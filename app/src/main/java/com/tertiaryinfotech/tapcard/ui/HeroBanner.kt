package com.tertiaryinfotech.tapcard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily

private val HeroViolet = Color(0xFF6A47F5)
private val HeroVioletDeep = Color(0xFF3B2199)
private val HeroCoral = Color(0xFFF86E59)
private val CardInk = Color(0xFF19112D)
private val CardMuted = Color(0xFF655C7A)

/**
 * Welcome-screen hero, in the LahLah family style (see LahLah Passport Photo): a
 * tilted pair of sample business cards and the tagline on a brand gradient. Cards
 * sit above the text on phones, beside it on tablets. Twin of iOS HeroBanner.swift.
 *
 * [float] (-1..1) gently bobs the cards.
 */
@Composable
fun HeroBanner(modifier: Modifier = Modifier, float: Float = 0f) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(24.dp), spotColor = HeroViolet)
            .clip(RoundedCornerShape(24.dp))
            // Fixed colours: white text needs the same contrast in light and dark.
            .background(Brush.linearGradient(listOf(HeroViolet, HeroVioletDeep)))
            .semantics(mergeDescendants = true) {},
    ) {
        // Soft decorative circle in the corner.
        Canvas(Modifier.size(180.dp).align(Alignment.TopEnd).offset(x = 60.dp, y = (-75).dp)) {
            drawCircle(Color.White.copy(alpha = 0.08f))
        }
        if (maxWidth >= 560.dp) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                HeroCards(float)
                HeroTagline(Modifier.weight(1f))
            }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                HeroCards(float, Modifier.align(Alignment.CenterHorizontally))
                HeroTagline()
            }
        }
    }
}

@Composable
private fun HeroTagline(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Your business card,\nnow digital.",
            color = Color.White,
            fontFamily = DisplayFontFamily,
            fontSize = 27.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.5).sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            "Create it, share it and capture leads in under two minutes.",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 15.sp,
            lineHeight = 21.sp,
        )
    }
}

@Composable
private fun HeroCards(float: Float, modifier: Modifier = Modifier) {
    Box(modifier.size(width = 270.dp, height = 176.dp).clearAndSetSemantics {}) {
        MockBusinessCard(
            HeroCoral,
            Modifier
                .align(Alignment.Center)
                .offset(x = (-14).dp, y = 6.dp)
                .graphicsLayer { translationY = -float * 3.dp.toPx() }
                .rotate(-9f)
                .alpha(0.85f),
        )
        Box(
            Modifier
                .align(Alignment.Center)
                .offset(x = 10.dp)
                .graphicsLayer { translationY = float * 3.dp.toPx() },
        ) {
            MockBusinessCard(HeroViolet, Modifier.rotate(4f))
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF34C759),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 18.dp, y = (-8).dp)
                    .size(34.dp)
                    .background(Color.White, CircleShape),
            )
        }
    }
}

/**
 * A drawn personal business card for a made-up person: portrait, name, job, contact
 * lines and a QR code. Artwork, so the phone's font size does not scale it.
 */
@Composable
private fun MockBusinessCard(accent: Color, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        Box(
            modifier
                .size(width = 228.dp, height = 138.dp)
                .shadow(8.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White),
        ) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MockPortrait(Modifier.size(46.dp).border(2.dp, accent, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Jordan Avery", color = CardInk, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("Product Design Lead", color = CardMuted, fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Text("Lumen Studio", color = accent, fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        CardLine(Icons.Filled.Phone, "+65 9123 4567", accent)
                        CardLine(Icons.Filled.Email, "jordan@lumen.studio", accent)
                        CardLine(Icons.Filled.Language, "lumen.studio", accent)
                    }
                    Icon(Icons.Filled.QrCode2, contentDescription = null, tint = CardInk, modifier = Modifier.size(46.dp))
                }
            }
        }
    }
}

@Composable
private fun CardLine(icon: ImageVector, text: String, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(10.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = CardMuted, fontSize = 9.5.sp, lineHeight = 13.sp, maxLines = 1)
    }
}

/** A stylised head and shoulders, so no real person's photo is used. */
@Composable
private fun MockPortrait(modifier: Modifier = Modifier) {
    Canvas(modifier.clip(CircleShape)) {
        val w = size.width
        val h = size.height
        fun oval(color: Color, x: Float, y: Float, ow: Float, oh: Float) =
            drawOval(color, topLeft = Offset(w * x, h * y), size = Size(w * ow, h * oh))
        val hair = Color(0xFF33241A)
        drawRect(Color(0xFFE7E0FF))
        oval(Color(0xFF29385C), 0.12f, 0.72f, 0.76f, 0.6f)
        drawRect(Color(0xFFE3B899), topLeft = Offset(w * 0.42f, h * 0.6f), size = Size(w * 0.16f, h * 0.17f))
        oval(hair, 0.28f, 0.15f, 0.44f, 0.42f)
        oval(Color(0xFFF2C7A6), 0.31f, 0.24f, 0.38f, 0.42f)
        oval(hair, 0.40f, 0.42f, 0.045f, 0.045f)
        oval(hair, 0.555f, 0.42f, 0.045f, 0.045f)
    }
}
