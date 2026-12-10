package com.example.clamhustel.feature.auth.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassPasswordField
import com.example.clamhustel.core.designsystem.glass.GlassTextField
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.flow.collectLatest

@Composable
fun RegisterScreen(
    onNavigateToMain: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is AuthEvent.NavigateToMain -> onNavigateToMain()
                is AuthEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GlassSpacing.ScreenHorizontal, vertical = GlassSpacing.SectionGap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Create account",
                style = MaterialTheme.typography.headlineLarge,
                color = Glass.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(GlassSpacing.Space8))
            Text(
                text = "Set up your ClamHustle workspace",
                style = MaterialTheme.typography.bodyMedium,
                color = Glass.colors.textSecondary
            )
            Spacer(modifier = Modifier.height(GlassSpacing.SectionGap))

            FocalCard {
                if (uiState.errorMessage != null) {
                    Text(
                        text = uiState.errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
                }

                GlassTextField(
                    value = uiState.name,
                    onValueChange = viewModel::onNameChanged,
                    label = "Name"
                )
                Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))

                GlassTextField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChanged,
                    label = "Email",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))

                GlassPasswordField(
                    value = uiState.password,
                    onValueChange = viewModel::onPasswordChanged,
                    label = "Password"
                )
                Spacer(modifier = Modifier.height(GlassSpacing.SectionGap))

                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    PrimaryButton(
                        text = "Create account",
                        onClick = viewModel::register
                    )
                }
            }

            Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
            TextButton(onClick = onNavigateToLogin) {
                Text("Already have an account? Sign in", color = Glass.colors.accentAlt)
            }
        }
    }
}
