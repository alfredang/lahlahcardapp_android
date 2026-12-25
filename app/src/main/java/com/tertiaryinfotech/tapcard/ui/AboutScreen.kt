package com.tertiaryinfotech.tapcard.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.tertiaryinfotech.tapcard.BuildConfig
import com.tertiaryinfotech.tapcard.net.ApiConfig
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.util.launchSafely
import com.tertiaryinfotech.tapcard.vm.CardViewModel

private const val SUPPORT_WHATSAPP = "6588666375"
private const val SUPPORT_EMAIL = "enquiry@tertiaryinfotech.com"

private val appVersion: String get() = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

/**
 * The About tab: what LahLah Card is, its version, links, and a feedback form that
 * opens in WhatsApp (the Tertiary Infotech support line) or email. Settings is
 * the gear at the top.
 */
@Composable
fun AboutScreen(vm: CardViewModel) {
    val context = LocalContext.current
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var sentVia by rememberSaveable { mutableStateOf<String?>(null) }
    val canSend = message.isNotBlank()

    fun open(url: String, failure: String) {
        context.launchSafely(Intent(Intent.ACTION_VIEW, Uri.parse(url)), failure)
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.page)
                .padding(top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.section),
        ) {
            TabHeader(vm, "About")

            // Icon, name, version.
            Column(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppIcon()
                Spacer(Modifier.height(10.dp))
                Text("LahLah Card", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("Version $appVersion", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            SectionLabel("About")
            AboutGroup {
                Text(
                    "LahLah Card turns any paper business card into a live digital card. Scan a card and it's read " +
                        "entirely on-device; review the details, pick one of 20 illustrated designs, and publish a " +
                        "shareable page with its own link and QR code. Edit everything right on the card, capture " +
                        "leads from people who view it, keep contacts, categories and follow-ups organised in the " +
                        "built-in planner, and watch views, taps and leads in Analytics — all from your phone.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
                AboutDivider()
                InfoRow("Version", appVersion)
                AboutDivider()
                InfoRow("Developer", "Tertiary Infotech Academy Pte Ltd")
                AboutDivider()
                LinkRow("tertiaryinfotech.com", Icons.Filled.Public) {
                    open("https://www.tertiaryinfotech.com", "No browser available")
                }
                AboutDivider()
                LinkRow("Privacy Policy", Icons.Filled.Shield) {
                    open("${ApiConfig.PUBLIC_WEB_URL}/privacy", "No browser available")
                }
                AboutDivider()
                LinkRow("Terms of Service", Icons.Filled.Description) {
                    open("https://www.tertiaryinfotech.com/terms", "No browser available")
                }
            }

            // Feedback
            Spacer(Modifier.height(8.dp))
            Text("Feedback", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Tell us what you love or what we can improve — your note opens in WhatsApp or email, ready to send.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FieldLabel("Title")
            FeedbackField(title, { title = it }, "A short subject", singleLine = true)
            FieldLabel("Message")
            FeedbackField(message, { message = it }, "Share your thoughts…", singleLine = false)

            SendButton("Send via WhatsApp", Icons.AutoMirrored.Filled.Send, WhatsAppGreen, canSend) {
                open(
                    "https://wa.me/$SUPPORT_WHATSAPP?text=" + Uri.encode(feedbackBody(title, message)),
                    "No app available to open WhatsApp",
                )
                sentVia = "WhatsApp"
            }
            SendButton("Send via Email", Icons.Filled.Email, BrandBlue, canSend) {
                val subject = title.trim().let { if (it.isEmpty()) "LahLah Card feedback" else "LahLah Card feedback: $it" }
                val body = "${message.trim()}\n\n— LahLah Card Android $appVersion"
                open(
                    "mailto:$SUPPORT_EMAIL?subject=" + Uri.encode(subject) + "&body=" + Uri.encode(body),
                    "No email app available",
                )
                sentVia = "your email app"
            }
            Text(
                sentVia?.let { "Thanks! Finish sending in $it." }
                    ?: "WhatsApp +65 8866 6375 · $SUPPORT_EMAIL. Your app version is added.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** "LahLah Card feedback: <title>" plus the message and the app version. */
private fun feedbackBody(title: String, message: String): String {
    val t = title.trim()
    val heading = if (t.isEmpty()) "LahLah Card feedback" else "LahLah Card feedback: $t"
    return "$heading\n\n${message.trim()}\n\n— LahLah Card Android $appVersion"
}

@Composable
private fun AppIcon() {
    BrandIcon(84.dp, Modifier.shadow(10.dp, RoundedCornerShape(19.dp)), "LahLah Card")
}

@Composable
private fun AboutGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(Radius.md)),
    ) { content() }
}

@Composable
private fun AboutDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 14.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

@Composable
private fun LinkRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tappable(onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 15.sp, color = BrandBlue, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun FeedbackField(value: String, onChange: (String) -> Unit, placeholder: String, singleLine: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 6,
        maxLines = if (singleLine) 1 else 12,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (singleLine) Modifier else Modifier.heightIn(min = 150.dp)),
    )
}

@Composable
private fun SendButton(text: String, icon: ImageVector, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(Radius.pill))
            .background(color.copy(alpha = if (enabled) 1f else 0.45f))
            .tappable { if (enabled) onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}
