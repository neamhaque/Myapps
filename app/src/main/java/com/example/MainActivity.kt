package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.data.LocalHydrationStore
import com.example.reminders.ReminderScheduler
import com.example.ui.DewdropApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.DewdropTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var pendingQuickLogMl by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderScheduler.ensureNotificationChannel(this)
        handleQuickLogIntent(intent)

        setContent {
            DewdropTheme {
                AppContent(
                    pendingQuickLogMl = pendingQuickLogMl,
                    onConsumeQuickLog = { pendingQuickLogMl = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleQuickLogIntent(intent)
    }

    private fun handleQuickLogIntent(intent: Intent?) {
        val ml = intent?.getIntExtra(ReminderScheduler.EXTRA_QUICK_LOG_ML, 0) ?: 0
        if (ml >= 10) {
            pendingQuickLogMl = ml
            intent?.removeExtra(ReminderScheduler.EXTRA_QUICK_LOG_ML)
        }
    }
}

@Composable
private fun AppContent(
    pendingQuickLogMl: Int?,
    onConsumeQuickLog: () -> Unit
) {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(LocalHydrationStore.isGuestModeActive(context)) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            currentUser = user
            if (user != null) {
                LocalHydrationStore.setGuestModeActive(context, false)
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    when {
        user != null -> {
            key("auth_${user.uid}") {
                DewdropApp(
                    currentUserId = user.uid,
                    displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Hydrator",
                    accountEmail = user.email,
                    isGuestMode = false,
                    pendingQuickLogMl = pendingQuickLogMl,
                    onConsumeQuickLog = onConsumeQuickLog,
                    onSwitchToSignIn = {},
                    onSignedOut = {
                        currentUser = null
                        LocalHydrationStore.setGuestModeActive(context, false)
                        isGuestMode = false
                    }
                )
            }
        }

        isGuestMode -> {
            key("guest_${LocalHydrationStore.GUEST_USER_ID}") {
                DewdropApp(
                    currentUserId = LocalHydrationStore.GUEST_USER_ID,
                    displayName = "Guest",
                    accountEmail = null,
                    isGuestMode = true,
                    pendingQuickLogMl = pendingQuickLogMl,
                    onConsumeQuickLog = onConsumeQuickLog,
                    onSwitchToSignIn = {
                        LocalHydrationStore.setGuestModeActive(context, false)
                        isGuestMode = false
                    },
                    onSignedOut = {
                        LocalHydrationStore.setGuestModeActive(context, false)
                        isGuestMode = false
                    }
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = {
                    LocalHydrationStore.setGuestModeActive(context, false)
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onSkipSignIn = {
                    LocalHydrationStore.setGuestModeActive(context, true)
                    isGuestMode = true
                }
            )
        }
    }
}
