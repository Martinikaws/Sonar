package app.sonar.ui

import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sonar.R

// Activity creation runs on the main thread. Consume this once per process,
// even when a restored activity or disabled animations suppresses the intro.
private var firstActivityCreation = true

internal fun ComponentActivity.prepareStartupIntro(savedState: Bundle?): Boolean {
    val first = firstActivityCreation
    firstActivityCreation = false
    val enabled = first && savedState == null &&
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        splashScreen.setOnExitAnimationListener { splash -> splash.remove() }
    }
    return enabled
}

private val introLoops = listOf(
    R.drawable.ic_sonar_intro_left to .325f,
    R.drawable.ic_sonar_intro_middle to .503f,
    R.drawable.ic_sonar_intro_right to .635f,
)

private const val INTRO_DURATION_MS = 1030f

@Composable
internal fun StartupIntro(show: Boolean, content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(show) }
    Box(Modifier.fillMaxSize()) {
        content()
        if (visible) {
            var elapsed by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(Unit) {
                val start = withFrameNanos { it }
                while (elapsed < INTRO_DURATION_MS) {
                    elapsed = withFrameNanos { (it - start) / 1_000_000f }
                }
                visible = false
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = 1f - FastOutSlowInEasing.transform(
                            ((elapsed - 760f) / (INTRO_DURATION_MS - 760f)).coerceIn(0f, 1f),
                        )
                    }
                    .background(Color.Black)
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClickLabel = stringResource(R.string.skip),
                    ) { visible = false },
                contentAlignment = Alignment.Center,
            ) {
                // Begin with the system splash silhouette, then dim it before the staggered pulses.
                Image(
                    painter = painterResource(R.drawable.ic_sonar_splash_mark),
                    contentDescription = null,
                    modifier = Modifier.size(288.dp).graphicsLayer {
                        alpha = 1f - ((elapsed - 65f) / 140f).coerceIn(0f, 1f)
                    },
                )
                introLoops.forEachIndexed { index, (drawable, pivotX) ->
                    Image(
                        painter = painterResource(drawable),
                        contentDescription = null,
                        modifier = Modifier.size(288.dp).graphicsLayer {
                            val pulse = ((elapsed - 190f - index * 115f) / 315f).coerceIn(0f, 1f)
                            val reveal = LinearOutSlowInEasing.transform(pulse)
                            transformOrigin = TransformOrigin(pivotX, .5f)
                            alpha = reveal
                            scaleX = .58f + .42f * reveal
                            scaleY = scaleX
                        },
                    )
                }
            }
        }
    }
}
