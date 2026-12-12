package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VolumeUnit
import com.example.data.formatVolume
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SuccessMintContainer
import com.example.ui.theme.WaveDeep
import com.example.ui.theme.WaveHighlight
import com.example.ui.theme.WaveMid
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WaterGauge(
    currentMl: Int,
    goalMl: Int,
    unit: VolumeUnit,
    modifier: Modifier = Modifier
) {
    val rawProgress = if (goalMl > 0) (currentMl.toFloat() / goalMl.toFloat()).coerceIn(0f, 1f) else 0f
    val percent = if (goalMl > 0) ((currentMl.toFloat() / goalMl.toFloat()) * 100f).roundToInt() else 0
    val goalReached = currentMl >= goalMl && goalMl > 0

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "water_fill"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "wave_motion")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val bubbleOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble_rise"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val innerBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val ringStart = if (goalReached) SuccessMint else MaterialTheme.colorScheme.primary
    val ringEnd = if (goalReached) WaveMid else WaveHighlight
    val primaryTextColor = if (animatedProgress > 0.56f) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (animatedProgress > 0.50f) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant

    val a11ySummary = "Hydration progress: ${formatVolume(currentMl, unit)} of ${formatVolume(goalMl, unit)}, $percent percent complete"

    Box(
        modifier = modifier
            .widthIn(max = 264.dp)
            .aspectRatio(1f)
            .semantics { contentDescription = a11ySummary },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = size.minDimension * 0.055f
            val outerPad = strokeWidth / 2f + 4f
            val arcSize = size.minDimension - outerPad * 2f

            // Subtle ambient halo behind the vessel
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (goalReached) SuccessMint else WaveMid).copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )

            // Outer progress track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(outerPad, outerPad),
                size = Size(arcSize, arcSize),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Animated outer progress sweep
            if (animatedProgress > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(ringStart, ringEnd, ringStart),
                        center = center
                    ),
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = Offset(outerPad, outerPad),
                    size = Size(arcSize, arcSize),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Inner glass vessel
            val innerInset = strokeWidth + size.minDimension * 0.055f
            val innerRadius = (size.minDimension / 2f) - innerInset
            val vesselLeft = center.x - innerRadius
            val vesselTop = center.y - innerRadius
            val vesselDiameter = innerRadius * 2f

            val circlePath = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = vesselLeft,
                        top = vesselTop,
                        right = vesselLeft + vesselDiameter,
                        bottom = vesselTop + vesselDiameter
                    )
                )
            }

            // Glass vessel background fill
            drawPath(path = circlePath, color = innerBg)

            // Liquid wave clipped inside circle
            if (animatedProgress > 0.01f) {
                clipPath(circlePath) {
                    val fillFraction = animatedProgress.coerceIn(0.06f, 0.96f)
                    val waterTopY = vesselTop + vesselDiameter * (1f - fillFraction)
                    val waveAmp = vesselDiameter * 0.036f * (1f - (fillFraction - 0.5f).let { it * it } * 1.4f).coerceAtLeast(0.45f)

                    // Back translucent wave
                    val backWave = Path().apply {
                        moveTo(vesselLeft, vesselTop + vesselDiameter + 2f)
                        val steps = 40
                        for (i in 0..steps) {
                            val ratio = i.toFloat() / steps
                            val x = vesselLeft + ratio * vesselDiameter
                            val y = waterTopY - waveAmp * 0.55f +
                                sin((ratio * 2f * PI + wavePhase * 1.0f + 1.8f)).toFloat() * waveAmp * 0.8f
                            lineTo(x, y)
                        }
                        lineTo(vesselLeft + vesselDiameter, vesselTop + vesselDiameter + 2f)
                        close()
                    }
                    drawPath(
                        path = backWave,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                WaveHighlight.copy(alpha = 0.65f),
                                WaveMid.copy(alpha = 0.72f)
                            ),
                            startY = waterTopY - waveAmp,
                            endY = vesselTop + vesselDiameter
                        )
                    )

                    // Front primary wave
                    val frontWave = Path().apply {
                        moveTo(vesselLeft, vesselTop + vesselDiameter + 2f)
                        val steps = 40
                        for (i in 0..steps) {
                            val ratio = i.toFloat() / steps
                            val x = vesselLeft + ratio * vesselDiameter
                            val y = waterTopY +
                                sin((ratio * 2f * PI - wavePhase)).toFloat() * waveAmp
                            lineTo(x, y)
                        }
                        lineTo(vesselLeft + vesselDiameter, vesselTop + vesselDiameter + 2f)
                        close()
                    }
                    drawPath(
                        path = frontWave,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                WaveMid,
                                WaveDeep
                            ),
                            startY = waterTopY - waveAmp,
                            endY = vesselTop + vesselDiameter
                        )
                    )

                    // Subtle rising bubbles
                    val bubbleSeeds = listOf(
                        Triple(0.24f, 0.0f, 0.022f),
                        Triple(0.68f, 0.35f, 0.017f),
                        Triple(0.45f, 0.7f, 0.014f),
                        Triple(0.79f, 0.55f, 0.012f)
                    )
                    bubbleSeeds.forEach { (xFrac, phaseOffset, rFrac) ->
                        val t = (bubbleOffset + phaseOffset) % 1f
                        val bx = vesselLeft + xFrac * vesselDiameter + sin(t * 2f * PI).toFloat() * 4f
                        val by = (vesselTop + vesselDiameter) - t * (vesselDiameter * fillFraction * 0.85f)
                        if (by > waterTopY + 8f) {
                            drawCircle(
                                color = Color.White.copy(alpha = (1f - t) * 0.28f),
                                radius = vesselDiameter * rFrac,
                                center = Offset(bx, by)
                            )
                        }
                    }
                }
            }

            // Crisp specular arc on glass edge
            drawArc(
                color = Color.White.copy(alpha = 0.28f),
                startAngle = 205f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = Offset(vesselLeft + 10f, vesselTop + 10f),
                size = Size(vesselDiameter - 20f, vesselDiameter - 20f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = formatVolume(currentMl, unit),
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = primaryTextColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "of ${formatVolume(goalMl, unit)}",
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryTextColor
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (goalReached) {
                    SuccessMintContainer
                } else if (animatedProgress > 0.48f) {
                    Color.White.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    if (goalReached) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = SuccessMint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.today_goal_met),
                            style = MaterialTheme.typography.labelMedium,
                            color = SuccessMint
                        )
                    } else {
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (animatedProgress > 0.48f) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }
        }
    }
}
