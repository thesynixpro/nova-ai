package com.novaai.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.novaai.ui.theme.NovaBlue
import com.novaai.ui.theme.NovaBorder
import com.novaai.ui.theme.NovaCyan
import com.novaai.ui.theme.NovaPurple
import com.novaai.ui.theme.NovaSurfaceGlass

/**
 * Frosted panel used across NOVA: translucent surface, hairline border,
 * rounded corners and a subtle top gradient sheen.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 18,
    borderColor: Color = NovaBorder,
    tint: Color = Color.White.copy(alpha = 0.02f),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(NovaSurfaceGlass)
            .background(
                Brush.verticalGradient(
                    0f to tint,
                    0.12f to Color.Transparent,
                    1f to Color.Transparent,
                ),
            )
            .border(1.dp, borderColor.copy(alpha = 0.6f), RoundedCornerShape(cornerRadius.dp)),
    ) { content() }
}

/**
 * Slowly drifting neon gradient - used behind the logo and header areas.
 * Cheap (single animated float) and disabled-friendly via [reduced].
 */
@Composable
fun AnimatedGradient(
    modifier: Modifier = Modifier,
    reduced: Boolean = false,
    colors: List<Color> = listOf(NovaPurple, NovaBlue, NovaCyan),
    alpha: Float = 0.9f,
) {
    val transition = rememberInfiniteTransition(label = "novaGradient")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reduced) 0 else 9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "drift",
    )
    val start = drift * 1200f
    Box(
        modifier = modifier.graphicsLayer { alpha = alpha }.background(
            Brush.linearGradient(
                colors = colors,
                start = Offset(start, 0f),
                end = Offset(start + 1400f, 900f),
            ),
        ),
    )
}

/** Breathing dots used for the "agent thinking" indicator. */
@Composable
fun ThinkingDots(
    modifier: Modifier = Modifier,
    reduced: Boolean = false,
    color: Color = NovaPurple,
    dotCount: Int = 3,
) {
    val transition = rememberInfiniteTransition(label = "dots")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (reduced) 0 else 700), RepeatMode.Restart),
        label = "dotProgress",
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until dotCount) {
            val phase = ((i.toFloat() / dotCount) + progress) % 1f
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        val s = if (reduced) 1f else 0.55f + 0.45f * phase
                        scaleX = s
                        scaleY = s
                        alpha = if (reduced) 1f else 0.35f + 0.65f * phase
                    }
                    .clip(RoundedCornerShape(50))
                    .background(color),
            )
        }
    }
}
