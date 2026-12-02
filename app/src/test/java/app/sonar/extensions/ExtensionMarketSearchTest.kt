package app.sonar.extensions

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionMarketSearchTest {
    @Test
    fun blankQueryMatchesEveryListing() {
        assertTrue(matchesMarketQuery("  ", "Lyrics"))
    }

    @Test
    fun matchesEveryTermAcrossFieldsIgnoringCaseAndWhitespace() {
        assertTrue(matchesMarketQuery("  LYR\tartist ", "Lyrics", "Example Artist"))
        assertFalse(matchesMarketQuery("lyrics video", "Lyrics", "Example Artist"))
    }

    @Test
    fun treatsPunctuationAsLiteralText() {
        assertTrue(matchesMarketQuery("tools.lyrics", "music.tools.lyrics"))
        assertFalse(matchesMarketQuery("tools.lyrics", "music.tools-lyrics"))
    }
}
