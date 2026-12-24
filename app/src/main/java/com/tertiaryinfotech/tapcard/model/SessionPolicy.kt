package com.tertiaryinfotech.tapcard.model

/**
 * How long LahLah Card stays signed in on this device before asking again
 * (Settings → Security → Stay signed in). A device setting, not synced.
 *
 * When it runs out the app asks again: with fingerprint / face unlock when
 * that's on, otherwise on the sign-in screen (email code, Google, password).
 * The server's own token (30 days, renewed while the app is used) is separate:
 * this only ever asks sooner. (Port of the iOS app's SessionPolicy.swift.)
 */
enum class SessionDuration(val days: Int, val label: String) {
    /** Every time the app opens, or comes back after a minute away. */
    ALWAYS(0, "Every time I open the app"),
    THREE_DAYS(3, "3 days"),
    SEVEN_DAYS(7, "7 days"),
    THIRTY_DAYS(30, "30 days");

    /** Milliseconds a sign-in lasts; null for [ALWAYS]. */
    val lifetimeMs: Long? get() = if (this == ALWAYS) null else days * 86_400_000L

    companion object {
        val DEFAULT = SEVEN_DAYS

        /** Time away that counts as "opening the app again" under [ALWAYS]. */
        const val ALWAYS_GRACE_MS = 60_000L

        fun fromDays(days: Int): SessionDuration? = entries.firstOrNull { it.days == days }

        /**
         * The saved choice ([storedDays] null when never chosen). Someone who
         * already used biometric unlock (which used to ask on every open) keeps
         * that until they pick a duration.
         */
        fun load(storedDays: Int?, biometricEnabled: Boolean): SessionDuration =
            storedDays?.let(::fromDays) ?: if (biometricEnabled) ALWAYS else DEFAULT

        /**
         * Whether the sign-in has run out: under [ALWAYS] on a cold launch or
         * after [ALWAYS_GRACE_MS] away; otherwise once [lifetimeMs] has passed
         * since [lastAuthAt] (0 = unknown, never lapses).
         */
        fun lapsed(
            duration: SessionDuration,
            lastAuthAt: Long,
            now: Long,
            awayMs: Long,
            coldLaunch: Boolean,
        ): Boolean {
            val lifetime = duration.lifetimeMs ?: return coldLaunch || awayMs >= ALWAYS_GRACE_MS
            return lastAuthAt > 0 && now - lastAuthAt > lifetime
        }
    }
}
