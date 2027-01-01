@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.library

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.model.CustomCollection
import cc.xdan.frontend.ui.components.ExpressiveShapeBadge
import cc.xdan.frontend.ui.components.pressBounce
import cc.xdan.frontend.ui.theme.ExpressiveShapes
import cc.xdan.frontend.ui.theme.FrontendEmphasizedType
import cc.xdan.frontend.ui.theme.FrontendMotion
import cc.xdan.frontend.ui.theme.FrontendShapes
import cc.xdan.frontend.ui.theme.LocalMotionFeel
import cc.xdan.frontend.ui.theme.buildExpressiveColorScheme
import cc.xdan.frontend.ui.theme.curatedPalettes
import kotlinx.coroutines.launch

data class CollectionIconOption(
    val id: String,
    val label: String,
    val icon: ImageVector,
)

val collectionIconOptions: List<CollectionIconOption> = listOf(
    CollectionIconOption("folder", "Shelf", Icons.Outlined.Folder),
    CollectionIconOption("star", "Star", Icons.Outlined.StarBorder),
    CollectionIconOption("favorite", "Heart", Icons.Outlined.FavoriteBorder),
    CollectionIconOption("gamepad", "Gamepad", Icons.Outlined.SportsEsports),
    CollectionIconOption("bolt", "Bolt", Icons.Outlined.Bolt),
    CollectionIconOption("rocket", "Rocket", Icons.Outlined.RocketLaunch),
    CollectionIconOption("trophy", "Trophy", Icons.Outlined.EmojiEvents),
    CollectionIconOption("bookmark", "Bookmark", Icons.Outlined.BookmarkBorder),
)

fun collectionIcon(iconName: String): ImageVector =
    collectionIconOptions.firstOrNull { it.id.equals(iconName, ignoreCase = true) }?.icon ?: Icons.Outlined.Folder

/** Tonal M3E colour scheme derived from a collection's seed ARGB, matching active surface darkness. */
@Composable
fun rememberCollectionScheme(colorArgb: Long): ColorScheme {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return remember(colorArgb, isDark) {
        buildExpressiveColorScheme(Color(colorArgb), isDark = isDark, vibrant = true)
    }
}

/** Vibrant M3E colour-tinted filter chip for a [CustomCollection]. */
@Composable
fun CollectionFilterChip(
    collection: CustomCollection,
    selected: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val tonal = rememberCollectionScheme(collection.colorArgb)
    val icon = remember(collection.iconName) { collectionIcon(collection.iconName) }
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = {
            Text(
                "${collection.name} · $count",
                style = FrontendEmphasizedType.tabularLabel,
            )
        },
        leadingIcon = {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(ExpressiveShapes.Cookie9)
                    .background(if (selected) tonal.primary else tonal.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (selected) Icons.Outlined.Check else icon,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = if (selected) tonal.onPrimary else tonal.onPrimaryContainer,
                )
            }
        },
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(if (selected) 20.dp else 12.dp),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = tonal.primary.copy(alpha = 0.36f),
            selectedBorderColor = tonal.primary,
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = tonal.primaryContainer.copy(alpha = 0.38f),
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = tonal.primaryContainer,
            selectedLabelColor = tonal.onPrimaryContainer,
        ),
    )
}

/**
 * Expressive M3E "Surprise Me" pill button featuring an organic polygon badge
 * and a springy press + 360-degree spin animation on click.
 */
@Composable
fun SurpriseMePillButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    label: String = "Surprise Me",
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val feel = LocalMotionFeel.current
    val interaction = remember { MutableInteractionSource() }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Surface(
        onClick = {
            if (enabled) {
                scope.launch {
                    spin.animateTo(spin.value + 360f, FrontendMotion.spatial(feel))
                }
                onClick()
            }
        },
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        interactionSource = interaction,
        modifier = modifier.pressBounce(interaction = interaction, depth = 0.92f),
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        0f to cs.primaryContainer,
                        1f to cs.tertiaryContainer,
                    ),
                    CircleShape,
                )
                .border(
                    width = 1.dp,
                    color = cs.primary.copy(alpha = if (enabled) 0.35f else 0.14f),
                    shape = CircleShape,
                )
                .padding(
                    start = if (compact) 6.dp else 8.dp,
                    end = if (compact) 14.dp else 18.dp,
                    top = if (compact) 5.dp else 6.dp,
                    bottom = if (compact) 5.dp else 6.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
        ) {
            ExpressiveShapeBadge(
                icon = Icons.Outlined.Casino,
                contentDescription = null,
                shape = ExpressiveShapes.Sunny,
                containerColor = if (enabled) cs.primary else cs.surfaceContainerHighest,
                contentColor = if (enabled) cs.onPrimary else cs.onSurfaceVariant,
                size = if (compact) 28.dp else 34.dp,
                iconSize = if (compact) 16.dp else 18.dp,
                modifier = Modifier.graphicsLayer { rotationZ = spin.value },
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    label,
                    style = if (compact) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.titleSmallEmphasized,
                    color = if (enabled) cs.onPrimaryContainer else cs.onSurfaceVariant,
                    maxLines = 1,
                )
                if (!compact) {
                    Icon(
                        Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (enabled) cs.tertiary else cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Pill dialog to create a new custom collection or rename/delete an existing one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionDialog(
    existing: CustomCollection? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, colorArgb: Long, iconName: String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var colorArgb by remember(existing) { mutableLongStateOf(existing?.colorArgb ?: curatedPalettes.first().seedArgb) }
    var iconName by remember(existing) { mutableStateOf(existing?.iconName ?: "folder") }
    val cs = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FrontendShapes.CornerExtraLarge),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val tonal = rememberCollectionScheme(colorArgb)
                ExpressiveShapeBadge(
                    icon = collectionIcon(iconName),
                    contentDescription = null,
                    shape = ExpressiveShapes.Cookie7,
                    containerColor = tonal.primaryContainer,
                    contentColor = tonal.onPrimaryContainer,
                    size = 40.dp,
                )
                Text(
                    if (existing == null) "New collection" else "Edit collection",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
            }
        },
        text = {
            Column(Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Collection name") },
                    placeholder = { Text("e.g. Cozy Weekend, Couch Co-op, JRPGs") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("COLOUR", style = FrontendEmphasizedType.eyebrow, color = cs.primary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            curatedPalettes.forEach { p ->
                                val selected = colorArgb == p.seedArgb
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(ExpressiveShapes.Cookie9)
                                        .background(Color(p.seedArgb))
                                        .then(
                                            if (selected) Modifier.border(3.dp, cs.onSurface, ExpressiveShapes.Cookie9)
                                            else Modifier
                                        )
                                        .clickable { colorArgb = p.seedArgb },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(Icons.Outlined.Check, p.name, Modifier.size(16.dp), tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ICON", style = FrontendEmphasizedType.eyebrow, color = cs.primary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            collectionIconOptions.forEach { opt ->
                                val selected = iconName == opt.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { iconName = opt.id },
                                    label = { Text(opt.label) },
                                    leadingIcon = { Icon(opt.icon, null, Modifier.size(16.dp)) },
                                    shape = RoundedCornerShape(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                shapes = ButtonDefaults.shapes(),
                enabled = name.isNotBlank(),
                onClick = { onSave(name.trim(), colorArgb, iconName) },
            ) {
                Text(if (existing == null) "Create" else "Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (existing != null && onDelete != null) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, null, Modifier.size(16.dp), tint = cs.error)
                        Text(" Delete", color = cs.error)
                    }
                }
                TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}
