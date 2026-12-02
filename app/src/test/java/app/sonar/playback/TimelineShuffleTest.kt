package app.sonar.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import app.sonar.data.validShuffleOrder
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Test

@UnstableApi
class TimelineShuffleTest {
    @Test
    fun restoresTheSavedOrderAndCurrentPosition() {
        var items = emptyList<MediaItem>()
        var index = 0
        var positionMs = 0L
        var shuffled = false
        val backingPlayer = Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, args ->
            when (method.name) {
                "setMediaItems" -> {
                    items = (args[0] as List<*>).filterIsInstance<MediaItem>()
                    index = args[1] as Int
                    positionMs = args[2] as Long
                    null
                }
                "setShuffleModeEnabled" -> {
                    shuffled = args[0] as Boolean
                    null
                }
                "getShuffleModeEnabled" -> shuffled
                "getMediaItemCount" -> items.size
                "getMediaItemAt" -> items[args[0] as Int]
                else -> error("Unexpected Player call: ${method.name}")
            }
        } as Player

        val player = PlayNextPlayer(backingPlayer)
        val original = listOf("a", "b", "c").map { MediaItem.Builder().setMediaId(it).build() }
        val order = listOf(2, 0, 1)
        player.restoreShuffledQueue(original, order, 1, 1234L)
        val played = items
        val savedOrder = player.shuffleOrder()
        val savedItems = played.inOriginalQueueOrder(savedOrder)

        assertEquals(listOf("c", "a", "b"), played.map { it.mediaId })
        assertEquals(order, savedOrder)
        assertEquals(original, savedItems)

        player.restoreShuffledQueue(savedItems, savedOrder.validShuffleOrder(savedItems.size)!!, 1, 1234L)
        assertEquals(played, items)
        assertEquals("a", items[index].mediaId)
        assertEquals(1234L, positionMs)
    }
}
