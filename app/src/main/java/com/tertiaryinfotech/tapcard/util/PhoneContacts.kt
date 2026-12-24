package com.tertiaryinfotech.tapcard.util

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds
import androidx.core.content.ContextCompat
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.linkedin
import com.tertiaryinfotech.tapcard.model.officePhone
import com.tertiaryinfotech.tapcard.model.website
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Copies LahLah Card contacts into the phone's contacts, so the person shows up by
 * name in the Phone app, Messages and WhatsApp (WhatsApp has no way to add a
 * contact: it names chats from the phone's address book). Android twin of iOS
 * `PhoneContacts`.
 *
 * Runs when a contact is saved, when you tap WhatsApp on one, and at launch for
 * every account contact not copied before, unless Settings → Contacts → "Save
 * to phone contacts" is off. Someone already in the phone (same LahLah Card
 * contact, number or email) only gets the details it lacks.
 */
object PhoneContacts {
    enum class Kind { MOBILE, WHATSAPP, WORK }

    data class Phone(val kind: Kind, val number: String)

    /** What goes into the phone's contact. */
    data class Entry(
        val givenName: String = "",
        val familyName: String = "",
        val company: String = "",
        val jobTitle: String = "",
        val phones: List<Phone> = emptyList(),
        val email: String = "",
        val address: String = "",
        val website: String = "",
        val linkedin: String = "",
    ) {
        val isEmpty: Boolean get() = givenName.isEmpty() && familyName.isEmpty() && phones.isEmpty() && email.isEmpty()
        val displayName: String get() = listOf(givenName, familyName).filter { it.isNotEmpty() }.joinToString(" ")
    }

    data class Summary(val added: Int = 0, val updated: Int = 0, val unchanged: Int = 0, val denied: Boolean = false) {
        val total: Int get() = added + updated + unchanged
    }

    /**
     * The phone-contact fields for [contact]. Numbers are international ("+65 …"),
     * so WhatsApp matches them; a WhatsApp number equal to the mobile is not repeated.
     */
    fun entry(contact: Contact, countryCode: String, office: String = contact.officePhone): Entry {
        val name = contact.name.trim()
        val space = name.lastIndexOf(' ')
        val seen = mutableSetOf<String>()
        val phones = listOf(Kind.MOBILE to contact.phone, Kind.WHATSAPP to contact.whatsapp, Kind.WORK to office)
            .mapNotNull { (kind, raw) ->
                val number = PhoneNumber.international(raw, countryCode)
                if (number.length < 8 || !seen.add(number)) null else Phone(kind, number)
            }
        return Entry(
            givenName = if (space > 0) name.substring(0, space).trim() else name,
            familyName = if (space > 0) name.substring(space + 1).trim() else "",
            company = contact.company.trim(),
            jobTitle = contact.position.trim(),
            phones = phones,
            email = contact.email.trim().takeIf { it.contains("@") }.orEmpty(),
            address = contact.address.trim(),
            website = contact.website.trim(),
            linkedin = contact.linkedin.trim(),
        )
    }

    /** What an existing phone contact already holds. */
    data class Existing(
        val hasName: Boolean = false,
        val hasCompany: Boolean = false,
        val phones: List<String> = emptyList(),
        val emails: List<String> = emptyList(),
        val hasAddress: Boolean = false,
        val websites: List<String> = emptyList(),
    )

    /**
     * The parts of [entry] the phone contact lacks; never replaces a value. A
     * number counts as there when its last 8 digits match one already saved.
     */
    fun missing(entry: Entry, existing: Existing): Entry {
        fun tail(s: String) = s.filter(Char::isDigit).takeLast(8)
        val have = existing.phones.map(::tail).toSet()
        return Entry(
            givenName = if (existing.hasName) "" else entry.givenName,
            familyName = if (existing.hasName) "" else entry.familyName,
            company = if (existing.hasCompany) "" else entry.company,
            jobTitle = if (existing.hasCompany) "" else entry.jobTitle,
            phones = entry.phones.filterNot { tail(it.number) in have },
            email = entry.email.takeUnless { e -> existing.emails.any { it.equals(e, ignoreCase = true) } }.orEmpty(),
            address = if (existing.hasAddress) "" else entry.address,
            website = entry.website.takeUnless { it in existing.websites }.orEmpty(),
            linkedin = entry.linkedin.takeUnless { it in existing.websites }.orEmpty(),
        )
    }

    private fun Entry.hasAnything(): Boolean =
        givenName.isNotEmpty() || familyName.isNotEmpty() || company.isNotEmpty() || jobTitle.isNotEmpty() ||
            phones.isNotEmpty() || email.isNotEmpty() || address.isNotEmpty() || website.isNotEmpty() || linkedin.isNotEmpty()

    // ---- Settings ----

    private const val PREFS = "tapcard.phoneContacts"
    private const val ENABLED = "enabled"
    private const val ASKED = "asked"
    private const val LINK = "link."

