package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.BeverageType
import com.example.data.HydrationDataSource
import com.example.data.HydrationRepository
import com.example.data.LocalHydrationStore
import com.example.data.VolumeUnit
import com.example.reminders.ReminderPrefs
import com.example.reminders.ReminderScheduler
import com.example.ui.screens.CustomDrinkDialog
import com.example.ui.screens.GoalCalculatorSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.TodayScreen
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.collectLatest

private data class NavTab(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_TABS = listOf(
    NavTab(
        destination = AppDestination.TODAY,
        labelRes = R.string.nav_today,
        selectedIcon = Icons.Rounded.WaterDrop,
        unselectedIcon = Icons.Outlined.WaterDrop,
        testTag = "nav_today"
    ),
    NavTab(
        destination = AppDestination.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_history"
    ),
    NavTab(
        destination = AppDestination.REMINDERS,
        labelRes = R.string.nav_reminders,
        selectedIcon = Icons.Rounded.Notifications,
        unselectedIcon = Icons.Outlined.Notifications,
        testTag = "nav_reminders"
    )
)

@Composable
fun DewdropApp(
    currentUserId: String,
    displayName: String,
    accountEmail: String?,
    isGuestMode: Boolean,
    pendingQuickLogMl: Int?,
    onConsumeQuickLog: () -> Unit,
    onSwitchToSignIn: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: HydrationViewModel = viewModel(
        key = "${if (isGuestMode) "guest" else "auth"}_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource: HydrationDataSource = if (isGuestMode) {
                    LocalHydrationStore(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    HydrationRepository(db)
                }
                HydrationViewModel(
                    repository = dataSource,
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    onSyncReminders = { profile, todayTotalMl ->
                        ReminderScheduler.syncAndSchedule(app, profile, todayTotalMl)
                    }
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentDestination by remember { mutableStateOf(AppDestination.TODAY) }
    var showCustomDrinkDialog by remember { mutableStateOf(false) }
    var showGoalCalculatorSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    // Return to Today when pressing system Back from secondary tabs
    BackHandler(enabled = currentDestination != AppDestination.TODAY) {
        currentDestination = AppDestination.TODAY
    }

    // Handle notification quick-log deep-link once authenticated
    LaunchedEffect(pendingQuickLogMl) {
        val ml = pendingQuickLogMl
        if (ml != null && ml >= 10) {
            val unit = (uiState as? UiState.Success)?.data?.profile?.volumeUnit ?: VolumeUnit.ML
            viewModel.addDrink(amountMl = ml, beverageType = BeverageType.WATER, unit = unit)
            onConsumeQuickLog()
        }
    }

    // Collect one-shot events for Snackbars with Undo support
    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is HydrationEvent.DrinkAdded -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Added ${event.formattedAmount}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.deleteDrink(event.log)
                    }
                }
                is HydrationEvent.DrinkDeleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Removed drink entry",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreDrink(event.log)
                    }
                }
                is HydrationEvent.Message -> {
                    snackbarHostState.showSnackbar(
                        message = event.text,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 2.dp
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentDestination == tab.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = tab.destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxHeight(),
                        header = {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.WaterDrop,
                                        contentDescription = stringResource(R.string.app_name),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentDestination == tab.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = tab.destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val state = uiState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Loading your hydration log...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.widthIn(max = 420.dp)
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            when (currentDestination) {
                                AppDestination.TODAY -> TodayScreen(
                                    data = data,
                                    isGuestMode = isGuestMode,
                                    onQuickAdd = { ml ->
                                        viewModel.addDrink(
                                            amountMl = ml,
                                            beverageType = BeverageType.WATER,
                                            unit = data.profile.volumeUnit
                                        )
                                    },
                                    onOpenCustomDrink = { showCustomDrinkDialog = true },
                                    onDeleteLog = { viewModel.deleteDrink(it) },
                                    onSnooze15 = {
                                        val trigger = ReminderScheduler.snoozeMinutes(appContext, 15)
                                        viewModel.notifySnoozedUntil(trigger)
                                    },
                                    onOpenReminders = {
                                        currentDestination = AppDestination.REMINDERS
                                    },
                                    onOpenGoalCalculator = { showGoalCalculatorSheet = true },
                                    onOpenSettings = { showSettingsSheet = true }
                                )

                                AppDestination.HISTORY -> HistoryScreen(
                                    data = data,
                                    selectedDateKey = selectedDateKey,
                                    onSelectDate = { viewModel.selectHistoryDate(it) },
                                    onDeleteLog = { viewModel.deleteDrink(it) }
                                )

                                AppDestination.REMINDERS -> RemindersScreen(
                                    data = data,
                                    onToggleEnabled = { enabled ->
                                        viewModel.updatePreferences(
                                            remindersEnabled = enabled,
                                            confirmationMessage = if (enabled) {
                                                "Reminders turned on"
                                            } else {
                                                "Reminders paused"
                                            }
                                        )
                                    },
                                    onSelectInterval = { mins ->
                                        viewModel.updatePreferences(
                                            reminderIntervalMinutes = mins,
                                            confirmationMessage = "Reminder interval updated"
                                        )
                                    },
                                    onUpdateWakeTime = { h, m ->
                                        viewModel.updatePreferences(
                                            wakeHour = h,
                                            wakeMinute = m,
                                            confirmationMessage = "Wake time saved"
                                        )
                                    },
                                    onUpdateSleepTime = { h, m ->
                                        viewModel.updatePreferences(
                                            sleepHour = h,
                                            sleepMinute = m,
                                            confirmationMessage = "Wind-down time saved"
                                        )
                                    },
                                    onToggleSkipWhenGoalMet = { skip ->
                                        viewModel.updatePreferences(skipWhenGoalMet = skip)
                                    },
                                    onSendTestNotification = {
                                        ReminderScheduler.showReminderNotification(
                                            appContext,
                                            isTest = true
                                        )
                                        viewModel.clearSnoozeOverride()
                                    }
                                )
                            }

                            if (showCustomDrinkDialog) {
                                CustomDrinkDialog(
                                    unit = data.profile.volumeUnit,
                                    onDismiss = { showCustomDrinkDialog = false },
                                    onConfirm = { amountMl, type, note ->
                                        showCustomDrinkDialog = false
                                        viewModel.addDrink(
                                            amountMl = amountMl,
                                            beverageType = type,
                                            note = note,
                                            unit = data.profile.volumeUnit
                                        )
                                    }
                                )
                            }

                            if (showGoalCalculatorSheet) {
                                GoalCalculatorSheet(
                                    profile = data.profile,
                                    onDismiss = { showGoalCalculatorSheet = false },
                                    onApplyGoal = { goalMl, weightKg, weightUnit, activity, weather, humid ->
                                        showGoalCalculatorSheet = false
                                        viewModel.updatePreferences(
                                            dailyGoalMl = goalMl,
                                            weightKg = weightKg,
                                            weightUnit = weightUnit,
                                            activityLevel = activity,
                                            weatherCondition = weather,
                                            humidOrDryAir = humid,
                                            confirmationMessage = "Personalized goal applied"
                                        )
                                    }
                                )
                            }

                            if (showSettingsSheet) {
                                SettingsBottomSheet(
                                    profile = data.profile,
                                    accountEmail = accountEmail,
                                    isGuestMode = isGuestMode,
                                    onDismiss = { showSettingsSheet = false },
                                    onOpenGoalCalculator = { showGoalCalculatorSheet = true },
                                    onSave = { goalMl, unit ->
                                        viewModel.updatePreferences(
                                            dailyGoalMl = goalMl,
                                            unit = unit,
                                            confirmationMessage = "Preferences saved"
                                        )
                                    },
                                    onSwitchToSignIn = {
                                        showSettingsSheet = false
                                        onSwitchToSignIn()
                                    },
                                    onSignOut = {
                                        showSettingsSheet = false
                                        ReminderScheduler.cancel(appContext)
                                        ReminderPrefs.clearAll(appContext)
                                        signOut(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onSignOutComplete = onSignedOut
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
