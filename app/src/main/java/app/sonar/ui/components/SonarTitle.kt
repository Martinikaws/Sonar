package app.sonar.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import app.sonar.ui.theme.Ink

/**
 * A page title in the app's own type. It used to be drawn in the wordmark's
 * square letters; [height] stays the capitals' height so callers keep their layout.
 */
@Composable
fun SonarTitle(
    text: String,
    height: Dp,
    modifier: Modifier = Modifier,
    color: Color = Ink,
) {
    val size = with(LocalDensity.current) { (height * 1.55f).toSp() }
    Text(
        text,
        modifier = modifier.semantics { heading() },
        color = color,
        fontSize = size,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        style = MaterialTheme.typography.headlineLarge,
    )
}
