package com.tertiaryinfotech.tapcard.model

/** Top-level screens the app routes between (mirrors the iOS app's flow). */
enum class AppScreen {
    HOME,       // "My Cards" list
    SCAN,       // Camera + OCR capture
    REVIEW,     // Confirm / edit the parsed fields (building YOUR card)
    CONTACT_REVIEW, // The contact form: a scan to check, a new contact, or an edit
    CARD,       // The finished digital card with QR
    CONTACTS,   // Captured leads + saved contacts (people you meet)
    PLANNER,    // Tasks + appointments (the CRM planner)
    ANALYTICS,  // Card performance (views, taps, leads)
    SETTINGS,   // Account, card design, security (the gear at the top of every tab)
    ABOUT,      // What LahLah Card is, version, links, feedback
}
