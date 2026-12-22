package com.tertiaryinfotech.tapcard.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.hasTag
import com.tertiaryinfotech.tapcard.model.officePhone
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.util.PhoneNumber
import com.tertiaryinfotech.tapcard.util.launchSafely
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import java.io.File

internal val WhatsAppGreen = Color(0xFF25D366)
internal val CallGreen = Color(0xFF34C759)

/**
 * Ways to reach a saved contact: phone, WhatsApp and email links built from
 * its fields with the account's default country code. [office] is the office
 * line (kept in the notes; the form passes its live value).
 */
class ContactLinks(
    val contact: Contact,
    val countryCode: String,
    val office: String = contact.officePhone,
) {
    /** Numbers to call, labelled: mobile first, then office. */
    val callTargets: List<Pair<String, String>> = run {
        val seen = mutableSetOf<String>()
        listOf("Mobile" to contact.phone, "Office" to office).mapNotNull { (label, raw) ->
            val number = PhoneNumber.international(raw, countryCode)
            if (number.length < 7 || !seen.add(number)) null else label to number
        }
    }

    /** wa.me chat with the WhatsApp number, or the mobile when none is set. */
    val whatsapp: String? = run {
        val raw = contact.whatsapp.ifBlank { contact.phone }
        val digits = PhoneNumber.internationalDigits(raw, countryCode)
        if (digits.length < 7) null else "https://wa.me/$digits"
    }

    val email: String? = contact.email.trim().takeIf { it.contains("@") && !it.contains(" ") }?.let { "mailto:$it" }

    val isEmpty: Boolean get() = callTargets.isEmpty() && whatsapp == null && email == null
}

internal fun Context.dial(number: String) =
    launchSafely(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")), "No phone app available")

internal fun Context.openLink(url: String, failure: String = "No app available to open this") {
    val intent = if (url.startsWith("mailto:")) Intent(Intent.ACTION_SENDTO, Uri.parse(url))
    else Intent(Intent.ACTION_VIEW, Uri.parse(url))
    launchSafely(intent, failure)
}

/**
 * Call · WhatsApp · Email buttons at the top of a contact. A button with
 * nothing to use is dimmed; a contact with a mobile and an office line asks
 * which to call.
 */
@Composable
fun ContactActionBar(links: ContactLinks, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val openWhatsApp = rememberWhatsAppOpener()
    var chooseCall by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f)) {
            ActionTile("Call", Icons.Filled.Call, CallGreen, links.callTargets.isNotEmpty()) {
                if (links.callTargets.size > 1) chooseCall = true
                else links.callTargets.firstOrNull()?.let { context.dial(it.second) }
            }
            DropdownMenu(expanded = chooseCall, onDismissRequest = { chooseCall = false }) {
                links.callTargets.forEach { (label, number) ->
                    DropdownMenuItem(
                        text = { Text("$label  $number") },
                        leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null) },
                        onClick = {
                            chooseCall = false
                            context.dial(number)
                        },
                    )
                }
            }
        }
        ActionTile("WhatsApp", Icons.AutoMirrored.Filled.Chat, WhatsAppGreen, links.whatsapp != null, Modifier.weight(1f)) {
            // Into the phone's contacts first, so WhatsApp shows their name.
            openWhatsApp(links)
        }
        ActionTile("Email", Icons.Filled.Email, BrandBlue, links.email != null, Modifier.weight(1f)) {
            links.email?.let { context.openLink(it, "No email app available") }
        }
    }
}

@Composable
private fun ActionTile(
    title: String,
    icon: ImageVector,
    color: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .tappable { if (enabled) onClick() }
            .alpha(if (enabled) 1f else 0.6f)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = if (enabled) title else "$title, not available", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Long-press menu on a contact row: Call mobile / office, Chat on WhatsApp, Send email. */
@Composable
fun ContactActionsMenu(links: ContactLinks, expanded: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val openWhatsApp = rememberWhatsAppOpener()
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        links.callTargets.forEach { (label, number) ->
            DropdownMenuItem(
                text = { Text("Call ${label.lowercase()}") },
                leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null) },
                onClick = {
                    onDismiss()
                    context.dial(number)
                },
            )
        }
        links.whatsapp?.let { url ->
            DropdownMenuItem(
                text = { Text("Chat on WhatsApp") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
                onClick = {
                    onDismiss()
                    openWhatsApp(links)
                },
            )
        }
        links.email?.let { url ->
            DropdownMenuItem(
                text = { Text("Send email") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                onClick = {
                    onDismiss()
                    context.openLink(url, "No email app available")
                },
            )
        }
        if (links.isEmpty) {
            DropdownMenuItem(text = { Text("No number or email saved") }, enabled = false, onClick = onDismiss)
        }
    }
}

