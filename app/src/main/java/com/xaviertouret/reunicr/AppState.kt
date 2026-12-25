package com.xaviertouret.reunicr

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xaviertouret.reunicr.data.AppSettings
import com.xaviertouret.reunicr.data.Reunion
import com.xaviertouret.reunicr.data.RecordingState
import com.xaviertouret.reunicr.data.Storage

object AppState {

    lateinit var storage: Storage
        private set

    var reunions by mutableStateOf<List<Reunion>>(emptyList())
        private set

    var settings by mutableStateOf(AppSettings())
        private set

    var recordingState by mutableStateOf(RecordingState())

    fun init(context: Context) {
        if (!::storage.isInitialized) {
            storage = Storage(context.applicationContext)
            reunions = storage.loadReunions()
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

    fun saveSettings() {
        storage.saveSettings(settings)
        settings = settings.copy()
    }
}
