package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassBorderEdge
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.GlassFill
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.MutedCaption
import com.example.ui.theme.PearlCanvas
import com.example.ui.theme.SeafoamMist
import com.example.ui.theme.SkyMist
import com.example.ui.theme.SlateInk
import com.example.ui.theme.VelaAzure
import com.example.ui.theme.VelaIris
import com.example.ui.theme.VelaTeal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Airy pearl-white frosted canvas with subtle radial sky, iris, and seafoam washes.
 */
@Composable
fun FrostedAtmosphere(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PearlCanvas)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SkyMist.copy(alpha = 0.78f), Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.10f),
                        radius = size.maxDimension * 0.62f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(LavenderMist.copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.24f),
                        radius = size.maxDimension * 0.56f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SeafoamMist.copy(alpha = 0.62f), Color.Transparent),
                        center = Offset(size.width * 0.52f, size.height * 0.86f),
                        radius = size.maxDimension * 0.58f
                    )
                )
            },
        content = content
    )
}

/**
 * Translucent frosted glass container with luminous top hairline border.
 */
@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    fillColor: Color = GlassFill,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            GlassBorderLight.copy(alpha = 0.96f),
            GlassBorderEdge.copy(alpha = 0.78f)
        )
    )
    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = VelaAzure),
                        role = Role.Button,
                        onClick = onClick
                    )
                } else Modifier
            ),
        shape = shape,
        color = fillColor,
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, borderBrush)
    ) {
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

enum class OrbVisualMode {
    IDLE,
    WAKE_STANDBY,
    LISTENING,
    PROCESSING,
    SPEAKING,
    SUCCESS,
    ERROR
}

/**
 * Sculptural frosted light orb reacting in real time to microphone RMS amplitude,
 * wake-word standby, AI streaming shimmer, and command confirmation.
 */
@Composable
fun VelaVoiceOrb(
    mode: OrbVisualMode,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 208.dp
) {
    val infinite = rememberInfiniteTransition(label = "orb_transition")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mode == OrbVisualMode.PROCESSING) 2600 else 9000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    OrbVisualMode.LISTENING -> 900
                    OrbVisualMode.SPEAKING -> 1100
                    else -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breathe"
    )

    val normalizedRms = ((rmsLevel + 2f) / 12f).coerceIn(0f, 1f)
    val animatedRms by animateFloatAsState(
        targetValue = if (mode == OrbVisualMode.LISTENING) normalizedRms else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 260f),
        label = "orb_rms"
    )

    val targetScale = when (mode) {
        OrbVisualMode.LISTENING -> 1.04f + animatedRms * 0.14f
        OrbVisualMode.PROCESSING -> 1.02f + breathe * 0.04f
        OrbVisualMode.SPEAKING -> 1.03f + breathe * 0.07f
        OrbVisualMode.SUCCESS -> 1.06f
        OrbVisualMode.WAKE_STANDBY -> 1.0f + breathe * 0.03f
        else -> 1.0f + breathe * 0.025f
    }
    val smoothScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 220f),
        label = "orb_scale"
    )

    val primaryColor = when (mode) {
        OrbVisualMode.SUCCESS -> VelaTeal
        OrbVisualMode.ERROR -> Color(0xFFDC2626)
        OrbVisualMode.PROCESSING -> VelaIris
        else -> VelaAzure
    }
    val secondaryColor = when (mode) {
        OrbVisualMode.SUCCESS -> Color(0xFF2DD4BF)
        OrbVisualMode.ERROR -> Color(0xFFF87171)
        OrbVisualMode.PROCESSING -> VelaAzure
        else -> VelaIris
    }
    val tertiaryColor = when (mode) {
        OrbVisualMode.ERROR -> Color(0xFFFCA5A5)
        else -> VelaTeal
    }

    val desc = when (mode) {
        OrbVisualMode.LISTENING -> "Listening. Tap to stop."
        OrbVisualMode.PROCESSING -> "Thinking. Tap to cancel."
        OrbVisualMode.WAKE_STANDBY -> "Wake word standby active. Tap to speak now."
        OrbVisualMode.SPEAKING -> "Speaking reply. Tap to stop speaking."
        else -> "Tap to speak to Vela"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .semantics { contentDescription = desc }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = size / 2, color = primaryColor),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = (this.size.minDimension / 2f) * 0.62f * smoothScale

            // Outer atmospheric frosted aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = if (mode == OrbVisualMode.LISTENING) 0.28f else 0.16f),
                        secondaryColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = this.size.minDimension * 0.50f
                ),
                center = center,
                radius = this.size.minDimension * 0.50f
            )

            // Reactive outer sound halo ring
            if (mode == OrbVisualMode.LISTENING || mode == OrbVisualMode.WAKE_STANDBY || mode == OrbVisualMode.SPEAKING) {
                val haloRadius = baseRadius * (1.20f + animatedRms * 0.20f + breathe * 0.06f)
                drawCircle(
                    color = primaryColor.copy(alpha = if (mode == OrbVisualMode.LISTENING) 0.28f else 0.15f),
                    radius = haloRadius,
                    center = center,
                    style = Stroke(width = if (mode == OrbVisualMode.LISTENING) 2.5.dp.toPx() else 1.5.dp.toPx())
                )
            }

            // Inner frosted glass body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.96f),
                        Color(0xFFF0F5FD).copy(alpha = 0.90f),
                        SkyMist.copy(alpha = 0.72f)
                    ),
                    center = Offset(center.x - baseRadius * 0.28f, center.y - baseRadius * 0.30f),
                    radius = baseRadius * 1.45f
                ),
                radius = baseRadius,
                center = center
            )

            // Layered flowing iridescent ribbons (Siri-like frosted light geometry)
            rotate(degrees = spin, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.78f),
                            secondaryColor.copy(alpha = 0.55f),
                            tertiaryColor.copy(alpha = 0.65f),
                            Color.White.copy(alpha = 0.3f),
                            primaryColor.copy(alpha = 0.78f)
                        ),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius * 0.84f, center.y - baseRadius * 0.84f),
                    size = androidx.compose.ui.geometry.Size(baseRadius * 1.68f, baseRadius * 1.68f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Counter-rotating soft ribbon
            rotate(degrees = -spin * 0.7f + 42f, pivot = center) {
                val r = baseRadius * (0.68f + animatedRms * 0.08f)
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            tertiaryColor.copy(alpha = 0.58f),
                            primaryColor.copy(alpha = 0.35f),
                            secondaryColor.copy(alpha = 0.58f)
                        )
                    ),
                    startAngle = 15f,
                    sweepAngle = 210f,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Orbiting pearl specular dot for gentle life
            val angleRad = (spin * PI / 180.0).toFloat()
            val dotRadius = baseRadius * 0.84f
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = 4.dp.toPx(),
                center = Offset(
                    center.x + cos(angleRad) * dotRadius,
                    center.y + sin(angleRad) * dotRadius
                )
            )

            // Crisp frosted rim highlight
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        GlassBorderEdge.copy(alpha = 0.6f)
                    ),
                    start = Offset(center.x, center.y - baseRadius),
                    end = Offset(center.x, center.y + baseRadius)
                ),
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        // Center microphone / waveform badge
        val barHeights = remember(breathe, animatedRms, mode) {
            when (mode) {
                OrbVisualMode.LISTENING -> listOf(
                    12f + animatedRms * 18f + breathe * 6f,
                    20f + animatedRms * 26f,
                    16f + animatedRms * 22f + (1f - breathe) * 8f,
                    10f + animatedRms * 14f + breathe * 5f
                )
                OrbVisualMode.SPEAKING -> listOf(
                    10f + breathe * 12f,
                    22f + (1f - breathe) * 14f,
                    14f + breathe * 16f,
                    12f + (1f - breathe) * 10f
                )
                OrbVisualMode.PROCESSING -> listOf(10f, 14f, 14f, 10f)
                else -> listOf(10f, 20f, 26f, 14f)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            barHeights.forEachIndexed { idx, h ->
                val barBrush = Brush.verticalGradient(
                    colors = if (idx % 2 == 0) listOf(primaryColor, secondaryColor)
                    else listOf(secondaryColor, tertiaryColor)
                )
                Box(
                    modifier = Modifier
                        .width(4.5.dp)
                        .height(h.dp)
                        .clip(CircleShape)
                        .background(barBrush)
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    accentColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .border(1.dp, accentColor.copy(alpha = 0.22f), CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = SlateInk
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    FrostedGlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(VelaAzure.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = VelaAzure,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SlateInk,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedCaption,
                textAlign = TextAlign.Center
            )
        }
    }
}
