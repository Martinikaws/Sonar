package app.sonar.data

import org.junit.Assert.*
import org.junit.Test

class SmartShuffleTest {
    @Test fun longPressTogglesSmartShuffleFromEveryMode() {
        for ((current, expected) in listOf(
            SmartShuffle.Mode.OFF to SmartShuffle.Mode.SMART,
            SmartShuffle.Mode.PLAIN to SmartShuffle.Mode.SMART,
            SmartShuffle.Mode.SMART to SmartShuffle.Mode.OFF,
        )) {
            assertEquals(current.name, expected, SmartShuffle.longPressTarget(current))
        }
    }

    @Test fun excludesPlaylistSongsDuplicatesAndLocalFiles() {
        assertEquals(listOf("spotify:track:new"), SmartShuffle.candidates(
            listOf("spotify:track:old", "spotify:local:file", "spotify:track:new", "spotify:track:new"),
            setOf("spotify:track:old"),
        ))
    }
    @Test fun preservesExplicitPlayNextEntries() {
        assertEquals(listOf(5), SmartShuffle.insertionPoints(listOf(false, true, true, false, false), 0, 3))
    }
    @Test fun spacesRecommendationsAmongOriginalSongs() {
        assertEquals(listOf(3, 6), SmartShuffle.insertionPoints(List(7) { false }, 0, 2))
    }
    @Test fun emptyQueueCannotEnableSmartShuffle() {
        assertTrue(SmartShuffle.insertionPoints(emptyList(), 0, 4).isEmpty())
        assertTrue(SmartShuffle.insertionPoints(listOf(false), 0, 0).isEmpty())
    }
}
