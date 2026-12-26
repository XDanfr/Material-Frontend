@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.data.AppPaths
import cc.xdan.frontend.data.RetroAchievements
import cc.xdan.frontend.data.SteamOwned
import cc.xdan.frontend.emulators.BiosCatalog
import cc.xdan.frontend.emulators.CoreCatalog
import cc.xdan.frontend.emulators.CoreDef
import cc.xdan.frontend.emulators.DetectedEmulator
import cc.xdan.frontend.emulators.EmulatorCatalog
import cc.xdan.frontend.input.Pad
import cc.xdan.frontend.model.EmulatorConfig
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.model.RomFolder
import cc.xdan.frontend.scraper.Igdb
import cc.xdan.frontend.scraper.SteamGridDb
import cc.xdan.frontend.ui.brand.CartridgeLoader
import cc.xdan.frontend.ui.components.ButtonGlyph
import cc.xdan.frontend.ui.components.FilePicker
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = Spacing.lg, bottom = Spacing.sm),
    )

@Composable
fun ConfirmRemoveDialog(
    title: String,
    body: String,
    confirmLabel: String = "Remove",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Text field backed by local draft state: commits trimmed value on blur, Enter, or dispose so
 * settings aren't written to disk on every keystroke and typing spaces isn't fought by `.trim()`.
 */
@Composable
fun CommitTextField(
    value: String,
    onCommit: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    placeholder: String? = null,
    secret: Boolean = false,
    maxLength: Int? = null,
    onDraftChange: ((String) -> Unit)? = null,
) {
    var draft by remember(value) { mutableStateOf(value) }
    var dirty by remember(value) { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    val latestDraft by rememberUpdatedState(draft)
    val latestDirty by rememberUpdatedState(dirty)
    val latestValue by rememberUpdatedState(value)
    val latestOnCommit by rememberUpdatedState(onCommit)

    fun commit() {
        if (!latestDirty) return
        val next = latestDraft.trim().let { if (maxLength != null) it.take(maxLength) else it }
        dirty = false
        if (next != latestValue) latestOnCommit(next)
        if (draft != next) draft = next
    }

    DisposableEffect(Unit) {
        onDispose { commit() }
    }

    OutlinedTextField(
        value = draft,
        onValueChange = { raw ->
            val clamped = if (maxLength != null) raw.take(maxLength) else raw
            draft = clamped
            dirty = true
            onDraftChange?.invoke(clamped)
        },
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = supportingText?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = if (secret && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (secret) {
            {
                IconButton(onClick = { revealed = !revealed }) {
                    Icon(
                        if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (revealed) "Hide secret" else "Show secret",
                    )
                }
            }
        } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { commit() }),
        modifier = modifier.onFocusChanged { fs ->
            if (fs.isFocused) hadFocus = true
            else if (hadFocus) {
                hadFocus = false
                commit()
            }
        },
    )
}

@Composable
fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .padding(vertical = 2.dp)
            .clip(MaterialTheme.shapes.medium)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}

/** Small anchored menu to pick a platform. */
@Composable
fun PlatformPicker(selected: String?, onPick: (String?) -> Unit, allowAuto: Boolean = true, label: String = "Auto-detect") {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = { open = true }) { Text(selected?.let { Platforms.get(it).name } ?: label) }
        DropdownMenu(open, { open = false }) {
            if (allowAuto) DropdownMenuItem(text = { Text(label) }, onClick = { onPick(null); open = false })
            Platforms.portTargets.forEach { p ->
                DropdownMenuItem(text = { Text("${p.name}  ·  ${p.manufacturer}") }, onClick = { onPick(p.id); open = false })
            }
        }
    }
}

// ---------------- ROM folders ----------------

