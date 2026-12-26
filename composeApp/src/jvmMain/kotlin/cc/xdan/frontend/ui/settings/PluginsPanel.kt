@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.data.AppPaths
import cc.xdan.frontend.emulators.Launchers
import cc.xdan.frontend.plugins.LoadedPlugin
import cc.xdan.frontend.plugins.PluginManager
import cc.xdan.frontend.plugins.PluginSettingKind
import cc.xdan.frontend.plugins.PluginSettingSpec
import cc.xdan.frontend.plugins.PluginStatus
import cc.xdan.frontend.ui.components.seasonalSnowCap
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PluginsPanel() {
    val app = LocalApp.current
    val plugins by app.plugins.plugins.collectAsState()
    val reloading by app.plugins.reloading.collectAsState()
    val settings by app.settings.state.collectAsState()
    val scope = rememberCoroutineScope()
    var pendingRemove by remember { mutableStateOf<LoadedPlugin?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            FilledTonalButton(
                shapes = ButtonDefaults.shapes(),
                onClick = { Launchers.reveal(AppPaths.plugins) },
                modifier = Modifier.seasonalSnowCap(seedBias = 41),
            ) {
                Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text("Open plugins folder")
            }
            OutlinedButton(
                shapes = ButtonDefaults.shapes(),
                enabled = !reloading,
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        val file = app.plugins.createSamplePlugin()
                        app.refreshRunnable()
                        app.toast("Created sample plugin at ${file.parentFile.name}/plugin.json")
                    }
                },
                modifier = Modifier.seasonalSnowCap(seedBias = 43),
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text("Create sample plugin")
            }
            OutlinedButton(
                shapes = ButtonDefaults.shapes(),
                enabled = !reloading,
                onClick = {
                    app.plugins.reloadAsync {
                        app.refreshRunnable()
                        app.toast("Reloaded ${app.plugins.plugins.value.size} plugin(s)")
                    }
                },
                modifier = Modifier.seasonalSnowCap(seedBias = 47),
            ) {
                if (reloading) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
                }
                Spacer(Modifier.width(Spacing.sm))
                Text(if (reloading) "Reloading…" else "Reload")
            }
        }

        if (plugins.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Extension, null, tint = MaterialTheme.colorScheme.primary)
                        Text("No plugins installed yet", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "Drop a folder containing a declarative plugin.json (and optional JVM .jar extensions) into ${AppPaths.plugins.path}, or create the sample plugin above. Plugins that run commands, hooks, emulators, or JVM code wait for your approval before loading.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            plugins.forEach { loaded ->
                PluginCard(
                    plugin = loaded,
                    config = settings.pluginConfigs[loaded.manifest.id].orEmpty(),
                    reloading = reloading,
                    onToggle = { enabled -> app.setPluginEnabled(loaded.manifest.id, enabled) },
                    onApprove = { app.approvePlugin(loaded.manifest.id) },
                    onSetting = { key, value -> app.setPluginSetting(loaded.manifest.id, key, value) },
                    onRemove = { pendingRemove = loaded },
                )
            }
        }

        // Starter Templates gallery
        val installedIds = plugins.map { it.manifest.id }.toSet()
        Text(
            "Starter templates",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = Spacing.sm),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PluginManager.BuiltInPluginTemplates.forEach { tpl ->
                val installed = tpl.id in installedIds
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().seasonalSnowCap(cornerInset = 16.dp, maxHeight = 4.2.dp, seedBias = tpl.id.hashCode(), catchChance = 0.44f),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                Text(tpl.title, style = MaterialTheme.typography.titleSmall)
                                Text(tpl.badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(tpl.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (installed) {
                            OutlinedButton(
                                shapes = ButtonDefaults.shapes(),
                                enabled = false,
                                onClick = {},
                            ) {
                                Icon(Icons.Outlined.Check, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Installed")
                            }
                        } else {
                            FilledTonalButton(
                                shapes = ButtonDefaults.shapes(),
                                enabled = !reloading,
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        app.plugins.installTemplate(tpl.id)
                                        app.refreshRunnable()
                                        app.toast("Installed ${tpl.title}")
                                    }
                                },
                                modifier = Modifier.seasonalSnowCap(cornerInset = 12.dp, maxHeight = 3.8.dp, seedBias = tpl.id.hashCode() + 7),
                            ) {
                                Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Install")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRemove?.let { target ->
        ConfirmRemoveDialog(
            title = "Remove ${target.manifest.name}?",
            body = "Delete the plugin folder “${target.dir.name}” from disk? This cannot be undone.",
            onConfirm = {
                app.removePluginAsync(target.manifest.id, target.manifest.name)
                pendingRemove = null
            },
            onDismiss = { pendingRemove = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PluginCard(
    plugin: LoadedPlugin,
    config: Map<String, String>,
    reloading: Boolean,
    onToggle: (Boolean) -> Unit,
    onApprove: () -> Unit,
    onSetting: (String, String) -> Unit,
    onRemove: () -> Unit,
) {
    val m = plugin.manifest
    val needsApproval = plugin.status == PluginStatus.PENDING_APPROVAL || plugin.status == PluginStatus.MODIFIED
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().seasonalSnowCap(cornerInset = 18.dp, maxHeight = 6.dp, seedBias = m.id.hashCode(), catchChance = 0.56f),
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Icon(
                    when {
                        plugin.error != null -> Icons.Outlined.ErrorOutline
                        needsApproval -> Icons.Outlined.Security
                        else -> Icons.Outlined.Extension
                    },
                    null,
                    tint = when {
                        plugin.error != null -> MaterialTheme.colorScheme.error
                        needsApproval -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.primary
                    },
                )
                Column(Modifier.weight(1f)) {
                    Text("${m.name}  ·  v${m.version}", style = MaterialTheme.typography.titleSmall)
                    val meta = listOfNotNull(m.author.takeIf { it.isNotBlank() }?.let { "by $it" }, m.id).joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onRemove, enabled = !reloading) {
                    Icon(Icons.Outlined.DeleteOutline, "Remove plugin", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = plugin.enabled,
                    onCheckedChange = onToggle,
                    enabled = !reloading && !needsApproval && plugin.error == null,
                )
            }

            if (m.description.isNotBlank()) {
                Text(m.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (plugin.capabilities.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    plugin.capabilities.forEach { cap ->
                        val risky = LoadedPlugin.isHighRiskCapability(cap)
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (risky) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                cap,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (risky) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (needsApproval) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (plugin.status == PluginStatus.MODIFIED) "Plugin changed since approval" else "Pending approval",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                if (plugin.hasJar) "This plugin loads JVM code with full access to your user account (no sandbox). Only approve plugins you trust."
                                else "Review the capabilities above before approving this plugin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        FilledTonalButton(shapes = ButtonDefaults.shapes(), enabled = !reloading, onClick = onApprove) {
                            Text(if (plugin.status == PluginStatus.MODIFIED) "Re-approve" else "Approve & enable")
                        }
                    }
                }
            }

            if (plugin.error != null) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        plugin.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    )
                }
            }

            plugin.warnings.forEach { warn ->
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Icon(Icons.Outlined.WarningAmber, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            if (plugin.enabled && m.settings.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    m.settings.forEach { spec ->
                        PluginSettingEditor(spec, config[spec.key] ?: spec.default) { value ->
                            onSetting(spec.key, value)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginSettingEditor(spec: PluginSettingSpec, value: String, onChange: (String) -> Unit) {
    when (spec.kind) {
        PluginSettingKind.TOGGLE -> {
            val checked = value.equals("true", ignoreCase = true)
            Row(
                Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .toggleable(value = checked, role = Role.Switch, onValueChange = { onChange(it.toString()) })
                    .padding(vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(spec.label, style = MaterialTheme.typography.bodyMedium)
                    spec.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Switch(checked = checked, onCheckedChange = null)
            }
        }
        PluginSettingKind.CHOICE -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(spec.label, style = MaterialTheme.typography.bodyMedium)
                spec.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (spec.options.isNotEmpty()) {
                    SingleChoiceSegmentedButtonRow {
                        spec.options.forEachIndexed { idx, opt ->
                            SegmentedButton(
                                selected = opt == value,
                                onClick = { onChange(opt) },
                                shape = SegmentedButtonDefaults.itemShape(idx, spec.options.size),
                            ) { Text(opt) }
                        }
                    }
                }
            }
        }
        PluginSettingKind.TEXT, PluginSettingKind.SECRET -> {
            val isSecret = spec.kind == PluginSettingKind.SECRET
            val help = if (isSecret) {
                listOfNotNull(spec.description, "Stored in plaintext in settings.json (masked here, not encrypted)").joinToString(" · ")
            } else spec.description
            CommitTextField(
                value = value,
                onCommit = onChange,
                label = spec.label,
                supportingText = help,
                secret = isSecret,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
