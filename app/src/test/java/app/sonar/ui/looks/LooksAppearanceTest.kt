package app.sonar.ui.looks

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.sonar.data.PreferencesStore.Looks
import app.sonar.data.PreferencesStore.LooksOption
import app.sonar.ui.theme.astralColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LooksAppearanceTest {
    @Test fun astralIsOptInAndLeavesSavedSonarAccentAvailable() {
        assertFalse(LooksOption.Astral.default)
        val looks = Looks(setOf(LooksOption.Astral), "7c5ce6")
        val sonar = looks.copy(enabled = looks.enabled - LooksOption.Astral)
        assertEquals(Color(0xFF7C5CE6), resolveLooksSeed(sonar, Color.Cyan))
    }

    @Test fun astralPaletteKeepsItsSignatureColorsAndReadableAccentInk() {
        val dark = astralColorScheme()
        assertEquals(Color(0xFFFFF3C4), dark.primary)
        assertEquals(Color(0xFF0A1422), dark.background)
        assertEquals(dark.background, dark.surface)
        assertEquals(Color(0xFF152238), dark.surfaceVariant)
        assertEquals(dark.surfaceVariant, dark.surfaceContainer)
        assertEquals(Color(0xFF4687D6), dark.secondary)
        val pureBlack = astralColorScheme(pureBlack = true)
        assertEquals(Color.Black, pureBlack.background)
        assertEquals(pureBlack.background, pureBlack.surface)
        val luminance = listOf(dark.primary.luminance(), dark.onPrimary.luminance())
        assertTrue((luminance.max() + 0.05f) / (luminance.min() + 0.05f) >= 4.5f)
    }

    @Test fun parsesOpaqueRgbWithOptionalHash() {
        assertEquals(0xFF7C5CE6.toInt(), looksAccentArgb(" #7c5ce6 "))
        assertEquals(0xFF000000.toInt(), looksAccentArgb("000000"))
    }

    @Test fun rejectsMalformedOrAlphaColors() {
        for (value in listOf("", "abc", "#11223344", "+12345", "1_2345", "##123456", "gg1234")) {
            assertNull(value, looksAccentArgb(value))
        }
    }

    @Test fun coverModeUsesArtworkAndFallsBackWhenItIsUnavailable() {
        val looks = Looks(setOf(LooksOption.CoverColors), "7c5ce6")
        assertEquals(Color.Cyan, resolveLooksSeed(looks, Color.Cyan))
        assertNull(resolveLooksSeed(looks, null))
    }

    @Test fun manualModeUsesThePickedColorOrThemeDefault() {
        assertEquals(Color(0xFF7C5CE6), resolveLooksSeed(Looks(emptySet(), "7c5ce6"), Color.Cyan))
        assertNull(resolveLooksSeed(Looks(emptySet()), Color.Cyan))
    }
}