@Composable
fun RomFoldersPanel() {
    val app = LocalApp.current
    val settings by app.settings.state.collectAsState()
    var pendingRemove by remember { mutableStateOf<RomFolder?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            "Add the folders that hold your games. Sub-folders named after systems (snes, psx, switch…) are detected automatically; " +
                "otherwise pick the system for the folder.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        settings.romFolders.forEachIndexed { i, f ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Row(
                    Modifier.padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.primary)
                    Text(f.path, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    PlatformPicker(f.platformOverride, { p ->
                        app.updateSettings { s ->
                            s.copy(romFolders = s.romFolders.toMutableList().also { list ->
                                if (i in list.indices) list[i] = f.copy(platformOverride = p)
                            })
                        }
                    })
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { pendingRemove = f }) {
                        Icon(Icons.Outlined.Delete, "Remove")
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = {
                FilePicker.pickFolder("Add game folder")?.let { dir ->
                    app.updateSettings { s -> if (s.romFolders.any { it.path == dir.path }) s else s.copy(romFolders = s.romFolders + RomFolder(dir.path)) }
                }
            }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(Spacing.sm)); Text("Add folder") }
        }
    }

    pendingRemove?.let { target ->
        ConfirmRemoveDialog(
            title = "Remove game folder?",
            body = "Remove “${target.path}” from your library folders? Your game files on disk will not be deleted.",
            onConfirm = {
                app.updateSettings { s -> s.copy(romFolders = s.romFolders.filterNot { it.path == target.path }) }
                pendingRemove = null
            },
            onDismiss = { pendingRemove = null },
        )
    }
}

// ---------------- Emulators ----------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmulatorsPanel(autoScan: Boolean = false) {
    val app = LocalApp.current
    val settings by app.settings.state.collectAsState()
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<EmulatorConfig?>(null) }
    var adding by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<EmulatorConfig?>(null) }

    fun scan() {
        if (scanning) return
        scanning = true
        scope.launch {
            val found: List<DetectedEmulator> = app.detectEmulators { progress = it }
            app.updateSettings { s ->
                val existing = s.emulators.map { it.path }.toSet()
                s.copy(emulators = s.emulators + found.filter { it.path !in existing }.map { it.toConfig() })
            }
            scanning = false
            app.toast(if (found.isEmpty()) "No emulators found — add them manually" else "Found ${found.size} emulator(s)")
        }
    }
    LaunchedEffect(autoScan) { if (autoScan && settings.emulators.isEmpty()) scan() }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = ::scan, enabled = !scanning) {
                Icon(Icons.Outlined.Search, null); Spacer(Modifier.width(Spacing.sm)); Text("Scan for emulators")
            }
            OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = { adding = true }) {
                Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(Spacing.sm)); Text("Add manually")
            }
            if (scanning) { CartridgeLoader(Modifier.size(44.dp)); Text(progress, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
        }
        if (settings.emulators.isEmpty() && !scanning) {
            Text("No standalone emulators configured yet. In-app cores still work for retro systems.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        settings.emulators.forEach { e ->
            ListItem(
                leadingContent = {
                    Checkbox(e.enabled, { v ->
                        app.updateSettings { s -> s.copy(emulators = s.emulators.map { if (it.id == e.id) it.copy(enabled = v) else it }) }
                    })
                },
                headlineContent = { Text(e.name) },
                supportingContent = {
                    Text("${e.platforms.joinToString { if (it == "*") "All systems" else Platforms.get(it).shortName }}  ·  ${e.flatpakId ?: e.path}", maxLines = 1)
                },
                trailingContent = {
                    Row {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { editing = e }) { Icon(Icons.Outlined.Edit, "Edit") }
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { pendingRemove = e }) { Icon(Icons.Outlined.Delete, "Remove") }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.clip(MaterialTheme.shapes.medium),
            )
        }
    }

    if (adding) AddEmulatorDialog(onDismiss = { adding = false })
    editing?.let { e ->
        EmulatorEditDialog(e, onDismiss = { editing = null }) { updated ->
            app.updateSettings { s ->
                s.copy(emulators = if (s.emulators.any { it.id == updated.id }) s.emulators.map { if (it.id == updated.id) updated else it } else s.emulators + updated)
            }
            editing = null
        }
    }
    pendingRemove?.let { target ->
        ConfirmRemoveDialog(
            title = "Remove ${target.name}?",
            body = "Remove ${target.name} from your configured emulators? The emulator application itself will not be uninstalled.",
            onConfirm = {
                app.updateSettings { s -> s.copy(emulators = s.emulators.filterNot { it.id == target.id }) }
                pendingRemove = null
            },
            onDismiss = { pendingRemove = null },
        )
    }
}

