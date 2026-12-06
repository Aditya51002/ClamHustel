package com.example.clamhustel.core.designsystem.state

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassSpacing
import com.example.clamhustel.ui.theme.GlassShapes

@Composable
fun <T> StateContainer(
    state: UiState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    isList: Boolean = false,
    emptyIcon: ImageVector = Icons.Default.Info,
    emptyText: String = stringResource(R.string.state_empty_default),
    emptyActionText: String = stringResource(R.string.retry),
    onEmptyAction: (() -> Unit)? = null,
    content: @Composable (T) -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (state) {
            UiState.Loading -> {
                if (isList) {
                    ShimmerListSkeleton()
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Content -> content(state.data)
            UiState.Empty -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(GlassSpacing.CardPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = emptyIcon,
                        contentDescription = null,
                        modifier = Modifier.padding(bottom = GlassSpacing.ItemGap),
                        tint = Glass.colors.accentMuted
                    )
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Glass.colors.textSecondary
                    )
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    PrimaryButton(
                        text = emptyActionText,
                        onClick = onEmptyAction ?: onRetry,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(GlassSpacing.CardPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    Text(
                        text = stringResource(errorMessageResource(state.code)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    PrimaryButton(
                        text = stringResource(R.string.retry),
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun ShimmerListSkeleton() {
    Column(
        modifier = Modifier.fillMaxSize().padding(GlassSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        repeat(3) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .glassSurface(GlassLevel.Raised, GlassShapes.Card)
                    .padding(GlassSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
            ) {
                Spacer(Modifier.fillMaxWidth(0.65f).height(GlassSpacing.ItemGap))
                Spacer(Modifier.fillMaxWidth().height(GlassSpacing.ItemGap))
            }
        }
    }
}

private fun errorMessageResource(code: String?): Int = when (code) {
    "AI_TIMEOUT" -> R.string.ai_timeout_message
    "AI_BAD_REQUEST", "VALIDATION_ERROR", "BAD_REQUEST" -> R.string.api_error_bad_request
    "UNAUTHORIZED" -> R.string.api_error_unauthorized
    "NOT_FOUND" -> R.string.api_error_not_found
    "TOO_MANY_REQUESTS" -> R.string.api_error_rate_limited
    "AI_UNAVAILABLE", "SERVER_ERROR", "INTERNAL_SERVER_ERROR", "HTTP_ERROR", "UNKNOWN_ERROR" ->
        R.string.api_error_unavailable
    "NETWORK_ERROR" -> R.string.api_error_network
    "OVERLAP_ERROR" -> R.string.api_error_overlap
    else -> R.string.api_error_generic
}
