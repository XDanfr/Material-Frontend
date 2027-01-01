package cc.xdan.frontend

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.ui.theme.FrontendShapes
import cc.xdan.frontend.ui.theme.buildExpressiveColorScheme
import cc.xdan.frontend.ui.theme.colourContrast
import cc.xdan.frontend.ui.theme.curatedPalettes
import cc.xdan.frontend.ui.theme.enlivenArtworkSeed
import cc.xdan.frontend.ui.theme.meetsContrast
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Verifies every curated M3E palette meets WCAG contrast and shape tokens follow M3E math. */
class PaletteAndDesignTest {
    @Test fun curatedPalettesMeetWcagContrastInAllModes() {
        assertTrue(curatedPalettes.size >= 8, "Should provide at least 8 curated M3E palettes")
        for (palette in curatedPalettes) {
            for (dark in listOf(false, true)) {
                for (vibrant in listOf(true, false)) {
                    val scheme = buildExpressiveColorScheme(
                        seedColor = Color(palette.seedArgb),
                        isDark = dark,
                        isAmoled = false,
                        vibrant = vibrant,
                    )
                    val tag = "${palette.name} (dark=$dark, vibrant=$vibrant)"
                    assertTrue(
                        meetsContrast(scheme.onSurface, scheme.surface, 4.5f),
                        "$tag: onSurface/surface contrast was ${colourContrast(scheme.onSurface, scheme.surface)}",
                    )
                    assertTrue(
                        meetsContrast(scheme.onPrimary, scheme.primary, 4.5f),
                        "$tag: onPrimary/primary contrast was ${colourContrast(scheme.onPrimary, scheme.primary)}",
                    )
                    assertTrue(
                        meetsContrast(scheme.onPrimaryContainer, scheme.primaryContainer, 4.5f),
                        "$tag: onPrimaryContainer/primaryContainer contrast was ${colourContrast(scheme.onPrimaryContainer, scheme.primaryContainer)}",
                    )
                    assertTrue(
                        meetsContrast(scheme.onSecondaryContainer, scheme.secondaryContainer, 4.5f),
                        "$tag: onSecondaryContainer/secondaryContainer contrast was ${colourContrast(scheme.onSecondaryContainer, scheme.secondaryContainer)}",
                    )
                    assertTrue(
                        meetsContrast(scheme.onTertiaryContainer, scheme.tertiaryContainer, 4.5f),
                        "$tag: onTertiaryContainer/tertiaryContainer contrast was ${colourContrast(scheme.onTertiaryContainer, scheme.tertiaryContainer)}",
                    )
                }
            }
        }
    }

    @Test fun enlivenArtworkSeedBoostsGreyscaleAndKeepsVibrant() {
        val grey = Color(0xFF777777)
        val enlivened = enlivenArtworkSeed(grey)
        val spread = maxOf(enlivened.red, enlivened.green, enlivened.blue) - minOf(enlivened.red, enlivened.green, enlivened.blue)
        assertTrue(spread >= 0.2f, "Greyscale seed should gain chroma so UI doesn't wash out, got spread=$spread")

        val vibrant = Color(0xFF2E7D32)
        assertEquals(vibrant, enlivenArtworkSeed(vibrant), "Already vibrant artwork colour should stay untouched")
    }

    @Test fun opticalNestedRadiiAndSegmentedGeometry() {
        assertEquals(20.dp, FrontendShapes.nestedRadius(outer = 28.dp, padding = 8.dp))
        assertEquals(8.dp, FrontendShapes.nestedRadius(outer = 12.dp, padding = 10.dp), "Should clamp at CornerSmall (8dp)")

        val selected = FrontendShapes.connectedSegmentCorners(index = 1, count = 3, selected = true, outer = 28.dp, inner = 6.dp)
        assertEquals(FrontendShapes.SegmentCorners(28.dp, 28.dp, 28.dp, 28.dp), selected, "Selected segment morphs to full pill")

        val firstUnselected = FrontendShapes.connectedSegmentCorners(index = 0, count = 3, selected = false, outer = 28.dp, inner = 6.dp)
        assertEquals(FrontendShapes.SegmentCorners(28.dp, 6.dp, 6.dp, 28.dp), firstUnselected)

        val middleUnselected = FrontendShapes.connectedSegmentCorners(index = 1, count = 3, selected = false, outer = 28.dp, inner = 6.dp)
        assertEquals(FrontendShapes.SegmentCorners(6.dp, 6.dp, 6.dp, 6.dp), middleUnselected)

        val lastUnselected = FrontendShapes.connectedSegmentCorners(index = 2, count = 3, selected = false, outer = 28.dp, inner = 6.dp)
        assertEquals(FrontendShapes.SegmentCorners(6.dp, 28.dp, 28.dp, 6.dp), lastUnselected)
    }
}
