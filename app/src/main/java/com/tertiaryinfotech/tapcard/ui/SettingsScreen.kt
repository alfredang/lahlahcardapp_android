package com.tertiaryinfotech.tapcard.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.tertiaryinfotech.tapcard.model.SessionDuration
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.OutlinedTextField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.PersonAdd
import com.tertiaryinfotech.tapcard.util.PhoneContacts
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.tertiaryinfotech.tapcard.util.Appearance
import com.tertiaryinfotech.tapcard.util.Biometrics
import com.tertiaryinfotech.tapcard.util.CardLinks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tertiaryinfotech.tapcard.model.DigitalCard
import com.tertiaryinfotech.tapcard.BuildConfig
import com.tertiaryinfotech.tapcard.net.ApiConfig
import com.tertiaryinfotech.tapcard.ui.theme.cardTheme
import com.tertiaryinfotech.tapcard.util.PhoneNumber
import com.tertiaryinfotech.tapcard.util.QrMode
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlueDeep
import com.tertiaryinfotech.tapcard.util.CardImages
import com.tertiaryinfotech.tapcard.util.launchSafely
import com.tertiaryinfotech.tapcard.vm.CardViewModel

private val DangerRed = Color(0xFFDC2626)

// Per-category chip colours — a calm, professional spread (iOS-style).
private val ColorSync = Color(0xFF059669)     // green
private val ColorInsights = Color(0xFF2563EB) // blue
private val ColorShare = Color(0xFF0891B2)    // cyan
private val ColorHelp = Color(0xFFF59E0B)     // amber
private val ColorPrivacy = Color(0xFF7C3AED)  // violet
private val ColorNeutral = Color(0xFF64748B)  // slate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: CardViewModel) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var showDesign by remember { mutableStateOf(false) }
    var showCountry by remember { mutableStateOf(false) }
    var showWhatsappQr by remember { mutableStateOf(false) }
    var showDuration by remember { mutableStateOf(false) }
    var biometricError by remember { mutableStateOf<String?>(null) }
    var savePhoneContacts by remember { mutableStateOf(PhoneContacts.isEnabled(context)) }
    var phoneContactsResult by remember { mutableStateOf<String?>(null) }
    var addingAll by remember { mutableStateOf(false) }
    var phoneContactsDenied by remember { mutableStateOf(false) }
    fun addAllContacts(everyone: Boolean) {
        addingAll = true
        vm.syncPhoneContacts(everyone) { summary ->
            addingAll = false
            phoneContactsDenied = summary?.denied == true
            phoneContactsResult = when {
                summary == null -> if (everyone) "Couldn't load your contacts. Check your connection and try again." else null
                summary.denied -> null
                !everyone && summary.total == 0 -> null
                summary.added + summary.updated == 0 ->
                    if (summary.total == 1) "Your contact is already in your phone's contacts."
                    else "All ${summary.total} contacts are already in your phone's contacts."
                else -> "Added ${summary.added} and updated ${summary.updated} of your " +
                    (if (summary.total == 1) "1 contact" else "${summary.total} contacts") + " in your phone's contacts."
            }
        }
    }
    var everyoneAfterGrant by remember { mutableStateOf(false) }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (PhoneContacts.hasPermission(context)) addAllContacts(everyoneAfterGrant)
        else phoneContactsDenied = true
    }
    fun withContactsPermission(everyone: Boolean) {
        if (PhoneContacts.hasPermission(context)) return addAllContacts(everyone)
        everyoneAfterGrant = everyone
        PhoneContacts.markAsked(context)
        contactsPermission.launch(PhoneContacts.permissions)
    }
    val myCard = vm.cards.firstOrNull()
    // Pick up anything changed on the web since launch.
    LaunchedEffect(Unit) { vm.refreshSettings() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = Spacing.page, end = Spacing.page, top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.section),
        ) {
            item {
                Column {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .tappable(vm::closeSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    ScreenTitle("Settings")
                }
            }
            item { AccountCard(vm) { vm.cards.firstOrNull()?.let(vm::openCard) } }

            // Mobile-first: the everyday card + sharing choices live here, and
            // sync to the web's /settings when signed in.
            item { SectionLabel("Your card") }
            item {
                SettingsGroup {
                    val banner = myCard?.coverBanner.orEmpty()
                    SettingRow(
                        title = "Card design",
                        subtitle = when {
                            myCard == null -> "Create your card first"
                            // An uploaded or generated banner makes the design "Custom".
                            banner.isNotBlank() -> "Custom · your own banner"
                            else -> "${cardTheme(myCard.theme).label} · tap to change style & colour"
                        },
                        icon = Icons.Filled.Palette,
                        tint = ColorPrivacy,
                        trailing = if (banner.isNotBlank()) {
                            {
                                Text("Custom", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                AsyncImage(
                                    model = CardImages.model(banner),
                                    contentDescription = "Your banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 22.dp)
                                        .clip(RoundedCornerShape(5.dp)),
                                )
                            }
                        } else null,
                    ) { if (myCard != null) showDesign = true else vm.scanForMyCard() }
                    RowDivider()
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingIcon(Icons.Filled.QrCode2, ColorShare)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Default QR code", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(
                                    "What people get when they scan your code",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        QrModePicker(
                            modes = QrMode.defaults,
                            selected = vm.settings.defaultQrMode,
                            onSelect = vm::setDefaultQrMode,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    RowDivider()
                    SettingRow(
                        title = "Country code",
                        subtitle = PhoneNumber.countryLabel(vm.settings.countryCode) +
                            " · added to local numbers for WhatsApp",
                        icon = Icons.Filled.Public,
                        tint = ColorSync,
                    ) { showCountry = true }
                    RowDivider()
                    SettingRow(
                        title = "WhatsApp QR",
                        subtitle = when {
                            vm.settings.whatsappQr.isNotBlank() -> "Adds you as a WhatsApp contact"
                            myCard != null && CardLinks.whatsappNumber(myCard, vm.settings.countryCode) != null ->
                                "Opens a chat with +" + CardLinks.whatsappNumber(myCard, vm.settings.countryCode) +
                                    " · add your own WhatsApp code"
                            myCard != null -> "Add a mobile or WhatsApp number to your card first"
                            else -> "Opens a chat · add your own WhatsApp code"
                        },
                        icon = Icons.Filled.QrCodeScanner,
                        tint = ColorSync,
                    ) { showWhatsappQr = true }
                }
            }
            if (vm.isAuthenticated) {
                item {
                    Text(
                        "Synced with your account — changes here also apply on tapcard.tertiaryinfotech.com.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            item { SectionLabel("Appearance") }
            item {
                SettingsGroup {
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingIcon(Icons.Filled.DarkMode, ColorPrivacy)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Theme",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    when (vm.appearance) {
                                        Appearance.SYSTEM -> "Follows your phone's light or dark setting"
                                        Appearance.LIGHT -> "Always light"
                                        Appearance.DARK -> "Always dark"
                                    },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        AppearancePicker(vm.appearance, vm::chooseAppearance)
                    }
                }
            }

            if (vm.isAuthenticated) {
                item { SectionLabel("Security") }
                item {
                    SettingsGroup {
                        val reason = Biometrics.unavailableReason(context)
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingIcon(Icons.Filled.Fingerprint, ColorInsights)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Unlock with fingerprint or face",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    if (!vm.biometricEnabled && reason != null) reason
                                    else "When your sign-in runs out, unlock with your fingerprint or face instead of signing in again.",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = vm.biometricEnabled,
                                enabled = vm.biometricEnabled || reason == null,
                                onCheckedChange = { wanted ->
                                    // Either way, prove it's you first.
                                    Biometrics.prompt(
                                        context,
                                        title = if (wanted) "Turn on biometric unlock" else "Turn off biometric unlock",
                                        subtitle = "Confirm it's you",
                                        onSuccess = { vm.setBiometricLock(wanted) },
                                        onError = { biometricError = it },
                                    )
                                },
                            )
                        }
                        RowDivider()
                        SettingRow(
                            title = "Stay signed in",
                            subtitle = vm.sessionDuration.label,
                            icon = Icons.Filled.Timer,
                            tint = ColorSync,
                        ) { showDuration = true }
                    }
                }
                item {
                    Text(
                        securityFooter(vm.sessionDuration, vm.biometricEnabled),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            if (vm.isAuthenticated) {
                item { SectionLabel("Contacts") }
                item {
                    SettingsGroup {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingIcon(Icons.Filled.PersonAdd, ColorSync)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Save to phone contacts",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    "People you save are added to your phone's contacts, so WhatsApp and the Phone app show their names.",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = savePhoneContacts,
                                onCheckedChange = { on ->
                                    savePhoneContacts = on
                                    PhoneContacts.setEnabled(context, on)
                                    if (on) withContactsPermission(everyone = false)
                                },
                            )
                        }
                        RowDivider()
                        SettingRow(
                            title = "Add all contacts now",
                            subtitle = if (addingAll) "Adding…" else null,
                            icon = Icons.Filled.Contacts,
                            tint = ColorSync,
                            showChevron = false,
                        ) { if (!addingAll) withContactsPermission(everyone = true) }
                    }
                }
                item {
                    Text(
                        phoneContactsResult ?: if (phoneContactsDenied)
                            "LahLah Card isn't allowed to use your contacts. Allow it in Settings → Apps → LahLah Card → Permissions → Contacts."
                        else "Someone already in your contacts only gets the missing details.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            item { SectionLabel("Sync") }
            item {
                SettingsGroup {
                    val signedIn = vm.isAuthenticated
                    SettingRow(
                        title = if (signedIn) "Cloud sync is on" else "Working offline",
                        subtitle = if (signedIn) "Cards, contacts & analytics sync to your account"
                        else "Sign in to sync and unlock contacts & insights",
                        icon = if (signedIn) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                        tint = if (signedIn) ColorSync else ColorNeutral,
                        showChevron = false,
                        onClick = { if (!signedIn) vm.openAuth() },
                    )
                }
            }

            item { SectionLabel("General") }
            item {
                SettingsGroup {
                    SettingRow(
                        title = "Share LahLah Card",
                        subtitle = "Send your card link to anyone",
                        icon = Icons.Filled.Share,
                        tint = ColorShare,
                    ) {
                        val slug = vm.cards.firstOrNull()?.slug.orEmpty()
                        val link = if (slug.isNotBlank()) "${ApiConfig.PUBLIC_WEB_URL}/c/$slug" else ApiConfig.PUBLIC_WEB_URL
                        context.launchSafely(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Here's my digital card on LahLah Card: $link")
                                },
                                "Share LahLah Card",
                            ),
                        )
                    }
                    RowDivider()
                    SettingRow(title = "Help & support", icon = Icons.Filled.HelpOutline, tint = ColorHelp) {
                        context.launchSafely(
                            Intent(Intent.ACTION_VIEW, Uri.parse("${ApiConfig.PUBLIC_WEB_URL}/help")),
                            "No browser available",
                        )
                    }
                    RowDivider()
                    SettingRow(title = "Privacy policy", icon = Icons.Filled.Shield, tint = ColorPrivacy) {
                        context.launchSafely(
                            Intent(Intent.ACTION_VIEW, Uri.parse("${ApiConfig.PUBLIC_WEB_URL}/privacy")),
                            "No browser available",
                        )
                    }
                }
            }

            item { SectionLabel("Account") }
            item {
                SettingsGroup {
                    if (vm.isAuthenticated) {
                        SettingRow(
                            title = "Log out",
                            icon = Icons.AutoMirrored.Filled.Logout,
                            showChevron = false,
                            onClick = vm::logout,
                        )
                        RowDivider()
                        SettingRow(
                            title = "Delete account",
                            subtitle = "Permanently remove your account & cards",
                            icon = Icons.Filled.DeleteForever,
                            danger = true,
                            showChevron = false,
                        ) { confirmDelete = true }
                    } else {
                        SettingRow(
                            title = "Sign in or create account",
                            icon = Icons.AutoMirrored.Filled.Login,
                            tint = ColorInsights,
                            onClick = vm::openAuth,
                        )
                    }
                }
            }

            item {
                Text(
                    "About LahLah Card, its version and feedback are on the About tab.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                )
            }
        }
    }

    if (showDesign && myCard != null) {
        CardDesignSheet(
            card = myCard,
            onApply = { theme, accent -> vm.updateCardDesign(myCard, theme, accent) },
            onPickTemplate = { theme -> vm.pickTemplate(myCard, theme) },
            onRemoveBanner = {
                vm.updateCardInPlace(myCard, myCard.copy(coverBanner = ""))
            },
            onDismiss = { showDesign = false },
        )
    }

    if (showWhatsappQr) {
        WhatsAppQrSheet(
            saved = vm.settings.whatsappQr,
            onSave = vm::setWhatsappQr,
            onDismiss = { showWhatsappQr = false },
        )
    }

    if (showDuration) {
        AlertDialog(
            onDismissRequest = { showDuration = false },
            title = { Text("Stay signed in") },
            text = {
                Column {
                    SessionDuration.entries.forEach { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .tappable {
                                    vm.chooseSessionDuration(option)
                                    showDuration = false
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(option.label, Modifier.weight(1f), fontSize = 15.sp)
                            if (option == vm.sessionDuration) {
                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = BrandBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDuration = false }) { Text("Close") } },
        )
    }

    biometricError?.let { message ->
        AlertDialog(
            onDismissRequest = { biometricError = null },
            title = { Text("Biometric unlock") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { biometricError = null }) { Text("OK") } },
        )
    }

    if (showCountry) {
        CountryCodeDialog(
            selected = vm.settings.countryCode,
            onSelect = {
                vm.setCountryCode(it)
                showCountry = false
            },
            onDismiss = { showCountry = false },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete account?") },
            text = {
                Text("This permanently deletes your account, cards and analytics. This can't be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteAccount()
                }) { Text("Delete", color = DangerRed) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AccountCard(vm: CardViewModel, onClick: () -> Unit) {
    val name = vm.authUserName ?: "Guest"
    val email = vm.authUserEmail ?: "Not signed in"
    val photo = vm.cards.firstOrNull()?.profilePhoto.orEmpty()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(Brush.linearGradient(listOf(BrandBlue, BrandBlueDeep)))
            .tappable(onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            if (photo.isNotBlank()) {
                AsyncImage(
                    model = CardImages.model(photo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            } else {
                Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(2.dp))
            Text(email, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
        )
    }
}

/** Rounded, bordered container that groups a set of [SettingRow]s (iOS-style). */
@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(Radius.md)),
        content = content,
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 66.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    )
}

@Composable
private fun SettingRow(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tint: Color = ColorNeutral,
    danger: Boolean = false,
    showChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val accent = if (danger) DangerRed else tint
    val titleColor = if (danger) DangerRed else MaterialTheme.colorScheme.onSurface
    Row(
        modifier
            .fillMaxWidth()
            .tappable(onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon, accent)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = titleColor)
            if (subtitle != null) {
                Spacer(Modifier.height(1.dp))
                Text(subtitle, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.let {
            Spacer(Modifier.width(8.dp))
            it()
        }
        if (showChevron) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingIcon(icon: ImageVector, tint: Color) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

/**
 * Pick a card style and accent with a live preview. Each tap applies (and, when
 * signed in, syncs to the web card) immediately — no separate save step.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardDesignSheet(
    card: DigitalCard,
    onApply: (String, Long) -> Unit,
    onPickTemplate: (String) -> Unit,
    onRemoveBanner: () -> Unit,
    onDismiss: () -> Unit,
) {
    val customBanner = card.coverBanner.takeIf { it.isNotBlank() }
    var theme by remember(card.id) { mutableStateOf(card.theme) }
    var accent by remember(card.id) { mutableStateOf(card.accentColor) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.page)
                .padding(bottom = 24.dp),
        ) {
            Text("Card design", fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text(
                "Pick a style — it updates your live card instantly.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            CardFace(card.copy(theme = theme, accentColor = accent))
            if (customBanner != null) {
                TextButton(onClick = onRemoveBanner) {
                    Text("Use the design's banner instead", color = DangerRed, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
            SectionLabel(if (customBanner != null) "Design · custom" else "Design · 20 templates")
            Spacer(Modifier.height(8.dp))
            ThemeGrid(selected = theme, customBanner = customBanner) {
                theme = it
                // A template on a card with its own banner switches to the
                // template's artwork: banner cleared and theme set in one save.
                if (customBanner != null) onPickTemplate(it) else onApply(theme, accent)
            }
            if (customBanner != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Your own banner is on the card. Pick a template to use its artwork instead.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(18.dp))
            SectionLabel("Colour scheme")
            Spacer(Modifier.height(8.dp))
            ColorPicker(selected = accent, themeKey = theme) {
                accent = it
                onApply(theme, accent)
            }
            Spacer(Modifier.height(22.dp))
            PrimaryButton("Done", onClick = onDismiss)
        }
    }
}

@Composable
private fun CountryCodeDialog(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Default country") },
        text = {
            LazyColumn(Modifier.height(360.dp)) {
                item {
                    Text(
                        "Added to numbers typed without a country code, so WhatsApp and calls connect.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                PhoneNumber.countries.forEach { (code, name, flag) ->
                    item(key = code) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .tappable { onSelect(code) }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(flag, fontSize = 20.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(name, Modifier.weight(1f), fontSize = 15.sp)
                            Text("+$code", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (code == selected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = BrandBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}


/** System / Light / Dark segmented switch. */
@Composable
private fun AppearancePicker(selected: Appearance, onSelect: (Appearance) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Appearance.entries.forEach { option ->
            val isSelected = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) BrandBlue else Color.Transparent)
                    .semantics {
                        role = Role.Tab
                        this.selected = isSelected
                    }
                    .tappable { onSelect(option) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option.label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The Security footer: how long a sign-in lasts and what happens after (as on iOS). */
private fun securityFooter(duration: SessionDuration, biometric: Boolean): String {
    val how = if (biometric) "unlock with your fingerprint or face"
    else "sign in again with an email code, Google or your password"
    if (duration == SessionDuration.ALWAYS) {
        return "Each time you open LahLah Card, or come back after a minute away, you $how."
    }
    return "LahLah Card stays signed in for ${duration.label}. After that you $how."
}
