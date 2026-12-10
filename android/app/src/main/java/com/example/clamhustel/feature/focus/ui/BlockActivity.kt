package com.example.clamhustel.feature.focus.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.clamhustel.MainActivity
import com.example.clamhustel.R
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.domain.FocusSessionState
import com.example.clamhustel.feature.focus.domain.loadFocusThemes
import com.example.clamhustel.ui.theme.AppTheme
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class BlockActivity : ComponentActivity() {
    @Inject lateinit var userPreferencesManager: UserPreferencesManager
    @Inject lateinit var focusSessionManager: FocusSessionManager

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "BLOCKED_PACKAGE"
        const val EXTRA_BLOCKED_LABEL = "BLOCKED_LABEL"
        const val EXTRA_TASK_NAME = "TASK_NAME"
        const val EXTRA_TIME_LEFT_SEC = "TIME_LEFT_SEC"
    }

    private val blockedPkgState = mutableStateOf("unknown")
    private val blockedLabelState = mutableStateOf("")
    private val fallbackTaskState = mutableStateOf("")
    private val fallbackTimeSecState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyIntentExtras(intent)

        setContent {
            val theme by userPreferencesManager.themeFlow.collectAsState(initial = "system")
            val focusThemeId by userPreferencesManager.focusThemeFlow.collectAsState(initial = "default")
            val sessionState by focusSessionManager.stateFlow.collectAsState()
            val focusThemes = remember { loadFocusThemes(this@BlockActivity) }
            val focusTheme = focusThemes.find { it.id == focusThemeId } ?: focusThemes.first()
            val darkTheme = when (theme) {
                "light" -> false
                "dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            // Close block screen automatically and return user to normal once timer ends/pauses/breaks
            LaunchedEffect(sessionState.state, sessionState.pomodoroPhase) {
                if (!focusSessionManager.isBlockingActive()) {
                    finish()
                }
            }

            val returnToCalmWeek: () -> Unit = {
                if (focusSessionManager.isBlockingActive()) {
                    startActivity(
                        Intent(this@BlockActivity, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                    )
                }
                finish()
            }

            BackHandler(enabled = true) {
                returnToCalmWeek()
            }

            val displayTask = sessionState.taskName.ifBlank { fallbackTaskState.value }
            val displayRemaining = if (sessionState.state == FocusSessionState.RUNNING) {
                sessionState.timeLeftSec
            } else {
                fallbackTimeSecState.intValue
            }

            AppTheme(darkTheme = darkTheme) {
                BlockScreenContent(
                    blockedAppLabel = blockedLabelState.value,
                    blockedPkg = blockedPkgState.value,
                    sessionTaskName = displayTask,
                    remainingSeconds = displayRemaining,
                    primaryColor = focusThemeColor(focusTheme.primaryColor),
                    backgroundColor = focusThemeColor(focusTheme.backgroundColor),
                    onBack = returnToCalmWeek
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntentExtras(intent)
    }

    private fun applyIntentExtras(intent: Intent?) {
        val pkg = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE) ?: "unknown"
        val label = intent?.getStringExtra(EXTRA_BLOCKED_LABEL)
            ?.takeIf { it.isNotBlank() }
            ?: focusSessionManager.resolveAppLabel(pkg)
        blockedPkgState.value = pkg
        blockedLabelState.value = label
        fallbackTaskState.value = intent?.getStringExtra(EXTRA_TASK_NAME).orEmpty()
        fallbackTimeSecState.intValue = intent?.getIntExtra(EXTRA_TIME_LEFT_SEC, 0) ?: 0
    }
}

@Composable
fun BlockScreenContent(
    blockedAppLabel: String,
    blockedPkg: String,
    sessionTaskName: String = "",
    remainingSeconds: Int = 0,
    primaryColor: Color,
    backgroundColor: Color,
    onBack: () -> Unit
) {
    val timeStr = String.format(
        Locale.getDefault(),
        "%02d:%02d",
        remainingSeconds.coerceAtLeast(0) / 60,
        remainingSeconds.coerceAtLeast(0) % 60
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = backgroundColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(GlassSpacing.SectionGap),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.focus_block_title),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Glass.colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
            Text(
                text = "$blockedAppLabel is paused while your focus session is running.",
                style = MaterialTheme.typography.bodyLarge,
                color = Glass.colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(GlassSpacing.SectionGap))

            FocalCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    if (sessionTaskName.isNotBlank()) {
                        Text(
                            text = sessionTaskName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Glass.colors.textPrimary
                        )
                    }
                    if (remainingSeconds > 0) {
                        Text(
                            text = "$timeStr remaining",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = primaryColor
                        )
                    }
                    Text(
                        text = "Package: $blockedPkg",
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textTertiary
                    )
                }
            }

            Spacer(modifier = Modifier.height(GlassSpacing.Space32))
            Button(
                onClick = onBack,
                shape = GlassShapes.Button,
                modifier = Modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget),
                colors = ButtonDefaults.buttonColors(
                    containerColor = primaryColor,
                    contentColor = if (primaryColor.luminance() > 0.5f) Glass.colors.textPrimary else Glass.colors.onAccent
                )
            ) {
                Text(stringResource(R.string.back_to_clamhustle))
            }
        }
    }
}
