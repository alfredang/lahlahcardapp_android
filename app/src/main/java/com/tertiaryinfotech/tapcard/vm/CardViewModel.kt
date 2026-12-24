package com.tertiaryinfotech.tapcard.vm

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tertiaryinfotech.tapcard.model.AnalyticsSummary
import com.tertiaryinfotech.tapcard.model.AppScreen
import com.tertiaryinfotech.tapcard.model.Appointment
import com.tertiaryinfotech.tapcard.model.CardChanges
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.ContactMatch
import com.tertiaryinfotech.tapcard.model.ContactMatcher
import com.tertiaryinfotech.tapcard.model.ContactMerge
import com.tertiaryinfotech.tapcard.model.ContactNotes
import com.tertiaryinfotech.tapcard.model.ContactTags
import com.tertiaryinfotech.tapcard.model.DigitalCard
import com.tertiaryinfotech.tapcard.model.Lead
import com.tertiaryinfotech.tapcard.model.Opportunities
import com.tertiaryinfotech.tapcard.model.SessionDuration
import com.tertiaryinfotech.tapcard.model.Task
import com.tertiaryinfotech.tapcard.model.UserSettings
import com.tertiaryinfotech.tapcard.model.tagList
import com.tertiaryinfotech.tapcard.model.updatedFromPicture
import com.tertiaryinfotech.tapcard.model.withTags
import com.tertiaryinfotech.tapcard.net.ApiConfig
import com.tertiaryinfotech.tapcard.net.ApiException
import com.tertiaryinfotech.tapcard.net.AuthResult
import com.tertiaryinfotech.tapcard.net.AuthStore
import com.tertiaryinfotech.tapcard.net.SESSION_EXPIRED_MESSAGE
import com.tertiaryinfotech.tapcard.net.SessionExpiredException
import com.tertiaryinfotech.tapcard.net.TapcardApi
import com.tertiaryinfotech.tapcard.ocr.CardScanner
import com.tertiaryinfotech.tapcard.util.PhoneContacts
import com.tertiaryinfotech.tapcard.util.Appearance
import com.tertiaryinfotech.tapcard.util.AppearanceStore
import com.tertiaryinfotech.tapcard.util.CardImageStore
import com.tertiaryinfotech.tapcard.util.CardImages
import com.tertiaryinfotech.tapcard.util.CardParser
import com.tertiaryinfotech.tapcard.util.ContactBanner
import com.tertiaryinfotech.tapcard.util.SignatureReader
import com.tertiaryinfotech.tapcard.util.CardStore
import com.tertiaryinfotech.tapcard.util.QrMode
import com.tertiaryinfotech.tapcard.util.SettingsStore
import com.tertiaryinfotech.tapcard.widget.WidgetStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** A simple alert payload surfaced by the UI. */
data class AppAlert(val title: String, val message: String)

/** Which step of the passwordless email-OTP flow the auth screen is on. */
enum class AuthStep { EMAIL, CODE }

/** Why the scanner was opened: to digitize YOUR paper card, or to save a person you met. */
enum class ScanIntent { MY_CARD, CONTACT }

/** A launcher shortcut asked for the Planner, listening for an opportunity or an appointment. */
enum class VoiceRequest { OPPORTUNITY, APPOINTMENT }

/** How "Use my LinkedIn photo" went. */
sealed interface LinkedInPhotoResult {
    data object Imported : LinkedInPhotoResult
    /** LinkedIn isn't connected yet: open LinkedIn's sign-in page ([url]) in a Custom Tab. */
    data class SignIn(val url: String) : LinkedInPhotoResult
    /** LinkedIn isn't switched on on the server: offer "Choose photo" instead. */
    data object NotAvailable : LinkedInPhotoResult
    data class Failed(val message: String) : LinkedInPhotoResult
}

/** The four tabs plus About: the screens that show the bottom bar and the Settings gear. */
val TabScreens = setOf(AppScreen.HOME, AppScreen.CONTACTS, AppScreen.PLANNER, AppScreen.ANALYTICS, AppScreen.ABOUT)

/**
 * Single source of truth for the app: holds the card list, the card being
 * edited/viewed, the active screen, auth state, and drives OCR + backend sync.
 *
 * When signed in, cards are backed by the shared web backend (two-way sync).
 * When signed out, the app works offline against local storage.
 */
class CardViewModel(app: Application) : AndroidViewModel(app) {

    private val store = CardStore(app)
    private val auth = AuthStore(app)
    private val settingsStore = SettingsStore(app)
    private val appearanceStore = AppearanceStore(app)
    private val cardImages = CardImageStore(app)
    private val json = Json { ignoreUnknownKeys = true }

    /** Light / Dark / System (Settings → Appearance). Per device, not synced. */
    var appearance by mutableStateOf(appearanceStore.load())
        private set

    fun chooseAppearance(value: Appearance) {
        appearance = value
        appearanceStore.save(value)
    }

    /**
     * Account preferences (country code, default QR). Cached locally and synced
     * with the web's /settings through `/api/mobile/settings`.
     */
    var settings by mutableStateOf(settingsStore.load())
        private set

    var screen by mutableStateOf(AppScreen.HOME)
        private set

    var cards by mutableStateOf<List<DigitalCard>>(emptyList())
        private set

    /** The card being edited (REVIEW) or shown (CARD). */
    var draft by mutableStateOf(DigitalCard())

    /** Leads captured from the user's web cards (server-backed; empty offline). */
    var leads by mutableStateOf<List<Lead>>(emptyList())
        private set

    /** People the user has saved (server-backed; empty offline). */
    var contacts by mutableStateOf<List<Contact>>(emptyList())
        private set

    var isPeopleLoading by mutableStateOf(false)
        private set

    /** Card-performance summary (server-backed; null until loaded). */
    var analytics by mutableStateOf<AnalyticsSummary?>(null)
        private set

    var isAnalyticsLoading by mutableStateOf(false)
        private set

    /** Planner: the signed-in user's tasks and appointments (server-backed). */
    var tasks by mutableStateOf<List<Task>>(emptyList())
        private set
    var appointments by mutableStateOf<List<Appointment>>(emptyList())
        private set
    var isPlannerLoading by mutableStateOf(false)
        private set

    /** Which draft field an AI request is currently generating ("bio"/"about"), or null. */
    var generatingField by mutableStateOf<String?>(null)
        private set

    var isScanning by mutableStateOf(false)
        private set

    var isPublishing by mutableStateOf(false)
        private set

    /** True while a create/update sync request is in flight. */
    var isSaving by mutableStateOf(false)
        private set

    var publishedUrl by mutableStateOf<String?>(null)

    var activeAlert by mutableStateOf<AppAlert?>(null)

    /** The card currently shown in the share bottom sheet, or null if closed. */
    var shareCard by mutableStateOf<DigitalCard?>(null)

    // ---- Auth state ----

    var token by mutableStateOf(auth.token)
        private set
    var authUserName by mutableStateOf(auth.userName)
        private set
    var authUserEmail by mutableStateOf(auth.userEmail)
        private set

    /** Whether the login/sign-up screen is showing. Defaults on when signed out. */
    var showAuth by mutableStateOf(auth.token == null)
        private set

    /**
     * While on the auth gate, whether to show the welcome landing page (vs the
     * actual sign-in / sign-up form). Blinq-style: land → choose Get started / Log in.
     */
    var authLanding by mutableStateOf(true)
        private set

    /** Whether the flow was entered via "Log in" (vs "Get started") — copy only. */
    var authStartInLogin by mutableStateOf(false)
        private set

    /** Current step of the passwordless flow: enter email → enter code. */
    var authStep by mutableStateOf(AuthStep.EMAIL)
        private set

    /** The email a code was sent to (carried into the verify step). */
    var authEmail by mutableStateOf("")
        private set

