package com.xaviertouret.reunicr

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xaviertouret.reunicr.data.AppSettings
import com.xaviertouret.reunicr.data.Dossier
import com.xaviertouret.reunicr.data.Reunion
import com.xaviertouret.reunicr.data.RecordingState
import com.xaviertouret.reunicr.data.Storage

object AppState {

    lateinit var storage: Storage
        private set

    var reunions by mutableStateOf<List<Reunion>>(emptyList())
        private set

    var dossiers by mutableStateOf<List<Dossier>>(emptyList())
        private set

    var settings by mutableStateOf(AppSettings())
        private set

    var recordingState by mutableStateOf(RecordingState())

    fun init(context: Context) {
        if (!::storage.isInitialized) {
            storage = Storage(context.applicationContext)
            reunions = storage.loadReunions()
            dossiers = storage.loadDossiers()
            settings = storage.loadSettings()
        }
    }

    fun reunion(id: String): Reunion? = reunions.firstOrNull { it.id == id }

    fun upsertReunion(reunion: Reunion) {
        storage.saveReunion(reunion)
        reunions = storage.loadReunions()
    }

    fun deleteReunion(id: String) {
        storage.deleteReunion(id)
        reunions = storage.loadReunions()
    }

    fun dossier(id: String?): Dossier? = dossiers.firstOrNull { it.id == id }

    fun upsertDossier(dossier: Dossier) {
        val tous = storage.loadDossiers().toMutableList()
        val index = tous.indexOfFirst { it.id == dossier.id }
        if (index >= 0) tous[index] = dossier else tous.add(dossier)
        storage.saveDossiers(tous)
        dossiers = storage.loadDossiers()
    }

    fun supprimerDossier(id: String) {
        val dossier = dossiers.firstOrNull { it.id == id } ?: return
        storage.loadReunions().forEach { reunion ->
            if (reunion.dossierId == id) {
                reunion.dossierId = dossier.parentId
                storage.saveReunion(reunion)
            }
        }
        val restants = storage.loadDossiers()
            .filterNot { it.id == id }
            .map { autre ->
                if (autre.parentId == id) autre.apply { parentId = dossier.parentId } else autre
            }
        storage.saveDossiers(restants)
        reunions = storage.loadReunions()
        dossiers = storage.loadDossiers()
    }

    fun updateSettings(block: AppSettings.() -> Unit) {
        val nouveau = settings.copy()
        nouveau.block()
        storage.saveSettings(nouveau)
        settings = nouveau
    }
}
