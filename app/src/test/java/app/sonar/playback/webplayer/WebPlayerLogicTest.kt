package app.sonar.playback.webplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebPlayerLogicTest {
    private fun answer(product: String?, ads: String? = null): String {
        val attrs = ads?.let { """,\"attributes\":{\"ads\":$it}""".replace("\\\"", "\"") } ?: ""
        val prod = product?.let { """\"product\":\"$it\"""".replace("\\\"", "\"") } ?: """\"country\":\"IT\"""".replace("\\\"", "\"")
        return """{"data":{"me":{"account":{$prod$attrs}}}}"""
    }

    @Test fun freeAndOpenAreNotPremium() {
        assertEquals(false, WebAccountPlan.premiumFromAnswer(answer("FREE")))
        assertEquals(false, WebAccountPlan.premiumFromAnswer(answer("open", "false")))
    }

    @Test fun paidWithoutAdsIsPremium() {
        assertEquals(true, WebAccountPlan.premiumFromAnswer(answer("PREMIUM", "false")))
        assertEquals(true, WebAccountPlan.premiumFromAnswer(answer("family", "false")))
    }

    @Test fun paidWithAdsIsNotPremium() {
        assertEquals(false, WebAccountPlan.premiumFromAnswer(answer("PREMIUM", "true")))
    }

    @Test fun unknownAnswersAreNull() {
        assertNull(WebAccountPlan.premiumFromAnswer(answer("PREMIUM")))
        assertNull(WebAccountPlan.premiumFromAnswer(answer(null)))
        assertNull(WebAccountPlan.premiumFromAnswer("""{"data":{}}"""))
        assertNull(WebAccountPlan.premiumFromAnswer("not json"))
        assertNull(WebAccountPlan.premiumFromAnswer(null))
    }

    @Test fun sessionNeedsSpDc() {
        assertTrue(WebPlayerPolicy.hasSession("a=1; sp_dc=AQB123; sp_t=x"))
        assertFalse(WebPlayerPolicy.hasSession("a=1; sp_t=x"))
        assertFalse(WebPlayerPolicy.hasSession("sp_dc="))
        assertFalse(WebPlayerPolicy.hasSession(null))
    }

    private fun use(
        enabled: Boolean = true, spotify: Boolean = true, online: Boolean = true, session: Boolean = true,
        premium: Boolean? = null, failedAt: Long = 0, now: Long = 1_000_000,
    ) = WebPlayerPolicy.useWebPlayer(enabled, spotify, online, session, premium, failedAt, now)

    @Test fun freeAccountWithSessionUsesWebPlayer() {
        assertTrue(use())
        assertTrue(use(premium = false))
    }

    @Test fun anyMissingConditionKeepsTheYouTubePath() {
        assertFalse(use(enabled = false))
        assertFalse(use(spotify = false))
        assertFalse(use(online = false))
        assertFalse(use(session = false))
        assertFalse(use(premium = true))
    }

    @Test fun aFailureHoldsTheWebPlayerOffForAWhile() {
        assertFalse(use(failedAt = 900_000, now = 1_000_000))
        assertTrue(use(failedAt = 100_000, now = 100_000 + WebPlayerPolicy.RETRY_AFTER_MS))
    }

    @Test fun onlySpotifyTracksAndEpisodesPlay() {
        assertTrue(WebPlayerPolicy.playable("spotify:track:abc"))
        assertTrue(WebPlayerPolicy.playable("spotify:episode:abc"))
        assertFalse(WebPlayerPolicy.playable("file:///x.mp3"))
        assertFalse(WebPlayerPolicy.playable(null))
    }
}
