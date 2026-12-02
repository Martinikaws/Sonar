package app.sonar.extensions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sonar.R
import app.sonar.ui.settings.ActionRow
import app.sonar.ui.settings.Section
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search

internal fun matchesMarketQuery(query: String, vararg fields: String): Boolean =
    query.split(Regex("\\s+")).filter(String::isNotBlank).all { term ->
        fields.any { it.contains(term, ignoreCase = true) }
    }

@Composable
internal fun MarketSearch(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.market_search)) },
        leadingIcon = { Icon(Lucide.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
    )
}

@Composable
internal fun MarketExtensionRow(
    name: String,
    subtitle: String,
    status: String?,
    action: @Composable (() -> Unit)? = null,
    onOpen: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(end = if (action == null) 0.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onOpen)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MarketExtensionIcon(40)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                status?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            }
            Icon(Lucide.ChevronRight, contentDescription = null)
        }
        action?.invoke()
    }
}

@Composable
internal fun MarketDetailHeader(name: String, subtitle: String, onBack: (() -> Unit)?) {
    Section(null) {
        if (onBack != null) {
            ActionRow(stringResource(R.string.market_back), destructive = false, icon = Lucide.ArrowLeft, onClick = onBack)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MarketExtensionIcon(64)
            Column {
                Text(name, style = MaterialTheme.typography.headlineSmall)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
internal fun MarketText(text: String) {
    Text(text, Modifier.padding(horizontal = 18.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MarketExtensionIcon(size: Int) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Lucide.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
