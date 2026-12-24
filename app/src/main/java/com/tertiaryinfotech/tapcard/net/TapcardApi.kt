package com.tertiaryinfotech.tapcard.net

import com.tertiaryinfotech.tapcard.model.AnalyticsSummary
import com.tertiaryinfotech.tapcard.model.Appointment
import com.tertiaryinfotech.tapcard.model.CardChanges
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.ContactTags
import com.tertiaryinfotech.tapcard.model.ACCENT_AUTO
import com.tertiaryinfotech.tapcard.model.DigitalCard
import com.tertiaryinfotech.tapcard.model.tagList
import com.tertiaryinfotech.tapcard.model.Lead
import com.tertiaryinfotech.tapcard.model.Task
import com.tertiaryinfotech.tapcard.model.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.net.HttpURLConnection
import java.net.URL

/** Signed-in identity returned by login/register/OTP verify. */
data class AuthResult(val token: String, val name: String?, val email: String?)

/** Shown wherever an expired or rejected session surfaces — never the raw "Unauthorized". */
const val SESSION_EXPIRED_MESSAGE = "Your session has expired. Please sign in again."

/**
 * The server rejected the bearer token (HTTP 401): it has expired (tokens last
 * 30 days) or been invalidated. The app returns to sign-in when it sees this.
 */
class SessionExpiredException : Exception(SESSION_EXPIRED_MESSAGE)

/**
 * A request the server answered with an error. [status] is the HTTP code;
 * [connect] is set when LinkedIn must first be connected on the website.
 */
class ApiException(message: String, val status: Int, val connect: Boolean = false) : Exception(message)

/** Result of requesting an email OTP — whether the email is a brand-new account. */
data class OtpRequestResult(val isNewAccount: Boolean)

/** What the app gets back after publishing a card via the onboard endpoint. */
data class PublishResult(
    val url: String,
    val slug: String,
    val isNewAccount: Boolean,
    val generatedPassword: String?,
)

/**
 * Client for the shared LahLah Card web backend (same Coolify/Postgres the web app
 * uses). Covers mobile auth (login/register → bearer token) and token-based
 * two-way card sync, plus the unauthenticated onboard publish.
 */
