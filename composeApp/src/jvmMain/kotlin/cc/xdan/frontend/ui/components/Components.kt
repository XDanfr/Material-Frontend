package cc.xdan.frontend.ui.components

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.blur
import androidx.compose.ui.zIndex
import cc.xdan.frontend.data.HostOs
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.VideogameAsset
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import cc.xdan.frontend.ui.theme.flex
import cc.xdan.frontend.ui.theme.Axes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import cc.xdan.frontend.input.ControllerFamily
import cc.xdan.frontend.input.Pad
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.Platforms

/** Shape that morphs between two Material shapes (normalised polygons) by [progress]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress, Path())
        path.transform(Matrix().apply { scale(size.width, size.height) })
        return Outline.Generic(path)
    }
}

@Composable
fun rememberMorph(from: RoundedPolygon, to: RoundedPolygon) = remember(from, to) { Morph(from.normalized(), to.normalized()) }

/** Systems that can run right now (provided by the app root). ROMs for other systems are greyed out. */
val LocalRunnable = androidx.compose.runtime.staticCompositionLocalOf<Set<String>?> { null }

/** A ROM whose system has no installed emulator or core (kept so its history survives). */
@Composable
fun isUnavailable(game: Game): Boolean = unavailableReason(game) != null

/** "Not installed" (owned launcher game) or "No emulator" (ROM whose system can't run), else null. */
@Composable
fun unavailableReason(game: Game): String? {
    if (!game.installed) return "Not installed"
    val r = LocalRunnable.current ?: return null
    return if (game.kind == cc.xdan.frontend.model.GameKind.ROM && game.platformId !in r) "No emulator" else null
}

private val greyscale = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) })

