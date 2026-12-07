package com.example.clamhustel

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.compose.rememberNavController
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.designsystem.network.ConnectivityMonitor
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.feature.study.notifications.StudyReminderConfig
import com.example.clamhustel.navigation.AppNavHost
import com.example.clamhustel.navigation.StartupViewModel
import com.example.clamhustel.ui.theme.AppTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var connectivityMonitor: ConnectivityMonitor

    @Inject
    lateinit var userPreferencesManager: UserPreferencesManager

    @Inject
    lateinit var tokenManager: TokenManager

    private val startupViewModel: StartupViewModel by viewModels()
    private var notificationNonce = 0
    private val studyNotificationRequest = mutableStateOf<Triple<String, String, Int>?>(null)
    private val focusNotificationRequest = mutableStateOf<Pair<String, Int>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        handleStudyNotificationIntent(intent)
        splashScreen.setKeepOnScreenCondition { startupViewModel.isCheckingSession }

        setContent {
            val theme by userPreferencesManager.themeFlow.collectAsState(initial = "system")
            val darkTheme = when (theme) {
                "light" -> false
                "dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            val systemBarStyle = if (darkTheme) {
                SystemBarStyle.dark(Color.Transparent.toArgb())
            } else {
                SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
            }
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = systemBarStyle,
                    navigationBarStyle = systemBarStyle
                )
            }

            AppTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    AppNavHost(
                        navController = navController,
                        connectivityMonitor = connectivityMonitor,
                        tokenManager = tokenManager,
                        startDestination = startupViewModel.startDestination,
                        initialStudyNotification = studyNotificationRequest.value,
                        initialFocusNotification = focusNotificationRequest.value
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleStudyNotificationIntent(intent)
    }

    private fun handleStudyNotificationIntent(intent: Intent?) {
        val focusAction = intent?.getStringExtra(StudyReminderConfig.MAIN_EXTRA_FOCUS_ACTION)
            ?.takeIf { it.isNotBlank() }
        if (focusAction != null) {
            notificationNonce += 1
            focusNotificationRequest.value = focusAction to notificationNonce
            return
        }
        val sessionKey = intent?.getStringExtra(StudyReminderConfig.MAIN_EXTRA_SESSION_KEY)
            ?.takeIf { it.isNotBlank() } ?: return
        val action = intent.getStringExtra(StudyReminderConfig.MAIN_EXTRA_STUDY_ACTION) ?: "open"
        notificationNonce += 1
        studyNotificationRequest.value = Triple(sessionKey, action, notificationNonce)
    }
}
