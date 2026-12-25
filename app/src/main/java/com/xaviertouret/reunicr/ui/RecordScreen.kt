package com.xaviertouret.reunicr.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.xaviertouret.reunicr.AppState
import com.xaviertouret.reunicr.data.Speaker
import com.xaviertouret.reunicr.data.TranscriptSegment
import com.xaviertouret.reunicr.recorder.RecordingService
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordScreen(
    reunionId: String,
    onBack: () -> Unit,
    onFinished: (String) -> Unit
) {
    val context = LocalContext.current
    val reunion = AppState.reunion(reunionId)
    val recording = AppState.recordingState

    var showSpeakerDialog by remember { mutableStateOf(false) }
    var newSpeakerName by remember { mutableStateOf("") }
    var editedSegmentId by remember { mutableStateOf<String?>(null)}

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) RecordingService.start(context, reunionId)
    }

    if (reunion == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Réunion") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                        }
                    }
                )
            }
        ) { padding ->
            Text(
                "Réunion introuvable.",
                modifier = Modifier.padding(padding).padding(16.dp)
            )
        }
        return
    }

    fun startRecording() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            RecordingService.start(context, reunionId)
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(reunion.title.ifBlank { "Réunion" }) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!recording.active) {
                    Button(onClick = { startRecording() }) {
                        Icon(Icons.Default.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Démarrer")
                    }
                } else {
                    Button(onClick = { RecordingService.stop(context) }) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Arrêter")
                    }
                    Text(
                        formatDuration(recording.elapsedMs),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    RecordingService.stop(context)
                    onFinished(reunionId)
                }) {
                    Text("Terminer la réunion")
                }
            }

            if (recording.error != null) {
                Card {
                    Text(
                        recording.error.orEmpty(),
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Text("Locuteur en cours", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reunion.speakers, key = { it.id }) { speaker ->
                    FilterChip(
                        selected = recording.currentSpeakerId == speaker.id,
                        onClick = {
                            AppState.recordingState = recording.copy(currentSpeakerId = speaker.id)
                        },
                        label = { Text(speaker.name) }
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showSpeakerDialog = true },
                        label = { Text("+ Locuteur") }
                    )
                }
            }

            if (recording.partialText.isNotBlank()) {
                Text(
                    recording.partialText,
                    fontStyle = FontStyle.Italic,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Text("Transcription en direct", style = MaterialTheme.typography.titleSmall)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(reunion.segments, key = { it.id }) { segment ->
                    val speakerName = reunion.speakers
                        .firstOrNull { it.id == segment.speakerId }?.name ?: "Non identifié"
                    Card {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    speakerName,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                if (segment.isDecision) {
                                    Text(
                                        "Décision",
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Text(segment.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(onClick = { editedSegmentId = segment.id }) {
                                Icon(
                                    Icons.Default.Flag,
                                    contentDescription = "Éditer l'intervention",
                                    tint = if (segment.isDecision) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSpeakerDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSpeakerDialog = false },
            title = { Text("Nouveau locuteur") },
            text = {
                OutlinedTextField(
                    value = newSpeakerName,
                    onValueChange = { newSpeakerName = it },
                    label = { Text("Nom du locuteur") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newSpeakerName.isNotBlank()) {
                            val speaker = Speaker(id = UUID.randomUUID().toString(), name = newSpeakerName.trim())
                            reunion.speakers.add(speaker)
                            AppState.upsertReunion(reunion)
                            AppState.recordingState = AppState.recordingState.copy(
                                currentSpeakerId = speaker.id
                            )
                            newSpeakerName = ""
                            showSpeakerDialog = false
                        }
                    }
                ) {
                    Text("Ajouter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSpeakerDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    val editedSegment = editedSegmentId?.let { id -> reunion.segments.firstOrNull { it.id == id } }
    if (editedSegment != null) {
        SegmentEditorDialog(
            segment = editedSegment,
            speakers = reunion.speakers,
            onDismiss = { editedSegmentId = null },
            onSave = { speakerId, isDecision, responsible, dueDate ->
                editedSegment.speakerId = speakerId
                editedSegment.isDecision = isDecision
                editedSegment.decisionResponsible = responsible
                editedSegment.decisionDueDate = dueDate
                AppState.upsertReunion(reunion)
                editedSegmentId = null
            },
            onDelete = {
                reunion.segments.remove(editedSegment)
                AppState.upsertReunion(reunion)
                editedSegmentId = null
            }
        )
    }
}
