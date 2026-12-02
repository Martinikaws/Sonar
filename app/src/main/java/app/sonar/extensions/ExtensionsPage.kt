package app.sonar.extensions

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.sonar.R
import app.sonar.parity.modules.extensionPackageUrl
import app.sonar.ui.settings.ActionRow
import app.sonar.ui.settings.RowDivider
import app.sonar.ui.settings.Section
import com.composables.icons.lucide.FolderOpen
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Trash
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

@Composable
internal fun ExtensionsPage(contentPadding: PaddingValues, header: @Composable (backEnabled: Boolean) -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { ExtensionStore(context.filesDir) }
    val scope = rememberCoroutineScope()
    var installed by remember { mutableStateOf(emptyList<ExtensionStore.Installed>()) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Int?>(null) }
    var importing by rememberSaveable { mutableStateOf(false) }
    var digest by rememberSaveable { mutableStateOf("") }
    var importingUrl by rememberSaveable { mutableStateOf(false) }
    var packageUrl by rememberSaveable { mutableStateOf("") }
    var pendingDigest by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var browsing by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<Pair<Int, String?>?>(null) }

    suspend fun checkStatus(id: String) {
        busy = true
        checking = true
        try {
            val report = withContext(Dispatchers.IO) {
                val response = store.status(id, Locale.getDefault())
                response?.let { Json.parseToJsonElement(it).jsonObject }
            }
            status = when {
                report == null -> R.string.ext_review_status_unavailable to null
                else -> {
                    val live = report.getValue("live").jsonPrimitive.boolean
                    val detail = report["detail"]?.jsonPrimitive?.contentOrNull
                    (if (live) R.string.ext_review_status_live else R.string.ext_review_status_inactive) to detail
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            status = R.string.ext_review_status_error to null
        } finally {
            checking = false
            busy = false
        }
    }

    suspend fun refresh(errorMessage: Int, operation: () -> Unit) {
        busy = true
        error = null
        try {
            installed = withContext(Dispatchers.IO) {
                operation()
                store.installed()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = errorMessage
        } finally {
            busy = false
        }
    }

    LaunchedEffect(store, browsing) {
        if (!browsing) refresh(R.string.ext_load_error) {}
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val expected = pendingDigest
        pendingDigest = null
        if (uri != null && expected != null) {
            scope.launch {
                refresh(R.string.ext_install_error) {
                    val bytes = checkNotNull(context.contentResolver.openInputStream(uri)).use {
                        it.readLimited(ExtensionPackage.MAX_ZIP)
                    }
                    store.install(bytes, expected)
                }
            }
        }
    }

    if (browsing) {
        ExtensionBrowsePage(
            store, contentPadding, header,
            showInstalled = { browsing = false },
            openInstalled = { id ->
                selectedId = id
                busy = true
                browsing = false
            },
        )
        return
    }

    val selected = installed.firstOrNull { it.id == selectedId }
    val controlsEnabled = !busy && pendingDigest == null
    val message = when {
        checking -> R.string.ext_review_status_loading
        busy -> R.string.ext_loading
        error != null -> error
        installed.isEmpty() -> R.string.ext_empty
        else -> null
    }
    BackHandler(enabled = selectedId != null) { selectedId = null }
    LaunchedEffect(busy, installed, selectedId) {
        if (!busy && selected == null) selectedId = null
    }

    if (selected != null) {
        val manifest = selected.manifest
        val name = manifest?.name ?: "${selected.id}.zip"
        val subtitle = if (manifest == null) stringResource(R.string.ext_review_unreadable)
        else stringResource(R.string.ext_details, manifest.version, manifest.author)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
            item("identity") { MarketDetailHeader(name, subtitle) { selectedId = null } }
            item("manage") {
                Section(stringResource(R.string.market_manage)) {
                    message?.let { MarketText(stringResource(it)) }
                    if (controlsEnabled) {
                        if (manifest != null) {
                            ActionRow(
                                stringResource(
                                    if (selected.enabled) R.string.modulereview_disable_extension
                                    else R.string.modulereview_enable_extension,
                                    name,
                                ),
                                destructive = false,
                            ) {
                                scope.launch {
                                    refresh(R.string.modulereview_extension_state_error) {
                                        store.setEnabled(selected.id, !selected.enabled)
                                    }
                                }
                            }
                        }
                        if (selected.enabled) {
                            RowDivider()
                            ActionRow(stringResource(R.string.ext_review_check_status), destructive = false) {
                                scope.launch { checkStatus(selected.id) }
                            }
                        }
                        if (manifest != null) RowDivider()
                        ActionRow(stringResource(R.string.ext_remove, name), destructive = true, icon = Lucide.Trash) {
                            removing = selected.id
                        }
                    }
                }
            }
            if (manifest != null && manifest.description.isNotBlank()) {
                item("about") {
                    Section(stringResource(R.string.market_about)) { MarketText(manifest.description) }
                }
            }
            item("details") {
                Section(stringResource(R.string.market_details)) {
                    MarketText(stringResource(R.string.market_identifier, selected.id))
                }
            }
        }
    } else {
        val matches = installed.filter { entry ->
            val manifest = entry.manifest
            matchesMarketQuery(query, entry.id, manifest?.name.orEmpty(), manifest?.author.orEmpty(), manifest?.description.orEmpty())
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding, state = listState) {
            item("top") { header(true) }
            item("tabs") { ExtensionTabs(browsing = false, enabled = controlsEnabled) { browsing = true } }
            item("search") { MarketSearch(query) { query = it } }
            if (message != null || matches.isEmpty()) {
                item("installed-status") {
                    Section(stringResource(R.string.market_installed).takeIf { matches.isEmpty() }) {
                        message?.let { MarketText(stringResource(it)) }
                        if (installed.isNotEmpty() && matches.isEmpty()) {
                            MarketText(stringResource(R.string.market_no_matches))
                        }
                        if (controlsEnabled && error == R.string.ext_load_error) {
                            ActionRow(stringResource(R.string.ext_retry), destructive = false) {
                                scope.launch { refresh(R.string.ext_load_error) {} }
                            }
                        }
                        if (controlsEnabled && message == R.string.ext_empty) {
                            ActionRow(stringResource(R.string.market_discover), destructive = false) { browsing = true }
                        }
                    }
                }
            }
            if (matches.isNotEmpty()) {
                item("installed") {
                    Section(stringResource(R.string.market_installed)) {
                        matches.forEachIndexed { index, entry ->
                            key(entry.id) {
                                if (index > 0) RowDivider()
                                val manifest = entry.manifest
                                val name = manifest?.name ?: "${entry.id}.zip"
                                val subtitle = if (manifest == null) stringResource(R.string.ext_review_unreadable)
                                else stringResource(R.string.ext_details, manifest.version, manifest.author)
                                MarketExtensionRow(
                                    name, subtitle, status = null,
                                    action = if (manifest == null) null else {
                                        {
                                            Switch(
                                                checked = entry.enabled,
                                                onCheckedChange = { enabled ->
                                                    scope.launch {
                                                        refresh(R.string.modulereview_extension_state_error) {
                                                            store.setEnabled(entry.id, enabled)
                                                        }
                                                    }
                                                },
                                                enabled = controlsEnabled,
                                                modifier = Modifier.heightIn(min = 44.dp)
                                                    .semantics { contentDescription = name },
                                            )
                                        }
                                    },
                                ) { selectedId = entry.id }
                            }
                        }
                    }
                }
            }
            if (controlsEnabled) {
                item("sources") {
                    Section(stringResource(R.string.market_sources)) {
                        ActionRow(stringResource(R.string.ext_install), destructive = false, icon = Lucide.FolderOpen) {
                            digest = ""
                            importingUrl = false
                            importing = true
                        }
                        RowDivider()
                        ActionRow(stringResource(R.string.modules_install_url), destructive = false) {
                            digest = ""
                            packageUrl = ""
                            importingUrl = true
                            importing = true
                        }
                    }
                }
            }
        }
    }

    if (importing) {
        val url = ExtensionDiscovery.allowedUrl(extensionPackageUrl(packageUrl)).takeIf { importingUrl }
        AlertDialog(
            onDismissRequest = { importing = false },
            title = { Text(stringResource(if (importingUrl) R.string.modules_install_url else R.string.ext_install)) },
            text = {
                Column {
                    if (importingUrl) {
                        OutlinedTextField(
                            value = packageUrl,
                            onValueChange = { packageUrl = it.take(2048) },
                            label = { Text(stringResource(R.string.modules_package_url)) },
                            singleLine = true,
                        )
                    }
                    OutlinedTextField(
                        value = digest,
                        onValueChange = { digest = it.trim().take(128) },
                        label = { Text(stringResource(R.string.ext_sha256)) },
                        supportingText = { Text(stringResource(R.string.ext_sha256_help)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 44.dp),
                    enabled = ExtensionPackage.validDigest(digest) && (!importingUrl || url != null),
                    onClick = {
                        importing = false
                        val expected = digest
                        if (url != null) {
                            scope.launch {
                                refresh(R.string.ext_install_error) {
                                    ExtensionDiscovery().installUrl(store, url, expected)
                                }
                            }
                        } else {
                            pendingDigest = expected
                            try {
                                picker.launch(arrayOf("*/*"))
                            } catch (_: android.content.ActivityNotFoundException) {
                                pendingDigest = null
                                error = R.string.ext_picker_error
                            }
                        }
                    },
                ) {
                    Text(stringResource(if (importingUrl) R.string.modules_install_confirm else R.string.ext_choose_package))
                }
            },
            dismissButton = {
                TextButton(onClick = { importing = false }, modifier = Modifier.heightIn(min = 44.dp)) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    status?.let { (message, detail) ->
        val result = stringResource(message)
        AlertDialog(
            onDismissRequest = { status = null },
            title = { Text(stringResource(R.string.ext_review_status_title)) },
            text = { Text(if (detail.isNullOrBlank()) result else "$result\n$detail") },
            confirmButton = {
                TextButton(onClick = { status = null }, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text(stringResource(R.string.ext_review_close))
                }
            },
        )
    }

    installed.firstOrNull { it.id == removing }?.let { entry ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.ext_remove, entry.manifest?.name ?: "${entry.id}.zip")) },
            confirmButton = {
                TextButton(onClick = {
                    removing = null
                    scope.launch { refresh(R.string.ext_remove_error) { store.uninstall(entry.id) } }
                }, modifier = Modifier.heightIn(min = 44.dp)) { Text(stringResource(R.string.ext_remove_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }, modifier = Modifier.heightIn(min = 44.dp)) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
