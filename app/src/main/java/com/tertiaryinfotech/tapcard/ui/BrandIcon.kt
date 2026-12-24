package com.tertiaryinfotech.tapcard.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.tertiaryinfotech.tapcard.R

/** The app icon as a rounded tile, drawn from the launcher's own artwork. */
@Composable
fun BrandIcon(size: Dp, modifier: Modifier = Modifier, description: String? = null) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.23f))
            .background(Brush.linearGradient(listOf(Color(0xFFFBF9F4), Color(0xFFECE9E0)))),
        contentAlignment = Alignment.Center,
    ) {
        // The launcher layer keeps a wide safe margin; enlarge it to fill the tile.
        Image(painterResource(R.drawable.ic_launcher_foreground), description, Modifier.requiredSize(size * 1.5f))
    }
}
