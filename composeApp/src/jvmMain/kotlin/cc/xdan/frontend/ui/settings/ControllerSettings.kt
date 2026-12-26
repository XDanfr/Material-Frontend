@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.input.Nav
import cc.xdan.frontend.model.UiMode
import cc.xdan.frontend.ui.components.LocalPressPulse
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.Spacing
import cc.xdan.frontend.ui.theme.reactive
import kotlinx.coroutines.delay

/** A row in the flat controller settings list (headers are non-focusable). */
private class CtlRow(val item: SettingItem, val section: SettingsSection, val firstInSection: Boolean)

private fun isFocusable(item: SettingItem): Boolean = item !is HeaderSetting

private fun nextFocusable(rows: List<CtlRow>, from: Int, step: Int): Int {
    if (rows.isEmpty()) return 0
    var i = from.coerceIn(0, rows.lastIndex) + step
    while (i in rows.indices) {
        if (isFocusable(rows[i].item)) return i
        i += step
    }
    return from.coerceIn(0, rows.lastIndex)
}

private fun jumpSection(rows: List<CtlRow>, from: Int, delta: Int): Int {
    val sectionStarts = rows.mapIndexedNotNull { idx, r -> if (r.firstInSection) idx else null }
    if (sectionStarts.isEmpty()) return from
    val currentSection = sectionStarts.indexOfLast { it <= from }.coerceAtLeast(0)
    val targetSection = (currentSection + delta).coerceIn(0, sectionStarts.lastIndex)
    val start = sectionStarts[targetSection]
    return if (isFocusable(rows[start].item)) start else nextFocusable(rows, start, +1)
}

/** What a controller press does to a setting. */
fun activateSetting(
    item: SettingItem,
    nav: Nav,
    armed: String?,
    setArmed: (String?) -> Unit,
    editInLibrary: (SettingsSection) -> Unit,
    section: SettingsSection,
) {
    when (item) {
        is HeaderSetting -> {}
        is ToggleSetting -> if (item.enabled) when (nav) {
            Nav.CONFIRM -> item.onChange(!item.value)
            Nav.LEFT -> if (item.value) item.onChange(false)
            Nav.RIGHT -> if (!item.value) item.onChange(true)
            else -> {}
        }
        is ChoiceSetting -> {
            val n = item.labels.size
            if (n > 0) when (nav) {
                Nav.LEFT -> item.onSelect((item.selected - 1 + n) % n)
                Nav.RIGHT, Nav.CONFIRM -> item.onSelect((item.selected + 1) % n)
                else -> {}
            }
        }
        is ActionSetting -> if (nav == Nav.CONFIRM && item.enabled && !item.busy) {
            // Destructive actions need a second press while armed.
            if (item.destructive && armed != item.key) setArmed(item.key) else { setArmed(null); item.run() }
        }
        is PanelSetting -> if (nav == Nav.CONFIRM) editInLibrary(section)
        is InfoSetting -> {}
    }
}

/**
 * Settings for Big Screen: the same settings list as everywhere else, as big controller rows.
 * Up/Down move, Left=off/Right=on on toggles, LB/RB or LT/RT jump sections, A toggles/opens/runs.
 * Destructive actions ask for a second press (timeout 4s).
 */