object TapcardApi {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Called (on the calling coroutine's thread) whenever a token-authenticated
     * request is answered 401. The view model uses it to end the session and
     * send the user back to sign-in.
     */
    @Volatile
    var onSessionExpired: (() -> Unit)? = null

    // ─── HTTP core ──────────────────────────────────────────────────────────

    private suspend fun request(
        method: String,
        path: String,
        token: String? = null,
        body: String? = null,
    ): Pair<Int, String> {
        val (code, bytes) = send(method, path, token, body?.toByteArray(Charsets.UTF_8), "application/json")
        return code to bytes.toString(Charsets.UTF_8)
    }

    /** The HTTP core: any body and content type, the raw response bytes back. */
    private suspend fun send(
        method: String,
        path: String,
        token: String?,
        body: ByteArray?,
        contentType: String?,
        accept: String = "application/json",
        timeoutMs: Int = 15_000,
    ): Pair<Int, ByteArray> = withContext(Dispatchers.IO) {
        val conn = (URL("${ApiConfig.BASE_URL}$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = timeoutMs
            setRequestProperty("Accept", accept)
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                if (contentType != null) setRequestProperty("Content-Type", contentType)
                setFixedLengthStreamingMode(body.size)
            }
        }
        if (body != null) conn.outputStream.use { it.write(body) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
        conn.disconnect()
        if (code == 401 && token != null) {
            onSessionExpired?.invoke()
            throw SessionExpiredException()
        }
        code to bytes
    }

    // ─── Session renewal ────────────────────────────────────────────────────

    /**
     * Swaps a still-valid token for a fresh 30-day one, so anyone who opens the
     * app within the token's lifetime stays signed in. Returns null when there is
     * nothing to change — the route isn't deployed (404), the server hiccuped or
     * the phone is offline — and the current token is kept. A 401 throws
     * [SessionExpiredException] like every other authenticated call.
     */
    suspend fun refreshToken(token: String): AuthResult? {
        val (code, text) = try {
            request("POST", "/api/mobile/token/refresh", token = token, body = "{}")
        } catch (e: SessionExpiredException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        if (code !in 200..299) return null
        val res = runCatching { json.decodeFromString<AuthResponse>(text) }.getOrNull() ?: return null
        return res.token?.let { AuthResult(it, res.user?.name, res.user?.email) }
    }

    private fun errorFrom(bodyText: String, code: Int): String =
        runCatching { json.decodeFromString<ErrorResponse>(bodyText).error }.getOrNull()
            ?: "Server error ($code)"

    private fun apiError(bodyText: String, code: Int): ApiException {
        val err = runCatching { json.decodeFromString<ErrorResponse>(bodyText) }.getOrNull()
        return ApiException(err?.error ?: "Server error ($code)", code, err?.connect == true)
    }

    // ─── Auth ───────────────────────────────────────────────────────────────

    suspend fun login(email: String, password: String): Result<AuthResult> = runCatching {
        val payload = buildJsonObject {
            put("email", email.trim())
            put("password", password)
        }.toString()
        val (code, text) = request("POST", "/api/mobile/login", body = payload)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        val res = json.decodeFromString<AuthResponse>(text)
        AuthResult(res.token ?: throw Exception("No token returned"), res.user?.name, res.user?.email)
    }

    suspend fun register(name: String, email: String, password: String): Result<AuthResult> = runCatching {
        val payload = buildJsonObject {
            put("name", name.trim())
            put("email", email.trim())
            put("password", password)
        }.toString()
        val (code, text) = request("POST", "/api/mobile/register", body = payload)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        val res = json.decodeFromString<AuthResponse>(text)
        AuthResult(res.token ?: throw Exception("No token returned"), res.user?.name, res.user?.email)
    }

    // ─── Passwordless email OTP ─────────────────────────────────────────────

    /** Requests a 6-digit code by email. Returns whether this email is new. */
    suspend fun requestOtp(email: String): Result<OtpRequestResult> = runCatching {
        val payload = buildJsonObject { put("email", email.trim()) }.toString()
        val (code, text) = request("POST", "/api/mobile/otp/request", body = payload)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        OtpRequestResult(json.decodeFromString<OtpRequestResponse>(text).isNewAccount)
    }

    /** Verifies the emailed code; creates the account if new. Returns a token. */
    suspend fun verifyOtp(email: String, code: String, name: String?): Result<AuthResult> = runCatching {
        val payload = buildJsonObject {
            put("email", email.trim())
            put("code", code.trim())
            if (!name.isNullOrBlank()) put("name", name.trim())
        }.toString()
        val (status, text) = request("POST", "/api/mobile/otp/verify", body = payload)
        if (status !in 200..299) throw Exception(errorFrom(text, status))
        val res = json.decodeFromString<AuthResponse>(text)
        AuthResult(res.token ?: throw Exception("No token returned"), res.user?.name, res.user?.email)
    }

    // ─── Google sign-in ─────────────────────────────────────────────────────

    /**
     * Exchanges a Google ID token (from the system account picker) for a LahLah Card
     * bearer token. The backend verifies the token with Google, then finds or
     * creates the account and returns the same shape as login/OTP verify.
     */
    suspend fun googleSignIn(idToken: String, name: String?): Result<AuthResult> = runCatching {
        val payload = buildJsonObject {
            put("idToken", idToken)
            if (!name.isNullOrBlank()) put("name", name.trim())
        }.toString()
        val (code, text) = request("POST", "/api/mobile/oauth/google", body = payload)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        val res = json.decodeFromString<AuthResponse>(text)
        AuthResult(res.token ?: throw Exception("No token returned"), res.user?.name, res.user?.email)
    }

    // ─── Public card lookup (scanned QR / link) ─────────────────────────────

    /** Fetches a published card by its public slug — used after scanning a QR. */
    suspend fun fetchPublicCard(slug: String): Result<DigitalCard> = runCatching {
        val (code, text) = request("GET", "/api/c/$slug")
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<CardResponse>(text).card?.toDigitalCard()
            ?: throw Exception("Card not found")
    }

    // ─── Card sync ──────────────────────────────────────────────────────────

    suspend fun fetchCards(token: String): Result<List<DigitalCard>> = runCatching {
        val (code, text) = request("GET", "/api/mobile/cards", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<CardsResponse>(text).cards.map { it.toDigitalCard() }
    }

    suspend fun createCard(token: String, card: DigitalCard): Result<DigitalCard> = runCatching {
        val (code, text) = request("POST", "/api/mobile/cards", token = token, body = card.toServerJson())
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<CardResponse>(text).card?.toDigitalCard()
            ?: throw Exception("Malformed response")
    }

    /**
     * Saves only the given fields of a published card (see [CardChanges]) and
     * returns the card as the server now holds it.
     */
    suspend fun updateCard(token: String, id: String, changes: Map<String, String>): Result<DigitalCard> = runCatching {
        val payload = buildJsonObject { changes.forEach { (k, v) -> put(k, v) } }.toString()
        val (code, text) = request("PATCH", "/api/mobile/cards/$id", token = token, body = payload)
        if (code !in 200..299) throw apiError(text, code)
        json.decodeFromString<CardResponse>(text).card?.toDigitalCard()
            ?: throw Exception("Malformed response")
    }

    /**
     * Puts the owner's LinkedIn profile photo on a card, through the server
     * (it reads the LinkedIn sign-in connected on the website). Fails with an
     * [ApiException] whose `connect` is set — "Connect your LinkedIn account
     * first." — until that's done.
     */
    suspend fun importLinkedInPhoto(token: String, cardId: String): Result<DigitalCard> = runCatching {
        val (code, text) = request("POST", "/api/mobile/cards/$cardId/linkedin-photo", token = token, body = "{}")
        if (code !in 200..299) {
            val err = apiError(text, code)
            throw if (err.connect || err.message.orEmpty().contains("connect", ignoreCase = true)) {
                ApiException(err.message.orEmpty(), code, connect = true)
            } else {
                err
            }
        }
        json.decodeFromString<CardResponse>(text).card?.toDigitalCard()
            ?: throw Exception("Malformed response")
    }

    /**
     * LinkedIn's sign-in page for putting the LinkedIn photo on [cardId]: the app
     * opens it in a Custom Tab, the server finishes the sign-in and sends the app
     * back to `tapcard://linkedin?status=…`. 503 (`configured: false`) when
     * LinkedIn isn't switched on on the server.
     */
    suspend fun linkedInConnectUrl(token: String, cardId: String): Result<String> = runCatching {
        val payload = buildJsonObject { put("cardId", cardId) }.toString()
        val (code, text) = request("POST", "/api/mobile/linkedin/connect", token = token, body = payload)
        if (code !in 200..299) throw apiError(text, code)
        json.decodeFromString<LinkedInConnectResponse>(text).url?.takeIf { it.isNotBlank() }
            ?: throw Exception("Malformed response")
    }

    suspend fun deleteCard(token: String, id: String): Result<Unit> = runCatching {
        val (code, text) = request("DELETE", "/api/mobile/cards/$id", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
    }

    // ─── Account settings (synced with the web's /settings) ─────────────────

    suspend fun fetchSettings(token: String): Result<UserSettings> = runCatching {
        val (code, text) = request("GET", "/api/mobile/settings", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<SettingsResponse>(text).settings ?: throw Exception("Malformed response")
    }

    /** PATCHes only the fields given; the server returns the full saved settings. */
    suspend fun updateSettings(
        token: String,
        countryCode: String? = null,
        qrMode: String? = null,
        whatsappQr: String? = null,
        contactTags: List<String>? = null,
    ): Result<UserSettings> = runCatching {
        val payload = buildJsonObject {
            if (countryCode != null) put("countryCode", countryCode)
            if (qrMode != null) put("qrMode", qrMode)
            if (whatsappQr != null) put("whatsappQr", whatsappQr)
            // The whole ordered list; [] clears it.
            if (contactTags != null) putJsonArray("contactTags") { contactTags.forEach { add(it) } }
        }.toString()
        val (code, text) = request("PATCH", "/api/mobile/settings", token = token, body = payload)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<SettingsResponse>(text).settings ?: throw Exception("Malformed response")
    }

    // ─── Contacts sync ────────────────────────────────────────────────────────

    suspend fun fetchContacts(token: String): Result<List<Contact>> = runCatching {
        val (code, text) = request("GET", "/api/mobile/contacts", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<ContactsResponse>(text).contacts.map { it.toContact() }
    }

    suspend fun createContact(token: String, contact: Contact): Result<Contact> = runCatching {
        val (code, text) = request("POST", "/api/mobile/contacts", token = token, body = contact.toServerJson(forUpdate = false))
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<ContactResponse>(text).contact?.toContact()
            ?: throw Exception("Malformed response")
    }

    suspend fun updateContact(token: String, contact: Contact): Result<Contact> = runCatching {
        val (code, text) = request("PATCH", "/api/mobile/contacts/${contact.id}", token = token, body = contact.toServerJson(forUpdate = true))
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<ContactResponse>(text).contact?.toContact()
            ?: throw Exception("Malformed response")
    }

    suspend fun deleteContact(token: String, id: String): Result<Unit> = runCatching {
        val (code, text) = request("DELETE", "/api/mobile/contacts/$id", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
    }

    // ─── A contact's scanned card photo ─────────────────────────────────────────

    /**
     * Stores the contact's card photo on the server (a JPEG, long side ≤ 1600 px,
     * 4 MB max). Returns its new `cardImageAt`.
     */
    suspend fun uploadCardImage(token: String, contactId: String, jpeg: ByteArray): Result<String> = runCatching {
        val (code, bytes) = send(
            "PUT", "/api/mobile/contacts/$contactId/card-image", token, jpeg, "image/jpeg", timeoutMs = 60_000,
        )
        val text = bytes.toString(Charsets.UTF_8)
        if (code !in 200..299) throw apiError(text, code)
        json.decodeFromString<CardImageResponse>(text).cardImageAt.orEmpty()
    }

    /** The contact's card photo, or null when it has none (404). */
    suspend fun downloadCardImage(token: String, contactId: String): Result<ByteArray?> = runCatching {
        val (code, bytes) = send(
            "GET", "/api/mobile/contacts/$contactId/card-image", token, null, null, accept = "image/*", timeoutMs = 60_000,
        )
        when {
            code == 404 -> null
            code !in 200..299 -> throw apiError(bytes.toString(Charsets.UTF_8), code)
            else -> bytes
        }
    }

    suspend fun deleteCardImage(token: String, contactId: String): Result<Unit> = runCatching {
        val (code, text) = request("DELETE", "/api/mobile/contacts/$contactId/card-image", token = token)
        if (code !in 200..299 && code != 404) throw apiError(text, code)
    }

    // ─── Leads inbox (captured from your web cards) ─────────────────────────────

    suspend fun fetchLeads(token: String): Result<List<Lead>> = runCatching {
        val (code, text) = request("GET", "/api/mobile/leads", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<LeadsResponse>(text).leads.map { it.toLead() }
    }

    suspend fun deleteLead(token: String, id: String): Result<Unit> = runCatching {
        val (code, text) = request("DELETE", "/api/mobile/leads/$id", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
    }

    // ─── Planner: tasks ─────────────────────────────────────────────────────────

    suspend fun fetchTasks(token: String): Result<List<Task>> = runCatching {
        val (code, text) = request("GET", "/api/mobile/tasks", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<TasksResponse>(text).tasks
    }

    /** Creates an opportunity (a Task with priority, tags and a contact). */
    suspend fun createTask(token: String, task: Task): Result<Task> = runCatching {
        val (code, text) = request("POST", "/api/mobile/tasks", token = token, body = task.toServerJson(forUpdate = false))
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<TaskResponse>(text).task ?: throw Exception("Malformed response")
    }

    suspend fun setTaskStatus(token: String, id: String, status: String): Result<Task> = runCatching {
        val payload = buildJsonObject { put("status", status) }.toString()
        val (code, text) = request("PATCH", "/api/mobile/tasks/$id", token = token, body = payload)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<TaskResponse>(text).task ?: throw Exception("Malformed response")
    }

    suspend fun updateTask(token: String, task: Task): Result<Task> = runCatching {
        val (code, text) = request("PATCH", "/api/mobile/tasks/${task.id}", token = token, body = task.toServerJson(forUpdate = true))
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<TaskResponse>(text).task ?: throw Exception("Malformed response")
    }

    private fun Task.toServerJson(forUpdate: Boolean): String = buildJsonObject {
        put("title", title.trim())
        put("type", type)
        put("status", status)
        put("priority", priorityLevel)
        put("tags", tags.orEmpty())
        // On an update, null clears the due date / the contact.
        if (forUpdate || !dueAt.isNullOrBlank()) put("dueAt", dueAt?.takeIf { it.isNotBlank() })
        if (forUpdate || !contactId.isNullOrBlank()) put("contactId", contactId?.takeIf { it.isNotBlank() })
    }.toString()

    suspend fun deleteTask(token: String, id: String): Result<Unit> = runCatching {
        val (code, text) = request("DELETE", "/api/mobile/tasks/$id", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
    }

    // ─── Planner: appointments ──────────────────────────────────────────────────

    suspend fun fetchAppointments(token: String): Result<List<Appointment>> = runCatching {
        val (code, text) = request("GET", "/api/mobile/appointments", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<AppointmentsResponse>(text).appointments
    }

    suspend fun createAppointment(token: String, appt: Appointment): Result<Appointment> = runCatching {
        val (code, text) = request("POST", "/api/mobile/appointments", token = token, body = appt.toServerJson(forUpdate = false))
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<AppointmentResponse>(text).appointment ?: throw Exception("Malformed response")
    }

    suspend fun updateAppointment(token: String, appt: Appointment): Result<Appointment> = runCatching {
        val (code, text) = request("PATCH", "/api/mobile/appointments/${appt.id}", token = token, body = appt.toServerJson(forUpdate = true))
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<AppointmentResponse>(text).appointment ?: throw Exception("Malformed response")
    }

    private fun Appointment.toServerJson(forUpdate: Boolean): String = buildJsonObject {
        put("name", name.trim())
        if (forUpdate) put("email", email?.trim().orEmpty()) else if (!email.isNullOrBlank()) put("email", email.trim())
        put("startAt", startAt)
        put("endAt", endAt)
        put("status", status)
        if (forUpdate) put("notes", notes?.trim().orEmpty()) else if (!notes.isNullOrBlank()) put("notes", notes.trim())
        // Must be one of your own contacts; null unlinks it.
        if (forUpdate || !contactId.isNullOrBlank()) put("contactId", contactId?.takeIf { it.isNotBlank() })
    }.toString()

    suspend fun deleteAppointment(token: String, id: String): Result<Unit> = runCatching {
        val (code, text) = request("DELETE", "/api/mobile/appointments/$id", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
    }

    // ─── Analytics summary ──────────────────────────────────────────────────────

    suspend fun fetchAnalytics(token: String): Result<AnalyticsSummary> = runCatching {
        val (code, text) = request("GET", "/api/mobile/analytics", token = token)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<AnalyticsSummary>(text)
    }

    // ─── AI text generation ─────────────────────────────────────────────────────

    /** Drafts card text via the backend AI. [action] is "bio", "about", "company" or "pitch". */
    suspend fun generateText(
        token: String,
        action: String,
        fullName: String,
        jobTitle: String,
        company: String,
    ): Result<String> = runCatching {
        val payload = buildJsonObject {
            put("action", action)
            if (fullName.isNotBlank()) put("fullName", fullName.trim())
            if (jobTitle.isNotBlank()) put("jobTitle", jobTitle.trim())
            if (company.isNotBlank()) put("company", company.trim())
        }.toString()
        val (code, text) = request("POST", "/api/mobile/ai", token = token, body = payload)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        json.decodeFromString<AiResponse>(text).text?.takeIf { it.isNotBlank() }
            ?: throw Exception("The AI didn't return any text. Try again.")
    }

    // ─── Unauthenticated publish (onboard) ────────────────────────────────────

    suspend fun publish(token: String?, card: DigitalCard): Result<PublishResult> = runCatching {
        val (code, text) = request("POST", "/api/mobile/onboard", token = token, body = card.toOnboardJson())
        if (code !in 200..299) throw Exception(errorFrom(text, code))
        val res = json.decodeFromString<OnboardResponse>(text)
        val url = res.card?.url ?: throw Exception("The server didn't return a card link.")
        PublishResult(url, res.card.slug.orEmpty(), res.isNewAccount, res.password)
    }

    // ─── Account deletion ─────────────────────────────────────────────────────

    /**
     * Permanently deletes the signed-in account. Sends the login [token] so the
     * backend can verify ownership from the token itself (email is included only
     * as a fallback for the legacy shared-key path).
     */
    suspend fun deleteAccount(token: String, email: String): Result<Unit> = runCatching {
        val payload = buildJsonObject { put("email", email.trim()) }.toString()
        val (code, text) = request("POST", "/api/mobile/delete-account", token = token, body = payload)
        if (code !in 200..299) throw Exception(errorFrom(text, code))
    }

    // ─── DTOs ─────────────────────────────────────────────────────────────────

    @Serializable
    private data class AuthUser(val id: String? = null, val name: String? = null, val email: String? = null)

    @Serializable
    private data class AuthResponse(val token: String? = null, val user: AuthUser? = null)

    @Serializable
    private data class OtpRequestResponse(val ok: Boolean = false, val isNewAccount: Boolean = false)

    @Serializable
    private data class ErrorResponse(val error: String? = null, val connect: Boolean? = null)

    @Serializable
    private data class CardImageResponse(val cardImageAt: String? = null)

    @Serializable
    private data class LinkedInConnectResponse(val url: String? = null)

    @Serializable
    private data class AiResponse(val text: String? = null)

    @Serializable
    private data class ServerCard(
        val id: String,
        val slug: String? = null,
        val fullName: String = "",
        val jobTitle: String? = null,
        val company: String? = null,
        val department: String? = null,
        val tagline: String? = null,
        val bio: String? = null,
        val about: String? = null,
        val mobile: String? = null,
        val officePhone: String? = null,
        val whatsapp: String? = null,
        val email: String? = null,
        val website: String? = null,
        val address: String? = null,
        val linkedin: String? = null,
        val facebook: String? = null,
        val instagram: String? = null,
        val tiktok: String? = null,
        val twitter: String? = null,
        val telegram: String? = null,
        val youtube: String? = null,
        val profilePhoto: String? = null,
        val companyLogo: String? = null,
        val coverBanner: String? = null,
        val theme: String? = null,
        val accentColor: String? = null,
    )

    @Serializable
    private data class SettingsResponse(val settings: UserSettings? = null)

    @Serializable
    private data class CardsResponse(val cards: List<ServerCard> = emptyList())

    @Serializable
    private data class CardResponse(val card: ServerCard? = null, val url: String? = null)

    @Serializable
    private data class ServerContact(
        val id: String,
        val name: String = "",
        val company: String? = null,
        val position: String? = null,
        val email: String? = null,
        val phone: String? = null,
        val whatsapp: String? = null,
        val address: String? = null,
        val notes: String? = null,
        val tags: String? = null,
        val cardImageAt: String? = null,
    )

    @Serializable
    private data class ContactsResponse(val contacts: List<ServerContact> = emptyList())

    @Serializable
    private data class ContactResponse(val contact: ServerContact? = null)

    @Serializable
    private data class ServerLead(
        val id: String,
        val name: String = "",
        val email: String? = null,
        val phone: String? = null,
        val company: String? = null,
        val message: String? = null,
        val source: String? = null,
        val createdAt: String? = null,
    )

    @Serializable
    private data class LeadsResponse(val leads: List<ServerLead> = emptyList())

    @Serializable
    private data class TasksResponse(val tasks: List<Task> = emptyList())

    @Serializable
    private data class TaskResponse(val task: Task? = null)

    @Serializable
    private data class AppointmentsResponse(val appointments: List<Appointment> = emptyList())

    @Serializable
    private data class AppointmentResponse(val appointment: Appointment? = null)

    @Serializable
    private data class OnboardResponse(
        val ok: Boolean = false,
        val isNewAccount: Boolean = false,
        val email: String? = null,
        val password: String? = null,
        val card: CardInfo? = null,
    ) {
        @Serializable
        data class CardInfo(val id: String? = null, val slug: String? = null, val url: String? = null)
    }

    // ─── Mapping ──────────────────────────────────────────────────────────────

    private fun ServerCard.toDigitalCard() = DigitalCard(
        id = id,
        name = fullName,
        title = jobTitle.orEmpty(),
        company = company.orEmpty(),
        department = department.orEmpty(),
        tagline = tagline.orEmpty(),
        bio = bio.orEmpty(),
        about = about.orEmpty(),
        phone = mobile.orEmpty(),
        officePhone = officePhone.orEmpty(),
        whatsapp = whatsapp.orEmpty(),
        email = email.orEmpty(),
        website = website.orEmpty(),
        address = address.orEmpty(),
        linkedin = linkedin.orEmpty(),
        facebook = facebook.orEmpty(),
        instagram = instagram.orEmpty(),
        tiktok = tiktok.orEmpty(),
        twitter = twitter.orEmpty(),
        telegram = telegram.orEmpty(),
        youtube = youtube.orEmpty(),
        profilePhoto = profilePhoto.orEmpty(),
        companyLogo = companyLogo.orEmpty(),
        coverBanner = coverBanner.orEmpty(),
        theme = theme?.ifBlank { "MODERN" } ?: "MODERN",
        accentColor = parseHexColor(accentColor),
        slug = slug.orEmpty(),
        // Non-zero marks this as an existing (server) card, so saves PATCH not POST.
        createdAtEpoch = System.currentTimeMillis(),
    )

    private fun DigitalCard.toServerJson(): String = buildJsonObject {
        put("fullName", name.trim())
        if (email.isNotBlank()) put("email", email.trim())
        if (title.isNotBlank()) put("jobTitle", title.trim())
        if (company.isNotBlank()) put("company", company.trim())
        if (department.isNotBlank()) put("department", department.trim())
        if (tagline.isNotBlank()) put("tagline", tagline.trim())
        if (bio.isNotBlank()) put("bio", bio.trim())
        if (about.isNotBlank()) put("about", about.trim())
        if (phone.isNotBlank()) put("mobile", phone.trim())
        if (officePhone.isNotBlank()) put("officePhone", officePhone.trim())
        if (whatsapp.isNotBlank()) put("whatsapp", whatsapp.trim())
        if (address.isNotBlank()) put("address", address.trim())
        normalizeUrl(website)?.let { put("website", it) }
        if (linkedin.isNotBlank()) put("linkedin", linkedin.trim())
        if (facebook.isNotBlank()) put("facebook", facebook.trim())
        if (instagram.isNotBlank()) put("instagram", instagram.trim())
        if (tiktok.isNotBlank()) put("tiktok", tiktok.trim())
        if (twitter.isNotBlank()) put("twitter", twitter.trim())
        if (telegram.isNotBlank()) put("telegram", telegram.trim())
        if (youtube.isNotBlank()) put("youtube", youtube.trim())
        // Always send media fields (even when blank) so REMOVING an image actually
        // clears it server-side — a partial update skips omitted fields.
        put("profilePhoto", profilePhoto.trim())
        put("companyLogo", companyLogo.trim())
        put("coverBanner", coverBanner.trim())
        put("theme", theme.ifBlank { "MODERN" })
        put("accentColor", CardChanges.accentHex(accentColor))
    }.toString()

    private fun DigitalCard.toOnboardJson(): String = buildJsonObject {
        put("fullName", name.trim())
        put("email", email.trim())
        if (title.isNotBlank()) put("jobTitle", title.trim())
        if (company.isNotBlank()) put("company", company.trim())
        if (phone.isNotBlank()) put("mobile", phone.trim())
        if (address.isNotBlank()) put("address", address.trim())
        normalizeUrl(website)?.let { put("website", it) }
    }.toString()

    private fun ServerContact.toContact() = Contact(
        id = id,
        name = name,
        company = company.orEmpty(),
        position = position.orEmpty(),
        email = email.orEmpty(),
        phone = phone.orEmpty(),
        whatsapp = whatsapp.orEmpty(),
        address = address.orEmpty(),
        notes = notes.orEmpty(),
        tags = tags.orEmpty(),
        cardImageAt = cardImageAt.orEmpty(),
    )

    /**
     * A new contact sends the fields it has; an edit sends every field, empty
     * ones as "", so clearing a field on the form clears it on the server.
     * `tags` is always sent: removing a contact's last category must clear it.
     */
    private fun Contact.toServerJson(forUpdate: Boolean): String = buildJsonObject {
        put("name", name.trim())
        fun field(key: String, value: String) {
            if (forUpdate || value.isNotBlank()) put(key, value.trim())
        }
        field("company", company)
        field("position", position)
        field("email", email)
        field("phone", phone)
        field("whatsapp", whatsapp)
        field("address", address)
        field("notes", notes)
        put("tags", ContactTags.join(tagList))
    }.toString()

    private fun ServerLead.toLead() = Lead(
        id = id,
        name = name,
        email = email.orEmpty(),
        phone = phone.orEmpty(),
        company = company.orEmpty(),
        message = message.orEmpty(),
        source = source ?: "card",
        createdAt = createdAt.orEmpty(),
    )

    /** Empty or one of the web's legacy defaults means "match the design" (web: resolveAccent). */
    private fun parseHexColor(hex: String?): Long {
        val h = hex?.trim()?.removePrefix("#")?.lowercase().orEmpty()
        if (h.isEmpty() || h == "7c5cff" || h == "6a47f5") return ACCENT_AUTO
        return runCatching { 0xFF000000 or (h.toLong(16) and 0xFFFFFF) }.getOrDefault(ACCENT_AUTO)
    }

    private fun normalizeUrl(raw: String): String? {
        val v = raw.trim()
        if (v.isBlank()) return null
        return if (v.startsWith("http://") || v.startsWith("https://")) v else "https://$v"
    }
}