/** Box art with a tonal placeholder when no artwork exists. */
@Composable
fun CoverArt(game: Game, modifier: Modifier = Modifier, maxDim: Int = 400, preferWide: Boolean = false) {
    val path = if (preferWide) game.assets.hero ?: game.assets.screenshot ?: game.assets.cover else game.assets.cover ?: game.assets.screenshot
    val img by rememberImage(path, maxDim)
    val reason = unavailableReason(game)
    val unavailable = reason != null
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .then(if (unavailable) Modifier.graphicsLayer { alpha = 0.55f } else Modifier)) {
        val bmp = img
        if (unavailable && bmp != null && maxWidth >= 90.dp) {
            androidx.compose.material3.Surface(Modifier.align(Alignment.TopEnd).padding(8.dp).zIndex(1f), shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.inverseSurface) {
                Text(reason, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1)
            }
        }
        if (bmp != null) {
            Image(bmp, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = if (unavailable) greyscale else null)
        } else if (maxWidth < 90.dp) {
            // Too small for a title: monogram.
            Text(game.title.split(' ').filter { it.firstOrNull()?.isLetterOrDigit() == true }.take(2).joinToString("") { it.first().uppercase() },
                Modifier.align(Alignment.Center), style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary)
        } else {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text(if (unavailable) reason.uppercase() + " · " + Platforms.get(game.platformId).shortName.uppercase() else Platforms.get(game.platformId).shortName.uppercase(),
                    style = MaterialTheme.typography.labelMediumEmphasized, color = if (unavailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                Text(game.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Focus/hover emphasis: spring scale + corner morph. No glow — tonal outline only. */
@Composable
fun Modifier.focusEmphasis(focused: Boolean, baseCorner: Dp = 12.dp, focusedCorner: Dp = 20.dp, scale: Float = 1.06f): Modifier {
    val s by animateFloatAsState(if (focused) scale else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    val corner by animateDpAsState(if (focused) focusedCorner else baseCorner, MaterialTheme.motionScheme.fastSpatialSpec())
    val outline by animateColorAsState(if (focused) MaterialTheme.colorScheme.primary else Color.Transparent, MaterialTheme.motionScheme.fastEffectsSpec())
    val pad by animateDpAsState(if (focused) 3.dp else 0.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    // Nested radii: the content sits [pad] inside the outline, so its corners are smaller by [pad]
    // (same radius would leave a sliver of gap at each corner).
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .border(3.dp, outline, RoundedCornerShape(corner))
        .padding(pad.coerceAtLeast(0.dp))
        .clip(RoundedCornerShape((corner - pad).coerceAtLeast(0.dp)))
}

/**
 * Press feedback: squish quickly while pressed, then spring back with a little overshoot
 * (M3 fast spatial spring). Triggered by a pointer press via [interaction], or — for controller /
 * keyboard confirm — by bumping [pulse] while [active] (the focused item).
 */
@Composable
fun Modifier.pressBounce(pulse: Int = 0, active: Boolean = true, interaction: InteractionSource? = null, depth: Float = 0.9f): Modifier {
    val scale = remember { Animatable(1f) }
    val release = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val pressed = interaction?.collectIsPressedAsState()?.value ?: false
    LaunchedEffect(pressed) {
        if (pressed) scale.animateTo(depth, spring(stiffness = Spring.StiffnessHigh))
        else if (scale.value != 1f) scale.animateTo(1f, release)
    }
    LaunchedEffect(pulse) {
        if (pulse > 0 && active) {
            scale.animateTo(depth, tween(70))
            scale.animateTo(1f, release)
        }
    }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Keyboard shortcut labels that differ per OS. */
object Shortcuts {
    /** Fullscreen: Control-Command-F is the macOS standard (F11 is Show Desktop there); F11 elsewhere. */
    val fullscreen: String = if (HostOs.current == HostOs.MAC) "⌃⌘F" else "F11"
}

/** Bumped by a screen when the controller/keyboard confirms; the focused control bounces. */
val LocalPressPulse = compositionLocalOf { 0 }

/** How long to let a press bounce play before an action that leaves the screen. */
const val PRESS_DELAY_MS = 150L

// ---------------- Controller glyphs ----------------

/** Label/shape for a positional button on a given controller family. */
fun glyphLabel(p: Pad, f: ControllerFamily): String = when (f) {
    ControllerFamily.PLAYSTATION -> when (p) {
        Pad.SOUTH -> "✕"; Pad.EAST -> "○"; Pad.WEST -> "□"; Pad.NORTH -> "△"
        Pad.LB -> "L1"; Pad.RB -> "R1"; Pad.LT -> "L2"; Pad.RT -> "R2"; Pad.SELECT -> "Create"; Pad.START -> "Options"; Pad.GUIDE -> "PS"
        else -> p.name
    }
    ControllerFamily.NINTENDO -> when (p) {
        Pad.SOUTH -> "B"; Pad.EAST -> "A"; Pad.WEST -> "Y"; Pad.NORTH -> "X"
        Pad.LB -> "L"; Pad.RB -> "R"; Pad.LT -> "ZL"; Pad.RT -> "ZR"; Pad.SELECT -> "−"; Pad.START -> "+"; Pad.GUIDE -> "⌂"
        else -> p.name
    }
    ControllerFamily.KEYBOARD -> when (p) {
        Pad.SOUTH -> "Enter"; Pad.EAST -> "Esc"; Pad.WEST -> "F"; Pad.NORTH -> "/"
        Pad.LB -> "Q"; Pad.RB -> "E"; Pad.LT -> "["; Pad.RT -> "]"; Pad.SELECT -> "Shift"; Pad.START -> "Tab"; Pad.GUIDE -> "F1"
        Pad.UP -> "↑"; Pad.DOWN -> "↓"; Pad.LEFT -> "←"; Pad.RIGHT -> "→"
        else -> p.name
    }
    else -> when (p) { // Xbox / Steam / generic
        Pad.SOUTH -> "A"; Pad.EAST -> "B"; Pad.WEST -> "X"; Pad.NORTH -> "Y"
        Pad.LB -> "LB"; Pad.RB -> "RB"; Pad.LT -> "LT"; Pad.RT -> "RT"; Pad.SELECT -> "View"; Pad.START -> "Menu"; Pad.GUIDE -> "Guide"
        else -> p.name
    }
}

@Composable
fun ButtonGlyph(pad: Pad, family: ControllerFamily, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val face = pad in setOf(Pad.SOUTH, Pad.EAST, Pad.WEST, Pad.NORTH)
    val label = glyphLabel(pad, family)
    if (face && family == ControllerFamily.PLAYSTATION) {
        // Draw PlayStation symbols as strokes so they render identically on every OS font.
        Box(modifier.size(26.dp).background(cs.inverseSurface, CircleShape), contentAlignment = Alignment.Center) {
            val color = cs.inverseOnSurface
            Canvas(Modifier.size(12.dp)) {
                val st = Stroke(width = 2.dp.toPx())
                val w = size.width; val h = size.height
                when (pad) {
                    Pad.SOUTH -> { drawLine(color, Offset(0f, 0f), Offset(w, h), st.width); drawLine(color, Offset(w, 0f), Offset(0f, h), st.width) }
                    Pad.EAST -> drawCircle(color, w / 2, style = st)
                    Pad.WEST -> drawRect(color, style = st)
                    else -> drawPath(Path().apply { moveTo(w / 2, 0f); lineTo(w, h); lineTo(0f, h); close() }, color, style = st)
                }
            }
        }
    } else {
        val round = face && family != ControllerFamily.KEYBOARD
        val shape = if (round) CircleShape else MaterialTheme.shapes.extraSmall
        Box(
            modifier.height(26.dp).widthIn(min = 26.dp).background(cs.inverseSurface, shape).padding(horizontal = if (round) 0.dp else 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Long labels (Options, Enter…) use a condensed width instead of shrinking.
            Text(label, color = cs.inverseOnSurface, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium.flex(Axes(wght = 720f, wdth = if (label.length > 2) 78f else 100f, rond = 100f)).copy(fontSize = if (label.length > 2) 12.sp else 13.sp))
        }
    }
}

/** Bottom hint bar: glyph + action label pairs, matching the active controller. */
@Composable
fun HintBar(hints: List<Pair<Pad, String>>, family: ControllerFamily, modifier: Modifier = Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f), shape = MaterialTheme.shapes.extraLarge) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            // A hint with an empty label shares the next hint's label (e.g. LB RB  Tabs).
            val groups = ArrayList<Pair<List<Pad>, String>>(); var pending = ArrayList<Pad>()
            hints.forEach { (pad, label) -> pending += pad; if (label.isNotEmpty()) { groups += pending to label; pending = ArrayList() } }
            groups.forEach { (pads, label) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { pads.forEach { ButtonGlyph(it, family) } }
                    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** Icon for a system/collection: storefronts, computers, handhelds and home consoles read differently. */
fun platformIcon(platformId: String): ImageVector = cc.xdan.frontend.ui.brand.PlatformMarks.forPlatform(platformId) ?: when (platformId) {
    "steam", "epic", "ea", "xbox-pc", "gog", "ubisoft", "amazon", "battlenet", "itch" -> Icons.Outlined.Storefront
    "pc", "lutris", "dos", "msx" -> Icons.Outlined.Computer
    "gb", "gbc", "gba", "nds", "3ds", "psp", "psvita", "ngp", "wonderswan", "lynx", "gamegear", "switch", "switch2" -> Icons.Outlined.Gamepad
    "arcade", "neogeo" -> Icons.Outlined.VideogameAsset
    else -> Icons.Outlined.SportsEsports
}

fun formatPlayTime(seconds: Long): String = when {
    seconds < 60 -> "Never played".takeIf { seconds == 0L } ?: "< 1 min"
    seconds < 3600 -> "${seconds / 60} min"
    else -> "%.1f h".format(seconds / 3600.0)
}

fun formatAgo(ms: Long?): String {
    if (ms == null) return "Never"
    val d = (System.currentTimeMillis() - ms) / 1000
    return when {
        d < 60 -> "Just now"; d < 3600 -> "${d / 60} min ago"; d < 86400 -> "${d / 3600} h ago"
        d < 86400 * 30 -> "${d / 86400} days ago"; else -> java.text.SimpleDateFormat("MMM d, yyyy").format(java.util.Date(ms))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlatformChipLabel(platformId: String) =
    Text(Platforms.get(platformId).shortName, style = MaterialTheme.typography.labelMedium)

/** Wide art for [game] in the chosen style: (path, needsBlur). Blurred prefers Steam's own library_hero_blur.jpg next to the hero. */
fun heroArt(game: Game, blurred: Boolean): Pair<String?, Boolean> {
    val hero = game.assets.hero
    val wide = hero ?: game.assets.screenshot ?: return null to false
    if (!blurred) return wide to false
    val steamBlur = hero?.let { java.io.File(java.io.File(it).parentFile, "library_hero_blur.jpg") }?.takeIf { it.isFile }
    return if (steamBlur != null) steamBlur.path to false else wide to true
}

/** [heroArt] for the current setting. */
@Composable
fun rememberHeroArt(game: Game): Pair<String?, Boolean> {
    val blurred = cc.xdan.frontend.ui.theme.LocalApp.current.settings.state.collectAsState().value.blurredHeroes
    return remember(game.assets, blurred) { heroArt(game, blurred) }
}

fun Modifier.heroBlur(apply: Boolean): Modifier = if (apply) this.blur(24.dp) else this

/** Where [game]'s logo goes on wide art (its own choice → global → Steam default). */
@Composable
fun rememberLogoPin(game: Game): cc.xdan.frontend.model.LogoPin {
    val global = cc.xdan.frontend.ui.theme.LocalApp.current.settings.state.collectAsState().value.logoPin
    return game.effectiveLogoPin(global)
}

fun cc.xdan.frontend.model.LogoPin.alignment(): androidx.compose.ui.Alignment = androidx.compose.ui.BiasAlignment((col - 1).toFloat(), (row - 1).toFloat())

private val ClearLogoPainter = androidx.compose.ui.graphics.painter.ColorPainter(androidx.compose.ui.graphics.Color.Transparent)

/**
 * A game's logo placed on wide art at its anchor, [widthFraction] of the space wide. Growing it keeps the
 * anchor fixed (bottom left grows up and right; centre grows outwards). With no logo, the title stands in.
 * Always the same nodes (images swap, alpha changes) — see ShelfCard.
 */
@Composable
fun PlacedLogo(logo: androidx.compose.ui.graphics.ImageBitmap?, title: String, pin: cc.xdan.frontend.model.LogoPin, widthFraction: Float,
               modifier: Modifier = Modifier, titleStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleLargeEmphasized,
               showTitle: Boolean = true, align: androidx.compose.ui.Alignment? = null, showBounds: Boolean = false) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
        val a = align ?: pin.alignment()
        val w = maxWidth * widthFraction.coerceIn(0.08f, 1f)
        // Editor: outline the logo's area so size changes are visible even when the art is small or missing.
        val bounds = if (showBounds) Modifier.border(2.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f), MaterialTheme.shapes.extraSmall) else Modifier
        androidx.compose.foundation.Image(logo?.let { androidx.compose.ui.graphics.painter.BitmapPainter(it) } ?: ClearLogoPainter, title,
            // A 2:1 box that scales as a whole, so square/tall logos (common on SteamGridDB) grow and shrink too.
            Modifier.align(a).width(w).height((w * 0.5f).coerceAtMost(maxHeight)).then(if (logo != null) bounds else Modifier),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit, alignment = a)
        // No logo: the title stands in, sized to the same width so it grows and shrinks like a logo would.
        val titleSize = with(androidx.compose.ui.platform.LocalDensity.current) {
            (w / (title.length.coerceIn(6, 28) * 0.56f)).coerceIn(12.dp, maxHeight * 0.3f).toSp()
        }
        Text(title, Modifier.align(a).width(w).then(if (logo == null) bounds.padding(6.dp) else Modifier).alpha(if (logo == null && showTitle) 1f else 0f),
            style = titleStyle.copy(fontSize = titleSize, lineHeight = titleSize * 1.1f),
            color = androidx.compose.ui.graphics.Color.White, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = when (pin.col) { 0 -> androidx.compose.ui.text.style.TextAlign.Start; 1 -> androidx.compose.ui.text.style.TextAlign.Center; else -> androidx.compose.ui.text.style.TextAlign.End })
    }
}
