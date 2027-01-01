@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import cc.xdan.frontend.data.HostOs
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.ui.theme.ExpressiveShapes
import cc.xdan.frontend.ui.theme.FrontendEmphasizedType
import cc.xdan.frontend.ui.theme.FrontendMotion
import cc.xdan.frontend.ui.theme.FrontendShapes
import cc.xdan.frontend.ui.theme.LocalMotionFeel
import cc.xdan.frontend.ui.theme.reactive

/** Descriptor for one segment in a [ConnectedSegmentGroup]. */
data class SegmentOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val badge: String? = null,
)

/**
 * Material 3 Expressive connected segmented button group:
 * unselected segments share tight 6.dp inner seams with 28.dp outer caps;
 * the active segment morphs smoothly into a full pill via the fastSpatial spring!
 */
@Composable
fun <T> ConnectedSegmentGroup(
    options: List<SegmentOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    compact: Boolean = false,
) {
    val feel = LocalMotionFeel.current
    val cs = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEachIndexed { index, option ->
            val isSelected = option.value == selected
            val targetCorners = FrontendShapes.connectedSegmentCorners(index, options.size, isSelected)
            val cornerSpec = FrontendMotion.fastSpatial<Dp>(feel)
            val ts by animateDpAsState(targetCorners.topStart, cornerSpec)
            val te by animateDpAsState(targetCorners.topEnd, cornerSpec)
            val be by animateDpAsState(targetCorners.bottomEnd, cornerSpec)
            val bs by animateDpAsState(targetCorners.bottomStart, cornerSpec)
            val bg by animateColorAsState(
                if (isSelected) cs.primaryContainer else cs.surfaceContainerHigh,
                FrontendMotion.effects(),
            )
            val fg by animateColorAsState(
                if (isSelected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                FrontendMotion.effects(),
            )
            val shape = RoundedCornerShape(topStart = ts, topEnd = te, bottomEnd = be, bottomStart = bs)
            val interaction = remember { MutableInteractionSource() }
            Row(
                Modifier
                    .height(height)
                    .pressBounce(interaction = interaction, depth = FrontendMotion.PressedScale)
                    .clip(shape)
                    .background(bg)
                    .clickable(interactionSource = interaction, indication = null) { onSelect(option.value) }
                    .padding(horizontal = if (compact) 12.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                option.icon?.let { Icon(it, option.label, Modifier.size(18.dp), tint = fg) }
                if (option.label.isNotEmpty()) {
                    Text(
                        option.label,
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.reactive(isSelected) { copy(wght = 720f, rond = 100f) },
                    )
                }
                option.badge?.let { badgeText ->
                    Text(
                        badgeText,
                        color = fg.copy(alpha = 0.8f),
                        style = FrontendEmphasizedType.tabularLabel,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Vertically stacked M3E segmented card group (outer 26.dp / inner 6.dp, 2.dp separation).
 */
@Composable
fun SegmentedCardGroup(
    count: Int,
    modifier: Modifier = Modifier,
    outer: Dp = 26.dp,
    inner: Dp = 6.dp,
    row: @Composable (index: Int, shape: RoundedCornerShape) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 0 until count) {
            row(i, FrontendShapes.segmentedItemShape(i, count, outer = outer, inner = inner))
        }
    }
}

/**
 * Decorative Material 3 Expressive polygon emblem (zero polygon re-normalisation per frame).
 * Use only for icons, status dots, and platform/hero badges.
 */
@Composable
fun ExpressiveShapeBadge(
    icon: ImageVector,
    contentDescription: String?,
    shape: Shape = ExpressiveShapes.Cookie7,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(size).clip(shape).background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(iconSize), tint = contentColor)
    }
}

/**
 * Subtle ambient hero/cover artwork backdrop for Library view.
 * Crossfades smoothly with the M3E effects spring (no overshoot) and layers a soft
 * primary/tertiary tonal wash so text & cards stay razor-sharp.
 */
@Composable
fun AmbientArtworkBackdrop(
    game: Game?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val path = if (enabled) game?.assets?.let { it.hero ?: it.screenshot ?: it.cover } else null
    Box(modifier.fillMaxSize()) {
        // Always-on soft tonal wash so the canvas feels expressive even before selecting a game
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to cs.primaryContainer.copy(alpha = 0.22f),
                    0.45f to cs.surface,
                    1f to cs.tertiaryContainer.copy(alpha = 0.14f),
                )
            )
        )
        Crossfade(
            targetState = path,
            animationSpec = FrontendMotion.effects(),
            label = "AmbientArtworkBackdrop",
        ) { artPath ->
            if (artPath != null) {
                val bmp by rememberImage(artPath, 640)
                Box(Modifier.fillMaxSize()) {
                    bmp?.let {
                        Image(
                            it,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().blur(48.dp).alpha(0.24f),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0f to cs.surface.copy(alpha = 0.55f),
                                0.55f to cs.surface.copy(alpha = 0.88f),
                                1f to cs.surface.copy(alpha = 0.96f),
                            )
                        )
                    )
                }
            }
        }
    }
}

