package com.example.data

import kotlinx.coroutines.flow.Flow

interface HydrationDataSource {
    fun observeProfile(userId: String): Flow<UserProfile?>
    fun observeLogs(userId: String): Flow<List<HydrationLog>>
    suspend fun ensureProfileExists(userId: String, initialDisplayName: String): Result<Unit>
    suspend fun updateProfile(
        userId: String,
        displayName: String? = null,
        dailyGoalMl: Int? = null,
        unit: VolumeUnit? = null,
        remindersEnabled: Boolean? = null,
        reminderIntervalMinutes: Int? = null,
        wakeHour: Int? = null,
        wakeMinute: Int? = null,
        sleepHour: Int? = null,
        sleepMinute: Int? = null,
        skipWhenGoalMet: Boolean? = null,
        quickPresetsMl: List<Int>? = null,
        weightKg: Int? = null,
        weightUnit: WeightUnit? = null,
        activityLevel: ActivityLevel? = null,
        weatherCondition: WeatherCondition? = null,
        humidOrDryAir: Boolean? = null
    ): Result<Unit>

    suspend fun addLog(
        userId: String,
        amountMl: Int,
        beverageType: BeverageType = BeverageType.WATER,
        note: String? = null,
        loggedAtMillis: Long = System.currentTimeMillis()
    ): Result<HydrationLog>

    suspend fun deleteLog(userId: String, logId: String): Result<Unit>
    suspend fun restoreLog(userId: String, log: HydrationLog): Result<Unit>
}
