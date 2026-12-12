package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivityLevel
import com.example.data.HydrationGoalBreakdown
import com.example.data.UserProfile
import com.example.data.VolumeUnit
import com.example.data.WeatherCondition
import com.example.data.WeightUnit
import com.example.data.calculatePersonalizedGoal
import com.example.data.formatVolume
import com.example.data.formatWeight
import com.example.ui.theme.CoralTertiary
import com.example.ui.theme.OceanPrimary
import com.example.ui.theme.WaveMid
import kotlin.math.roundToInt

private fun activityIcon(level: ActivityLevel): ImageVector = when (level) {
    ActivityLevel.SEDENTARY -> Icons.Rounded.EventSeat
    ActivityLevel.LIGHT -> Icons.Rounded.DirectionsWalk
    ActivityLevel.MODERATE -> Icons.Rounded.DirectionsRun
    ActivityLevel.ACTIVE -> Icons.Rounded.FitnessCenter
    ActivityLevel.INTENSE -> Icons.Rounded.LocalFireDepartment
}

private fun weatherIcon(condition: WeatherCondition): ImageVector = when (condition) {
    WeatherCondition.COOL -> Icons.Rounded.AcUnit
    WeatherCondition.MILD -> Icons.Rounded.WbCloudy
    WeatherCondition.WARM -> Icons.Rounded.Thermostat
    WeatherCondition.HOT -> Icons.Rounded.WbSunny
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalCalculatorSheet(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onApplyGoal: (
        dailyGoalMl: Int,
        weightKg: Int,
        weightUnit: WeightUnit,
        activityLevel: ActivityLevel,
        weatherCondition: WeatherCondition,
        humidOrDryAir: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val volumeUnit = profile.volumeUnit

    var weightUnit by remember(profile.weightUnit) {
        mutableStateOf(profile.resolvedWeightUnit)
    }
    var weightKgFloat by remember(profile.weightKg) {
        mutableFloatStateOf((profile.weightKg?.toFloat() ?: 70f).coerceIn(35f, 160f))
    }
    var activityLevel by remember(profile.activityLevel) {
        mutableStateOf(profile.resolvedActivityLevel)
    }
    var weatherCondition by remember(profile.weatherCondition) {
        mutableStateOf(profile.resolvedWeatherCondition)
    }
    var humidOrDryAir by remember(profile.humidOrDryAir) {
        mutableStateOf(profile.humidOrDryAir ?: false)
    }

    val weightKg = weightKgFloat.roundToInt().coerceIn(35, 160)
    val breakdown = remember(weightKg, activityLevel, weatherCondition, humidOrDryAir) {
        calculatePersonalizedGoal(
            weightKg = weightKg,
            activityLevel = activityLevel,
            weatherCondition = weatherCondition,
            humidOrDryAir = humidOrDryAir
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Title header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.goal_calc_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.goal_calc_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Segmented visual progress ring showing goal composition
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GoalBreakdownRing(
                        breakdown = breakdown,
                        unit = volumeUnit,
                        modifier = Modifier.size(182.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        BreakdownLegendItem(
                            color = OceanPrimary,
                            label = stringResource(R.string.goal_calc_base),
                            value = formatVolume(breakdown.baseWeightMl, volumeUnit, includeSpace = false)
                        )
                        BreakdownLegendItem(
                            color = WaveMid,
                            label = stringResource(R.string.goal_calc_activity_short),
                            value = "+${formatVolume(breakdown.activityMl, volumeUnit, includeSpace = false)}"
                        )
                        BreakdownLegendItem(
                            color = CoralTertiary,
                            label = stringResource(R.string.goal_calc_weather_short),
                            value = "+${formatVolume(breakdown.weatherMl + breakdown.humidityMl, volumeUnit, includeSpace = false)}"
                        )
                    }
                }
            }

            // Body weight section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.goal_calc_weight_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = formatWeight(weightKg, weightUnit),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Slider(
                    value = weightKgFloat,
                    onValueChange = { weightKgFloat = it },
                    valueRange = 35f..160f,
                    modifier = Modifier.testTag("goal_calc_weight_slider")
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = weightUnit == WeightUnit.KG,
                        onClick = { weightUnit = WeightUnit.KG },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("goal_calc_unit_kg")
                    ) {
                        Text("Kilograms (kg)")
                    }
                    SegmentedButton(
                        selected = weightUnit == WeightUnit.LB,
                        onClick = { weightUnit = WeightUnit.LB },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("goal_calc_unit_lb")
                    ) {
                        Text("Pounds (lb)")
                    }
                }
            }

            // Activity level section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.goal_calc_activity_label),
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ActivityLevel.entries.forEach { level ->
                        FilterChip(
                            selected = activityLevel == level,
                            onClick = { activityLevel = level },
                            leadingIcon = {
                                Icon(
                                    imageVector = activityIcon(level),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(level.displayName) },
                            modifier = Modifier.testTag("activity_chip_${level.name}")
                        )
                    }
                }
                Text(
                    text = "${activityLevel.description} (+${formatVolume(activityLevel.extraMl, volumeUnit)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Weather section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.goal_calc_weather_label),
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WeatherCondition.entries.forEach { condition ->
                        FilterChip(
                            selected = weatherCondition == condition,
                            onClick = { weatherCondition = condition },
                            leadingIcon = {
                                Icon(
                                    imageVector = weatherIcon(condition),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                val tempLabel = if (weightUnit == WeightUnit.KG) {
                                    condition.tempRangeC
                                } else {
                                    condition.tempRangeF
                                }
                                Text("${condition.displayName} · $tempLabel")
                            },
                            modifier = Modifier.testTag("weather_chip_${condition.name}")
                        )
                    }
                }

                // Humidity / dry AC toggle
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Air,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.goal_calc_humidity_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${stringResource(R.string.goal_calc_humidity_subtitle)} (+${formatVolume(150, volumeUnit)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = humidOrDryAir,
                            onCheckedChange = { humidOrDryAir = it },
                            modifier = Modifier.testTag("goal_calc_humidity_switch")
                        )
                    }
                }
            }

            // Apply button
            Button(
                onClick = {
                    onApplyGoal(
                        breakdown.totalMl,
                        weightKg,
                        weightUnit,
                        activityLevel,
                        weatherCondition,
                        humidOrDryAir
                    )
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("apply_personalized_goal_button")
            ) {
                Text(
                    text = "${stringResource(R.string.goal_calc_apply)} (${formatVolume(breakdown.totalMl, volumeUnit)})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun GoalBreakdownRing(
    breakdown: HydrationGoalBreakdown,
    unit: VolumeUnit,
    modifier: Modifier = Modifier
) {
    val total = (breakdown.baseWeightMl + breakdown.activityMl + breakdown.weatherMl + breakdown.humidityMl)
        .coerceAtLeast(1)
        .toFloat()

    val baseSweep by animateFloatAsState(
        targetValue = (breakdown.baseWeightMl / total) * 360f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "base_arc"
    )
    val activitySweep by animateFloatAsState(
        targetValue = (breakdown.activityMl / total) * 360f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "activity_arc"
    )
    val weatherSweep by animateFloatAsState(
        targetValue = ((breakdown.weatherMl + breakdown.humidityMl) / total) * 360f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "weather_arc"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = size.minDimension * 0.11f
            val inset = strokeWidth / 2f + 4f
            val arcSize = size.minDimension - inset * 2f

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(arcSize, arcSize),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            var currentAngle = -90f
            val gap = if (activitySweep > 4f || weatherSweep > 4f) 5f else 0f

            if (baseSweep > 2f) {
                drawArc(
                    color = OceanPrimary,
                    startAngle = currentAngle + gap / 2f,
                    sweepAngle = (baseSweep - gap).coerceAtLeast(2f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(arcSize, arcSize),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                currentAngle += baseSweep
            }
            if (activitySweep > 2f) {
                drawArc(
                    color = WaveMid,
                    startAngle = currentAngle + gap / 2f,
                    sweepAngle = (activitySweep - gap).coerceAtLeast(2f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(arcSize, arcSize),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                currentAngle += activitySweep
            }
            if (weatherSweep > 2f) {
                drawArc(
                    color = CoralTertiary,
                    startAngle = currentAngle + gap / 2f,
                    sweepAngle = (weatherSweep - gap).coerceAtLeast(2f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(arcSize, arcSize),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatVolume(breakdown.totalMl, unit),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "recommended / day",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BreakdownLegendItem(
    color: Color,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