@Composable
fun EmulatorEditDialog(initial: EmulatorConfig, onDismiss: () -> Unit, onSave: (EmulatorConfig) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var path by remember { mutableStateOf(initial.path) }
    var args by remember { mutableStateOf(initial.args) }
    var platforms by remember { mutableStateOf(initial.platforms) }
    val def = EmulatorCatalog.get(initial.defId)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.path.isEmpty()) "Add emulator" else "Edit ${initial.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.width(520.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(path, { path = it }, label = { Text("Executable / AppImage / .app") }, modifier = Modifier.weight(1f))
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { FilePicker.pickFile("Choose emulator")?.let { path = it.path } }) {
                        Icon(Icons.Outlined.Folder, "Browse")
                    }
                }
                OutlinedTextField(args, { args = it }, label = { Text("Arguments") }, supportingText = { Text("Tokens: {rom} {romdir} {romname} {core}") }, modifier = Modifier.fillMaxWidth())
                def?.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
                Text("Systems: " + platforms.joinToString { Platforms.get(it).shortName }.ifEmpty { "none" }, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PlatformPicker(null, { p -> if (p != null && p !in platforms) platforms = platforms + p }, allowAuto = false, label = "Add system")
                    if (platforms.isNotEmpty()) TextButton(shapes = ButtonDefaults.shapes(), onClick = { platforms = platforms.dropLast(1) }) { Text("Remove last") }
                }
            }
        },
        confirmButton = {
            Button(shapes = ButtonDefaults.shapes(), onClick = { onSave(initial.copy(name = name, path = path, args = args, platforms = platforms)) }, enabled = path.isNotBlank() && platforms.isNotEmpty()) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------- Cores ----------------

/** First core per system (GPU cores included now that they run in the app). */
fun recommendedCores(): List<CoreDef> = Platforms.all.mapNotNull { p -> p.cores.mapNotNull { CoreCatalog.get(it) }.firstOrNull() }.distinct()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CoresPanel(preselectRecommended: Boolean = false) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val recommended = remember { recommendedCores().map { it.id }.toSet() }
    val selected = remember { mutableStateMapOf<String, Boolean>().apply { if (preselectRecommended) recommended.forEach { if (!CoreCatalog.isInstalled(it)) put(it, true) } } }
    val progress = remember { mutableStateMapOf<String, Float>() }
    var refresh by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<CoreDef?>(null) }
    val supported = CoreCatalog.downloadUrl("mesen") != null

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            "Cores run games inside Material Frontend, so overlays, save states, rewind and controller menus work everywhere. " +
                "Cores marked “GPU” use OpenGL inside the app (or RetroArch, if you turn that off under In-game).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!supported) Text("The libretro buildbot has no builds for this OS/architecture; place cores in ${AppPaths.cores} manually.", color = MaterialTheme.colorScheme.error)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Button(enabled = !busy && selected.values.any { it } && supported, onClick = {
                busy = true
                scope.launch {
                    selected.filterValues { it }.keys.toList().forEach { id ->
                        progress[id] = 0f
                        app.coreInstaller.install(id) { p -> progress[id] = p }
                            .onSuccess { selected.remove(id) }
                            .onFailure { app.toast("${CoreCatalog.get(id)?.name}: ${it.message}") }
                        progress.remove(id)
                        refresh++
                    }
                    busy = false
                    app.toast("Cores installed")
                }
            }) { Icon(Icons.Outlined.Download, null); Spacer(Modifier.width(Spacing.sm)); Text("Install selected (${selected.values.count { it }})") }
            TextButton(shapes = ButtonDefaults.shapes(), enabled = !busy, onClick = {
                recommended.forEach { if (!CoreCatalog.isInstalled(it)) selected[it] = true }
            }) { Text("Select recommended") }
        }
        val _r = refresh
        CoreCatalog.all.filter { it.platforms.isNotEmpty() }.forEach { core ->
            val installed = CoreCatalog.isInstalled(core.id)
            ListItem(
                leadingContent = {
                    if (installed) Icon(Icons.Outlined.CheckCircle, "Installed", tint = MaterialTheme.colorScheme.primary)
                    else Checkbox(selected[core.id] == true, { selected[core.id] = it }, enabled = !busy)
                },
                headlineContent = { Text(core.name + if (core.id in recommended) "  ·  Recommended" else "") },
                supportingContent = {
                    Column {
                        Text(core.platforms.joinToString { Platforms.get(it).name } + (if (core.hw) "  ·  GPU" else "") + "  ·  ~${core.sizeMb} MB")
                        AnimatedVisibility(core.id in progress) {
                            LinearWavyProgressIndicator(progress = { progress[core.id] ?: 0f }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                        }
                    }
                },
                trailingContent = {
                    if (installed) TextButton(shapes = ButtonDefaults.shapes(), enabled = !busy, onClick = { pendingRemove = core }) {
                        Text("Remove")
                    }
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.clip(MaterialTheme.shapes.medium),
            )
        }
    }

    pendingRemove?.let { target ->
        ConfirmRemoveDialog(
            title = "Remove ${target.name}?",
            body = "Delete the installed ${target.name} core from disk? Your games and saves will not be affected.",
            onConfirm = {
                app.coreInstaller.uninstall(target.id)
                refresh++
                app.refreshRunnable()
                pendingRemove = null
            },
            onDismiss = { pendingRemove = null },
        )
    }
}