@Composable
fun ControllerSettings(mode: UiMode, active: Boolean, modifier: Modifier = Modifier, onExitTop: (() -> Unit)? = null) {
    val app = LocalApp.current
    val groups = settingsGroups(mode)
    val rows = groups.flatMap { g -> g.items.mapIndexed { i, it -> CtlRow(it, g.section, i == 0) } }
    var focus by remember { mutableIntStateOf(rows.indexOfFirst { isFocusable(it.item) }.coerceAtLeast(0)) }
    var armed by remember { mutableStateOf<String?>(null) }
    val latestRows by rememberUpdatedState(rows)
    val list = rememberLazyListState()

    // Clamp focus when rows change or land on a header.
    LaunchedEffect(rows.map { it.item.key }) {
        if (rows.isEmpty()) {
            focus = 0
            armed = null
        } else {
            val clamped = focus.coerceIn(0, rows.lastIndex)
            focus = if (isFocusable(rows[clamped].item)) clamped else nextFocusable(rows, clamped, +1)
        }
    }

    // Auto-clear armed destructive confirmation after 4 seconds.
    LaunchedEffect(armed) {
        if (armed != null) {
            delay(4_000L)
            armed = null
        }
    }

    // Clear armed state when leaving Settings focus.
    LaunchedEffect(active) {
        if (!active) {
            armed = null
            return@LaunchedEffect
        }
        app.controllers.events.collect { e ->
            val r = latestRows
            if (r.isEmpty()) return@collect
            focus = focus.coerceIn(0, r.lastIndex)
            when (e.nav) {
                Nav.UP -> {
                    val prev = nextFocusable(r, focus, -1)
                    if (prev == focus && onExitTop != null) onExitTop() else focus = prev
                    armed = null
                }
                Nav.DOWN -> {
                    focus = nextFocusable(r, focus, +1)
                    armed = null
                }
                Nav.PREV_TAB, Nav.PREV_PAGE -> {
                    focus = jumpSection(r, focus, -1)
                    armed = null
                }
                Nav.NEXT_TAB, Nav.NEXT_PAGE -> {
                    focus = jumpSection(r, focus, +1)
                    armed = null
                }
                Nav.CONFIRM, Nav.LEFT, Nav.RIGHT -> r.getOrNull(focus)?.let { row ->
                    activateSetting(row.item, e.nav, armed, { armed = it }, { app.editInLibraryView(it) }, row.section)
                }
                else -> {}
            }
        }
    }

    LaunchedEffect(focus, rows.size) {
        if (rows.isNotEmpty()) {
            val target = (focus - 2).coerceIn(0, rows.lastIndex)
            list.animateScrollToItem(target)
        }
    }

    LazyColumn(modifier, state = list, contentPadding = PaddingValues(bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(rows, key = { _, r -> r.item.key }) { i, row ->
            Column {
                if (row.firstInSection) Text(
                    row.section.labelFor(mode),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 20.dp, top = if (i == 0) 0.dp else 20.dp, bottom = 6.dp),
                )
                if (row.item is HeaderSetting) {
                    Text(
                        row.item.title,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = if (row.item.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, top = Spacing.md, bottom = Spacing.xs),
                    )
                } else {
                    ControllerSettingRow(row.item, focused = i == focus && active, armed = armed == row.item.key) {
                        focus = i
                        activateSetting(row.item, Nav.CONFIRM, armed, { armed = it }, { app.editInLibraryView(it) }, row.section)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControllerSettingRow(item: SettingItem, focused: Boolean, armed: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val enabled = when (item) {
        is ToggleSetting -> item.enabled
        is ActionSetting -> item.enabled && !item.busy
        else -> true
    }
    val bg by animateColorAsState(if (focused) cs.secondaryContainer else cs.surfaceContainer.copy(alpha = 0.7f), MaterialTheme.motionScheme.fastEffectsSpec())
    val corner by animateDpAsState(if (focused) 18.dp else 28.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    val fg = if (focused) cs.onSecondaryContainer else cs.onSurface
    Row(
        Modifier
            .widthIn(max = 1100.dp)
            .fillMaxWidth()
            .alpha(if (enabled || (item is ActionSetting && item.busy)) 1f else 0.55f)
            .pressBounce(LocalPressPulse.current, focused, depth = 0.97f)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Spacing.xl, vertical = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.title, color = fg, style = MaterialTheme.typography.titleLarge.reactive(focused) { copy(wght = 700f, rond = 100f) })
            val sub = when (item) {
                is PanelSetting -> item.summary + " · edit in the Library view"
                is ActionSetting -> item.subtitle ?: item.status
                else -> item.subtitle
            }
            sub?.let { Text(it, color = fg.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        when (item) {
            is HeaderSetting -> {}
            is ToggleSetting -> Switch(checked = item.value, onCheckedChange = null, enabled = item.enabled)
            is ChoiceSetting -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (item.style == ChoiceStyle.ACCENT) {
                    val dark = cs.surface.luminance() < 0.5f
                    AccentChip(item.values[item.selected], dark, selected = false, name = item.selectedLabel, size = 40.dp) {}
                }
                Text("‹  ${item.selectedLabel}  ›", color = fg, style = MaterialTheme.typography.titleMedium.reactive(focused) { copy(wght = 720f, wdth = 108f) })
            }
            is ActionSetting -> Box(
                Modifier.clip(CircleShape).background(
                    when {
                        armed -> cs.error
                        item.destructive -> cs.errorContainer
                        else -> cs.primaryContainer
                    },
                ).padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    if (armed) "Press again to confirm" else item.button,
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        armed -> cs.onError
                        item.destructive -> cs.onErrorContainer
                        else -> cs.onPrimaryContainer
                    },
                )
            }
            is PanelSetting -> Text("Open ›", color = fg, style = MaterialTheme.typography.titleMedium)
            is InfoSetting -> Box(Modifier.size(1.dp).background(Color.Transparent))
        }
    }
}
