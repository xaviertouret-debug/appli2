package com.xaviertouret.reunicr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaviertouret.reunicr.AppState
import com.xaviertouret.reunicr.cr.ExecutiveSummarizer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyntheseScreen(
    reunionId: String,
    onBack: () -> Unit
) {
    val reunion = AppState.reunion(reunionId)

    if (reunion == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Synthèse exécutive") },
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

    val synthese = remember(reunion.id) { ExecutiveSummarizer.resumer(reunion) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Synthèse exécutive") },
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
                Text(synthese.titre, style = MaterialTheme.typography.titleLarge)
                Text(synthese.dateLabel, style = MaterialTheme.typography.bodySmall)
                Text("Participants : ${synthese.participantsLabel}", style = MaterialTheme.typography.bodySmall)
            }
            item {
                Text(
                    "Estimation : ≈ ${synthese.nombrePagesEstime} page(s) · ${synthese.nombreMots} mots. " +
                        "L'export Word de la synthèse tient en 2 à 3 pages maximum.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item {
                Text("Points clés", style = MaterialTheme.typography.titleLarge)
            }
            if (synthese.pointsCles.isEmpty()) {
                item { Text("Aucun point clé identifié.") }
            }
            items(synthese.pointsCles) { point ->
                Card {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(point.locuteur, fontWeight = FontWeight.Bold)
                        Text(point.texte)
                    }
                }
            }

            item {
                HorizontalDivider()
                Text("Relevé de décisions", style = MaterialTheme.typography.titleLarge)
            }
            if (synthese.decisions.isEmpty()) {
                item { Text("Aucune décision relevée.") }
            }
            items(synthese.decisions) { segment ->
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
                Text("Actions à suivre", style = MaterialTheme.typography.titleLarge)
            }
            if (synthese.actions.isEmpty()) {
                item { Text("Aucune action identifiée.") }
            }
            items(synthese.actions) { action ->
                Card {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("• ${action.decision}")
                        Text(
                            "Responsable : ${action.responsable.ifBlank { "—" }} · " +
                                "Échéance : ${action.echeance.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                HorizontalDivider()
                Text(
                    "Synthèse produite localement à partir de la transcription (sélection des passages clés). " +
                        "La transcription complète reste disponible dans le détail de la réunion.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
