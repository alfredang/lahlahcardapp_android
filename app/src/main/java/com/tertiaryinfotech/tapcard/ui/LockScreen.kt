package com.tertiaryinfotech.tapcard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Login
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily
import com.tertiaryinfotech.tapcard.util.Biometrics
import com.tertiaryinfotech.tapcard.vm.CardViewModel

/**
 * Shown instead of the app while the biometric lock is on (Settings →
 * Security): unlock with fingerprint / face, or sign in another way.
 */
@Composable
fun LockScreen(vm: CardViewModel) {
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }

    fun unlock() {
        error = null
        Biometrics.prompt(
            context,
            title = "Unlock LahLah Card",
            subtitle = "Confirm it's you to open your account",
            onSuccess = vm::unlock,
            onError = { error = it },
        )
    }

    // Ask straight away; the button is there if the prompt is dismissed.
    LaunchedEffect(Unit) { unlock() }

    Box(Modifier.fillMaxSize()) {
        AppBackground()
        Column(
            Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Filled.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "Welcome back",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Unlock your LahLah Card account with your fingerprint or face.",
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, fontSize = 13.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(28.dp))
            PrimaryButton("Unlock", icon = Icons.Filled.Fingerprint) { unlock() }
            Spacer(Modifier.height(12.dp))
            OutlinedActionButton("Use another login", Icons.Filled.Login) { vm.logout() }
        }
    }
}
