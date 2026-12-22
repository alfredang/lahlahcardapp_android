package com.tertiaryinfotech.tapcard.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tertiaryinfotech.tapcard.util.PhoneContacts
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import kotlinx.coroutines.launch

/**
 * Opens a WhatsApp chat after putting the person in the phone's contacts, so
 * WhatsApp shows their name. Asks for the contacts permission the first time;
 * the chat opens whatever the answer.
 */
@Composable
fun rememberWhatsAppOpener(): (ContactLinks) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<ContactLinks?>(null) }

    fun openAfterSaving(links: ContactLinks) {
        val url = links.whatsapp ?: return
        scope.launch {
            PhoneContacts.save(context, links.contact, links.countryCode, links.office)
            context.openLink(url, "No app available to open WhatsApp")
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        pending?.let(::openAfterSaving)
        pending = null
    }
    return { links ->
        when {
            !PhoneContacts.isEnabled(context) || PhoneContacts.hasPermission(context) -> openAfterSaving(links)
            else -> {
                pending = links
                PhoneContacts.markAsked(context)
                launcher.launch(PhoneContacts.permissions)
            }
        }
    }
}

/**
 * At sign-in: puts every account contact into the phone's contacts. Asks for
 * the permission once; after that only Settings asks again.
 */
@Composable
fun PhoneContactsLaunchSync(vm: CardViewModel) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (PhoneContacts.hasPermission(context)) vm.syncPhoneContacts()
    }
    LaunchedEffect(vm.isAuthenticated) {
        if (!vm.isAuthenticated || !PhoneContacts.isEnabled(context)) return@LaunchedEffect
        when {
            PhoneContacts.hasPermission(context) -> vm.syncPhoneContacts()
            !PhoneContacts.wasAsked(context) -> {
                PhoneContacts.markAsked(context)
                launcher.launch(PhoneContacts.permissions)
            }
        }
    }
}
