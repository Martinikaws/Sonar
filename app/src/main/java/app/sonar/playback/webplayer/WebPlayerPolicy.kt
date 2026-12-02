/* SPDX-License-Identifier: GPL-3.0-only */
package app.sonar.playback.webplayer

/** Pure decisions about the Spotify web player engine, kept apart from Android so they are tested. */
internal object WebPlayerPolicy {
    /** How long a failed web player is left alone before it is tried again. */
    const val RETRY_AFTER_MS = 10 * 60_000L

    /** The cookie names that make a web session: Spotify's long-lived sign-in cookie. */
    fun hasSession(cookieHeader: String?): Boolean = parseCookies(cookieHeader)["sp_dc"].orEmpty().isNotEmpty()

    /** Splits a `Cookie` header into names and values (the first value of a name wins). */
    fun parseCookies(header: String?): Map<String, String> {
        if (header.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (part in header.split(';')) {
            val eq = part.indexOf('=')
            if (eq <= 0) continue
            val name = part.substring(0, eq).trim()
            if (name.isNotEmpty() && name !in out) out[name] = part.substring(eq + 1).trim()
        }
        return out
    }

    /**
     * Whether a Free account's Spotify track plays through the web player: the switch is on, Spotify
     * is an enabled source, playback is not manually offline, the web session is there, the page did
     * not fail lately ([failedAt], 0 = never; [now] the same clock) and the page did not say the
     * account is Premium ([webPremium]: that account belongs to the native engine).
     */
    fun useWebPlayer(
        enabled: Boolean,
        spotifyAllowed: Boolean,
        onlineAllowed: Boolean,
        sessionPresent: Boolean,
        webPremium: Boolean?,
        failedAt: Long,
        now: Long,
    ): Boolean = enabled && spotifyAllowed && onlineAllowed && sessionPresent && webPremium != true &&
        (failedAt == 0L || now - failedAt >= RETRY_AFTER_MS)

    /** Where a play of a queue item goes: only Spotify tracks and episodes can be played by the page. */
    fun playable(mediaId: String?): Boolean =
        mediaId != null && (mediaId.startsWith("spotify:track:") || mediaId.startsWith("spotify:episode:"))
}
