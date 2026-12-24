package com.tertiaryinfotech.tapcard.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.model.DigitalCard
import com.tertiaryinfotech.tapcard.model.UserSettings
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily
import com.tertiaryinfotech.tapcard.util.CardLinks
import com.tertiaryinfotech.tapcard.util.QrMode
import com.tertiaryinfotech.tapcard.util.VCard
import com.tertiaryinfotech.tapcard.util.launchSafely

/**
 * Blinq-style share surface: a big QR (works offline via vCard), the public link
 * with copy, and quick share / save-contact actions. Opened from the My Card hero
 * and from the card detail screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(
    card: DigitalCard,
    settings: UserSettings,
    onSaveCard: (DigitalCard) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val countryCode = settings.countryCode
    val modes = remember(card.id, card.slug) { CardLinks.availableModes(card) }
    var mode by remember(card.id, settings.qrMode) {
        mutableStateOf(CardLinks.resolveMode(card, settings.defaultQrMode, countryCode, settings.whatsappQr))
    }
    val qrUrl = CardLinks.qrUrl(card, mode, countryCode, settings.whatsappQr)
    val addsContact = CardLinks.addsWhatsAppContact(mode, settings.whatsappQr)
    // LinkedIn shares the profile, your own WhatsApp code shares that link;
    // every other tab shares the card.
    val link = when {
        mode == QrMode.LINKEDIN -> CardLinks.linkedInUrl(card)
        addsContact -> settings.whatsappQr
        else -> CardLinks.publicUrl(card)
    }
    val shareText = when {
        mode == QrMode.LINKEDIN -> "Let's connect on LinkedIn: $link"
        addsContact -> "Add me on WhatsApp: $link"
        else -> "$link\n\nMy digital business card, powered by LahLah Card."
    }

    var reveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { reveal = true }
    val qrScale by animateFloatAsState(
        targetValue = if (reveal) 1f else 0.6f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
        label = "qrScale",
    )
    val qrAlpha by animateFloatAsState(if (reveal) 1f else 0f, label = "qrAlpha")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Spacing.page)
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Share your card",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                card.displayName,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            QrModePicker(modes, mode, { mode = it }, Modifier.fillMaxWidth())
            if (modes.size > 1) Spacer(Modifier.height(16.dp))

            // QR panel (springs in on open)
            if (qrUrl == null) {
                QrMissingDetail(card, mode, countryCode, onSaveCard)
            } else {
            Box(
                Modifier
                    .graphicsLayer {
                        scaleX = qrScale
                        scaleY = qrScale
                        alpha = qrAlpha
                    }
                    .shadow(16.dp, RoundedCornerShape(Radius.lg), spotColor = BrandBlue.copy(alpha = 0.4f))
                    .clip(RoundedCornerShape(Radius.lg)),
            ) {
                CardQrImage(card, mode, settings, size = 230.dp)
            }
            Spacer(Modifier.height(12.dp))
            QrCaption(card, mode, settings)
            }
            Spacer(Modifier.height(20.dp))

            // Public link (only once published)
            if (link != null) {
                LinkRow(link = link, clipboard = clipboard) {
                    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    when {
                        mode == QrMode.LINKEDIN -> "Share LinkedIn profile"
                        addsContact -> "Share WhatsApp link"
                        else -> "Share card link"
                    },
                    icon = Icons.Filled.Share,
                ) {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.launchSafely(Intent.createChooser(share, "Share link"))
                }
                Spacer(Modifier.height(10.dp))
                OutlinedActionButton("Send via SMS", Icons.Filled.Sms) {
                    val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                        putExtra("sms_body", shareText)
                    }
                    runCatching { context.startActivity(sms) }
                        .onFailure { Toast.makeText(context, "No messaging app found", Toast.LENGTH_SHORT).show() }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (qrUrl != null) {
                OutlinedActionButton("Share QR image", Icons.Filled.QrCode2) {
                    VCard.shareQr(
                        context,
                        card,
                        payload = qrUrl,
                        caption = CardLinks.caption(mode, settings.whatsappQr) + ".",
                        whatsapp = mode == QrMode.WHATSAPP,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedActionButton("Save to contacts", Icons.Filled.PersonAdd) {
                VCard.addToContacts(context, card)
            }
        }
    }
}

@Composable
private fun LinkRow(link: String, clipboard: ClipboardManager, onCopied: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .tappable {
                clipboard.setText(AnnotatedString(link))
                onCopied()
            }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            link.removePrefix("https://"),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy link", tint = BrandBlue, modifier = Modifier.size(18.dp))
    }
}