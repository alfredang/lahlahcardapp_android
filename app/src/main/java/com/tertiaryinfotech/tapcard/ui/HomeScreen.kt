package com.tertiaryinfotech.tapcard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlueDeep
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import com.tertiaryinfotech.tapcard.vm.ScanIntent
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import kotlin.math.absoluteValue
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import com.tertiaryinfotech.tapcard.model.DigitalCard
import com.tertiaryinfotech.tapcard.util.CardImages
import com.tertiaryinfotech.tapcard.util.launchSafely
import com.tertiaryinfotech.tapcard.vm.AppAlert
import com.tertiaryinfotech.tapcard.vm.LinkedInPhotoResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: CardViewModel) {
    // The camera button asks whose card it is: yours, or someone else's for Contacts.
    var askWhoseCard by remember { mutableStateOf(false) }
    // Someone else's details from an email signature: a photo of it, or a screenshot.
    val photographSignature = rememberSignaturePhoto(vm)
    val pickScreenshot = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importScreenshot(uri)
    }
    Box(Modifier.fillMaxSize()) {
        AppBackground()
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BrandIcon(32.dp)
                            Spacer(Modifier.size(10.dp))
                            Text(
                                "LahLah Card",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                            )
                        }
                    },
                    actions = {
                        // With a card on file, scanning is mostly for other people's
                        // cards (to Contacts) — or another card of your own.
                        if (vm.cards.isNotEmpty()) {
                            IconButton(onClick = { askWhoseCard = true }) {
                                Icon(
                                    Icons.Filled.DocumentScanner,
                                    contentDescription = "Scan a business card",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        SettingsGear(vm)
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
        ) { padding ->
            if (vm.cards.isEmpty()) {
                EmptyHome(padding, onScan = vm::scanForMyCard, onManual = vm::startManualEntry)
            } else {
                CardHero(vm, padding)
            }
        }
    }

    if (askWhoseCard) {
        AlertDialog(
            onDismissRequest = { askWhoseCard = false },
            title = { Text("Whose business card is this?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedActionButton("Someone else's — save to Contacts", Icons.Filled.PersonAdd) {
                        askWhoseCard = false
                        vm.scanFor(ScanIntent.CONTACT)
                    }
                    OutlinedActionButton("Someone else's — photo of an email signature", Icons.Filled.PhotoCamera) {
                        askWhoseCard = false
                        photographSignature()
                    }
                    OutlinedActionButton("Someone else's — from a screenshot", Icons.Filled.Screenshot) {
                        askWhoseCard = false
                        pickScreenshot.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    OutlinedActionButton("Mine — create a digital card", Icons.Filled.CreditCard) {
                        askWhoseCard = false
                        vm.scanFor(ScanIntent.MY_CARD)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { askWhoseCard = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardHero(vm: CardViewModel, padding: PaddingValues) {
    val cards = vm.cards
    val pagerState = rememberPagerState(pageCount = { cards.size })

    // Your card: WhatsApp defaults to the mobile (once), and a card with no
    // photo gets the LinkedIn one when it can (quietly, at most once a day).
    val primary = cards.firstOrNull()
    LaunchedEffect(primary?.id, primary?.createdAtEpoch) {
        primary?.let {
            vm.fillWhatsAppIfMissing(it)
            vm.importLinkedInPhotoIfMissing(it)
        }
    }

    // Entrance animation.
    var appear by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appear = true }
    val enter by animateFloatAsState(if (appear) 1f else 0f, tween(500), label = "enter")

    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .graphicsLayer {
                alpha = enter
                translationY = (1f - enter) * 40.dp.toPx()
            }
            .padding(vertical = 8.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 16.dp,
            contentPadding = PaddingValues(horizontal = 32.dp),
        ) { page ->
            val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
            val t = 1f - offset.coerceIn(0f, 1f)
            Box(
                Modifier.graphicsLayer {
                    val s = lerp(0.88f, 1f, t)
                    scaleX = s
                    scaleY = s
                    alpha = lerp(0.55f, 1f, t)
                },
            ) {
                CardFace(cards[page], modifier = Modifier.tappable { vm.openCard(cards[page]) })
                ProfilePhotoButton(
                    vm,
                    cards[page],
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                )
            }
        }

        if (cards.size > 1) {
            Spacer(Modifier.height(14.dp))
            PageDots(count = cards.size, selected = pagerState.currentPage)
        }

        Spacer(Modifier.height(24.dp))

        val current = cards[pagerState.currentPage.coerceIn(0, cards.lastIndex)]
        Column(Modifier.padding(horizontal = Spacing.page)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickAction("Share", Icons.Filled.Share, ShareBlue, Modifier.weight(1f)) { vm.openShare(current) }
                QuickAction("View", Icons.Filled.Visibility, ViewViolet, Modifier.weight(1f)) { vm.openCard(current) }
                QuickAction("Edit", Icons.Filled.Edit, EditAmber, Modifier.weight(1f)) {
                    vm.draft = current
                    vm.editDraft()
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PageDots(count: Int, selected: Int) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { i ->
            val active = i == selected
            val color by animateColorAsState(
                if (active) BrandBlue else MaterialTheme.colorScheme.outline,
                label = "dot",
            )
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = if (active) 22.dp else 7.dp, height = 7.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

private val ShareBlue = Color(0xFF2563EB)
private val ViewViolet = Color(0xFF7C3AED)
private val EditAmber = Color(0xFFF59E0B)

@Composable
private fun QuickAction(
    text: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(Radius.md))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(Radius.md))
            .tappable(onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.height(9.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun EmptyHome(
    padding: PaddingValues,
    onScan: () -> Unit,
    onManual: () -> Unit,
) {
    var appear by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appear = true }
    val enter by animateFloatAsState(if (appear) 1f else 0f, tween(500), label = "enterEmpty")

    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = Spacing.page)
            .graphicsLayer {
                alpha = enter
                translationY = (1f - enter) * 40.dp.toPx()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(64.dp))
        Box(
            Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(Brush.linearGradient(listOf(BrandBlue, BrandBlueDeep))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.CreditCard,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(48.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Create your first card",
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Scan a paper business card or add one by hand, then share it instantly with a tap or a QR code.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        PrimaryButton("Scan contact information", icon = Icons.Filled.PhotoCamera, onClick = onScan)
        Spacer(Modifier.height(12.dp))
        OutlinedActionButton("Add manually", Icons.Filled.Add, onClick = onManual)
    }
}

/**
 * The camera button on your card: put a profile photo on it — your LinkedIn
 * photo (signing in to LinkedIn in the app when needed), one from the phone,
 * or one from a link — or remove it. Saved like any card edit (only the photo).
 */
@Composable
private fun ProfilePhotoButton(vm: CardViewModel, card: DigitalCard, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }
    var notAvailable by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val dataUrl = CardImages.uriToDataUrl(context, uri, maxDim = 720)
            busy = false
            if (dataUrl != null) vm.setProfilePhoto(card, dataUrl)
            else vm.activeAlert = AppAlert("Couldn't use that photo", "Try a different image.")
        }
    }
    fun choosePhoto() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    Box(modifier) {
        Box(
            Modifier
                .size(38.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .tappable { if (!busy) menu = true },
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else {
                Icon(Icons.Filled.PhotoCamera, contentDescription = "Profile photo", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (vm.isAuthenticated && card.createdAtEpoch != 0L) {
                DropdownMenuItem(
                    text = { Text("Use my LinkedIn photo") },
                    leadingIcon = { Icon(Icons.Filled.AccountBox, contentDescription = null) },
                    onClick = {
                        menu = false
                        busy = true
                        vm.importLinkedInPhoto(card) { result ->
                            busy = false
                            when (result) {
                                LinkedInPhotoResult.Imported -> Unit
                                is LinkedInPhotoResult.SignIn -> {
                                    vm.beginLinkedInSignIn()
                                    openCustomTab(context, result.url)
                                }
                                LinkedInPhotoResult.NotAvailable -> notAvailable = true
                                is LinkedInPhotoResult.Failed ->
                                    vm.activeAlert = AppAlert("Couldn't get your LinkedIn photo", result.message)
                            }
                        }
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Choose photo") },
                leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null) },
                onClick = {
                    menu = false
                    choosePhoto()
                },
            )
            DropdownMenuItem(
                text = { Text("Paste image URL") },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                onClick = {
                    menu = false
                    pasting = true
                },
            )
            if (card.profilePhoto.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("Remove photo", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menu = false
                        vm.setProfilePhoto(card, "")
                    },
                )
            }
        }
    }

    if (pasting) {
        var link by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasting = false },
            title = { Text("Paste image URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Copy an image address from the web (or a photo you've uploaded somewhere public) and paste it here.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = link,
                        onValueChange = { link = it.trim() },
                        placeholder = { Text("https://…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = link.startsWith("http"),
                    onClick = {
                        pasting = false
                        busy = true
                        val url = link
                        scope.launch {
                            val dataUrl = CardImages.urlToDataUrl(context, url)
                            busy = false
                            if (dataUrl != null) vm.setProfilePhoto(card, dataUrl)
                            else vm.activeAlert = AppAlert(
                                "That link isn't an image",
                                "Copy the image address itself (it usually ends in .jpg or .png) and try again.",
                            )
                        }
                    },
                ) { Text("Use photo") }
            },
            dismissButton = { TextButton(onClick = { pasting = false }) { Text("Cancel") } },
        )
    }

    if (notAvailable) {
        AlertDialog(
            onDismissRequest = { notAvailable = false },
            title = { Text("LinkedIn photo") },
            text = { Text("LinkedIn photos aren't available yet. Choose a photo instead.") },
            confirmButton = {
                TextButton(onClick = {
                    notAvailable = false
                    choosePhoto()
                }) { Text("Choose photo") }
            },
            dismissButton = { TextButton(onClick = { notAvailable = false }) { Text("Not now") } },
        )
    }
}

/** LinkedIn's sign-in in a Custom Tab; it comes back to the app via tapcard://linkedin. */
private fun openCustomTab(context: android.content.Context, url: String) {
    val uri = Uri.parse(url)
    runCatching { CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri) }
        .onFailure { context.launchSafely(Intent(Intent.ACTION_VIEW, uri), "No browser available") }
}
