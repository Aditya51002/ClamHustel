package com.example.clamhustel.feature.wellness.ui.relaxation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class GroundingStep(val count: Int, val prompt: String, val description: String)

val groundingSteps = listOf(
    GroundingStep(5, "5 things you can see", "Look around you and name 5 things you can see."),
    GroundingStep(4, "4 things you can touch", "Acknowledge 4 things you can touch or feel."),
    GroundingStep(3, "3 things you can hear", "Listen for 3 sounds around you."),
    GroundingStep(2, "2 things you can smell", "Notice 2 things you can smell."),
    GroundingStep(1, "1 thing you can taste", "Focus on 1 thing you can taste.")
)

@Composable
fun GroundingScreen(onComplete: () -> Unit) {
    val checkedState = remember { mutableStateMapOf<Int, Boolean>() }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("5-4-3-2-1 Grounding Technique", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Work through your senses to bring yourself back to the present moment.", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(groundingSteps) { index, step ->
                val checked = checkedState[index] ?: false
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (checked) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${step.count} - ${step.prompt}", style = MaterialTheme.typography.titleMedium)
                            Text(step.description, style = MaterialTheme.typography.bodySmall)
                        }
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { checkedState[index] = it }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onComplete,
            modifier = Modifier.fillMaxWidth(),
            enabled = checkedState.values.count { it } >= 3
        ) {
            Text("Complete Exercise")
        }
    }
}
