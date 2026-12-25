package com.xaviertouret.reunicr.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaviertouret.reunicr.AppState
import com.xaviertouret.reunicr.data.Dossier
import com.xaviertouret.reunicr.data.Reunion
import com.xaviertouret.reunicr.data.TranscriptionImporter
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    reunions: List<Reunion>,
    dossiers: List<Dossier>,
    recordingActive: Boolean,
    recordingElapsedMs: Long,
    onOpenMeeting: (Reunion) -> Unit,
    onCreateReunion: (Reunion, Boolean) -> Unit,
    onOpenRecording: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var dossierCourantId by rememberSaveable { mutableStateOf<String?>(null) }
    var filtre by rememberSaveable { mutableStateOf("toutes") }

    var showCreateDialog by remember { mutableStateOf(false) }
    var nouveauTitre by remember { mutableStateOf("") }
    var nouvelleDate by remember { mutableStateOf(formatDateCourte(System.currentTimeMillis())) }
    var showDossierDialog by remember { mutableStateOf(false) }
    var nouveauDossierNom by remember { mutableStateOf("") }
    var dossierARenommer by remember { mutableStateOf<Dossier?>(null) }
    var nomRenomme by remember { mutableStateOf("") }
    var dossierASupprimer by remember { mutableStateOf<Dossier?>(null) }

    val importTexteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { selection ->
            val contenu = context.contentResolver.openInputStream(selection)
                ?.bufferedReader()?.use { it.readText() }
            if (!contenu.isNullOrBlank()) {
                val nom = nomFichier(context, selection)
                val reunion = TranscriptionImporter.importerTexte(
                    titre = nom?.substringBeforeLast('.') ?: "Import transcription",
                    contenu = contenu,
                    dossierId = dossierCourantId
                )
                onCreateReunion(reunion, false)
            } else {
                Toast.makeText(context, "Fichier vide ou illisible.", Toast.LENGTH_LONG).show()
            }
        }
    }
    val importAudioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { selection ->
            val nom = nomFichier(context, selection) ?: "audio_import"
            val extension = nom.substringAfterLast('.', "")
            val fichier = File(
                AppState.storage.recordingsDir,
                "import_${UUID.randomUUID()}" + if (extension.isNotBlank()) ".$extension" else ""
            )
            val copieOk = try {
                val source = context.contentResolver.openInputStream(selection)
                if (source == null) {
                    false
                } else {
                    source.use { input ->
                        fichier.outputStream().use { output -> input.copyTo(output) }
                    }
                    true
                }
            } catch (e: Exception) {
                false
            }
            if (copieOk) {
                val reunion = Reunion(
                    title = nom.substringBeforeLast('.'),
                    audioFilePath = fichier.absolutePath,
                    dossierId = dossierCourantId
                )
                onCreateReunion(reunion, false)
            } else {
                Toast.makeText(context, "Impossible de lire le fichier audio.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val maintenant = System.currentTimeMillis()
    val modeDashboard = filtre != "toutes"
    val chemin = remember(dossierCourantId, dossiers) {
        val resultat = mutableListOf<Dossier>()
        var courant = dossiers.firstOrNull { it.id == dossierCourantId }
        while (courant != null) {
            resultat.add(0, courant)
            val parentId = courant.parentId
            courant = dossiers.firstOrNull { it.id == parentId }
        }
        resultat
    }
    val sousDossiers = dossiers.filter { it.parentId == dossierCourantId }
    val listeAffichee = if (modeDashboard) {
        when (filtre) {
            "a_exporter" -> reunions.filter { !it.exportee && it.dateEpochMs <= maintenant }
            "exportees" -> reunions.filter { it.exportee }
            "a_venir" -> reunions.filter { it.dateEpochMs > maintenant }
            else -> reunions
        }
    } else {
        reunions.filter { it.dossierId == dossierCourantId }
    }.sortedByDescending { it.dateEpochMs }

    val nbAExporter = reunions.count { !it.exportee && it.dateEpochMs <= maintenant }
    val nbExportees = reunions.count { it.exportee }
    val nbAVenir = reunions.count { it.dateEpochMs > maintenant }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("CR Réunions") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Réglages")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nouvelle réunion") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DashboardHeader(
                    nbAExporter = nbAExporter,
                    nbExportees = nbExportees,
                    nbAVenir = nbAVenir,
                    filtre = filtre,
                    onSelectFiltre = { selection ->
                        filtre = if (filtre == selection) "toutes" else selection
                    }
                )
            }
            if (recordingActive) {
                item {
                    Card(onClick = onOpenRecording, shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = Color.Red)
                                Spacer(Modifier.width(8.dp))
                                Text("Enregistrement en cours", fontWeight = FontWeight.Bold)
                            }
                            Text(formatDuration(recordingElapsedMs))
                            Text("Appuyer pour revenir à la réunion en cours")
                        }
                    }
                }
            }

            if (modeDashboard) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Réunions : ${libelleFiltre(filtre)} (${listeAffichee.size})",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { filtre = "toutes" }) {
                            Text("Toutes les réunions")
                        }
                    }
                }
            } else {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Dossiers",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showDossierDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Nouveau dossier")
                        }
                    }
                }
                if (chemin.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { dossierCourantId = null }) {
                                Text("Accueil")
                            }
                            chemin.forEach { dossier ->
                                Text(" / ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { dossierCourantId = dossier.id }) {
                                    Text(dossier.nom)
                                }
                            }
                        }
                    }
                }
                items(sousDossiers, key = { "dossier-${it.id}" }) { dossier ->
                    CarteDossier(
                        dossier = dossier,
                        nombreReunions = reunions.count { it.dossierId == dossier.id },
                        nombreSousDossiers = dossiers.count { it.parentId == dossier.id },
                        onOpen = { dossierCourantId = dossier.id },
                        onRename = {
                            dossierARenommer = dossier
                            nomRenomme = dossier.nom
                        },
                        onDelete = { dossierASupprimer = dossier }
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { importTexteLauncher.launch(arrayOf("text/*")) }) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Importer une transcription")
                        }
                        OutlinedButton(onClick = { importAudioLauncher.launch(arrayOf("audio/*")) }) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Importer un audio")
                        }
                    }
                }
                item {
                    Text(
                        "Réunions (${listeAffichee.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }

            if (listeAffichee.isEmpty()) {
                item {
                    Text(
                        if (modeDashboard) "Aucune réunion dans cette vue."
                        else "Aucune réunion ici. Créez-en une, créez un dossier, ou importez une transcription ou un audio."
                    )
                }
            }
            items(listeAffichee, key = { "reunion-${it.id}" }) { reunion ->
                CarteReunion(reunion = reunion, onClick = { onOpenMeeting(reunion) })
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Nouvelle réunion") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nouveauTitre,
                        onValueChange = { nouveauTitre = it },
                        label = { Text("Titre de la réunion") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nouvelleDate,
                        onValueChange = { nouvelleDate = it },
                        label = { Text("Date (JJ/MM/AAAA ou AAAA-MM-JJ)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Date interprétée : ${formatDateCourte(parseDateFr(nouvelleDate, System.currentTimeMillis()))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Vous pourrez ensuite enregistrer la réunion, ou importer un audio ou une transcription depuis l'accueil.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nouveauTitre.isNotBlank()) {
                            val reunion = Reunion(
                                title = nouveauTitre.trim(),
                                dateEpochMs = parseDateFr(nouvelleDate, System.currentTimeMillis()),
                                dossierId = dossierCourantId
                            )
                            showCreateDialog = false
                            nouveauTitre = ""
                            onCreateReunion(reunion, true)
                        }
                    }
                ) {
                    Text("Créer et enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showDossierDialog) {
        AlertDialog(
            onDismissRequest = { showDossierDialog = false },
            title = { Text("Nouveau dossier") },
            text = {
                OutlinedTextField(
                    value = nouveauDossierNom,
                    onValueChange = { nouveauDossierNom = it },
                    label = { Text("Nom du dossier") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nouveauDossierNom.isNotBlank()) {
                            AppState.upsertDossier(
                                Dossier(nom = nouveauDossierNom.trim(), parentId = dossierCourantId)
                            )
                            nouveauDossierNom = ""
                            showDossierDialog = false
                        }
                    }
                ) {
                    Text("Créer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDossierDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    val aRenommer = dossierARenommer
    if (aRenommer != null) {
        AlertDialog(
            onDismissRequest = { dossierARenommer = null },
            title = { Text("Renommer le dossier") },
            text = {
                OutlinedTextField(
                    value = nomRenomme,
                    onValueChange = { nomRenomme = it },
                    label = { Text("Nom du dossier") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val nouveauNom = nomRenomme.trim()
                        if (nouveauNom.isNotBlank()) {
                            aRenommer.nom = nouveauNom
                            AppState.upsertDossier(aRenommer)
                        }
                        dossierARenommer = null
                    }
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { dossierARenommer = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    val aSupprimer = dossierASupprimer
    if (aSupprimer != null) {
        AlertDialog(
            onDismissRequest = { dossierASupprimer = null },
            title = { Text("Supprimer le dossier") },
            text = {
                Text("Les réunions et sous-dossiers seront déplacés vers le dossier parent, ou vers la racine.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppState.supprimerDossier(aSupprimer.id)
                        if (dossierCourantId == aSupprimer.id) {
                            dossierCourantId = aSupprimer.parentId
                        }
                        dossierASupprimer = null
                    }
                ) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { dossierASupprimer = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun DashboardHeader(
    nbAExporter: Int,
    nbExportees: Int,
    nbAVenir: Int,
    filtre: String,
    onSelectFiltre: (String) -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF0D9488))))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Dashboard, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Tableau de bord",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatistiqueDashboard(
                    libelle = "À exporter",
                    valeur = nbAExporter,
                    icone = Icons.Default.UploadFile,
                    selectionne = filtre == "a_exporter",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFiltre("a_exporter") }
                )
                StatistiqueDashboard(
                    libelle = "Exportées",
                    valeur = nbExportees,
                    icone = Icons.Default.CheckCircle,
                    selectionne = filtre == "exportees",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFiltre("exportees") }
                )
                StatistiqueDashboard(
                    libelle = "À venir",
                    valeur = nbAVenir,
                    icone = Icons.AutoMirrored.Filled.EventNote,
                    selectionne = filtre == "a_venir",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFiltre("a_venir") }
                )
            }
        }
    }
}

@Composable
private fun RowScope.StatistiqueDashboard(
    libelle: String,
    valeur: Int,
    icone: ImageVector,
    selectionne: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selectionne) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icone, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(
            "$valeur",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            libelle,
            color = Color.White.copy(alpha = 0.92f),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun CarteDossier(
    dossier: Dossier,
    nombreReunions: Int,
    nombreSousDossiers: Int,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Card(onClick = onOpen, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    dossier.nom,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "$nombreReunions réunion(s) · $nombreSousDossiers sous-dossier(s)",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Default.Edit, contentDescription = "Renommer", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Supprimer",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun CarteReunion(reunion: Reunion, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (reunion.exportee) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (reunion.audioFilePath != null) Icons.Default.AudioFile else Icons.Default.Description,
                    contentDescription = null,
                    tint = if (reunion.exportee) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    reunion.title.ifBlank { "Réunion sans titre" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(formatDate(reunion.dateEpochMs), style = MaterialTheme.typography.bodySmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (reunion.exportee) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Exportée",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(
                        "${reunion.segments.size} intervention(s) · ${reunion.segments.count { it.isDecision }} décision(s)",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun libelleFiltre(filtre: String): String = when (filtre) {
    "a_exporter" -> "à exporter"
    "exportees" -> "exportées"
    "a_venir" -> "à venir"
    else -> "toutes"
}

private fun nomFichier(context: Context, uri: Uri): String? {
    var resultat: String? = null
    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { curseur ->
        val index = curseur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && curseur.moveToFirst()) {
            resultat = curseur.getString(index)
        }
    }
    return resultat
}
