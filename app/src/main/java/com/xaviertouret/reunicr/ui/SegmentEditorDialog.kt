package com.xaviertouret.reunicr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xaviertouret.reunicr.data.Speaker
import com.xaviertouret.reunicr.data.TranscriptSegment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegmentEditorDialog(
    segment: TranscriptSegment,
    speakers: List<Speaker>,
    onDismiss: () -> Unit,
    onSave: (speakerId: String?, isDecision: Boolean, responsible: String, dueDate: String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var speakerId by remember { mutableStateOf(segment.speakerId) }
    var isDecision by remember { mutableStateOf(segment.isDecision) }
    var responsible by remember { mutableStateOf(segment.decisionResponsible) }
    var dueDate by remember { mutableStateOf(segment.decisionDueDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Intervention") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(segment.text, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                Text("Locuteur")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    speakers.forEach { speaker ->
                        FilterChip(
                            selected = speakerId == speaker.id,
                            onClick = { speakerId = speaker.id },
                            label = { Text(speaker.name) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = isDecision, onCheckedChange = { isDecision = it })
                    Text("Marquer comme décision")
                }
                OutlinedTextField(
                    value = responsible,
                    onValueChange = { responsible = it },
                    label = { Text("Responsable de la décision") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Échéance (ex. 2025-01-31)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(speakerId, isDecision, responsible.trim(), dueDate.trim()) }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Supprimer", color = androidx.compose.material3.MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Annuler")
                }
            }
        }
    )
}