/** A category pill: filled when selected. */
@Composable
fun TagChip(
    title: String,
    selected: Boolean,
    count: Int? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .clip(RoundedCornerShape(Radius.pill))
            .background(if (selected) BrandBlue else BrandBlue.copy(alpha = 0.10f))
            .tappable(onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val fg = if (selected) Color.White else BrandBlue
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(title, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        if (count != null) Text("$count", color = fg.copy(alpha = 0.7f), fontSize = 12.sp)
    }
}

/** "All · Work · Personal · …" filter chips, and the way into editing them. */
@Composable
fun CategoryBar(
    tags: List<String>,
    contacts: List<Contact>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onManage: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TagChip("All", selected = selected == null, count = contacts.size) { onSelect(null) }
        tags.forEach { tag ->
            val isOn = selected != null && selected.equals(tag, ignoreCase = true)
            TagChip(tag, selected = isOn, count = contacts.count { it.hasTag(tag) }) {
                onSelect(if (isOn) null else tag)
            }
        }
        Box(
            Modifier
                .size(width = 36.dp, height = 34.dp)
                .clip(CircleShape)
                .background(BrandBlue.copy(alpha = 0.10f))
                .tappable(onManage),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Tune, contentDescription = "Edit categories", tint = BrandBlue, modifier = Modifier.size(18.dp))
        }
    }
}

/** The scanned business card on a contact, from this phone's copy (reloads when [version] changes). */
@Composable
fun CardPhotoThumbnail(file: File?, version: Int, modifier: Modifier = Modifier) {
    if (file == null || !file.exists()) return
    val context = LocalContext.current
    val request = remember(file.path, version, file.lastModified()) {
        ImageRequest.Builder(context)
            .data(file)
            .memoryCacheKey("${file.path}#$version#${file.lastModified()}")
            .diskCachePolicy(CachePolicy.DISABLED)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = "Business card",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(width = 56.dp, height = 36.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
    )
}

/**
 * Add, rename, reorder and delete contact categories. Renaming or deleting
 * updates every contact that has the category.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagManagerSheet(vm: CardViewModel, onDismiss: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val contacts = vm.contacts
    fun count(tag: String) = contacts.count { it.hasTag(tag) }
    fun plural(n: Int) = "$n contact${if (n == 1) "" else "s"}"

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Categories", fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
                if (vm.isRetagging) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = BrandBlue)
                TextButton(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.md))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(Radius.md)),
            ) {
                val tags = vm.contactTags
                tags.forEachIndexed { index, tag ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tappable { if (!vm.isRetagging) renaming = tag }
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Sell, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(tag, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text("${count(tag)}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SmallIcon(Icons.Filled.KeyboardArrowUp, "Move $tag up", enabled = index > 0) { vm.moveTag(tag, -1) }
                        SmallIcon(Icons.Filled.KeyboardArrowDown, "Move $tag down", enabled = index < tags.lastIndex) { vm.moveTag(tag, 1) }
                        SmallIcon(Icons.Filled.Delete, "Delete $tag", enabled = !vm.isRetagging, tint = MaterialTheme.colorScheme.error) {
                            confirmDelete = tag
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .tappable { adding = true }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.AddCircle, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Add category", color = BrandBlue, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Tap a category to rename it. Changes apply to every contact in it, here and on the web.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    if (adding) {
        NameDialog("New category", initial = "", confirm = "Add", onDismiss = { adding = false }) {
            vm.addTag(it)
            adding = false
        }
    }
    renaming?.let { old ->
        val n = count(old)
        NameDialog(
            "Rename category",
            initial = old,
            confirm = "Save",
            message = if (n > 0) "${plural(n)} will move to the new name." else null,
            onDismiss = { renaming = null },
        ) {
            vm.renameTag(old, it)
            renaming = null
        }
    }
    confirmDelete?.let { tag ->
        val n = count(tag)
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete “$tag”?") },
            text = { if (n > 0) Text("It is removed from ${plural(n)}. The contacts are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteTag(tag)
                    confirmDelete = null
                }) { Text("Delete category", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SmallIcon(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .tappable { if (enabled) onClick() }
            .alpha(if (enabled) 1f else 0.3f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** A one-field dialog for naming a category. */
@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirm: String,
    message: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (message != null) Text(message, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.replace(",", "") },
                    placeholder = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onConfirm(text) }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** "+ New" chip helper icon, shared by the form. */
internal val NewChipIcon = Icons.Filled.Add
