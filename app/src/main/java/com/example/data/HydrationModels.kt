package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class VolumeUnit(val label: String) {
    ML("ml"),
    OZ("oz");

    companion object {
        fun fromRaw(raw: String?): VolumeUnit =
            entries.firstOrNull { it.name == raw } ?: ML
    }
}

enum class WeightUnit(val label: String) {
    KG("kg"),
    LB("lb");

    companion object {
        fun fromRaw(raw: String?): WeightUnit =
            entries.firstOrNull { it.name == raw } ?: KG
    }
}

enum class ActivityLevel(
    val displayName: String,
    val description: String,
    val extraMl: Int
) {
    SEDENTARY("Sedentary", "Mostly sitting or desk work", 0),
    LIGHT("Light", "Light walks, 1–3 days/week", 300),
    MODERATE("Moderate", "Workouts 3–5 days/week", 550),
    ACTIVE("Active", "Daily exercise or active job", 850),
    INTENSE("Intense", "Endurance or heavy training", 1200);

    companion object {
        fun fromRaw(raw: String?): ActivityLevel =
            entries.firstOrNull { it.name == raw } ?: MODERATE
    }
}

enum class WeatherCondition(
    val displayName: String,
    val tempRangeC: String,
    val tempRangeF: String,
    val extraMl: Int
) {
    COOL("Cool", "Under 15°C", "Under 59°F", 0),
    MILD("Mild", "15–22°C", "59–72°F", 150),
    WARM("Warm", "23–30°C", "73–86°F", 400),
    HOT("Hot", "Over 30°C", "Over 86°F", 700);

    companion object {
        fun fromRaw(raw: String?): WeatherCondition =
            entries.firstOrNull { it.name == raw } ?: MILD
    }
}

data class HydrationGoalBreakdown(
    val baseWeightMl: Int,
    val activityMl: Int,
    val weatherMl: Int,
    val humidityMl: Int,
    val totalMl: Int
)

fun calculatePersonalizedGoal(
    weightKg: Int,
    activityLevel: ActivityLevel,
    weatherCondition: WeatherCondition,
    humidOrDryAir: Boolean
): HydrationGoalBreakdown {
    val safeWeight = weightKg.coerceIn(25, 300)
    val base = (((safeWeight * 33f) / 50f).roundToInt() * 50).coerceAtLeast(1000)
    val activity = activityLevel.extraMl
    val weather = weatherCondition.extraMl
    val humidity = if (humidOrDryAir) 150 else 0
    val rawTotal = base + activity + weather + humidity
    val roundedTotal = (((rawTotal / 50f).roundToInt()) * 50).coerceIn(1200, 6000)
    return HydrationGoalBreakdown(
        baseWeightMl = base,
        activityMl = activity,
        weatherMl = weather,
        humidityMl = humidity,
        totalMl = roundedTotal
    )
}

fun kgToLb(kg: Int): Int = (kg * 2.20462).roundToInt()
fun lbToKg(lb: Int): Int = (lb / 2.20462).roundToInt()

enum class BeverageType(val displayName: String, val hydrationFactor: Float) {
    WATER("Water", 1.0f),
    SPARKLING("Sparkling", 1.0f),
    TEA("Herbal Tea", 1.0f),
    ELECTROLYTE("Electrolyte", 1.0f),
    INFUSED("Infused", 1.0f);

    companion object {
        fun fromRaw(raw: String?): BeverageType =
            entries.firstOrNull { it.name == raw } ?: WATER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Hydrator",
    val dailyGoalMl: Long = 2500L,
    val unit: String = VolumeUnit.ML.name,
    val remindersEnabled: Boolean = true,
    val reminderIntervalMinutes: Long = 60L,
    val wakeHour: Long = 8L,
    val wakeMinute: Long = 0L,
    val sleepHour: Long = 22L,
    val sleepMinute: Long = 0L,
    val skipWhenGoalMet: Boolean = true,
    val quickPresetsMl: List<Long> = listOf(150L, 250L, 350L, 500L),
    val weightKg: Long? = null,
    val weightUnit: String? = null,
    val activityLevel: String? = null,
    val weatherCondition: String? = null,
    val humidOrDryAir: Boolean? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val volumeUnit: VolumeUnit
        get() = VolumeUnit.fromRaw(unit)

    val resolvedWeightUnit: WeightUnit
        get() = WeightUnit.fromRaw(weightUnit)

    val resolvedActivityLevel: ActivityLevel
        get() = ActivityLevel.fromRaw(activityLevel)

    val resolvedWeatherCondition: WeatherCondition
        get() = WeatherCondition.fromRaw(weatherCondition)

    val hasPersonalizedMetrics: Boolean
        get() = weightKg != null && activityLevel != null && weatherCondition != null
}

@Keep
@IgnoreExtraProperties
data class HydrationLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amountMl: Long = 0L,
    val beverageType: String = BeverageType.WATER.name,
    val dateKey: String = todayDateKey(),
    val loggedAtMillis: Long = System.currentTimeMillis(),
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val beverage: BeverageType
        get() = BeverageType.fromRaw(beverageType)
}

data class DaySummary(
    val dateKey: String,
    val shortDayLabel: String,
    val dayNumberLabel: String,
    val totalMl: Int,
    val logCount: Int,
    val goalMet: Boolean
)

fun formatVolume(amountMl: Int, unit: VolumeUnit, includeSpace: Boolean = true): String {
    val sep = if (includeSpace) " " else ""
    return when (unit) {
        VolumeUnit.ML -> "${amountMl}${sep}ml"
        VolumeUnit.OZ -> {
            val oz = (amountMl / 29.5735).roundToInt()
            "${oz}${sep}oz"
        }
    }
}

fun formatWeight(weightKg: Int, unit: WeightUnit): String = when (unit) {
    WeightUnit.KG -> "$weightKg kg"
    WeightUnit.LB -> "${kgToLb(weightKg)} lb"
}

fun formatTimeOfDay(hour: Int, minute: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
    }
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
}

fun formatMillisTime(millis: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

fun dateKeyForMillis(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

fun todayDateKey(): String = dateKeyForMillis(System.currentTimeMillis())

fun formatFriendlyDate(dateKey: String): String {
    val today = todayDateKey()
    if (dateKey == today) return "Today"
    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val yesterday = dateKeyForMillis(cal.timeInMillis)
    if (dateKey == yesterday) return "Yesterday"
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        if (parsed != null) {
            SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(parsed)
        } else {
            dateKey
        }
    } catch (_: Exception) {
        dateKey
    }
}

fun mlToOz(ml: Int): Int = (ml / 29.5735).roundToInt()
fun ozToMl(oz: Int): Int = (oz * 29.5735).roundToInt()
