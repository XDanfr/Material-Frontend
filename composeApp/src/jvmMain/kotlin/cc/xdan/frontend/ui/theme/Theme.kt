package cc.xdan.frontend.ui.theme

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.AppController
import cc.xdan.frontend.model.Settings
import cc.xdan.frontend.model.ThemeMode

val LocalApp = staticCompositionLocalOf<AppController> { error("No AppController") }

/** Seed colour picked from the focused game's artwork (null = user seed). */
val LocalArtworkSeed = compositionLocalOf<MutableState<Color?>> { error("No seed state") }

/** Shared shape scale matching Material 3 Expressive corner radii across the app. */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Shared spacing scale for consistent padding and gaps. */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

val LocalIsDarkTheme = compositionLocalOf { false }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialFrontendTheme(settings: Settings, artworkSeed: Color?, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val feel = if (settings.reduceMotion) MotionFeel.CALM else MotionFeel.EXPRESSIVE
    val activeSeed = (if (settings.colorFromArtwork) artworkSeed?.let(::enlivenArtworkSeed) else null)
        ?: Color(settings.seedColor)
    val amoled = settings.themeMode == ThemeMode.AMOLED
    val targetScheme = remember(activeSeed, dark, amoled, settings.vibrantPalette) {
        buildExpressiveColorScheme(
            seedColor = activeSeed,
            isDark = dark,
            isAmoled = amoled,
            vibrant = settings.vibrantPalette,
        )
    }
    val shapes = remember(feel) {
        if (feel == MotionFeel.EXPRESSIVE) {
            Shapes(
                extraSmall = RoundedCornerShape(FrontendShapes.CornerSmall),
                small = RoundedCornerShape(FrontendShapes.CornerMedium),
                medium = RoundedCornerShape(FrontendShapes.CornerLargeIncreased),
                large = RoundedCornerShape(FrontendShapes.CornerExtraLarge),
                extraLarge = RoundedCornerShape(FrontendShapes.CornerExtraLargeIncreased),
            )
        } else {
            AppShapes
        }
    }
    CompositionLocalProvider(
        LocalMotionFeel provides feel,
        LocalIsDarkTheme provides dark,
    ) {
        MaterialExpressiveTheme(
            colorScheme = animateFrontendColorScheme(targetScheme),
            motionScheme = if (feel == MotionFeel.EXPRESSIVE) MotionScheme.expressive() else MotionScheme.standard(),
            typography = remember { flexTypography() },
            shapes = shapes,
            content = content,
        )
    }
}

/**
 * Animates every Material 3 colour role with the official M3E effects spring
 * (dampingRatio = 1.0, stiffness = 1600) so dynamic artwork tinting and palette switches
 * glide smoothly with zero overshoot.
 */
@Composable
private fun animateFrontendColorScheme(target: ColorScheme): ColorScheme {
    val transition = updateTransition(targetState = target, label = "MaterialFrontendTheme")
    @Composable
    fun c(label: String, pick: @Composable (ColorScheme) -> Color): Color =
        transition.animateColor(
            transitionSpec = { spring(dampingRatio = 1f, stiffness = 1600f) },
            label = label,
            targetValueByState = pick,
        ).value

    return target.copy(
        primary = c("primary") { it.primary },
        onPrimary = c("onPrimary") { it.onPrimary },
        primaryContainer = c("primaryContainer") { it.primaryContainer },
        onPrimaryContainer = c("onPrimaryContainer") { it.onPrimaryContainer },
        inversePrimary = c("inversePrimary") { it.inversePrimary },
        secondary = c("secondary") { it.secondary },
        onSecondary = c("onSecondary") { it.onSecondary },
        secondaryContainer = c("secondaryContainer") { it.secondaryContainer },
        onSecondaryContainer = c("onSecondaryContainer") { it.onSecondaryContainer },
        tertiary = c("tertiary") { it.tertiary },
        onTertiary = c("onTertiary") { it.onTertiary },
        tertiaryContainer = c("tertiaryContainer") { it.tertiaryContainer },
        onTertiaryContainer = c("onTertiaryContainer") { it.onTertiaryContainer },
        background = c("background") { it.background },
        onBackground = c("onBackground") { it.onBackground },
        surface = c("surface") { it.surface },
        onSurface = c("onSurface") { it.onSurface },
        surfaceVariant = c("surfaceVariant") { it.surfaceVariant },
        onSurfaceVariant = c("onSurfaceVariant") { it.onSurfaceVariant },
        surfaceTint = c("surfaceTint") { it.surfaceTint },
        inverseSurface = c("inverseSurface") { it.inverseSurface },
        inverseOnSurface = c("inverseOnSurface") { it.inverseOnSurface },
        error = c("error") { it.error },
        onError = c("onError") { it.onError },
        errorContainer = c("errorContainer") { it.errorContainer },
        onErrorContainer = c("onErrorContainer") { it.onErrorContainer },
        outline = c("outline") { it.outline },
        outlineVariant = c("outlineVariant") { it.outlineVariant },
        scrim = c("scrim") { it.scrim },
        surfaceBright = c("surfaceBright") { it.surfaceBright },
        surfaceDim = c("surfaceDim") { it.surfaceDim },
        surfaceContainerLowest = c("surfaceContainerLowest") { it.surfaceContainerLowest },
        surfaceContainerLow = c("surfaceContainerLow") { it.surfaceContainerLow },
        surfaceContainer = c("surfaceContainer") { it.surfaceContainer },
        surfaceContainerHigh = c("surfaceContainerHigh") { it.surfaceContainerHigh },
        surfaceContainerHighest = c("surfaceContainerHighest") { it.surfaceContainerHighest },
        primaryFixed = c("primaryFixed") { it.primaryFixed },
        primaryFixedDim = c("primaryFixedDim") { it.primaryFixedDim },
        onPrimaryFixed = c("onPrimaryFixed") { it.onPrimaryFixed },
        onPrimaryFixedVariant = c("onPrimaryFixedVariant") { it.onPrimaryFixedVariant },
        secondaryFixed = c("secondaryFixed") { it.secondaryFixed },
        secondaryFixedDim = c("secondaryFixedDim") { it.secondaryFixedDim },
        onSecondaryFixed = c("onSecondaryFixed") { it.onSecondaryFixed },
        onSecondaryFixedVariant = c("onSecondaryFixedVariant") { it.onSecondaryFixedVariant },
        tertiaryFixed = c("tertiaryFixed") { it.tertiaryFixed },
        tertiaryFixedDim = c("tertiaryFixedDim") { it.tertiaryFixedDim },
        onTertiaryFixed = c("onTertiaryFixed") { it.onTertiaryFixed },
        onTertiaryFixedVariant = c("onTertiaryFixedVariant") { it.onTertiaryFixedVariant },
    )
}
