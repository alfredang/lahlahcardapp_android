package com.tertiaryinfotech.tapcard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.model.AppScreen
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import com.tertiaryinfotech.tapcard.vm.TabScreens

// Screens that show the persistent bottom bar: Cards, Contacts, Planner,
// Analytics and About (as on iOS). Scanning is full-screen (its own controls),
// reached from the camera buttons on Cards and Contacts; Settings opens from the
// gear at the top of every tab.
private val TabRoots = TabScreens

/**
 * Top-level shell. A persistent bottom tab bar (Blinq-style) is shown on the tab
 * root screens; the scan / review / card-detail flows push full-screen over it.
 * The share sheet is hosted here so it can overlay any tab.
 */
@Composable
fun RootScreen(vm: CardViewModel) {
    when (vm.screen) {
        AppScreen.HOME -> Unit
        AppScreen.SETTINGS -> BackHandler { vm.closeSettings() }
        else -> BackHandler { vm.goHome() }
    }

    val showBar = vm.screen in TabRoots
    // Account contacts into the phone's contacts (Settings → Save to phone contacts).
    PhoneContactsLaunchSync(vm)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { if (showBar) TapBottomBar(vm) },
    ) { scaffoldPadding ->
        AnimatedContent(
            targetState = vm.screen,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                val bothTabs = targetState in TabRoots && initialState in TabRoots
                if (bothTabs) {
                    // Quiet cross-fade when switching between tabs.
                    fadeIn(tween(200)).togetherWith(fadeOut(tween(150)))
                } else {
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(320)) { w -> dir * w / 5 } + fadeIn(tween(240)))
                        .togetherWith(
                            slideOutHorizontally(tween(320)) { w -> -dir * w / 5 } + fadeOut(tween(200)),
                        )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = scaffoldPadding.calculateBottomPadding()),
            label = "screen",
        ) { screen ->
            when (screen) {
                AppScreen.HOME -> HomeScreen(vm)
                AppScreen.SCAN -> ScanScreen(vm)
                AppScreen.REVIEW -> ReviewScreen(vm)
                AppScreen.CONTACT_REVIEW -> ContactReviewScreen(vm)
                AppScreen.CARD -> CardDetailScreen(vm)
                AppScreen.CONTACTS -> ContactsScreen(vm)
                AppScreen.PLANNER -> PlannerScreen(vm)
                AppScreen.ANALYTICS -> AnalyticsScreen(vm)
                AppScreen.SETTINGS -> SettingsScreen(vm)
                AppScreen.ABOUT -> AboutScreen(vm)
            }
        }
    }

    vm.shareCard?.let { card ->
        ShareSheet(
            card = card,
            settings = vm.settings,
            onSaveCard = { vm.updateCardInPlace(card, it) },
            onDismiss = vm::dismissShare,
        )
    }

    if (vm.isReadingScreenshot) {
        Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(22.dp), color = BrandBlue, strokeWidth = 2.5.dp)
                Spacer(Modifier.width(14.dp))
                Text("Reading the signature…", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }

    vm.activeAlert?.let { alert ->
        AlertDialog(
            onDismissRequest = { vm.activeAlert = null },
            title = { Text(alert.title) },
            text = { Text(alert.message) },
            confirmButton = { TextButton(onClick = { vm.activeAlert = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun TapBottomBar(vm: CardViewModel) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        TabItem(vm, AppScreen.HOME, "Cards", Icons.Filled.CreditCard) { vm.goHome() }
        TabItem(vm, AppScreen.CONTACTS, "Contacts", Icons.Filled.Groups) { vm.openContacts() }
        TabItem(vm, AppScreen.PLANNER, "Planner", Icons.Filled.EventNote) { vm.openPlanner() }
        TabItem(vm, AppScreen.ANALYTICS, "Analytics", Icons.Filled.BarChart) { vm.openAnalytics() }
        TabItem(vm, AppScreen.ABOUT, "About", Icons.Filled.Info) { vm.openAbout() }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItem(
    vm: CardViewModel,
    target: AppScreen,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val selected = vm.screen == target
    NavigationBarItem(
        selected = selected,
        onClick = { if (!selected) onClick() },
        icon = { Icon(icon, contentDescription = label) },
        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = BrandBlue,
            selectedTextColor = BrandBlue,
            indicatorColor = BrandBlue.copy(alpha = 0.16f),
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}