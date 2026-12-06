package com.example.clamhustel.feature.focus.ui

import com.example.clamhustel.ui.theme.GlassSpacing
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.R
import com.example.clamhustel.ui.theme.AppTheme
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.feature.focus.domain.loadFocusThemes
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BlockActivity : ComponentActivity() {
    @Inject lateinit var userPreferencesManager: UserPreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val blockedPkg = intent.getStringExtra("BLOCKED_PACKAGE") ?: "unknown"

        setContent {
            val theme by userPreferencesManager.themeFlow.collectAsState(initial = "system")
            val focusThemeId by userPreferencesManager.focusThemeFlow.collectAsState(initial = "default")
            val focusThemes = androidx.compose.runtime.remember { loadFocusThemes(this@BlockActivity) }
            val focusTheme = focusThemes.find { it.id == focusThemeId } ?: focusThemes.first()
            val darkTheme = when (theme) {
                "light" -> false
                "dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            AppTheme(darkTheme = darkTheme) {
                BlockScreenContent(
                    blockedPkg = blockedPkg,
                    primaryColor = focusThemeColor(focusTheme.primaryColor),
                    backgroundColor = focusThemeColor(focusTheme.backgroundColor),
                    onBack = { finish() }
                )
            }
        }
    }
}

@Composable
fun BlockScreenContent(
    blockedPkg: String,
    primaryColor: Color,
    backgroundColor: Color,
    onBack: () -> Unit
) {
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
                color = Glass.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
            Text(
                text = stringResource(R.string.focus_block_message),
                style = MaterialTheme.typography.bodyLarge,
                color = Glass.colors.textSecondary
            )
            Spacer(modifier = Modifier.height(GlassSpacing.Space8))
            Text(
                text = stringResource(R.string.focus_blocked_package, blockedPkg),
                style = MaterialTheme.typography.bodyMedium,
                color = Glass.colors.textTertiary
            )
            Spacer(modifier = Modifier.height(GlassSpacing.Space32))
            Button(
                onClick = onBack,
                modifier = Modifier.heightIn(min = GlassSpacing.ControlTarget),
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