// ---------------- BIOS ----------------

@Composable
fun BiosPanel() {
    val app = LocalApp.current
    val settings by app.settings.state.collectAsState()
    val dir = File(settings.biosDir ?: AppPaths.system.path)
    var refresh by remember { mutableStateOf(0) }
    val played by produceState<Set<String>?>(null, settings.romFolders) { value = app.playedPlatforms() }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            "BIOS and firmware files are never downloaded. Copy your own dumps into the folder below; they're checked against known-good hashes.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(dir.path, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { FilePicker.pickFolder("BIOS folder")?.let { d -> app.updateSettings { it.copy(biosDir = d.path) } } }) { Text("Change") }
            OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = { refresh++ }) { Text("Re-check") }
        }
        val _r = refresh
        val relevant = BiosCatalog.all.filter { played?.contains(it.platformId) == true }
        if (played == null) Text("Checking your systems…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else if (relevant.isEmpty()) Text("None of the systems in your library need BIOS files.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        relevant.groupBy { it.platformId }.forEach { (pid, files) ->
            Text(Platforms.get(pid).name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.sm))
            files.forEach { b ->
                val st = remember(b, dir, refresh) { BiosCatalog.status(dir, b) }
                Row(Modifier.padding(start = Spacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    when (st) {
                        BiosCatalog.Status.OK -> Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        BiosCatalog.Status.UNKNOWN_VERSION -> Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.tertiary)
                        BiosCatalog.Status.MISSING -> Icon(Icons.Outlined.ErrorOutline, null, tint = if (b.required) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline)
                    }
                    Text(b.file, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        listOfNotNull(if (b.required) "required" else "optional", b.note.ifBlank { null }, if (st == BiosCatalog.Status.UNKNOWN_VERSION) "unrecognised dump" else null).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---------------- Scraping ----------------

private sealed interface KeyTestState {
    data object Idle : KeyTestState
    data object Testing : KeyTestState
    data class Ok(val message: String) : KeyTestState
    data class Error(val message: String) : KeyTestState
}

@Composable
private fun ProviderHeaderWithTest(
    title: String,
    testState: KeyTestState,
    canTest: Boolean,
    onTest: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.lg, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        when (testState) {
            KeyTestState.Idle -> {}
            KeyTestState.Testing -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Testing…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is KeyTestState.Ok -> {
                Icon(Icons.Outlined.CheckCircle, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(testState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            is KeyTestState.Error -> {
                Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                Text(testState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        OutlinedButton(
            shapes = ButtonDefaults.shapes(),
            enabled = canTest && testState !is KeyTestState.Testing,
            onClick = onTest,
        ) { Text("Test") }
    }
}

@Composable
fun ScraperPanel() {
    val app = LocalApp.current
    val settings by app.settings.state.collectAsState()
    val s = settings.scraper
    val scope = rememberCoroutineScope()

    fun upd(fn: (cc.xdan.frontend.model.ScraperSettings) -> cc.xdan.frontend.model.ScraperSettings) =
        app.updateSettings { it.copy(scraper = fn(it.scraper)) }

    var draftSgdb by remember(s.steamGridDbKey) { mutableStateOf(s.steamGridDbKey) }
    var draftSteam by remember(s.steamApiKey) { mutableStateOf(s.steamApiKey) }
    var draftRaUser by remember(s.raUser) { mutableStateOf(s.raUser) }
    var draftRaKey by remember(s.raApiKey) { mutableStateOf(s.raApiKey) }
    var draftIgdbId by remember(s.igdbClientId) { mutableStateOf(s.igdbClientId) }
    var draftIgdbSecret by remember(s.igdbClientSecret) { mutableStateOf(s.igdbClientSecret) }

    var sgdbTest by remember { mutableStateOf<KeyTestState>(KeyTestState.Idle) }
    var steamTest by remember { mutableStateOf<KeyTestState>(KeyTestState.Idle) }
    var raTest by remember { mutableStateOf<KeyTestState>(KeyTestState.Idle) }
    var igdbTest by remember { mutableStateOf<KeyTestState>(KeyTestState.Idle) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            "libretro-thumbnails and Steam work without an account. Add a SteamGridDB key for logos and hero art, and IGDB for descriptions and metadata. " +
                "Keys are stored in plaintext in settings.json on this device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ProviderHeaderWithTest(
            title = "SteamGridDB",
            testState = sgdbTest,
            canTest = draftSgdb.isNotBlank(),
            onTest = {
                val key = draftSgdb.trim()
                upd { it.copy(steamGridDbKey = key) }
                sgdbTest = KeyTestState.Testing
                scope.launch {
                    sgdbTest = SteamGridDb.testKey(app.http, key).fold(
                        onSuccess = { KeyTestState.Ok(it) },
                        onFailure = { KeyTestState.Error(it.message ?: "Failed") },
                    )
                }
            },
        )
        CommitTextField(
            value = s.steamGridDbKey,
            onCommit = { v -> upd { it.copy(steamGridDbKey = v) } },
            onDraftChange = { draftSgdb = it; sgdbTest = KeyTestState.Idle },
            label = "API key",
            supportingText = "steamgriddb.com → Preferences → API",
            secret = true,
            modifier = Modifier.fillMaxWidth(),
        )

        ProviderHeaderWithTest(
            title = "Steam Web API",
            testState = steamTest,
            canTest = draftSteam.isNotBlank(),
            onTest = {
                val key = draftSteam.trim()
                upd { it.copy(steamApiKey = key) }
                steamTest = KeyTestState.Testing
                scope.launch {
                    steamTest = SteamOwned.testKey(app.http, key).fold(
                        onSuccess = { KeyTestState.Ok(it) },
                        onFailure = { KeyTestState.Error(it.message ?: "Failed") },
                    )
                }
            },
        )
        CommitTextField(
            value = s.steamApiKey,
            onCommit = { v -> upd { it.copy(steamApiKey = v) } },
            onDraftChange = { draftSteam = it; steamTest = KeyTestState.Idle },
            label = "API key",
            supportingText = "Optional: lists every Steam game you own, installed or not · steamcommunity.com/dev/apikey",
            secret = true,
            modifier = Modifier.fillMaxWidth(),
        )

        ProviderHeaderWithTest(
            title = "RetroAchievements",
            testState = raTest,
            canTest = draftRaUser.isNotBlank() && draftRaKey.isNotBlank(),
            onTest = {
                val u = draftRaUser.trim()
                val k = draftRaKey.trim()
                upd { it.copy(raUser = u, raApiKey = k) }
                raTest = KeyTestState.Testing
                scope.launch {
                    raTest = RetroAchievements.testKey(app.http, u, k).fold(
                        onSuccess = { KeyTestState.Ok(it) },
                        onFailure = { KeyTestState.Error(it.message ?: "Failed") },
                    )
                }
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            CommitTextField(
                value = s.raUser,
                onCommit = { v -> upd { it.copy(raUser = v) } },
                onDraftChange = { draftRaUser = it; raTest = KeyTestState.Idle },
                label = "Username",
                modifier = Modifier.weight(1f),
            )
            CommitTextField(
                value = s.raApiKey,
                onCommit = { v -> upd { it.copy(raApiKey = v) } },
                onDraftChange = { draftRaKey = it; raTest = KeyTestState.Idle },
                label = "Web API key",
                supportingText = "retroachievements.org → Settings → Keys · shows your progress on game pages",
                secret = true,
                modifier = Modifier.weight(1f),
            )
        }

        ProviderHeaderWithTest(
            title = "IGDB (Twitch)",
            testState = igdbTest,
            canTest = draftIgdbId.isNotBlank() && draftIgdbSecret.isNotBlank(),
            onTest = {
                val id = draftIgdbId.trim()
                val secret = draftIgdbSecret.trim()
                upd { it.copy(igdbClientId = id, igdbClientSecret = secret) }
                igdbTest = KeyTestState.Testing
                scope.launch {
                    igdbTest = Igdb.testKey(app.http, id, secret).fold(
                        onSuccess = { KeyTestState.Ok(it) },
                        onFailure = { KeyTestState.Error(it.message ?: "Failed") },
                    )
                }
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            CommitTextField(
                value = s.igdbClientId,
                onCommit = { v -> upd { it.copy(igdbClientId = v) } },
                onDraftChange = { draftIgdbId = it; igdbTest = KeyTestState.Idle },
                label = "Client ID",
                modifier = Modifier.weight(1f),
            )
            CommitTextField(
                value = s.igdbClientSecret,
                onCommit = { v -> upd { it.copy(igdbClientSecret = v) } },
                onDraftChange = { draftIgdbSecret = it; igdbTest = KeyTestState.Idle },
                label = "Client secret",
                secret = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// ---------------- Controllers ----------------

@Composable
fun ControllersPanel() {
    val app = LocalApp.current
    val pads by app.controllers.controllers.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (!app.controllers.sdlAvailable) Text("SDL couldn't start — only keyboard input is available.", color = MaterialTheme.colorScheme.error)
        if (pads.isEmpty()) Text("No controllers connected. Plug one in or pair it over Bluetooth — it's picked up instantly.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        pads.forEachIndexed { i, p ->
            Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.large) {
                Row(
                    Modifier.padding(Spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    Icon(Icons.Outlined.Gamepad, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Player ${i + 1} · ${p.typeLabel}", style = MaterialTheme.typography.titleMedium)
                        Text(p.name + (p.battery?.let { " · $it%" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    listOf(Pad.SOUTH, Pad.EAST, Pad.WEST, Pad.NORTH).forEach { ButtonGlyph(it, p.family) }
                }
            }
        }
        Text(
            "In game: Guide (or Select + Start) opens the quick menu · Select + RB toggles fast-forward · hold Select + LB to rewind. " +
                "Keyboard: arrows, Z/X/A/S face buttons, Q/W shoulders, Enter start, Shift select, Esc menu.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