    var isAuthBusy by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)

    val isAuthenticated: Boolean get() = token != null

    /**
     * True while loading into the authenticated app — the "Hang tight!" splash is
     * shown while cards are fetched (on cold start when already signed in, and
     * right after a successful login). Logged-out users go straight to the welcome
     * page and never see it.
     */
    var isBooting by mutableStateOf(false)
        private set

    // ---- Biometric lock + "Stay signed in" (Settings → Security) ----

    /** Whether the app asks for fingerprint / face unlock when the sign-in lapses. */
    var biometricEnabled by mutableStateOf(auth.biometricEnabled)
        private set

    /** True while the signed-in app is hidden behind the unlock screen. */
    var isLocked by mutableStateOf(false)
        private set

    /** How long a sign-in lasts on this device before LahLah Card asks again. */
    var sessionDuration by mutableStateOf(SessionDuration.load(auth.sessionDays, auth.biometricEnabled))
        private set

    private var backgroundedAt = 0L

    /** Call only after a successful biometric prompt, so the lock can't be switched off by someone else. */
    fun setBiometricLock(enabled: Boolean) {
        auth.biometricEnabled = enabled
        biometricEnabled = enabled
        isLocked = false
    }

    fun chooseSessionDuration(value: SessionDuration) {
        sessionDuration = value
        auth.sessionDays = value.days
    }

    fun unlock() {
        isLocked = false
        markAuthenticated()
    }

    private fun markAuthenticated() {
        auth.lastAuthAt = System.currentTimeMillis()
    }

    fun onAppBackgrounded() {
        backgroundedAt = System.currentTimeMillis()
    }

    /**
     * Back in front: ask again when the "Stay signed in" time has run out (or,
     * for "every time", after a minute away). The minute's grace keeps the
     * camera, photo picker and share sheet — which all leave the activity for a
     * moment — from throwing up the unlock screen mid-task.
     */
    fun onAppForegrounded() {
        val away = if (backgroundedAt == 0L) 0L else System.currentTimeMillis() - backgroundedAt
        backgroundedAt = 0L
        if (token == null || isLocked) return
        if (System.currentTimeMillis() < externalFlowUntil) return // signing in to LinkedIn
        if (sessionLapsed(away, coldLaunch = false)) requireSignInAgain()
    }

    private fun sessionLapsed(awayMs: Long, coldLaunch: Boolean): Boolean =
        SessionDuration.lapsed(sessionDuration, auth.lastAuthAt, System.currentTimeMillis(), awayMs, coldLaunch)

    /**
     * The sign-in has run out: back to biometric unlock, or to the sign-in
     * screen (cards and settings stay cached on this device).
     */
    private fun requireSignInAgain() {
        if (biometricEnabled) {
            isLocked = true
            return
        }
        val notice = if (sessionDuration == SessionDuration.ALWAYS) {
            "Please sign in again."
        } else {
            "Please sign in again. LahLah Card keeps you signed in for ${sessionDuration.label}; you can change this in Settings."
        }
        endSession(notice)
    }

    // ---- Session expiry ----

    /**
     * A contact that was being saved when the session expired. Its form reopens
     * after sign-in, so a scan or anything typed is never lost.
     */
    var pendingContact by mutableStateOf(
        auth.pendingContact?.let { runCatching { json.decodeFromString<Contact>(it) }.getOrNull() },
    )
        private set

    private fun stashPendingContact(contact: Contact?) {
        pendingContact = contact
        auth.pendingContact = contact?.let { json.encodeToString(it) }
    }

    /**
     * The server answered 401: the 30-day token has expired or been revoked.
     * End the session and return to sign-in with a plain explanation. Cards and
     * settings already on screen stay cached; only the token goes.
     */
    private fun handleSessionExpired() {
        if (token == null) return
        endSession(SESSION_EXPIRED_MESSAGE)
    }

    /** Drop the token and return to sign-in with [notice]; cached cards and settings stay. */
    private fun endSession(notice: String) {
        auth.clearToken()
        token = null
        isLocked = false
        isBooting = false
        isSaving = false
        isPublishing = false
        shareCard = null
        activeAlert = null
        resetOtpFlow()
        authStartInLogin = true
        authLanding = false
        authError = notice
        showAuth = true
    }

    /** An alert for a failed call — silent when it failed because the session ended. */
    private fun alertFailure(title: String, error: Throwable, fallback: String = "Please try again.") {
        if (error is SessionExpiredException) return
        activeAlert = AppAlert(title, error.message ?: fallback)
    }

    init {
        TapcardApi.onSessionExpired = {
            viewModelScope.launch(Dispatchers.Main.immediate) { handleSessionExpired() }
        }
        if (token != null) {
            // Signed in before "Stay signed in" existed: the clock starts now.
            if (auth.lastAuthAt == 0L) markAuthenticated()
            if (sessionLapsed(0L, coldLaunch = true)) requireSignInAgain()
        }
        val t = token
        if (t != null) enterAppWithSplash(t, renew = true) else updateCards(store.allCards())
    }

    override fun onCleared() {
        TapcardApi.onSessionExpired = null
        super.onCleared()
    }

    /**
     * Show the splash while the initial card fetch validates the session. On a
     * cold start ([renew]) the stored token is first swapped for a fresh one, so
     * the session slides forward instead of dying 30 days after the last login.
     */
    private fun enterAppWithSplash(startToken: String, renew: Boolean = false) {
        isBooting = true
        viewModelScope.launch {
            var active = startToken
            if (renew) {
                val renewed = try {
                    TapcardApi.refreshToken(startToken)
                } catch (_: SessionExpiredException) {
                    return@launch // handleSessionExpired() already sent us to sign-in
                }
                if (renewed != null && token == startToken) {
                    active = renewed.token
                    auth.save(active, renewed.name ?: authUserName, renewed.email ?: authUserEmail)
                    token = active
                    renewed.name?.let { authUserName = it }
                    renewed.email?.let { authUserEmail = it }
                }
            }
            refreshSettings()
            TapcardApi.fetchCards(active)
                .onSuccess { updateCards(it) }
                .onFailure { if (cards.isEmpty()) updateCards(store.allCards()) }
            // Floor the splash so a fast fetch doesn't flash the mark on/off.
            delay(BOOT_MIN_MS)
            isBooting = false
            reopenPendingContact()
        }
    }

    /** After signing back in, reopen the contact that couldn't be saved (with its card photo). */
    private fun reopenPendingContact() {
        val pending = pendingContact ?: return
        if (token == null) return
        openContactForm(
            pending,
            photo = cardImages.read(CardImageStore.PENDING_ID),
            returnTo = AppScreen.CONTACTS,
        )
        contactRestored = true
    }

    private fun reload() {
        val t = token
        if (t != null) refreshFromServer() else updateCards(store.allCards())
    }

    private fun refreshFromServer() {
        val t = token ?: return
        refreshSettings()
        viewModelScope.launch {
            TapcardApi.fetchCards(t).onSuccess { updateCards(it) }
        }
    }

    // ---- Synced settings ----

    /** Pulls the latest preferences — picks up changes made on the web. */
    fun refreshSettings() {
        val t = token ?: return
        viewModelScope.launch {
            // Categories changed offline go up first, so the server's older list doesn't replace them.
            if (settingsStore.contactTagsDirty) {
                TapcardApi.updateSettings(t, contactTags = settings.contactTags)
                    .onSuccess { settingsStore.contactTagsDirty = false }
                    .onFailure { return@launch }
            }
            TapcardApi.fetchSettings(t).onSuccess(::applySettings)
        }
    }

    private fun applySettings(value: UserSettings) {
        settings = value
        settingsStore.save(value)
    }

    fun setCountryCode(code: String) =
        updateSettings(settings.copy(countryCode = code)) { TapcardApi.updateSettings(it, countryCode = code) }

    fun setDefaultQrMode(mode: QrMode) =
        updateSettings(settings.copy(qrMode = mode.serverValue)) { TapcardApi.updateSettings(it, qrMode = mode.serverValue) }

    /** Your own WhatsApp contact link ("https://wa.me/qr/…"), or "" to go back to the chat QR. */
    fun setWhatsappQr(link: String) =
        updateSettings(settings.copy(whatsappQr = link)) { TapcardApi.updateSettings(it, whatsappQr = link) }

    /** Optimistic: applies locally at once, then syncs; rolls back if the server refuses. */
    private fun updateSettings(next: UserSettings, push: suspend (String) -> Result<UserSettings>) {
        val previous = settings
        applySettings(next)
        val t = token ?: return
        viewModelScope.launch {
            push(t)
                .onSuccess(::applySettings)
                .onFailure {
                    applySettings(previous)
                    alertFailure("Couldn't save setting", it, "Please check your connection.")
                }
        }
    }

    /**
     * Changes a card's theme + accent straight from Settings, without opening the
     * editor. Signed in, the change syncs to the web card immediately.
     */
    fun updateCardDesign(card: DigitalCard, theme: String, accentColor: Long) =
        updateCardInPlace(card, card.copy(theme = theme, accentColor = accentColor), "Couldn't update design")

    /**
     * Picking a template on a card with its own banner ("Custom") switches back
     * to the template's artwork: the banner is cleared and the design set in one save.
     */
    fun pickTemplate(card: DigitalCard, theme: String) =
        updateCardInPlace(card, card.copy(theme = theme, coverBanner = ""), "Couldn't update design")

    /** Saves in flight; the list is refreshed from the server once they're all back. */
    private var cardSavesInFlight = 0

    /**
     * Saves a change to a card without opening the editor — a design tap in
     * Settings, a profile photo, a LinkedIn profile or WhatsApp number added from
     * the QR panel, or a custom banner removed. [card] is the card as the edit
     * began: only the fields that differ from it are sent and applied, so the
     * rest keeps what the server and this phone hold now (two saves in a row keep
     * each other's result). Applied at once, undone if the sync fails.
     */
    fun updateCardInPlace(
        card: DigitalCard,
        updated: DigitalCard,
        errorTitle: String = "Couldn't save your card",
        onDone: (Boolean) -> Unit = {},
    ) {
        val changes = CardChanges.changes(card, updated)
        if (changes.isEmpty()) {
            onDone(true)
            return
        }
        applyCardEdit(card.id, updated, card)
        val t = token
        if (t == null || card.createdAtEpoch == 0L) {
            if (t == null) cards.firstOrNull { it.id == card.id }?.let(store::save)
            onDone(true)
            return
        }
        cardSavesInFlight++
        viewModelScope.launch {
            TapcardApi.updateCard(t, card.id, changes)
                .onSuccess { onDone(true) }
                .onFailure {
                    applyCardEdit(card.id, card, updated) // put the edited fields back
                    alertFailure(errorTitle, it, "Please check your connection.")
                    onDone(false)
                }
            if (--cardSavesInFlight == 0) refreshFromServer()
        }
    }

    /** Applies an edit ([edited] vs [original]) to the list, the open card and the share sheet. */
    private fun applyCardEdit(id: String, edited: DigitalCard, original: DigitalCard) {
        updateCards(cards.map { if (it.id == id) it.applying(edited, original) else it })
        if (draft.id == id) draft = draft.applying(edited, original)
        shareCard?.let { if (it.id == id) shareCard = it.applying(edited, original) }
    }

    // ---- Your card: profile photo, WhatsApp default ----

    /** The profile-photo button on the Cards tab: a data URL or link, or "" to remove it. */
    fun setProfilePhoto(card: DigitalCard, photo: String) =
        updateCardInPlace(card, card.copy(profilePhoto = photo), "Couldn't save the photo")

    /**
     * "Use my LinkedIn photo": the server puts the LinkedIn photo on the card
     * (silently, once LinkedIn is connected). Not connected yet → the app opens
     * LinkedIn's sign-in ([LinkedInPhotoResult.SignIn]); the server finishes it
     * and sends the app back to `tapcard://linkedin` ([onLinkedInReturn]).
     */
    fun importLinkedInPhoto(
        card: DigitalCard,
        /** False for the quiet daily try: never start a sign-in nobody asked for. */
        offerSignIn: Boolean = true,
        onResult: (LinkedInPhotoResult) -> Unit = {},
    ) {
        val t = token ?: run {
            onResult(LinkedInPhotoResult.Failed("You're signed out. Sign in again."))
            return
        }
        viewModelScope.launch {
            TapcardApi.importLinkedInPhoto(t, card.id)
                .onSuccess { saved ->
                    applyCardEdit(card.id, card.copy(profilePhoto = saved.profilePhoto), card)
                    onResult(LinkedInPhotoResult.Imported)
                }
                .onFailure {
                    if (it is SessionExpiredException) return@onFailure
                    if (it is ApiException && it.connect) {
                        if (offerSignIn) onResult(linkedInSignIn(t, card.id))
                    } else {
                        onResult(LinkedInPhotoResult.Failed(it.message ?: "Please try again."))
                    }
                }
        }
    }

    /** LinkedIn's sign-in page for this card, or why it can't be offered. */
    private suspend fun linkedInSignIn(token: String, cardId: String): LinkedInPhotoResult =
        TapcardApi.linkedInConnectUrl(token, cardId).fold(
            onSuccess = { LinkedInPhotoResult.SignIn(it) },
            onFailure = {
                if (it is ApiException && it.status == 503) LinkedInPhotoResult.NotAvailable
                else LinkedInPhotoResult.Failed(it.message ?: "Please try again.")
            },
        )

    /** Until when coming back to the app skips the "Stay signed in" check (LinkedIn sign-in open). */
    private var externalFlowUntil = 0L

    /** Called as the LinkedIn sign-in opens: its round trip shouldn't lock the app. */
    fun beginLinkedInSignIn() {
        externalFlowUntil = System.currentTimeMillis() + 15 * 60_000L
    }

    /** Back from LinkedIn: tapcard://linkedin?status=ok | cancelled | error&message=… */
    fun onLinkedInReturn(status: String?, message: String?) {
        externalFlowUntil = 0L
        when (status) {
            "ok" -> {
                refreshFromServer()
                activeAlert = AppAlert("LinkedIn photo added", "Your LinkedIn photo is on your card.")
            }
            "cancelled" -> Unit
            else -> activeAlert = AppAlert(
                "Couldn't get your LinkedIn photo",
                message?.takeIf { it.isNotBlank() } ?: "Please try again, or choose a photo instead.",
            )
        }
    }

    /**
     * A card with no photo gets the LinkedIn one by default: tried quietly, at
     * most once a day per card, until it works or a photo is set.
     */
    fun importLinkedInPhotoIfMissing(card: DigitalCard) {
        if (token == null || card.createdAtEpoch == 0L || card.profilePhoto.isNotBlank()) return
        val key = "linkedinPhotoTried.${card.id}"
        val now = System.currentTimeMillis()
        if (now - settingsStore.time(key) < 86_400_000L) return
        settingsStore.setTime(key, now)
        importLinkedInPhoto(card, offerSignIn = false)
    }

    /**
     * Your card's WhatsApp defaults to its mobile — the number the WhatsApp QR
     * already chats with — so the card shows a WhatsApp row that matches the QR.
     * Done once per card: clearing WhatsApp afterwards is respected.
     */
    fun fillWhatsAppIfMissing(card: DigitalCard) {
        if (token == null || card.createdAtEpoch == 0L) return
        val key = "whatsappFilled.${card.id}"
        if (settingsStore.flag(key)) return
        if (card.whatsapp.isNotBlank()) {
            settingsStore.setFlag(key) // already has one: a later clear is the owner's choice
            return
        }
        val filled = card.withWhatsAppFromMobile() ?: return
        updateCardInPlace(card, filled, "Couldn't save your card") { ok -> if (ok) settingsStore.setFlag(key) }
    }

    /** Updates the card list and keeps the home-screen widget's card in sync. */
    private fun updateCards(list: List<DigitalCard>) {
        cards = list
        WidgetStore.savePrimary(getApplication(), list.firstOrNull())
    }

    /**
     * Every account contact into the phone's contacts (those not copied before),
     * at launch, so it happens without opening Contacts. [everyone] re-checks
     * people copied before (Settings → Add all contacts now). Null when the
     * contacts couldn't be loaded.
     */
    fun syncPhoneContacts(everyone: Boolean = false, done: (PhoneContacts.Summary?) -> Unit = {}) {
        val t = token ?: return done(null)
        viewModelScope.launch {
            val fetched = TapcardApi.fetchContacts(t).getOrNull()
            done(fetched?.let { PhoneContacts.saveAll(getApplication(), it, settings.countryCode, everyone) })
        }
    }

    /** Reloads the leads inbox + saved contacts from the backend. */
    fun refreshPeople() {
        val t = token ?: return
        isPeopleLoading = true
        viewModelScope.launch {
            TapcardApi.fetchLeads(t).onSuccess { leads = it }
            TapcardApi.fetchContacts(t).onSuccess {
                contacts = it
                learnTags(it)
                syncCardImages(it)
                // Anyone not yet in the phone's contacts (made on the web, iPhone…).
                launch { PhoneContacts.saveAll(getApplication(), it, settings.countryCode) }
            }
            isPeopleLoading = false
        }
    }

    // ---- Navigation ----

    fun goHome() {
        reload()
        screen = AppScreen.HOME
    }

    /** Why the current scan was started — drives where a scanned card lands. */
    var scanIntent by mutableStateOf(ScanIntent.CONTACT)
        private set

    /** Scan tab: capture someone you met → save to Contacts. */
    fun startScan() {
        scanIntent = ScanIntent.CONTACT
        screen = AppScreen.SCAN
    }

    /** "Create your first card": scan your own paper card to prefill YOUR card. */
    fun scanForMyCard() {
        scanIntent = ScanIntent.MY_CARD
        screen = AppScreen.SCAN
    }

    /** Where a scanned card should land, based on why the scanner was opened. */
    private fun scanDestination(): AppScreen =
        if (scanIntent == ScanIntent.MY_CARD) AppScreen.REVIEW else AppScreen.CONTACT_REVIEW

    /** Home's camera button, once you have a card: "whose card is this?" → the chosen scan. */
    fun scanFor(intent: ScanIntent) {
        scanIntent = intent
        screen = AppScreen.SCAN
    }

    fun startManualEntry() {
        draft = DigitalCard()
        draftOriginal = null
        screen = AppScreen.REVIEW
    }

    // ---- The contact form (scan to check, new contact, edit) ----

    /**
     * The contact on the form: pre-filled from a scan (or a match it updates),
     * blank for a new contact, a saved one to edit, or restored after the
     * session expired mid-save. Always editable.
     */
    var contactDraft by mutableStateOf(Contact())

    /**
     * Office, website, LinkedIn and opportunities: kept inside `notes` on the
     * server, edited on the form as fields and written back only on save.
     */
    var contactDetails by mutableStateOf(ContactNotes())

    /** Set when the capture matched someone already in Contacts or Leads. */
    var contactMerge by mutableStateOf<ContactMerge?>(null)
        private set

    /** The user chose "Save as a new contact instead". */
    var contactKeptSeparate by mutableStateOf(false)
        private set

    /** A just-scanned card's photo (JPEG), saved with the contact. */
    var contactPhoto by mutableStateOf<ByteArray?>(null)
        private set

    /**
     * True when the form's photo is a banner drawn from the details (a
     * screenshot has no paper card): it follows the fields as they're edited
     * and is drawn again on save.
     */
    var contactPhotoIsBanner by mutableStateOf(false)
        private set

    /** A shared or picked screenshot is being read. */
    var isReadingScreenshot by mutableStateOf(false)
        private set

    /** True when [contactDraft] came back from an interrupted save (shows a short note). */
    var contactRestored by mutableStateOf(false)
        private set

    /** True when the form holds a fresh scan (shows "nothing could be read" when it's empty). */
    var contactFromScan by mutableStateOf(false)
        private set

    /** Where the form goes back to: the scanner, or Contacts. */
    private var contactFormReturn = AppScreen.CONTACTS

    /** Bumped whenever card photos change on this phone, so thumbnails reload. */
    var cardPhotoVersion by mutableStateOf(0)
        private set

    /** Open the contact form. */
    fun openContactForm(
        contact: Contact = Contact(),
        merge: ContactMerge? = null,
        photo: ByteArray? = null,
        returnTo: AppScreen = AppScreen.CONTACTS,
        fromScan: Boolean = false,
    ) {
        // WhatsApp defaults to the mobile (no way to look a number up on WhatsApp).
        val start = contact.withWhatsAppFromMobile(settings.countryCode)
        contactDraft = start
        contactDetails = ContactNotes.parse(start.notes)
        contactMerge = merge
        contactKeptSeparate = false
        contactPhoto = photo
        contactPhotoIsBanner = false
        contactRestored = false
        contactFromScan = fromScan
        contactFormReturn = returnTo
        contactPictureNote = null
        learnTags(listOf(start))
        screen = AppScreen.CONTACT_REVIEW
    }

    /** "Save as a new contact instead": the capture on its own, not merged into the match. */
    fun keepContactSeparate() {
        val merge = contactMerge ?: return
        val asNew = merge.asNew.withWhatsAppFromMobile(settings.countryCode)
        contactDraft = asNew
        contactDetails = ContactNotes.parse(asNew.notes)
        contactKeptSeparate = true
    }

    /** The saved card photo of a contact, from this phone's copy. */
    fun cardPhotoFile(contactId: String) = cardImages.file(contactId)

    /** Leave the contact form without saving; a restored draft is dropped for good. */
    fun discardContactDraft() {
        val wasRestored = contactRestored
        stashPendingContact(null)
        if (wasRestored) cardImages.delete(CardImageStore.PENDING_ID)
        clearContactForm()
        if (contactFormReturn == AppScreen.SCAN && !wasRestored) startScan() else openContacts()
    }

    private fun clearContactForm() {
        contactPictureNote = null
        contactRestored = false
        contactDraft = Contact()
        contactDetails = ContactNotes()
        contactMerge = null
        contactKeptSeparate = false
        contactPhoto = null
        contactPhotoIsBanner = false
        contactFromScan = false
    }

    /**
     * "Enter manually" from the scanner. Manual entry needs an editable form:
     *  • MY_CARD  → the card editor (build your own card)
     *  • CONTACT  → the contact form, blank
     */
    fun enterScannedManually() {
        draft = DigitalCard()
        draftOriginal = null
        if (scanIntent == ScanIntent.MY_CARD) {
            screen = AppScreen.REVIEW
        } else {
            openContactForm(returnTo = AppScreen.SCAN)
        }
    }

    fun openCard(card: DigitalCard) {
        draft = card
        screen = AppScreen.CARD
    }

    /** The card as the editor opened it: a save sends only what changed since. */
    private var draftOriginal: DigitalCard? = null

    fun editDraft() {
        draftOriginal = draft
        screen = AppScreen.REVIEW
    }

    fun openContacts() {
        refreshPeople()
        screen = AppScreen.CONTACTS
    }

    fun openAnalytics() {
        refreshAnalytics()
        screen = AppScreen.ANALYTICS
    }

    fun openAbout() {
        screen = AppScreen.ABOUT
    }

    // ---- Planner (tasks + appointments) ----

    fun openPlanner() {
        refreshPlanner()
        // Opportunities and appointments link to contacts: have them to hand.
        if (contacts.isEmpty()) refreshPeople()
        screen = AppScreen.PLANNER
    }

    /** Set by a launcher shortcut; the Planner opens the matching form, listening. */
    var voiceRequest by mutableStateOf<VoiceRequest?>(null)

    /** "Add opportunity" / "Set appointment" from the launcher: the Planner, listening. */
    fun launchVoice(request: VoiceRequest) {
        if (!isAuthenticated) {
            activeAlert = AppAlert("Sign in needed", "Sign in to add opportunities and appointments.")
            return
        }
        voiceRequest = request
        openPlanner()
    }

    fun refreshPlanner() {
        val t = token ?: return
        isPlannerLoading = true
        viewModelScope.launch {
            TapcardApi.fetchTasks(t).onSuccess { tasks = it }
            TapcardApi.fetchAppointments(t).onSuccess { appointments = it }
            isPlannerLoading = false
        }
    }

    /** Topic tags to pick from: the defaults plus every tag on an opportunity. */
    val opportunityTags: List<String> get() = Opportunities.tags(tasks)

    fun contact(id: String?): Contact? = if (id.isNullOrBlank()) null else contacts.firstOrNull { it.id == id }

    /** Creates or updates an opportunity; [onSaved] closes the form. */
    fun saveOpportunity(task: Task, onSaved: () -> Unit) {
        val t = token ?: return
        if (task.title.isBlank()) {
            activeAlert = AppAlert("What's the opportunity?", "Say it or type a short title first.")
            return
        }
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            val result = if (task.id.isBlank()) TapcardApi.createTask(t, task) else TapcardApi.updateTask(t, task)
            isSaving = false
            result
                .onSuccess { saved ->
                    tasks = if (tasks.any { it.id == saved.id }) tasks.map { if (it.id == saved.id) saved else it } else listOf(saved) + tasks
                    onSaved()
                }
                .onFailure { alertFailure("Couldn't save the opportunity", it, "Please try again.") }
        }
    }

    /** Optimistically flip a task between DONE and TODO. */
    fun toggleTask(task: Task) {
        val t = token ?: return
        val next = if (task.isDone) "TODO" else "DONE"
        tasks = tasks.map { if (it.id == task.id) it.copy(status = next) else it }
        viewModelScope.launch {
            TapcardApi.setTaskStatus(t, task.id, next).onFailure { refreshPlanner() }
        }
    }

    fun removeTask(task: Task) {
        val t = token ?: return
        tasks = tasks.filterNot { it.id == task.id }
        viewModelScope.launch {
            // A refused delete puts the row back and says why.
            TapcardApi.deleteTask(t, task.id).onFailure {
                refreshPlanner()
                alertFailure("Couldn't delete the opportunity", it)
            }
        }
    }

    /** Creates or updates an appointment; [onSaved] closes the form. */
    fun saveAppointment(appt: Appointment, onSaved: () -> Unit) {
        val t = token ?: return
        if (appt.name.isBlank()) {
            activeAlert = AppAlert("Who is it with?", "Choose a contact or add a name for this appointment.")
            return
        }
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            val result = if (appt.id.isBlank()) TapcardApi.createAppointment(t, appt) else TapcardApi.updateAppointment(t, appt)
            isSaving = false
            result
                .onSuccess { saved ->
                    appointments = if (appointments.any { it.id == saved.id }) {
                        appointments.map { if (it.id == saved.id) saved else it }
                    } else {
                        appointments + saved
                    }
                    onSaved()
                }
                .onFailure { alertFailure("Couldn't save the appointment", it, "Please try again.") }
        }
    }

    fun removeAppointment(appt: Appointment) {
        val t = token ?: return
        appointments = appointments.filterNot { it.id == appt.id }
        viewModelScope.launch {
            TapcardApi.deleteAppointment(t, appt.id).onFailure {
                refreshPlanner()
                alertFailure("Couldn't delete the appointment", it)
            }
        }
    }

    /** The tab Settings was opened from (the gear sits on every tab). */
    private var settingsReturn = AppScreen.HOME

    fun openSettings() {
        if (screen != AppScreen.SETTINGS) settingsReturn = screen
        screen = AppScreen.SETTINGS
    }

    fun closeSettings() {
        when (val back = settingsReturn.takeIf { it in TabScreens } ?: AppScreen.HOME) {
            AppScreen.HOME -> goHome()
            AppScreen.CONTACTS -> openContacts()
            AppScreen.PLANNER -> openPlanner()
            AppScreen.ANALYTICS -> openAnalytics()
            else -> screen = back
        }
    }

    /** Opens the share bottom sheet for [card]. */
    fun openShare(card: DigitalCard) {
        shareCard = card
    }

    fun dismissShare() {
        shareCard = null
    }

    /** Reloads the card-performance summary from the backend. */
    fun refreshAnalytics() {
        val t = token ?: return
        isAnalyticsLoading = true
        viewModelScope.launch {
            TapcardApi.fetchAnalytics(t).onSuccess { analytics = it }
            isAnalyticsLoading = false
        }
    }

    // ---- People (leads + contacts) ----

    /** Saves the contact form: a new contact, an edit, or a capture merged into a match. */
    fun saveContactForm() {
        val t = token ?: run {
            activeAlert = AppAlert("Sign in needed", "Sign in to save contacts to your account.")
            return
        }
        val contact = contactDraft.copy(notes = contactDetails.composed).withWhatsAppFromMobile(settings.countryCode)
        if (contact.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before saving this contact.")
            return
        }
        if (isSaving) return
        isSaving = true
        // A screenshot's banner is drawn from the details as saved.
        val photo = if (contactPhotoIsBanner) runCatching { ContactBanner.jpeg(contact, contactDetails) }.getOrNull() else contactPhoto
        val merge = contactMerge
        val keptSeparate = contactKeptSeparate
        val restored = contactRestored
        viewModelScope.launch {
            val result = if (contact.id.isBlank()) TapcardApi.createContact(t, contact)
            else TapcardApi.updateContact(t, contact)
            result
                .onSuccess { saved ->
                    isSaving = false
                    when {
                        photo != null -> storeCardPhoto(saved.id, photo)
                        restored -> cardImages.read(CardImageStore.PENDING_ID)?.let { storeCardPhoto(saved.id, it) }
                    }
                    cardImages.delete(CardImageStore.PENDING_ID)
                    // A matched lead is now this contact: clear it from the inbox.
                    val lead = (merge?.match as? ContactMatch.SavedLead)?.lead
                    if (lead != null && !keptSeparate) {
                        TapcardApi.deleteLead(t, lead.id)
                        leads = leads.filterNot { it.id == lead.id }
                    }
                    upsertContact(saved)
                    stashPendingContact(null)
                    clearContactForm()
                    openContacts()
                }
                .onFailure {
                    isSaving = false
                    // Keep what was scanned or typed; the form reopens after sign-in.
                    if (it is SessionExpiredException) {
                        stashPendingContact(contact)
                        if (photo != null) cardImages.save(CardImageStore.PENDING_ID, photo)
                    }
                    alertFailure("Couldn't save the contact", it, "Please try again.")
                }
        }
    }

    private fun upsertContact(saved: Contact) {
        // Into the phone's contacts too (Settings → Save to phone contacts).
        viewModelScope.launch { PhoneContacts.save(getApplication(), saved, settings.countryCode) }
        contacts = if (contacts.any { it.id == saved.id }) {
            contacts.map { if (it.id == saved.id) saved else it }
        } else {
            listOf(saved) + contacts
        }
    }

    /** Saves edits to an existing contact (synced to the web CRM). */
    fun updateContact(contact: Contact) {
        val t = token ?: return
        if (contact.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before saving this contact.")
            return
        }
        viewModelScope.launch {
            TapcardApi.updateContact(t, contact)
                .onSuccess(::upsertContact)
                .onFailure {
                    if (it is SessionExpiredException) stashPendingContact(contact)
                    alertFailure("Couldn't save", it, "Please try again.")
                }
        }
    }

    fun deleteContact(contact: Contact) {
        val t = token ?: return
        viewModelScope.launch {
            TapcardApi.deleteContact(t, contact.id)
                .onSuccess {
                    // The server deletes the card photo with the contact.
                    cardImages.delete(contact.id)
                    contacts = contacts.filterNot { it.id == contact.id }
                    if (screen == AppScreen.CONTACT_REVIEW && contactDraft.id == contact.id) {
                        clearContactForm()
                        openContacts()
                    } else {
                        refreshPeople()
                    }
                }
                .onFailure { alertFailure("Couldn't delete", it, "Please try again.") }
        }
    }

    /**
     * Converts a captured lead into a saved contact, then dismisses the lead.
     * Someone already in Contacts gets the lead's details added instead of a
     * second entry.
     */
    fun saveLeadAsContact(lead: Lead) {
        val t = token ?: return
        val draft = ContactMatcher.draft(lead.toContact(), contacts, emptyList(), settings.countryCode)
        val contact = draft.contact.withWhatsAppFromMobile(settings.countryCode)
        viewModelScope.launch {
            val result = if (contact.id.isBlank()) TapcardApi.createContact(t, contact)
            else TapcardApi.updateContact(t, contact)
            result
                .onSuccess { saved ->
                    TapcardApi.deleteLead(t, lead.id)
                    leads = leads.filterNot { it.id == lead.id }
                    upsertContact(saved)
                    refreshPeople()
                }
                .onFailure { alertFailure("Couldn't save", it, "Please try again.") }
        }
    }

    fun dismissLead(lead: Lead) {
        val t = token ?: return
        viewModelScope.launch {
            TapcardApi.deleteLead(t, lead.id)
                .onSuccess { refreshPeople() }
                .onFailure { alertFailure("Couldn't dismiss", it, "Please try again.") }
        }
    }

    // ---- Card photos (the scanned business card on a contact) ----

    /** Keep the photo on this phone, then upload it; a failed upload is retried on the next sync. */
    private fun storeCardPhoto(contactId: String, jpeg: ByteArray) {
        cardImages.save(contactId, jpeg)
        cardImages.markUpload(contactId)
        cardPhotoVersion++
        val t = token ?: return
        viewModelScope.launch {
            TapcardApi.uploadCardImage(t, contactId, jpeg).onSuccess { at ->
                cardImages.setStamp(contactId, at)
                cardImages.clearUpload(contactId)
                contacts = contacts.map { if (it.id == contactId) it.copy(cardImageAt = at) else it }
            }
        }
    }

    private var isSyncingImages = false

    /**
     * Bring this phone's card photos level with the server: upload the ones
     * still waiting, download any that are new or changed (`cardImageAt`
     * differs from the copy here), and drop copies of photos removed elsewhere.
     */
    private fun syncCardImages(list: List<Contact>) {
        val t = token ?: return
        if (isSyncingImages) return
        isSyncingImages = true
        viewModelScope.launch {
            var changed = false
            val byId = list.associateBy { it.id }
            for (id in cardImages.pendingUploads()) {
                if (byId[id] == null) continue // not (yet) in this list
                val bytes = cardImages.read(id)
                if (bytes == null) {
                    cardImages.clearUpload(id)
                    continue
                }
                TapcardApi.uploadCardImage(t, id, bytes).onSuccess { at ->
                    cardImages.setStamp(id, at)
                    cardImages.clearUpload(id)
                }
            }
            val waiting = cardImages.pendingUploads()
            for (contact in list) {
                if (contact.id in waiting) continue
                val at = contact.cardImageAt
                if (at.isBlank()) {
                    // Removed on the server (or never there) — but keep a photo that hasn't been uploaded.
                    if (cardImages.stamp(contact.id).isNotBlank()) {
                        cardImages.delete(contact.id)
                        changed = true
                    }
                    continue
                }
                if (cardImages.has(contact.id) && cardImages.stamp(contact.id) == at) continue
                TapcardApi.downloadCardImage(t, contact.id).onSuccess { bytes ->
                    if (bytes != null) {
                        cardImages.save(contact.id, bytes)
                        cardImages.setStamp(contact.id, at)
                        changed = true
                    }
                }
            }
            isSyncingImages = false
            if (changed) cardPhotoVersion++
        }
    }

    // ---- Contact categories (tags) ----

    /** The categories to choose from: the account's list, or the defaults while it has none. */
    val contactTags: List<String> get() = ContactTags.effective(settings.contactTags)

    /** Add any category these contacts carry that isn't in the list yet (one typed on the web, say). */
    fun learnTags(from: List<Contact>) {
        val tags = contactTags.toMutableList()
        for (tag in from.flatMap { it.tagList }) {
            if (tags.none { ContactTags.same(it, tag) }) tags += tag
        }
        if (tags != contactTags) pushContactTags(tags, quiet = true)
    }

    /** The category as stored: an existing one with that name (any case), or the new one added. */
    fun addTag(name: String): String? {
        val clean = ContactTags.clean(name)
        if (clean.isEmpty()) return null
        contactTags.firstOrNull { ContactTags.same(it, clean) }?.let { return it }
        pushContactTags(contactTags + clean)
        return clean
    }

    /** Moves a category up (-1) or down (+1) the list. */
    fun moveTag(tag: String, delta: Int) {
        val tags = contactTags.toMutableList()
        val from = tags.indexOfFirst { ContactTags.same(it, tag) }
        val to = from + delta
        if (from < 0 || to !in tags.indices) return
        tags.add(to, tags.removeAt(from))
        pushContactTags(tags)
    }

    /** True while a rename or delete updates the contacts. */
    var isRetagging by mutableStateOf(false)
        private set

    /** Rename a category on every contact that has it. Renaming onto another category's name merges the two. */
    fun renameTag(old: String, newName: String) {
        val new = ContactTags.clean(newName)
        if (new.isEmpty() || new == old) return
        retag({ tags ->
            if (tags.none { ContactTags.same(it, old) }) return@retag null
            val result = mutableListOf<String>()
            for (tag in tags) {
                val renamed = if (ContactTags.same(tag, old)) new else tag
                if (result.none { ContactTags.same(it, renamed) }) result += renamed
            }
            result
        }) {
            val tags = contactTags.toMutableList()
            val merging = tags.any { ContactTags.same(it, new) && !ContactTags.same(it, old) }
            if (merging) {
                tags.removeAll { ContactTags.same(it, old) }
            } else {
                val i = tags.indexOfFirst { ContactTags.same(it, old) }
                if (i >= 0) tags[i] = new
            }
            pushContactTags(tags)
        }
    }

    /** Remove a category from the list and from every contact that has it. The contacts are kept. */
    fun deleteTag(tag: String) {
        retag({ tags ->
            if (tags.any { ContactTags.same(it, tag) }) tags.filterNot { ContactTags.same(it, tag) } else null
        }) {
            pushContactTags(contactTags.filterNot { ContactTags.same(it, tag) })
        }
    }

    /** Apply [change] (null = leave alone) to each contact's categories, save the ones that changed, then [after]. */
    private fun retag(change: (List<String>) -> List<String>?, after: () -> Unit) {
        val t = token ?: return
        if (isRetagging) return
        isRetagging = true
        viewModelScope.launch {
            var failed: Throwable? = null
            for (contact in contacts) {
                val tags = change(contact.tagList) ?: continue
                TapcardApi.updateContact(t, contact.withTags(tags))
                    .onSuccess(::upsertContact)
                    .onFailure { failed = it }
                if (failed != null) break
            }
            isRetagging = false
            val error = failed
            if (error != null) alertFailure("Couldn't update the category", error, "Please try again.")
            else after()
        }
    }

    /** Save the category list on the account (synced with the web and iOS). Kept here if offline. */
    private fun pushContactTags(tags: List<String>, quiet: Boolean = false) {
        applySettings(settings.copy(contactTags = tags))
        val t = token ?: return
        viewModelScope.launch {
            TapcardApi.updateSettings(t, contactTags = tags)
                .onSuccess {
                    settingsStore.contactTagsDirty = false
                    applySettings(it)
                }
                .onFailure {
                    settingsStore.contactTagsDirty = true
                    if (!quiet) alertFailure("Couldn't sync categories", it, "Saved on this phone; they'll sync when you're back online.")
                }
        }
    }

    // ---- Auth actions ----

    fun openAuth() {
        authError = null
        authLanding = true
        showAuth = true
    }

    /** From the welcome landing → open the email step (sign-up framing). */
    fun beginSignUp() {
        resetOtpFlow()
        authStartInLogin = false
        authLanding = false
    }

    /** From the welcome landing → open the email step (login framing). */
    fun beginLogin() {
        resetOtpFlow()
        authStartInLogin = true
        authLanding = false
    }

    /** From the form's back arrow → return to the welcome landing. */
    fun backToWelcome() {
        authError = null
        authLanding = true
    }

    private fun resetOtpFlow() {
        authStep = AuthStep.EMAIL
        authEmail = ""
        authError = null
        isAuthBusy = false
    }

    private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    /** Step 1 — email a 6-digit code, then advance to the code step. */
    fun requestOtp(email: String) {
        val trimmed = email.trim()
        if (!emailRegex.matches(trimmed)) {
            authError = "Enter a valid email address."
            return
        }
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.requestOtp(trimmed)
                .onSuccess {
                    authEmail = trimmed
                    authStep = AuthStep.CODE
                    isAuthBusy = false
                }
                .onFailure {
                    authError = it.message ?: "Couldn't send the code. Try again."
                    isAuthBusy = false
                }
        }
    }

    /** Step 2 — verify the code (and name for new accounts) → sign in. */
    fun verifyOtp(code: String, name: String? = null) {
        if (code.trim().length < 4) {
            authError = "Enter the code from your email."
            return
        }
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.verifyOtp(authEmail, code.trim(), name?.takeIf { it.isNotBlank() })
                .onSuccess { onAuthSuccess(it) }
                .onFailure {
                    authError = it.message ?: "That code didn't work."
                    isAuthBusy = false
                }
        }
    }

    /** Re-send a fresh code to the same email. */
    fun resendOtp() {
        if (authEmail.isNotBlank()) requestOtp(authEmail)
    }

    /** Back arrow on the code step → return to the email step. */
    fun backToEmailStep() {
        authStep = AuthStep.EMAIL
        authError = null
        isAuthBusy = false
    }

    // ---- Google sign-in ----

    /**
     * Completes sign-in with a Google ID token from the system account picker
     * (see [com.tertiaryinfotech.tapcard.net.requestGoogleIdToken]). Same flow as
     * OTP/password: a new Google account is created server-side, an existing one
     * signs straight in.
     */
    fun signInWithGoogle(idToken: String) {
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.googleSignIn(idToken, null)
                .onSuccess { onAuthSuccess(it) }
                .onFailure {
                    authError = it.message ?: "Google sign-in failed. Try again."
                    isAuthBusy = false
                }
        }
    }

    // ---- Password auth ----

    /** Create a new account with name + email + password. */
    fun signUpWithPassword(name: String, email: String, password: String) {
        val e = email.trim()
        if (name.isBlank()) { authError = "Enter your name."; return }
        if (!emailRegex.matches(e)) { authError = "Enter a valid email address."; return }
        if (password.length < 6) { authError = "Use a password of at least 6 characters."; return }
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.register(name.trim(), e, password)
                .onSuccess { onAuthSuccess(it) }
                .onFailure {
                    authError = it.message ?: "Couldn't create your account. Try again."
                    isAuthBusy = false
                }
        }
    }

    /** Log in with email + password. */
    fun logInWithPassword(email: String, password: String) {
        val e = email.trim()
        if (!emailRegex.matches(e)) { authError = "Enter a valid email address."; return }
        if (password.isBlank()) { authError = "Enter your password."; return }
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.login(e, password)
                .onSuccess { onAuthSuccess(it) }
                .onFailure {
                    authError = it.message ?: "Invalid email or password."
                    isAuthBusy = false
                }
        }
    }

    private fun onAuthSuccess(result: AuthResult) {
        // A new sign-in replaces any lock set up for the previous session.
        auth.biometricEnabled = false
        biometricEnabled = false
        isLocked = false
        activeAlert = null
        auth.save(result.token, result.name, result.email)
        markAuthenticated()
        token = result.token
        authUserName = result.name
        authUserEmail = result.email
        isAuthBusy = false
        authError = null
        showAuth = false
        screen = AppScreen.HOME
        // Show "Hang tight!" while the freshly signed-in account's cards load.
        enterAppWithSplash(result.token)
    }

    fun logout() {
        auth.clear()
        // Other people's card photos and the account's settings leave this phone.
        cardImages.clearAll()
        settingsStore.clear()
        settings = UserSettings()
        biometricEnabled = false
        sessionDuration = SessionDuration.load(auth.sessionDays, biometricEnabled = false)
        isLocked = false
        pendingContact = null
        clearContactForm()
        token = null
        authUserName = null
        authUserEmail = null
        updateCards(store.allCards())
        leads = emptyList()
        contacts = emptyList()
        analytics = null
        screen = AppScreen.HOME
        // Return to the welcome landing page, not the offline home.
        authLanding = true
        showAuth = true
    }

    /** Permanently deletes the signed-in account, then drops back to the offline home. */
    fun deleteAccount() {
        val email = authUserEmail ?: return
        val authToken = token ?: return
        viewModelScope.launch {
            TapcardApi.deleteAccount(authToken, email)
                .onSuccess { logout() }
                .onFailure { alertFailure("Couldn't delete account", it, "Please try again.") }
        }
    }

    // ---- AI text generation ----

    /**
     * Drafts the given [field] ("bio" or "about") from the current name/title/company
     * via the backend AI, writing the result straight into the draft. Requires sign-in.
     */
    fun generateField(field: String) {
        val t = token
        if (t == null) {
            activeAlert = AppAlert(
                "Sign in for AI",
                "Writing with AI needs a LahLah Card account. Sign in, then try again.",
            )
            return
        }
        if (draft.name.isBlank()) {
            activeAlert = AppAlert("Add a name first", "The AI needs at least a name to write from.")
            return
        }
        if (generatingField != null) return
        generatingField = field
        viewModelScope.launch {
            val result = TapcardApi.generateText(t, field, draft.name, draft.title, draft.company)
            generatingField = null
            result.onSuccess { text ->
                draft = when (field) {
                    "about" -> draft.copy(about = text)
                    else -> draft.copy(bio = text)
                }
            }.onFailure {
                alertFailure("AI couldn't write that", it, "Please try again.")
            }
        }
    }

    // ---- Scanning ----

    /**
     * A QR / barcode was detected live from the camera stream — go straight to
     * review with its details. Guarded so late frames can't re-trigger after we
     * navigate away from the scanner.
     */
    fun onScannedCard(card: DigitalCard) {
        if (screen != AppScreen.SCAN) return
        isScanning = true
        viewModelScope.launch {
            val enriched = enrichIfTapcardLink(card)
            if (scanIntent == ScanIntent.MY_CARD) {
                isScanning = false
                draft = enriched
                draftOriginal = null
                screen = AppScreen.REVIEW
                return@launch
            }
            // Someone already saved: update them, not a duplicate. (Leads aren't
            // offered here: a lead becomes a contact through its own "Save".)
            val (known, _) = matchingPool(includeLeads = false)
            isScanning = false
            val draft = ContactMatcher.draft(enriched.toContact(), known, emptyList(), settings.countryCode)
            openContactForm(draft.contact, draft.merge, returnTo = AppScreen.SCAN, fromScan = true)
        }
    }

    /**
     * If a scanned QR was really a LahLah Card web-card link (…/c/slug), pull the full
     * card from the backend so the review shows the person's real details — not
     * just the bare URL. Falls back to the original card if the lookup fails.
     */
    private suspend fun enrichIfTapcardLink(card: DigitalCard): DigitalCard {
        val slug = Regex("/c/([A-Za-z0-9_-]+)").find(card.website)?.groupValues?.get(1)
            ?: return card
        return TapcardApi.fetchPublicCard(slug).getOrNull() ?: card
    }

    /**
     * Who's already saved, fetched fresh for matching a capture (offline or
     * signed out: what's on screen, or nobody).
     */
    private suspend fun matchingPool(includeLeads: Boolean): Pair<List<Contact>, List<Lead>> {
        val t = token ?: return contacts to (if (includeLeads) leads else emptyList())
        return coroutineScope {
            val c = async { TapcardApi.fetchContacts(t).getOrNull() }
            val l = async { if (includeLeads) TapcardApi.fetchLeads(t).getOrNull() else null }
            val fetchedContacts = c.await()?.also { contacts = it } ?: contacts
            val fetchedLeads = l.await()?.also { leads = it } ?: if (includeLeads) leads else emptyList()
            fetchedContacts to fetchedLeads
        }
    }

    fun onImageCaptured(uri: Uri) {
        isScanning = true
        val forContact = scanIntent == ScanIntent.CONTACT
        viewModelScope.launch {
            val result = runCatching {
                // Universal scan: try a QR/barcode first (vCard/MECARD/profile link),
                // then fall back to reading the printed text (OCR).
                val base = CardScanner.scanCardFromQr(getApplication(), uri)
                    ?: CardParser.parse(
                        withContext(Dispatchers.Default) { CardScanner.recognize(getApplication(), uri) },
                    )
                // If it was a LahLah Card link, pull the full card behind that slug.
                enrichIfTapcardLink(base)
            }
            if (!forContact) {
                isScanning = false
                result.onSuccess { parsed ->
                    draft = if (parsed.isBlank) {
                        activeAlert = AppAlert(
                            "No text found",
                            "Couldn't read any details from that photo. Try again with better lighting, or fill the card in by hand.",
                        )
                        DigitalCard()
                    } else {
                        parsed
                    }
                }.onFailure {
                    alertFailure("Scan failed", it, "Could not process the image.")
                    draft = DigitalCard()
                }
                draftOriginal = null
                screen = AppScreen.REVIEW
                return@launch
            }
            // Someone else's card: keep the photo with the contact, and match the
            // scan against who's already saved so a re-scan updates them.
            val photo = CardImages.jpegBytes(getApplication(), uri)
            val (known, knownLeads) = matchingPool(includeLeads = true)
            isScanning = false
            result.exceptionOrNull()?.let { alertFailure("Scan failed", it, "Could not process the image.") }
            // A card that can't be read still opens the form, empty, to fill in.
            val scanned = result.getOrNull()?.takeUnless { it.isBlank }?.toContact() ?: Contact()
            val draft = ContactMatcher.draft(scanned, known, knownLeads, settings.countryCode)
            openContactForm(draft.contact, draft.merge, photo, returnTo = AppScreen.SCAN, fromScan = true)
        }
    }

    /**
     * A screenshot (an email signature, a web page) shared to LahLah Card or
     * picked in Contacts, or a camera photo of a signature on a screen or
     * paper (same path, no card crop): read it on-device, keep only the signature, match it
     * against who's saved, and open the contact form with a business-card
     * banner drawn from the details. A matched contact's real card photo is
     * never replaced.
     */
    fun importScreenshot(uri: Uri) {
        if (isReadingScreenshot) return
        isReadingScreenshot = true
        viewModelScope.launch {
            val text = runCatching { withContext(Dispatchers.Default) { CardScanner.recognize(getApplication(), uri) } }
            text.exceptionOrNull()?.let {
                isReadingScreenshot = false
                alertFailure("Couldn't read the picture", it, "Try another picture.")
                return@launch
            }
            val captured = SignatureReader.contact(text.getOrDefault("").lines(), settings.countryCode, ownEmails())
            val (known, knownLeads) = matchingPool(includeLeads = true)
            val draft = ContactMatcher.draft(captured, known, knownLeads, settings.countryCode)
            val matchedId = draft.contact.id
            val hasPhoto = matchedId.isNotBlank() &&
                (cardImages.has(matchedId) || known.firstOrNull { it.id == matchedId }?.cardImageAt?.isNotBlank() == true)
            isReadingScreenshot = false
            openContactForm(draft.contact, draft.merge, null, returnTo = AppScreen.CONTACTS, fromScan = true)
            contactPhotoIsBanner = !hasPhoto && captured != Contact()
        }
    }

    /** "Update from a photo or screenshot" on the contact form is reading a picture. */
    var isReadingContactPicture by mutableStateOf(false)
        private set
    /** What that update did: "Updated Email, Mobile from the photo — check and Save." */
    var contactPictureNote by mutableStateOf<String?>(null)
        private set

    /** Your addresses (account, your cards): the To/Cc of an email, never the contact's. */
    private fun ownEmails(): Set<String> =
        (listOfNotNull(authUserEmail) + cards.map { it.email }).filter { it.isNotBlank() }.toSet()

    /**
     * The open contact form updated from a photo or screenshot of the same
     * person: read like a signature screenshot, then merged into the form
     * (new values win, replaced ones go to the notes' history). The name and
     * card photo stay; nothing is saved until Save.
     */
    fun updateContactFromPicture(uri: Uri) {
        if (isReadingContactPicture) return
        isReadingContactPicture = true
        contactPictureNote = null
        viewModelScope.launch {
            val text = runCatching { withContext(Dispatchers.Default) { CardScanner.recognize(getApplication(), uri) } }
            isReadingContactPicture = false
            text.exceptionOrNull()?.let {
                alertFailure("Couldn't read the picture", it, "Try another picture.")
                return@launch
            }
            if (screen != AppScreen.CONTACT_REVIEW) return@launch
            val read = SignatureReader.contact(text.getOrDefault("").lines(), settings.countryCode, ownEmails())
            val base = contactDraft.copy(notes = contactDetails.composed)
            val (updated, changes) = base.updatedFromPicture(read, settings.countryCode)
            contactDraft = updated
            contactDetails = ContactNotes.parse(updated.notes)
            contactPictureNote = if (changes.isEmpty()) {
                "Nothing new found in the picture."
            } else {
                val labels = changes.map { when (it) { "Phone" -> "Mobile"; "Office" -> "Office no."; else -> it } }
                "Updated ${labels.joinToString(", ")} from the photo — check and Save."
            }
        }
    }

    // ---- Persistence (local or synced) ----

    fun saveDraft(now: Long) {
        if (draft.isBlank) {
            activeAlert = AppAlert("Nothing to save", "Add at least a name, phone or email first.")
            return
        }

        val t = token
        if (t == null) {
            // Offline: save locally (existing behavior).
            val toSave = if (draft.createdAtEpoch == 0L) draft.copy(createdAtEpoch = now) else draft
            draft = toSave
            store.save(toSave)
            reload()
            screen = AppScreen.CARD
            return
        }

        // Signed in: sync to the backend. A name is required server-side.
        if (draft.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before saving this card.")
            return
        }
        if (isSaving) return
        val isNew = draft.createdAtEpoch == 0L
        // An edit sends only the fields that changed since the editor opened, so
        // a photo or link set elsewhere since isn't blanked by this copy.
        val original = draftOriginal ?: cards.firstOrNull { it.id == draft.id }
        val changes = if (isNew || original == null) emptyMap() else CardChanges.changes(original, draft)
        if (!isNew && original != null && changes.isEmpty()) {
            screen = AppScreen.CARD
            return
        }
        isSaving = true
        val edited = draft
        viewModelScope.launch {
            val result = if (isNew || original == null) TapcardApi.createCard(t, edited)
            else TapcardApi.updateCard(t, edited.id, changes)
            isSaving = false
            result.onSuccess { saved ->
                draft = saved
                draftOriginal = null
                updateCards(cards.map { if (it.id == saved.id) saved else it })
                refreshFromServer()
                screen = AppScreen.CARD
            }.onFailure {
                alertFailure("Couldn't save", it, "Please check your connection and try again.")
            }
        }
    }

    fun deleteCard(card: DigitalCard) {
        val t = token
        if (t == null) {
            store.delete(card.id)
            reload()
            if (draft.id == card.id) screen = AppScreen.HOME
            return
        }
        viewModelScope.launch {
            TapcardApi.deleteCard(t, card.id)
                .onSuccess {
                    refreshFromServer()
                    if (draft.id == card.id) screen = AppScreen.HOME
                }
                .onFailure {
                    alertFailure("Couldn't delete", it, "Please try again.")
                }
        }
    }

    // ---- Web publishing (onboard) ----

    fun publishDraft() {
        val card = draft
        if (card.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before publishing this card to the web.")
            return
        }
        if (card.email.isBlank()) {
            activeAlert = AppAlert(
                "Email needed",
                "Publishing creates a live web card and an account, which needs a valid email address. Add one to the card first.",
            )
            return
        }
        if (isPublishing) return

        isPublishing = true
        viewModelScope.launch {
            val result = TapcardApi.publish(token, card)
            isPublishing = false
            result
                .onSuccess { publishedUrl = it.url }
                .onFailure {
                    alertFailure("Couldn't publish", it, "Please check your internet connection and try again.")
                }
        }
    }

    fun dismissPublished() {
        publishedUrl = null
    }

    private companion object {
        /** Minimum time the boot splash stays up, so it never flashes on a fast path. */
        const val BOOT_MIN_MS = 800L

        /** How long the app can be in the background before the biometric lock re-engages. */
        const val LOCK_GRACE_MS = 60_000L
    }
}