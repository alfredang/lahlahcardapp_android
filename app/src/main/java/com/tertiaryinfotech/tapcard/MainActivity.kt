package com.tertiaryinfotech.tapcard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tertiaryinfotech.tapcard.ui.AuthScreen
import com.tertiaryinfotech.tapcard.ui.LoadingScreen
import com.tertiaryinfotech.tapcard.ui.LockScreen
import com.tertiaryinfotech.tapcard.ui.RootScreen
import com.tertiaryinfotech.tapcard.ui.WelcomeScreen
import com.tertiaryinfotech.tapcard.ui.theme.TapcardTheme
import com.tertiaryinfotech.tapcard.util.Appearance
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import com.tertiaryinfotech.tapcard.vm.VoiceRequest

// FragmentActivity (a ComponentActivity) because BiometricPrompt needs one.
class MainActivity : FragmentActivity() {

    private val cardViewModel: CardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleDeepLink(intent)
        setContent {
            val vm: CardViewModel = viewModel()
            val dark = when (vm.appearance.shown(signedOut = vm.showAuth)) {
                Appearance.SYSTEM -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }

            // Re-lock after time away (Settings → Security).
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> vm.onAppBackgrounded()
                        Lifecycle.Event.ON_START -> vm.onAppForegrounded()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            TapcardTheme(darkTheme = dark) {
                when {
                    vm.showAuth && vm.authLanding -> WelcomeScreen(vm)
                    vm.showAuth -> AuthScreen(vm)
                    vm.isLocked -> LockScreen(vm)
                    vm.isBooting -> LoadingScreen()
                    else -> RootScreen(vm)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    /**
     * - tapcard://linkedin?status=ok|cancelled|error&message=… — back from the LinkedIn sign-in.
     * - tapcard://planner?voice=opportunity|appointment — a launcher shortcut: the Planner, listening.
     * - ACTION_SEND of an image — a screenshot shared from another app becomes a contact.
     */
    private fun handleDeepLink(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            val image = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            if (image != null) cardViewModel.importScreenshot(image)
            intent.action = null
            intent.removeExtra(Intent.EXTRA_STREAM)
            return
        }
        val uri = intent.data ?: return
        if (uri.scheme != "tapcard") return
        when (uri.host) {
            "linkedin" -> cardViewModel.onLinkedInReturn(uri.getQueryParameter("status"), uri.getQueryParameter("message"))
            "planner" -> when (uri.getQueryParameter("voice")) {
                "opportunity" -> cardViewModel.launchVoice(VoiceRequest.OPPORTUNITY)
                "appointment" -> cardViewModel.launchVoice(VoiceRequest.APPOINTMENT)
                else -> cardViewModel.openPlanner()
            }
            else -> return
        }
        intent.data = null
    }
}
