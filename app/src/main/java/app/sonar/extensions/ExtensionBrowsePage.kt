package app.sonar.extensions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.sonar.R
import app.sonar.ui.settings.ActionRow
import app.sonar.ui.settings.RowDivider
import app.sonar.ui.settings.Section
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExtensionTabs(browsing: Boolean, enabled: Boolean, switch: () -> Unit) {
    PrimaryTabRow(selectedTabIndex = if (browsing) 1 else 0) {
        Tab(selected = !browsing, enabled = enabled || !browsing, onClick = { if (browsing) switch() },
            text = { Text(stringResource(R.string.market_installed)) })
        Tab(selected = browsing, enabled = enabled || browsing, onClick = { if (!browsing) switch() },
            text = { Text(stringResource(R.string.market_discover)) })
    }
}

@Composable
internal fun ExtensionBrowsePage(
    store: ExtensionStore,
    padding: PaddingValues,
    header: @Composable (backEnabled: Boolean) -> Unit,
    showInstalled: () -> Unit,
    openInstalled: (String) -> Unit,
) {
    val discovery = remember { ExtensionDiscovery() }
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<ExtensionBrowseResult?>(null) }
    var installed by remember { mutableStateOf(emptyMap<String, ExtensionStore.Installed>()) }
    var loading by remember { mutableStateOf(true) }
    var installing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var confirmation by remember { mutableStateOf<ExtensionListing?>(null) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            installed = withContext(Dispatchers.IO) { store.installed().associateBy { it.id } }
            result = discovery.browse(installed.values)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            result = null
            error = R.string.extstore_error
        } finally {
            loading = false
        }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var selectedSource by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val listings = result?.listings.orEmpty()
    val selected = listings.firstOrNull { it.source == selectedSource && it.entry.id == selectedId }
    val closeDetail = {
        selectedSource = null
        selectedId = null
    }
    BackHandler {
        if (!installing) {
            if (selectedId != null) closeDetail() else showInstalled()
        }
    }
    LaunchedEffect(store) { refresh() }
    val canInstall = !loading && !installing && error == null && result?.incomplete == false
    val canRefresh = !loading && !installing
    val refreshCatalog: () -> Unit = { scope.launch { refresh() } }
    val message = when {
        installing -> R.string.extstore_installing
        loading -> R.string.extstore_loading
        error != null -> error
        result?.incomplete == true && listings.isEmpty() -> R.string.extstore_error
        result?.incomplete == true -> R.string.extstore_incomplete
        listings.isEmpty() -> R.string.extstore_empty
        else -> null
    }
    if (selectedId != null && selected == null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item("unlisted") {
                Section(null) {
                    if (!installing) {
                        ActionRow(stringResource(R.string.market_back), destructive = false, onClick = closeDetail)
                    }
                    MarketText(stringResource(message ?: R.string.market_not_listed))
                    if (canRefresh && error != null) {
                        ActionRow(stringResource(R.string.extstore_check_updates), destructive = false, onClick = refreshCatalog)
                    }
                }
            }
        }
    } else if (selected != null) {
        val entry = selected.entry
        val current = installed[entry.id]
        val update = current?.let(selected::isUpdate) == true
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item("identity") {
                MarketDetailHeader(
                    entry.name,
                    stringResource(R.string.ext_details, entry.version, entry.author),
                    closeDetail.takeUnless { installing },
                )
            }
            item("action") {
                Section(null) {
                    when {
                        message != null -> MarketText(stringResource(message))
                        current != null && !update -> MarketText(stringResource(R.string.market_installed))
                        selected.packageUrl == null -> MarketText(stringResource(R.string.extstore_unavailable))
                    }
                    if (canRefresh && error != null) {
                        ActionRow(stringResource(R.string.extstore_check_updates), destructive = false, onClick = refreshCatalog)
                    }
                    if (canInstall && selected.packageUrl != null && (current == null || update)) {
                        if (update && current?.manifest != null) {
                            MarketText(stringResource(R.string.market_update_version, current.manifest.version, entry.version))
                        }
                        Button(
                            onClick = { confirmation = selected },
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp).heightIn(min = 44.dp),
                        ) {
                            Text(stringResource(if (update) R.string.extstore_update else R.string.extstore_install, entry.name))
                        }
                    }
                    if (!loading && !installing && current != null) {
                        ActionRow(stringResource(R.string.market_open_installed), destructive = false) {
                            openInstalled(current.id)
                        }
                    }
                }
            }
            if (entry.description.isNotBlank()) {
                item("about") {
                    Section(stringResource(R.string.market_about)) { MarketText(entry.description) }
                }
            }
            item("details") {
                Section(stringResource(R.string.market_details)) {
                    MarketText(stringResource(R.string.market_identifier, entry.id))
                    MarketText(stringResource(R.string.market_source, selected.source))
                    if (entry.sha256.isNotBlank()) MarketText(stringResource(R.string.market_checksum, entry.sha256))
                    selected.rating?.let { MarketText(ratingText(it)) }
                }
            }
        }
    } else {
        val matches = listings.filter {
            val entry = it.entry
            matchesMarketQuery(query, entry.name, entry.author, entry.id, entry.description, it.source)
        }
        val (updates, discover) = matches.partition { listing ->
            installed[listing.entry.id]?.let(listing::isUpdate) == true
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding, state = listState) {
            item("top") { header(!installing) }
            item("tabs") { ExtensionTabs(browsing = true, enabled = !installing, switch = showInstalled) }
            item("search") { MarketSearch(query) { query = it } }
            if (message != null || matches.isEmpty()) {
                item("status") {
                    Section(stringResource(R.string.market_discover).takeIf { discover.isEmpty() }) {
                        message?.let { MarketText(stringResource(it)) }
                        if (listings.isNotEmpty() && matches.isEmpty()) {
                            MarketText(stringResource(R.string.market_no_matches))
                        }
                    }
                }
            }
            for ((title, group) in listOf(R.string.market_updates to updates, R.string.market_discover to discover)) {
                if (group.isEmpty()) continue
                item(title) {
                    Section(stringResource(title)) {
                        group.forEachIndexed { index, listing ->
                            key(listing.source, listing.entry.id) {
                                if (index > 0) RowDivider()
                                val current = installed[listing.entry.id]
                                val update = current?.let(listing::isUpdate) == true
                                val status = when {
                                    update -> stringResource(R.string.market_update_available)
                                    current != null -> stringResource(R.string.market_installed)
                                    listing.packageUrl == null -> stringResource(R.string.extstore_unavailable)
                                    else -> listing.rating?.let { ratingText(it) }
                                }
                                BrowseRow(
                                    listing, status, update,
                                    onInstall = if (canInstall && listing.packageUrl != null && (current == null || update)) {
                                        { confirmation = listing }
                                    } else null,
                                ) {
                                    selectedSource = listing.source
                                    selectedId = listing.entry.id
                                }
                            }
                        }
                    }
                }
            }
            item("sources") {
                Section(stringResource(R.string.market_sources)) {
                    MarketText(stringResource(R.string.market_discovery_sources))
                    if (canRefresh) {
                        ActionRow(stringResource(R.string.extstore_check_updates), destructive = false, onClick = refreshCatalog)
                    }
                }
            }
        }
    }

    confirmation?.takeIf { canInstall }?.let { listing ->
        val update = installed[listing.entry.id]?.let(listing::isUpdate) == true
        val action = if (update) R.string.extstore_update else R.string.extstore_install
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(stringResource(action, listing.entry.name)) },
            text = { Text(stringResource(R.string.extstore_confirm, listing.entry.version, listing.source)) },
            confirmButton = {
                TextButton(modifier = Modifier.heightIn(min = 44.dp), onClick = {
                    confirmation = null
                    installing = true
                    error = null
                    scope.launch {
                        try {
                            installed = withContext(Dispatchers.IO) {
                                discovery.install(store, listing, update)
                                store.installed().associateBy { it.id }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            error = R.string.extstore_install_error
                        } finally {
                            installing = false
                        }
                    }
                }) { Text(stringResource(action, listing.entry.name)) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = 44.dp), onClick = { confirmation = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun BrowseRow(
    listing: ExtensionListing,
    status: String?,
    update: Boolean,
    onInstall: (() -> Unit)?,
    onOpen: () -> Unit,
) {
    val entry = listing.entry
    MarketExtensionRow(
        entry.name, stringResource(R.string.ext_details, entry.version, entry.author), status,
        action = if (onInstall == null) null else {
            {
                val label = stringResource(if (update) R.string.extstore_update else R.string.extstore_install, entry.name)
                TextButton(
                    onClick = onInstall,
                    modifier = Modifier.heightIn(min = 44.dp).semantics { contentDescription = label },
                ) {
                    Text(stringResource(if (update) R.string.marketrow_update else R.string.marketrow_install))
                }
            }
        },
        onOpen = onOpen,
    )
}

@Composable
private fun ratingText(rating: ExtensionRating): String {
    val format = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }
    return stringResource(R.string.extstore_rating, format.format(rating.stars), rating.up.toLong() + rating.down)
}
