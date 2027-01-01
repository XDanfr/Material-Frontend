package cc.xdan.frontend.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/**
 * Full 10-step Material 3 Expressive corner scale plus optical nested radii,
 * segmented container groups, connected pill button groups, and cached abstract shapes.
 */
object FrontendShapes {
    val CornerNone: Dp = 0.dp
    val CornerExtraSmall: Dp = 4.dp
    val CornerSmall: Dp = 8.dp
    val CornerMedium: Dp = 12.dp
    val CornerLarge: Dp = 16.dp
    val CornerLargeIncreased: Dp = 20.dp
    val CornerExtraLarge: Dp = 28.dp
    val CornerExtraLargeIncreased: Dp = 32.dp
    val CornerExtraExtraLarge: Dp = 48.dp

    /** Mandatory optical roundness for nested rounded containers: inner = outer - padding. */
    fun nestedRadius(outer: Dp, padding: Dp, min: Dp = CornerSmall): Dp =
        (outer - padding).coerceAtLeast(min)

    /**
     * Corner shape for rows inside a vertically stacked segmented card group
     * (settings panels, metadata blocks, shortcuts cards).
     * Outer ends get [outer] (default 26.dp) while interior seams tighten to [inner] (default 6.dp).
     */
    fun segmentedItemShape(
        index: Int,
        count: Int,
        outer: Dp = 26.dp,
        inner: Dp = 6.dp,
    ): RoundedCornerShape = when {
        count <= 1 -> RoundedCornerShape(outer)
        index <= 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index >= count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }

    /** Target corner radii for a connected horizontal button group segment. */
    data class SegmentCorners(
        val topStart: Dp,
        val topEnd: Dp,
        val bottomEnd: Dp,
        val bottomStart: Dp,
    )

    /**
     * Selected segment morphs into a full pill ([outer]); unselected outer ends keep [outer]
     * on their outer edge and tighten to [inner] on interior seams.
     */
    fun connectedSegmentCorners(
        index: Int,
        count: Int,
        selected: Boolean,
        outer: Dp = 28.dp,
        inner: Dp = 6.dp,
    ): SegmentCorners = when {
        selected || count <= 1 -> SegmentCorners(outer, outer, outer, outer)
        index <= 0 -> SegmentCorners(outer, inner, inner, outer)
        index >= count - 1 -> SegmentCorners(inner, outer, outer, inner)
        else -> SegmentCorners(inner, inner, inner, inner)
    }
}

/**
 * Cached decorative Material 3 Expressive polygon shapes (zero polygon re-normalisation per frame).
 * Use exclusively for decorative badges, platform emblems, hero accents, and empty-state art —
 * never on text-heavy containers.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object ExpressiveShapes {
    private class CachedPolygonShape(polygon: RoundedPolygon) : Shape {
        // Pre-compute unit [0..1] Path once; createOutline scales a lightweight copy.
        private val unitPath: Path = run {
            val norm = polygon.normalized()
            Morph(norm, norm).toPath(0f, Path())
        }

        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
            val scaled = Path().apply {
                addPath(unitPath)
                transform(Matrix().apply { scale(size.width, size.height) })
            }
            return Outline.Generic(scaled)
        }
    }

    val Cookie7: Shape by lazy { CachedPolygonShape(MaterialShapes.Cookie7Sided) }
    val Cookie9: Shape by lazy { CachedPolygonShape(MaterialShapes.Cookie9Sided) }
    val Clover4: Shape by lazy { CachedPolygonShape(MaterialShapes.Clover4Leaf) }
    val Sunny: Shape by lazy { CachedPolygonShape(MaterialShapes.Sunny) }
    val SoftBurst: Shape by lazy { CachedPolygonShape(MaterialShapes.SoftBurst) }
    val Gem: Shape by lazy { CachedPolygonShape(MaterialShapes.Gem) }
    val Pill: Shape by lazy { CachedPolygonShape(MaterialShapes.Pill) }
    val Arch: Shape by lazy { CachedPolygonShape(MaterialShapes.Arch) }
}