    val permissions = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(ENABLED, true)
    fun setEnabled(context: Context, on: Boolean) = prefs(context).edit().putBoolean(ENABLED, on).apply()

    /** Asked for the contacts permission once already (so launch doesn't nag). */
    fun wasAsked(context: Context): Boolean = prefs(context).getBoolean(ASKED, false)
    fun markAsked(context: Context) = prefs(context).edit().putBoolean(ASKED, true).apply()

    fun hasPermission(context: Context): Boolean = permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    // ---- Writing ----

    /** One writer, so the launch pass, a save and a WhatsApp tap never add the same person twice. */
    private val mutex = Mutex()

    /** Adds or completes [contact] in the phone's contacts. Needs the permission; never asks. */
    suspend fun save(context: Context, contact: Contact, countryCode: String, office: String = contact.officePhone): Summary {
        if (!isEnabled(context)) return Summary()
        if (!hasPermission(context)) return Summary(denied = true)
        val entry = entry(contact, countryCode, office)
        if (entry.isEmpty) return Summary()
        return write(context, listOf(contact.id to entry), skipLinked = false)
    }

    /**
     * Every LahLah Card contact into the phone. A contact copied before is skipped
     * (deleting it from the phone sticks) unless [everyone] is set (Settings →
     * "Add all contacts now").
     */
    suspend fun saveAll(context: Context, contacts: List<Contact>, countryCode: String, everyone: Boolean = false): Summary {
        if (!isEnabled(context) && !everyone) return Summary()
        if (!hasPermission(context)) return Summary(denied = true)
        val jobs = contacts.filter { it.id.isNotBlank() }
            .map { it.id to entry(it, countryCode) }
            .filterNot { it.second.isEmpty }
        return write(context, jobs, skipLinked = !everyone)
    }

