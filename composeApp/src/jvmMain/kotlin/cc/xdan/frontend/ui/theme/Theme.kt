package cc.xdan.frontend.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.AppController
import cc.xdan.frontend.model.Settings
import cc.xdan.frontend.model.ThemeMode
import com.materialkolor.DynamicMaterialExpressiveTheme
import com.materialkolor.PaletteStyle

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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialFrontendTheme(settings: Settings, artworkSeed: Color?, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    DynamicMaterialExpressiveTheme(
        seedColor = (if (settings.colorFromArtwork) artworkSeed else null) ?: Color(settings.seedColor),
        motionScheme = if (settings.reduceMotion) MotionScheme.standard() else MotionScheme.expressive(),
        isDark = dark,
        isAmoled = settings.themeMode == ThemeMode.AMOLED,
        style = PaletteStyle.TonalSpot,
        shapes = AppShapes,
        typography = remember { flexTypography() },
        animate = true,
        content = content,
    )
}
