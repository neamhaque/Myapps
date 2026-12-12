package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DaySummary
import com.example.data.VolumeUnit
import com.example.data.formatVolume
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WaveDeep
import com.example.ui.theme.WaveMid
import kotlin.math.max

@Composable
fun WeeklyBarChart(
    summaries: List<DaySummary>,
    dailyGoalMl: Int,
    unit: VolumeUnit,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxVal = max(dailyGoalMl, summaries.maxOfOrNull { it.totalMl } ?: dailyGoalMl)
        .coerceAtLeast(500)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val goalLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val selectedColor = MaterialTheme.colorScheme.primary
    val goalMetColor = SuccessMint
    val defaultBarColor = WaveMid.copy(alpha = 0.72f)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            // Dashed goal threshold line drawn across the full chart width
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(bottom = 8.dp, top = 16.dp)
            ) {
                val goalRatio = (dailyGoalMl.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val goalY = size.height * (1f - goalRatio)
                drawLine(
                    color = goalLineColor,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                summaries.forEach { day ->
                    val isSelected = day.dateKey == selectedDateKey
                    val barFraction = (day.totalMl.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val a11y = "${day.shortDayLabel} ${day.dayNumberLabel}: ${formatVolume(day.totalMl, unit)}"

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 48.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = { onSelectDate(day.dateKey) }
                            )
                            .testTag("chart_bar_${day.dateKey}")
                            .semantics { contentDescription = a11y },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth(0.54f)
                                .fillMaxHeight()
                                .padding(top = 16.dp, bottom = 8.dp)
                        ) {
                            val corner = CornerRadius(size.width / 2f, size.width / 2f)
                            // Background slot
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset.Zero,
                                size = size,
                                cornerRadius = corner
                            )
                            // Filled volume bar
                            if (barFraction > 0.01f) {
                                val barHeight = (size.height * barFraction).coerceAtLeast(size.width * 0.65f)
                                val topY = size.height - barHeight
                                val brush = when {
                                    isSelected -> Brush.verticalGradient(
                                        listOf(WaveMid, selectedColor),
                                        startY = topY,
                                        endY = size.height
                                    )
                                    day.goalMet -> Brush.verticalGradient(
                                        listOf(goalMetColor, WaveDeep),
                                        startY = topY,
                                        endY = size.height
                                    )
                                    else -> Brush.verticalGradient(
                                        listOf(defaultBarColor, defaultBarColor.copy(alpha = 0.9f)),
                                        startY = topY,
                                        endY = size.height
                                    )
                                }
                                drawRoundRect(
                                    brush = brush,
                                    topLeft = Offset(0f, topY),
                                    size = Size(size.width, barHeight),
                                    cornerRadius = corner
                                )
                            }

                            // Tiny celebration dot above goal-met bar
                            if (day.goalMet) {
                                drawCircle(
                                    color = goalMetColor,
                                    radius = 5.dp.toPx().coerceAtMost(size.width * 0.2f),
                                    center = Offset(size.width / 2f, -9.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            summaries.forEach { day ->
                val isSelected = day.dateKey == selectedDateKey
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = day.shortDayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = day.dayNumberLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        }
                    )
                }
            }
        }
    }
}
