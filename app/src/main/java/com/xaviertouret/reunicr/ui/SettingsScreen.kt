package com.xaviertouret.reunicr.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xaviertouret.reunicr.AppState
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = AppState.settings

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { selected ->
            copyToMedia(context, selected, "logo")?.let { path ->
                settings.orgLogoPath = path
                AppState.saveSettings()
            }
        }
    }
    val headerPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { selected ->
            copyToMedia(context, selected, "header")?.let { path ->
                settings.headerTemplatePath = path
                AppState.saveSettings()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Réglages") },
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Papier en-tête des comptes rendus", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = settings.orgName,
                onValueChange = {
                    settings.orgName = it
                    AppState.saveSettings()
                },
                label = { Text("Nom de l'organisation") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = settings.orgAddress,
                onValueChange = {
                    settings.orgAddress = it
                    AppState.saveSettings()
                },
                label = { Text("Adresse / coordonnées") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { logoPicker.launch(arrayOf("image/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (settings.orgLogoPath == null) "Choisir un logo" else "Modifier le logo")
            }
            Button(
                onClick = { headerPicker.launch(arrayOf("image/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (settings.headerTemplatePath == null) {
                        "Choisir une trame d'en-tête (image)"
                    } else {
                        "Modifier la trame d'en-tête"
                    }
                )
            }

            Text("Confidentialité", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = settings.anonymizeByDefault,
                    onCheckedChange = {
                        settings.anonymizeByDefault = it
                        AppState.saveSettings()
                    }
                )
                Text("Anonymiser les identités avant chaque export")
            }
            Text(
                "Les enregistrements, transcriptions et comptes rendus restent stockés localement sur l'appareil. " +
                    "L'application ne demande aucune permission Internet : la transcription utilise uniquement " +
                    "la reconnaissance vocale embarquée de l'appareil.",
                style = MaterialTheme.typography.bodySmall
            )

            Text("Préférences", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = settings.userName,
                onValueChange = {
                    settings.userName = it
                    AppState.saveSettings()
                },
                label = { Text("Votre nom") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun copyToMedia(context: Context, uri: Uri, prefix: String): String? {
    val input = context.contentResolver.openInputStream(uri) ?: return null
    val file = File(AppState.storage.mediaDir, "${prefix}_${UUID.randomUUID()}.img")
    file.outputStream().use { output ->
        input.use { source -> source.copyTo(output) }
    }
    return file.absolutePath
}
