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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.data.AppPaths
import cc.xdan.frontend.emulators.Launchers
import cc.xdan.frontend.plugins.LoadedPlugin
import cc.xdan.frontend.plugins.PluginManager
import cc.xdan.frontend.plugins.PluginSettingKind
import cc.xdan.frontend.plugins.PluginSettingSpec
import cc.xdan.frontend.ui.components.seasonalSnowCap
import cc.xdan.frontend.ui.theme.LocalApp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PluginsPanel() {
    val app = LocalApp.current
    val plugins by app.plugins.plugins.collectAsState()
    val settings by app.settings.state.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                shapes = ButtonDefaults.shapes(),
                onClick = { Launchers.reveal(AppPaths.plugins) },
                modifier = Modifier.seasonalSnowCap(seedBias = 41),
            ) {
                Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open plugins folder")
            }
            OutlinedButton(
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    val file = app.plugins.createSamplePlugin()
                    app.toast("Created sample plugin at ${file.parentFile.name}/plugin.json")
                },
                modifier = Modifier.seasonalSnowCap(seedBias = 43),
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Create sample plugin")
            }
            OutlinedButton(
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    app.plugins.reload()
                    app.toast("Reloaded ${app.plugins.plugins.value.size} plugin(s)")
                },
                modifier = Modifier.seasonalSnowCap(seedBias = 47),
            ) {
                Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reload")
            }
        }

        if (plugins.isEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Extension, null, tint = MaterialTheme.colorScheme.primary)
                        Text("No plugins installed yet", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "Drop a folder containing plugin.json (and optional JVM .jar extensions) into ${AppPaths.plugins.path}, or create the sample plugin above to see how actions, emulators, hooks and accents work.",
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
                    onToggle = { enabled -> app.setPluginEnabled(loaded.manifest.id, enabled) },
                    onSetting = { key, value -> app.setPluginSetting(loaded.manifest.id, key, value) },
                    onRemove = {
                        if (app.plugins.removePlugin(loaded.manifest.id)) {
                            app.toast("Removed ${loaded.manifest.name}")
                        }
                    },
                )
            }
        }

        // Starter Templates gallery
        val installedIds = plugins.map { it.manifest.id }.toSet()
        Text(
            "Starter templates",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PluginManager.BuiltInPluginTemplates.forEach { tpl ->
                val installed = tpl.id in installedIds
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().seasonalSnowCap(cornerInset = 16.dp, maxHeight = 4.2.dp, seedBias = tpl.id.hashCode(), catchChance = 0.44f),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                onClick = {
                                    app.plugins.installTemplate(tpl.id)
                                    app.toast("Installed ${tpl.title}")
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PluginCard(
    plugin: LoadedPlugin,
    config: Map<String, String>,
    onToggle: (Boolean) -> Unit,
    onSetting: (String, String) -> Unit,
    onRemove: () -> Unit,
) {
    val m = plugin.manifest
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().seasonalSnowCap(cornerInset = 18.dp, maxHeight = 6.dp, seedBias = m.id.hashCode(), catchChance = 0.56f),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    if (plugin.error != null) Icons.Outlined.ErrorOutline else Icons.Outlined.Extension,
                    null,
                    tint = if (plugin.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.weight(1f)) {
                    Text("${m.name}  ·  v${m.version}", style = MaterialTheme.typography.titleSmall)
                    val meta = listOfNotNull(m.author.takeIf { it.isNotBlank() }?.let { "by $it" }, m.id).joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Outlined.DeleteOutline, "Remove plugin", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = plugin.enabled, onCheckedChange = onToggle)
            }

            if (m.description.isNotBlank()) {
                Text(m.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (plugin.error != null) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        plugin.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            if (plugin.capabilities.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    plugin.capabilities.forEach { cap ->
                        AssistChip(onClick = {}, enabled = false, label = { Text(cap) })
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(spec.label, style = MaterialTheme.typography.bodyMedium)
                    spec.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Switch(checked = value.equals("true", ignoreCase = true), onCheckedChange = { onChange(it.toString()) })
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
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                label = { Text(spec.label) },
                supportingText = spec.description?.let { { Text(it) } },
                singleLine = true,
                visualTransformation = if (spec.kind == PluginSettingKind.SECRET) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
