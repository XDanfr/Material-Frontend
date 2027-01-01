package cc.xdan.frontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.ui.theme.Axes
import cc.xdan.frontend.ui.theme.ExpressiveShapes
import cc.xdan.frontend.ui.theme.FrontendMotion
import cc.xdan.frontend.ui.theme.LocalMotionFeel
import cc.xdan.frontend.ui.theme.MotionFeel
import cc.xdan.frontend.ui.theme.flex
import kotlinx.coroutines.delay

const val DEFAULT_FEEDBACK_DURATION_MS = 2600L

private val FeedbackPillShape = RoundedCornerShape(percent = 50)

enum class FeedbackTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    WARNING,
}

@Immutable
data class FeedbackMessage(
    val id: Long,
    val text: String,
    val icon: ImageVector = Icons.Rounded.Info,
    val tone: FeedbackTone = FeedbackTone.PRIMARY,
    val durationMs: Long = DEFAULT_FEEDBACK_DURATION_MS,
) {
    companion object {
        private var counter = 0L

        fun fromToast(raw: String): FeedbackMessage {
            val lower = raw.lowercase()
            val (icon, tone) = when {
                "surprise" in lower -> Icons.Rounded.AutoAwesome to FeedbackTone.TERTIARY
                "favourite" in lower || "favorite" in lower -> Icons.Rounded.Favorite to FeedbackTone.PRIMARY
                "collection" in lower -> Icons.Rounded.Folder to FeedbackTone.SECONDARY
                "deleted" in lower || "removed" in lower -> Icons.Rounded.DeleteOutline to FeedbackTone.WARNING
                "error" in lower || "failed" in lower || "couldn't" in lower || "no " in lower -> Icons.Rounded.WarningAmber to FeedbackTone.WARNING
                "palette" in lower || "theme" in lower -> Icons.Rounded.Palette to FeedbackTone.PRIMARY
                "rescan" in lower || "refresh" in lower || "synced" in lower -> Icons.Rounded.Refresh to FeedbackTone.TERTIARY
                else -> Icons.Rounded.Check to FeedbackTone.PRIMARY
            }
            return FeedbackMessage(id = ++counter, text = raw, icon = icon, tone = tone)
        }
    }
}

/**
 * Hearth-parity M3 Expressive floating status pill:
 * - Fast spatial spring slide-in + organic `ExpressiveShapes` icon badge
 * - Auto-dismisses after [FeedbackMessage.durationMs]
 * - Reduced-motion safe (replaces spring slide/scale with instant fade)
 */
@Composable
fun ExpressiveFeedbackPill(
    message: FeedbackMessage?,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val feel = LocalMotionFeel.current
    val reduced = feel == MotionFeel.CALM

    // Retain last non-null content during exit animation so text never snaps blank mid-fade.
    var rendered by remember { mutableStateOf(message) }
    if (message != null) rendered = message

    LaunchedEffect(message?.id) {
        val current = message ?: return@LaunchedEffect
        delay(current.durationMs)
        onDismiss(current.id)
    }

    val enter = if (reduced) {
        fadeIn(FrontendMotion.effects())
    } else {
        fadeIn(FrontendMotion.effects()) +
            slideInVertically(FrontendMotion.fastSpatial(feel)) { it } +
            scaleIn(FrontendMotion.fastSpatial(feel), initialScale = 0.92f)
    }
    val exit = if (reduced) {
        fadeOut(FrontendMotion.effects())
    } else {
        fadeOut(FrontendMotion.exit()) +
            slideOutVertically(FrontendMotion.exit()) { it / 2 }
    }

    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = enter,
        exit = exit,
    ) {
        val active = rendered ?: return@AnimatedVisibility
        val (badgeBg, badgeFg, accent) = when (active.tone) {
            FeedbackTone.PRIMARY -> Triple(cs.primary, cs.onPrimary, cs.primary)
            FeedbackTone.SECONDARY -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, cs.secondary)
            FeedbackTone.TERTIARY -> Triple(cs.tertiary, cs.onTertiary, cs.tertiary)
            FeedbackTone.WARNING -> Triple(cs.errorContainer, cs.onErrorContainer, cs.error)
        }
        val pillBg = lerp(cs.surfaceContainerHighest, accent, 0.16f)
        val badgeShape: Shape = when (active.tone) {
            FeedbackTone.PRIMARY -> ExpressiveShapes.Cookie7
            FeedbackTone.SECONDARY -> ExpressiveShapes.Clover4
            FeedbackTone.TERTIARY -> ExpressiveShapes.SoftBurst
            FeedbackTone.WARNING -> ExpressiveShapes.Cookie9
        }

        Surface(
            modifier = Modifier
                .widthIn(min = 220.dp, max = 560.dp)
                .border(1.5.dp, accent.copy(alpha = 0.42f), FeedbackPillShape),
            shape = FeedbackPillShape,
            color = pillBg,
            tonalElevation = 10.dp,
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveShapeBadge(
                    icon = active.icon,
                    contentDescription = null,
                    shape = badgeShape,
                    containerColor = badgeBg,
                    contentColor = badgeFg,
                    size = 34.dp,
                    iconSize = 18.dp,
                )
                Text(
                    text = active.text,
                    style = MaterialTheme.typography.titleSmall.flex(
                        Axes(wght = 700f, wdth = 102f, rond = 100f),
                    ),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
