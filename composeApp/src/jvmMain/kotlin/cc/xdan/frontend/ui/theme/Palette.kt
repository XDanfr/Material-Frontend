package cc.xdan.frontend.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme

/**
 * Curated vibrant Material 3 Expressive tonal palettes for Material-Frontend.
 * Existing seed hex values are preserved so saved user preferences map cleanly.
 */
data class CuratedPalette(
    val id: String,
    val name: String,
    val seedArgb: Long,
    val tagline: String,
)

val curatedPalettes: List<CuratedPalette> = listOf(
    CuratedPalette("arcade-violet", "Arcade Violet", 0xFF6750A4, "Signature violet with magenta-rose accents"),
    CuratedPalette("teal-horizon", "Teal Horizon", 0xFF006A6A, "Cool oceanic teal with aqua highlights"),
    CuratedPalette("hyper-violet", "Hyper Violet", 0xFF8A4FFF, "Electric neon lavender & coral pop"),
    CuratedPalette("crimson-rush", "Crimson Rush", 0xFFB3261E, "Arcade cabinet crimson & warm amber"),
    CuratedPalette("emerald-quest", "Emerald Quest", 0xFF386A20, "Lush adventure green with mint highlights"),
    CuratedPalette("amber-gold", "Amber Gold", 0xFFE8A33D, "Golden cartridge warmth & terracotta"),
    CuratedPalette("cobalt-pulse", "Cobalt Pulse", 0xFF0061A4, "Deep console cobalt & cyan energy"),
    CuratedPalette("cyber-rose", "Cyber Rose", 0xFFC2185B, "Vibrant arcade rose & violet depth"),
)

/** Build a rich M3E ColorScheme from a seed colour with vibrant tonal stepping. */
fun buildExpressiveColorScheme(
    seedColor: Color,
    isDark: Boolean,
    isAmoled: Boolean = false,
    vibrant: Boolean = true,
): ColorScheme = dynamicColorScheme(
    seedColor = seedColor,
    isDark = isDark,
    isAmoled = isAmoled,
    style = if (vibrant) PaletteStyle.Expressive else PaletteStyle.TonalSpot,
)

/** WCAG 2.1 relative contrast ratio between two opaque colours (1.0 .. 21.0). */
fun colourContrast(a: Color, b: Color): Float {
    val l1 = maxOf(a.luminance(), b.luminance())
    val l2 = minOf(a.luminance(), b.luminance())
    return (l1 + 0.05f) / (l2 + 0.05f)
}

/** True when [foreground] and [background] satisfy the minimum WCAG contrast ratio. */
fun meetsContrast(foreground: Color, background: Color, minRatio: Float = 4.5f): Boolean =
    colourContrast(foreground, background) >= minRatio

/**
 * Ensures an extracted artwork accent has enough saturation/chroma to look lively rather than
 * muddy grey; if the colour is nearly achromatic, nudges saturation gently while preserving hue.
 */
fun enlivenArtworkSeed(color: Color): Color {
    val r = color.red; val g = color.green; val b = color.blue
    val max = maxOf(r, g, b); val min = minOf(r, g, b)
    val delta = max - min
    if (delta >= 0.22f && max in 0.25f..0.92f) return color
    // Compute HSV
    val h = when {
        delta < 1e-4f -> 265f // fallback to brand violet hue if completely greyscale
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = (if (max == 0f) 0f else delta / max).coerceIn(0.45f, 0.78f)
    val v = max.coerceIn(0.55f, 0.86f)
    return Color.hsv(h, s, v)
}
