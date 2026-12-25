package com.tertiaryinfotech.tapcard.ui

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily
import com.tertiaryinfotech.tapcard.vm.CardViewModel

// Aurora blob colours (sampled from the card themes) for the animated backdrop.
private val Coral = Color(0xFFFB7185)
private val Sky = Color(0xFF2563EB)
private val Violet = Color(0xFF7C5CFF)
private val Amber = Color(0xFFF59E0B)

/** Entrance helper: fade + rise as [p] goes 0→1. */
private fun Modifier.appear(p: Float, dy: Dp = 26.dp): Modifier =
    graphicsLayer {
        alpha = p
        translationY = (1f - p) * dy.toPx()
    }

/**
 * Logged-out landing page: the LahLah hero banner (a personal business card), feature
 * rows and a pulsing CTA over a soft aurora backdrop, with a staggered entrance.
 * Light by default, see [com.tertiaryinfotech.tapcard.util.Appearance.shown].
 */
@Composable
fun WelcomeScreen(vm: CardViewModel) {
    // ---- Continuous motion ----
    val t = rememberInfiniteTransition(label = "welcome")
    val floatA by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(2800, easing = EaseInOut), RepeatMode.Reverse), label = "a")
    val glow by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = EaseInOut), RepeatMode.Reverse), label = "glow")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")

    // ---- Staggered entrance ----
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val eWord by animateFloatAsState(if (shown) 1f else 0f, tween(600, 60, EaseOutCubic), label = "eWord")
    val eHero by animateFloatAsState(if (shown) 1f else 0f, tween(700, 160, EaseOutCubic), label = "eHero")
    val eFeat by animateFloatAsState(if (shown) 1f else 0f, tween(700, 280, EaseOutCubic), label = "eFeat")
    val eCta by animateFloatAsState(if (shown) 1f else 0f, tween(700, 640, EaseOutCubic), label = "eCta")
    val eLogin by animateFloatAsState(if (shown) 1f else 0f, tween(700, 760, EaseOutCubic), label = "eLogin")

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AuroraBackdrop(drift)

        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Centred; scrolls only when it has to (small phones, large text).
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // ---- Wordmark ----
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.appear(eWord),
                ) {
                    BrandIcon(
                        34.dp,
                        Modifier.graphicsLayer {
                            val s = 1f + glow * 0.06f
                            scaleX = s; scaleY = s
                        },
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "LahLah Card",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        letterSpacing = (-0.3).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(Modifier.height(18.dp))

                HeroBanner(Modifier.appear(eHero), float = floatA)

                Spacer(Modifier.height(18.dp))
                Column(
                    Modifier
                        .appear(eFeat)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp),
                ) {
                    FeatureRow(Icons.Filled.DocumentScanner, "Scan paper cards with on-device OCR")
                    FeatureRow(Icons.Filled.QrCode2, "Share your card by QR code in seconds")
                    FeatureRow(Icons.Filled.People, "Keep leads and contacts in one place")
                    FeatureRow(Icons.Filled.BarChart, "See views, taps and leads for your card")
                }
            }

            Spacer(Modifier.height(16.dp))

            // ---- CTA with a pulsing glow ----
            Box(Modifier.appear(eCta), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .graphicsLayer { alpha = 0.35f + glow * 0.3f }
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.radialGradient(
                                listOf(BrandBlue.copy(alpha = 0.45f), Color.Transparent),
                            ),
                        ),
                )
                PrimaryButton(text = "Get started", onClick = vm::beginSignUp)
            }

            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.appear(eLogin, dy = 14.dp),
            ) {
                Text(
                    "Already have an account? ",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Log in",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandBlue,
                    modifier = Modifier.tappable(vm::beginLogin),
                )
            }
        }
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, fontSize = 15.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Slowly drifting coloured blobs behind everything, for depth and life. */
@Composable
private fun AuroraBackdrop(drift: Float) {
    Box(Modifier.fillMaxSize()) {
        AuroraBlob(Coral, size = 380.dp, x = (-120).dp + (drift * 40).dp, y = (-80).dp + (drift * 30).dp)
        AuroraBlob(Sky, size = 420.dp, x = (170).dp - (drift * 50).dp, y = (60).dp + (drift * 40).dp)
        AuroraBlob(Violet, size = 360.dp, x = (-90).dp + (drift * 30).dp, y = (420).dp - (drift * 40).dp)
        AuroraBlob(Amber, size = 300.dp, x = (150).dp + (drift * 30).dp, y = (520).dp + (drift * 30).dp)
    }
}

@Composable
private fun AuroraBlob(color: Color, size: Dp, x: Dp, y: Dp) {
    Box(
        Modifier
            .size(size)
            .offset(x = x, y = y)
            .background(
                Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset.Unspecified,
                ),
            ),
    )
}