    private suspend fun write(context: Context, jobs: List<Pair<String, Entry>>, skipLinked: Boolean): Summary =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val prefs = prefs(context)
                val resolver = context.contentResolver
                var summary = Summary()
                for ((id, entry) in jobs) {
                    val known = if (id.isBlank()) null else prefs.getLong(LINK + id, -1L).takeIf { it >= 0 }
                    if (skipLinked && known != null) continue
                    val rawId = runCatching { writeOne(resolver, entry, known) }.getOrNull()
                    summary = when (rawId?.second) {
                        Outcome.ADDED -> summary.copy(added = summary.added + 1)
                        Outcome.UPDATED -> summary.copy(updated = summary.updated + 1)
                        else -> summary.copy(unchanged = summary.unchanged + 1)
                    }
                    if (rawId != null && id.isNotBlank()) prefs.edit().putLong(LINK + id, rawId.first).apply()
                }
                summary
            }
        }

    private enum class Outcome { ADDED, UPDATED, UNCHANGED }

    /** Returns the raw contact written to and what happened. */
    private fun writeOne(resolver: ContentResolver, entry: Entry, knownRawId: Long?): Pair<Long, Outcome> {
        val rawId = knownRawId?.takeIf { rawContactExists(resolver, it) } ?: find(resolver, entry)
        if (rawId != null) {
            val contactId = contactIdOf(resolver, rawId) ?: return rawId to Outcome.UNCHANGED
            val add = missing(entry, existing(resolver, contactId))
            if (!add.hasAnything()) return rawId to Outcome.UNCHANGED
            val ops = ArrayList<ContentProviderOperation>()
            dataRows(add) { values -> ops += ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId).also(values).build() }
            resolver.applyBatch(ContactsContract.AUTHORITY, ops)
            return rawId to Outcome.UPDATED
        }
        val ops = ArrayList<ContentProviderOperation>()
        ops += ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
            .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
            .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
            .build()
        dataRows(entry) { values -> ops += ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).also(values).build() }
        val results = resolver.applyBatch(ContactsContract.AUTHORITY, ops)
        val newId = results.firstOrNull()?.uri?.lastPathSegment?.toLongOrNull() ?: -1L
        return newId to Outcome.ADDED
    }

    private fun ContentProviderOperation.Builder.also(values: List<Pair<String, Any?>>): ContentProviderOperation.Builder {
        values.forEach { (k, v) -> withValue(k, v) }
        return this
    }

    /** One Data row per detail of [entry]. */
    private fun dataRows(entry: Entry, add: (List<Pair<String, Any?>>) -> Unit) {
        val mime = ContactsContract.Data.MIMETYPE
        if (entry.givenName.isNotEmpty() || entry.familyName.isNotEmpty()) add(listOf(
            mime to CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
            CommonDataKinds.StructuredName.GIVEN_NAME to entry.givenName,
            CommonDataKinds.StructuredName.FAMILY_NAME to entry.familyName,
        ))
        if (entry.company.isNotEmpty() || entry.jobTitle.isNotEmpty()) add(listOf(
            mime to CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
            CommonDataKinds.Organization.COMPANY to entry.company,
            CommonDataKinds.Organization.TITLE to entry.jobTitle,
            CommonDataKinds.Organization.TYPE to CommonDataKinds.Organization.TYPE_WORK,
        ))
        entry.phones.forEach { phone ->
            val type = when (phone.kind) {
                Kind.MOBILE -> CommonDataKinds.Phone.TYPE_MOBILE
                Kind.WHATSAPP -> CommonDataKinds.Phone.TYPE_CUSTOM
                Kind.WORK -> CommonDataKinds.Phone.TYPE_WORK
            }
            add(listOf(
                mime to CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                CommonDataKinds.Phone.NUMBER to phone.number,
                CommonDataKinds.Phone.TYPE to type,
                CommonDataKinds.Phone.LABEL to if (phone.kind == Kind.WHATSAPP) "WhatsApp" else null,
            ))
        }
        if (entry.email.isNotEmpty()) add(listOf(
            mime to CommonDataKinds.Email.CONTENT_ITEM_TYPE,
            CommonDataKinds.Email.ADDRESS to entry.email,
            CommonDataKinds.Email.TYPE to CommonDataKinds.Email.TYPE_WORK,
        ))
        if (entry.address.isNotEmpty()) add(listOf(
            mime to CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE,
            CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS to entry.address,
            CommonDataKinds.StructuredPostal.TYPE to CommonDataKinds.StructuredPostal.TYPE_WORK,
        ))
        if (entry.website.isNotEmpty()) add(listOf(
            mime to CommonDataKinds.Website.CONTENT_ITEM_TYPE,
            CommonDataKinds.Website.URL to entry.website,
            CommonDataKinds.Website.TYPE to CommonDataKinds.Website.TYPE_WORK,
        ))
        if (entry.linkedin.isNotEmpty()) add(listOf(
            mime to CommonDataKinds.Website.CONTENT_ITEM_TYPE,
            CommonDataKinds.Website.URL to entry.linkedin,
            CommonDataKinds.Website.TYPE to CommonDataKinds.Website.TYPE_CUSTOM,
            CommonDataKinds.Website.LABEL to "LinkedIn",
        ))
    }

    // ---- Lookups ----

    private fun rawContactExists(resolver: ContentResolver, rawId: Long): Boolean =
        resolver.query(
            ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(ContactsContract.RawContacts._ID),
            "${ContactsContract.RawContacts._ID} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
            arrayOf(rawId.toString()), null,
        )?.use { it.moveToFirst() } ?: false

    private fun contactIdOf(resolver: ContentResolver, rawId: Long): Long? =
        resolver.query(
            ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(ContactsContract.RawContacts.CONTACT_ID),
            "${ContactsContract.RawContacts._ID} = ?", arrayOf(rawId.toString()), null,
        )?.use { if (it.moveToFirst()) it.getLong(0) else null }

    private fun firstRawId(resolver: ContentResolver, contactId: Long): Long? =
        resolver.query(
            ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(ContactsContract.RawContacts._ID),
            "${ContactsContract.RawContacts.CONTACT_ID} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
            arrayOf(contactId.toString()), null,
        )?.use { if (it.moveToFirst()) it.getLong(0) else null }

    /** The same person already in the phone: same number, else same email. */
    private fun find(resolver: ContentResolver, entry: Entry): Long? {
        for (phone in entry.phones) {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(phone.number))
            val id = resolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { if (it.moveToFirst()) it.getLong(0) else null }
            if (id != null) return firstRawId(resolver, id) ?: continue
        }
        if (entry.email.isNotEmpty()) {
            val id = resolver.query(
                CommonDataKinds.Email.CONTENT_URI,
                arrayOf(CommonDataKinds.Email.CONTACT_ID),
                "${CommonDataKinds.Email.ADDRESS} = ? COLLATE NOCASE", arrayOf(entry.email), null,
            )?.use { if (it.moveToFirst()) it.getLong(0) else null }
            if (id != null) return firstRawId(resolver, id)
        }
        return null
    }

    private fun existing(resolver: ContentResolver, contactId: Long): Existing {
        var result = Existing()
        resolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1),
            "${ContactsContract.Data.CONTACT_ID} = ?", arrayOf(contactId.toString()), null,
        )?.use { c ->
            while (c.moveToNext()) {
                val value = c.getString(1).orEmpty()
                if (value.isBlank()) continue
                result = when (c.getString(0)) {
                    CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> result.copy(hasName = true)
                    CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> result.copy(hasCompany = true)
                    CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> result.copy(phones = result.phones + value)
                    CommonDataKinds.Email.CONTENT_ITEM_TYPE -> result.copy(emails = result.emails + value)
                    CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> result.copy(hasAddress = true)
                    CommonDataKinds.Website.CONTENT_ITEM_TYPE -> result.copy(websites = result.websites + value)
                    else -> result
                }
            }
        }
        return result
    }
}
