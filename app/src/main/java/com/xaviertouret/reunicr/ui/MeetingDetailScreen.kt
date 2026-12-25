package com.xaviertouret.reunicr.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaviertouret.reunicr.AppState
import androidx.core.content.ContextCompat
import com.xaviertouret.reunicr.cr.DocxExporter
import com.xaviertouret.reunicr.data.Dossier
import com.xaviertouret.reunicr.data.ExportMode
import com.xaviertouret.reunicr.data.Reunion
import com.xaviertouret.reunicr.recorder.RecordingService
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingDetailScreen(
    reunionId: String,
    onBack: () -> Unit,
    onOpenSynthese: (String) -> Unit
) {
    val context = LocalContext.current
    val reunion = AppState.reunion(reunionId)

    var editedSegmentId by remember { mutableStateOf<String?>(null) }
    var showParticipantDialog by remember { mutableStateOf(false) }
    var newParticipantName by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDossierPicker by remember { mutableStateOf(false) }
    var showDateDialog by remember { mutableStateOf(false) }
    var dateEdition by remember { mutableStateOf("") }
    var anonymize by remember { mutableStateOf(AppState.settings.anonymizeByDefault) }
    var exportMode by remember { mutableStateOf(ExportMode.COMPLET) }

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

    val recording = AppState.recordingState

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reunion.audioFilePath?.let { path ->
                RecordingService.transcrireFichier(context, reunion.id, path)
            }
        }
    }

    fun demarrerTranscriptionAudio() {
        val path = reunion.audioFilePath ?: return
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            RecordingService.transcrireFichier(context, reunion.id, path)
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun exportFile(): File = File(AppState.storage.exportsDir, docxFileName(reunion.title))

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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatDate(reunion.dateEpochMs),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    dateEdition = formatDateCourte(reunion.dateEpochMs)
                                    showDateDialog = true
                                }
                            ) {
                                Text("Modifier")
                            }
                        }
                        Text("Durée : ${formatDuration(reunion.durationMs)}")
                        Text(
                            "Participants : ${reunion.participants.joinToString(", ").ifBlank { "Non renseignés" }}"
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Dossier : ${nomDossier(reunion.dossierId, AppState.dossiers)}")
                            TextButton(onClick = { showDossierPicker = true }) {
                                Text("Changer")
                            }
                        }
                        Row {
                            TextButton(onClick = { showParticipantDialog = true }) {
                                Text("+ Participant")
                            }
                            if (!reunion.audioFilePath.isNullOrBlank()
                                && !(recording.active && recording.reunionId == reunion.id)
                            ) {
                                AudioButton(reunion.audioFilePath!!)
                            }
                        }
                        if (!reunion.audioFilePath.isNullOrBlank()) {
                            val transcriptionEnCours =
                                recording.active && recording.reunionId == reunion.id
                            if (transcriptionEnCours) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Mic, contentDescription = null, tint = Color.Red)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Transcription en cours… ${formatDuration(recording.elapsedMs)}")
                                    Spacer(Modifier.width(8.dp))
                                    TextButton(onClick = { RecordingService.stop(context) }) {
                                        Text("Arrêter")
                                    }
                                }
                            } else {
                                Button(onClick = { demarrerTranscriptionAudio() }) {
                                    Icon(Icons.Default.Mic, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Transcrire l'audio (lecture + micro)")
                                }
                                Text(
                                    "L'audio sera lu au haut-parleur pendant que le micro écoute. " +
                                        "Attribuez ensuite les locuteurs intervention par intervention.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            recording.error?.let { message ->
                                Text(
                                    message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text("Relevé de décisions", style = MaterialTheme.typography.titleLarge)
            }
            val decisions = reunion.segments.filter { it.isDecision }
            if (decisions.isEmpty()) {
                item {
                    Text("Aucune décision relevée. Marquez une intervention avec le drapeau pour en faire une décision.")
                }
            }
            items(decisions, key = { "decision-${it.id}" }) { segment ->
                Card {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(segment.text, fontWeight = FontWeight.SemiBold)
                        Text("Responsable : ${segment.decisionResponsible.ifBlank { "—" }}")
                        Text("Échéance : ${segment.decisionDueDate.ifBlank { "—" }}")
                    }
                }
            }

            item {
                HorizontalDivider()
                Text("Transcription", style = MaterialTheme.typography.titleLarge)
            }
            if (reunion.segments.isEmpty()) {
                item {
                    Text("Aucune transcription pour cette réunion.")
                }
            }
            items(reunion.segments, key = { it.id }) { segment ->
                val speakerName = reunion.speakers
                    .firstOrNull { it.id == segment.speakerId }?.name ?: "Non identifié"
                Card {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(speakerName, fontWeight = FontWeight.Bold)
                                if (segment.isDecision) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        Icons.Default.Flag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                }
                            }
                            Text(segment.text)
                        }
                        IconButton(onClick = { editedSegmentId = segment.id }) {
                            Icon(Icons.Default.Flag, contentDescription = "Éditer l'intervention")
                        }
                    }
                }
            }

            item {
                HorizontalDivider()
                Text("Export Word", style = MaterialTheme.typography.titleLarge)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = anonymize, onCheckedChange = { anonymize = it })
                    Text("Anonymiser les identités avant export")
                }
            }
            item {
                Text("Contenu de l'export", style = MaterialTheme.typography.titleSmall)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = exportMode == ExportMode.COMPLET,
                        onClick = { exportMode = ExportMode.COMPLET },
                        label = { Text("Compte rendu complet") }
                    )
                    FilterChip(
                        selected = exportMode == ExportMode.SYNTHESE,
                        onClick = { exportMode = ExportMode.SYNTHESE },
                        label = { Text("Synthèse exécutive (2-3 pages max)") }
                    )
                }
            }
            item {
                TextButton(onClick = { onOpenSynthese(reunion.id) }) {
                    Text("Aperçu de la synthèse exécutive")
                }
            }
            item {
                Button(
                    onClick = {
                        val file = exportFile()
                        DocxExporter.exportDocx(reunion, AppState.settings, anonymize, file, mode = exportMode)
                        reunion.exportee = true
                        AppState.upsertReunion(reunion)
                        DocxExporter.share(context, file)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Exporter en Word (.docx) et partager")
                }
            }
            item {
                Button(
                    onClick = {
                        val file = exportFile()
                        DocxExporter.exportDocx(reunion, AppState.settings, anonymize, file, mode = exportMode)
                        reunion.exportee = true
                        AppState.upsertReunion(reunion)
                        val saved = DocxExporter.saveToDocuments(context, file, file.name)
                        val message = if (saved) {
                            "Compte rendu enregistré dans Documents."
                        } else {
                            "Enregistrement direct indisponible : utilisez le partage."
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enregistrer dans Documents")
                }
            }
            item {
                TextButton(onClick = { showDeleteDialog = true }) {
                    Text("Supprimer la réunion", color = MaterialTheme.colorScheme.error)
                }
            }
        }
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

    if (showParticipantDialog) {
        AlertDialog(
            onDismissRequest = { showParticipantDialog = false },
            title = { Text("Ajouter un participant") },
            text = {
                OutlinedTextField(
                    value = newParticipantName,
                    onValueChange = { newParticipantName = it },
                    label = { Text("Nom du participant") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newParticipantName.isNotBlank()) {
                            reunion.participants.add(newParticipantName.trim())
                            AppState.upsertReunion(reunion)
                            newParticipantName = ""
                            showParticipantDialog = false
                        }
                    }
                ) {
                    Text("Ajouter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showParticipantDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Supprimer la réunion") },
            text = { Text("La réunion, sa transcription et ses décisions seront supprimées. L'audio local sera conservé.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppState.deleteReunion(reunion.id)
                        showDeleteDialog = false
                        onBack()
                    }
                ) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }
    if (showDateDialog) {
        AlertDialog(
            onDismissRequest = { showDateDialog = false },
            title = { Text("Modifier la date de la réunion") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateEdition,
                        onValueChange = { dateEdition = it },
                        label = { Text("Date (JJ/MM/AAAA ou AAAA-MM-JJ)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Date interprétée : ${formatDateCourte(parseDateFr(dateEdition, reunion.dateEpochMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        reunion.dateEpochMs = parseDateFr(dateEdition, reunion.dateEpochMs)
                        AppState.upsertReunion(reunion)
                        showDateDialog = false
                    }
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showDossierPicker) {
        AlertDialog(
            onDismissRequest = { showDossierPicker = false },
            title = { Text("Déplacer vers un dossier") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(
                        onClick = {
                            reunion.dossierId = null
                            AppState.upsertReunion(reunion)
                            showDossierPicker = false
                        }
                    ) {
                        Text("Racine")
                    }
                    aplatirDossiers(AppState.dossiers).forEach { (dossier, profondeur) ->
                        TextButton(
                            onClick = {
                                reunion.dossierId = dossier.id
                                AppState.upsertReunion(reunion)
                                showDossierPicker = false
                            }
                        ) {
                            Text("      ".repeat(profondeur) + dossier.nom)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDossierPicker = false }) {
                    Text("Fermer")
                }
            }
        )
    }
}

@Composable
private fun AudioButton(audioPath: String) {
    var playing by remember { mutableStateOf(false) }
    val player = remember {
        MediaPlayer().apply {
            setOnCompletionListener { playing = false }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            player.release()
        }
    }
    TextButton(
        onClick = {
            if (playing) {
                player.pause()
                playing = false
            } else {
                try {
                    player.reset()
                    player.setDataSource(audioPath)
                    player.prepare()
                    player.start()
                    playing = true
                } catch (e: Exception) {
                    playing = false
                }
            }
        }
    ) {
        Icon(
            if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (playing) "Pause" else "Écouter l'audio"
        )
        Spacer(Modifier.width(4.dp))
        Text(if (playing) "Pause" else "Audio")
    }
}

private fun nomDossier(dossierId: String?, dossiers: List<Dossier>): String =
    dossiers.firstOrNull { it.id == dossierId }?.nom ?: "Racine"

private fun aplatirDossiers(dossiers: List<Dossier>): List<Pair<Dossier, Int>> {
    val resultat = mutableListOf<Pair<Dossier, Int>>()

    fun descendre(parentId: String?, profondeur: Int) {
        dossiers.filter { it.parentId == parentId }.forEach { dossier ->
            resultat.add(dossier to profondeur)
            descendre(dossier.id, profondeur + 1)
        }
    }

    descendre(null, 0)
    return resultat
}
