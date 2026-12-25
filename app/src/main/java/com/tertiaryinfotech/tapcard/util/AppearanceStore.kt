package com.tertiaryinfotech.tapcard.util

import android.content.Context

/** How the app is themed: follow the phone, or always light / always dark. */
enum class Appearance(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    ;

    /**
     * What to show now. The welcome and sign-in screens are light unless the user
     * picked Dark; System follows the phone only once signed in.
     */
    fun shown(signedOut: Boolean): Appearance = if (this == SYSTEM && signedOut) LIGHT else this
}

/**
 * The Appearance choice (Settings → Appearance). Stored on this device only —
 * it is a per-phone preference, not part of the synced account settings — and
 * kept apart from the auth prefs so signing out doesn't reset it.
 */
class AppearanceStore(context: Context) {

    private val prefs = context.getSharedPreferences("TapcardAppearance", Context.MODE_PRIVATE)

    fun load(): Appearance =
        Appearance.entries.firstOrNull { it.name == prefs.getString(KEY, null) } ?: Appearance.SYSTEM

    fun save(value: Appearance) = prefs.edit().putString(KEY, value.name).apply()

    private companion object {
        const val KEY = "appearance"
    }
}
