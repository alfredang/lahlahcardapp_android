package com.tertiaryinfotech.tapcard.util

import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.util.PhoneContacts.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a LahLah Card contact becomes in the phone's contacts, and what an existing entry gets added. */
class PhoneContactsTest {
    private val anna = Contact(
        id = "c1",
        name = "Anna Sumino",
        company = "Acme Pte Ltd",
        position = "Sales Director",
        email = "anna@acme.com",
        phone = "9022 4491",
        address = "1 Raffles Place",
        notes = "Office: 6123 4567\nWebsite: https://acme.com\nLinkedIn: https://linkedin.com/in/anna",
    )

    @Test fun entryHasNameCompanyAndInternationalNumbers() {
        val e = PhoneContacts.entry(anna, "65")
        assertEquals("Anna", e.givenName)
        assertEquals("Sumino", e.familyName)
        assertEquals("Acme Pte Ltd", e.company)
        assertEquals("Sales Director", e.jobTitle)
        assertEquals(listOf(Kind.MOBILE to "+6590224491", Kind.WORK to "+6561234567"), e.phones.map { it.kind to it.number })
        assertEquals("https://acme.com", e.website)
        assertEquals("https://linkedin.com/in/anna", e.linkedin)
    }

    @Test fun whatsAppSameAsMobileIsNotRepeated() {
        assertEquals(2, PhoneContacts.entry(anna.copy(whatsapp = "+65 9022 4491"), "65").phones.size)
        val phones = PhoneContacts.entry(anna.copy(whatsapp = "8111 2222"), "65").phones
        assertEquals(listOf(Kind.MOBILE, Kind.WHATSAPP, Kind.WORK), phones.map { it.kind })
    }

    @Test fun multiWordNameKeepsItsOrder() {
        val e = PhoneContacts.entry(anna.copy(name = "Tan Ah Kow"), "65")
        assertEquals("Tan Ah Kow", e.displayName)
        assertEquals("Madonna", PhoneContacts.entry(anna.copy(name = "Madonna"), "65").givenName)
    }

    @Test fun emptyContactIsSkipped() {
        assertTrue(PhoneContacts.entry(Contact(company = "Acme"), "65").isEmpty)
    }

    @Test fun missingOnlyAddsWhatIsNotThere() {
        val existing = PhoneContacts.Existing(
            hasName = true,
            phones = listOf("9022 4491"),
            emails = listOf("ANNA@acme.com"),
        )
        val add = PhoneContacts.missing(PhoneContacts.entry(anna, "65"), existing)
        assertEquals("", add.givenName)
        assertEquals("Acme Pte Ltd", add.company)
        assertEquals(listOf("+6561234567"), add.phones.map { it.number })
        assertEquals("", add.email)
        assertEquals("1 Raffles Place", add.address)
    }
}
