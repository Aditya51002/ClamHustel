package com.example.clamhustel.feature.wellness.ui.support

import com.example.clamhustel.ui.theme.GlassSpacing
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.feature.wellness.data.remote.SupportResourceDto
import com.example.clamhustel.feature.wellness.data.remote.NearbySupportDto

@Composable
fun SupportScreen(
    viewModel: SupportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // In a real app we'd fetch actual location via FusedLocationProvider
            // Mocking location here for the prototype
            val mockLat = 40.7128
            val mockLng = -74.0060
            viewModel.loadNearbySupport(mockLat, mockLng)
        }
    }

    LaunchedEffect(Unit) {
        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(GlassSpacing.ScreenHorizontal)
    ) {
        Text("Helplines", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(GlassSpacing.Space8))

        if (uiState.helplines.isEmpty() && uiState.isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            LazyColumn(modifier = Modifier.weight(1f), contentPadding = dockContentPadding()) {
                items(uiState.helplines) { helpline ->
                    HelplineCard(helpline) {
                        val intent = Intent(Intent.ACTION_DIAL).apply {
                            data = Uri.parse("tel:${helpline.phone}")
                        }
                        context.startActivity(intent)
                    }
                    Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                }
            }
        }

        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
        Text("Nearby Support", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(GlassSpacing.Space8))

        if (uiState.nearbySupport.isEmpty() && uiState.isLoading) {
             CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else if (uiState.nearbySupport.isEmpty()) {
             Text("No nearby support found or permission denied.")
        } else {
            LazyColumn(modifier = Modifier.weight(1f), contentPadding = dockContentPadding()) {
                items(uiState.nearbySupport) { support ->
                    NearbySupportCard(support) {
                        val gmmIntentUri = Uri.parse("geo:${support.lat},${support.lon}?q=${Uri.encode(support.name)}")
                        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                        mapIntent.setPackage("com.google.android.apps.maps")
                        context.startActivity(mapIntent)
                    }
                    Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                }
            }
        }
    }
}

@Composable
fun HelplineCard(helpline: SupportResourceDto, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.padding(GlassSpacing.ScreenHorizontal), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(helpline.name, style = MaterialTheme.typography.titleMedium)
                Text(helpline.phone ?: "No phone", style = MaterialTheme.typography.bodyMedium)
                Text(helpline.hours ?: "Hours unknown", style = MaterialTheme.typography.labelSmall)
            }
            Icon(Icons.Default.Phone, contentDescription = "Call")
        }
    }
}

@Composable
fun NearbySupportCard(support: NearbySupportDto, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(GlassSpacing.ScreenHorizontal)) {
            Text(support.name, style = MaterialTheme.typography.titleMedium)
            support.address?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            support.phone?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