private data class ShortcutEntry(val keys: String, val description: String)
private data class ShortcutGroup(val title: String, val entries: List<ShortcutEntry>)

/**
 * Keyboard & Controller Shortcuts overlay triggered by `?` or `F1` (or toolbar button).
 */
@Composable
fun ShortcutsOverlay(onDismiss: () -> Unit) {
    val mod = if (HostOs.current == HostOs.MAC) "⌘" else "Ctrl+"
    val groups = remember(mod) {
        listOf(
            ShortcutGroup(
                "Library View",
                listOf(
                    ShortcutEntry("${mod}K", "Quick jump command palette (Shift+Enter launches)"),
                    ShortcutEntry("${mod}F", "Focus search bar"),
                    ShortcutEntry("${mod},", "Open Settings"),
                    ShortcutEntry("? or F1", "Toggle this shortcuts overlay"),
                    ShortcutEntry(Shortcuts.fullscreen, "Toggle fullscreen window"),
                    ShortcutEntry("Esc", "Close inspector or clear multi-selection"),
                    ShortcutEntry("Double-click", "Launch game immediately"),
                    ShortcutEntry("${mod}Click / Shift+Click", "Multi-select games for batch actions"),
                ),
            ),
            ShortcutGroup(
                "Big Screen & XMB",
                listOf(
                    ShortcutEntry("Arrows / D-Pad", "Move focus across shelves, grid, or XMB cross"),
                    ShortcutEntry("Enter / A / ✕", "Open game details or launch"),
                    ShortcutEntry("Esc / B / ○", "Go back or return to Home"),
                    ShortcutEntry("Q / E  or  LB / RB", "Switch tabs / resize logo in editor"),
                    ShortcutEntry("/  or  Y / △", "Open Search (Big Screen) or Options (XMB)"),
                    ShortcutEntry("F  or  X / □", "Toggle Favourite on focused game"),
                    ShortcutEntry("Tab / Start", "Open Quick Menu"),
                ),
            ),
            ShortcutGroup(
                "In-Game (Built-in Cores)",
                listOf(
                    ShortcutEntry("Esc / F1 / Guide", "Open in-game Quick Menu (also Select + Start)"),
                    ShortcutEntry("F5 / F7", "Quick Save State / Quick Load State"),
                    ShortcutEntry("Tab  or  Select + RB", "Fast-forward"),
                    ShortcutEntry("Backspace  or  Select + LB", "Hold to Rewind"),
                    ShortcutEntry("Z / X / A / S  ·  Q / W", "Face buttons & L / R shoulders"),
                ),
            ),
        )
    }

    val cs = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(FrontendShapes.CornerExtraLarge),
            color = cs.surfaceContainerHigh,
            modifier = Modifier.width(680.dp).heightIn(max = 720.dp),
        ) {
            Column(Modifier.padding(24.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExpressiveShapeBadge(
                        icon = Icons.Outlined.Keyboard,
                        contentDescription = null,
                        shape = ExpressiveShapes.Clover4,
                        containerColor = cs.primaryContainer,
                        contentColor = cs.onPrimaryContainer,
                        size = 44.dp,
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Keyboard & Controller Shortcuts", style = MaterialTheme.typography.headlineSmallEmphasized)
                        Text("Press ? or Esc anytime to close", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, "Close")
                    }
                }
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    groups.forEach { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                group.title.uppercase(),
                                style = FrontendEmphasizedType.eyebrow,
                                color = cs.primary,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                            SegmentedCardGroup(group.entries.size, outer = 22.dp, inner = 6.dp) { idx, shape ->
                                val entry = group.entries[idx]
                                Surface(shape = shape, color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = cs.secondaryContainer,
                                        ) {
                                            Text(
                                                entry.keys,
                                                style = FrontendEmphasizedType.tabularLabel,
                                                color = cs.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                        Text(
                                            entry.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
