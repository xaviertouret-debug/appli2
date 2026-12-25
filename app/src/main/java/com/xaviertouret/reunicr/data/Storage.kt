package com.xaviertouret.reunicr.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class Storage(context: Context) {

    private val dataDir = File(context.filesDir, "data").apply { mkdirs() }
    val recordingsDir = File(context.filesDir, "recordings").apply { mkdirs() }
    val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
    val mediaDir = File(context.filesDir, "media").apply { mkdirs() }

    private val reunionsFile = File(dataDir, "reunions.json")
    private val settingsFile = File(dataDir, "settings.json")
    private val dossiersFile = File(dataDir, "dossiers.json")

    @Synchronized
    fun loadReunions(): List<Reunion> {
        if (!reunionsFile.exists()) return emptyList()
        val array = JSONArray(reunionsFile.readText())
        val result = mutableListOf<Reunion>()
        for (index in 0 until array.length()) {
            result.add(reunionFromJson(array.getJSONObject(index)))
        }
        return result
    }

    @Synchronized
    fun saveReunion(reunion: Reunion) {
        val reunions = loadReunions().toMutableList()
        val index = reunions.indexOfFirst { it.id == reunion.id }
        if (index >= 0) reunions[index] = reunion else reunions.add(reunion)
        writeReunions(reunions)
    }

    @Synchronized
    fun deleteReunion(id: String) {
        writeReunions(loadReunions().filterNot { it.id == id })
    }

    private fun writeReunions(reunions: List<Reunion>) {
        val array = JSONArray()
        reunions.forEach { array.put(reunionToJson(it)) }
        reunionsFile.writeText(array.toString(2))
    }

    @Synchronized
    fun loadSettings(): AppSettings {
        if (!settingsFile.exists()) return AppSettings()
        val json = JSONObject(settingsFile.readText())
        return AppSettings(
            orgName = json.optString("orgName", ""),
            orgAddress = json.optString("orgAddress", ""),
            orgLogoPath = json.optString("orgLogoPath").takeIf { it.isNotBlank() && it != "null" },
            headerTemplatePath = json.optString("headerTemplatePath").takeIf { it.isNotBlank() && it != "null" },
            userName = json.optString("userName", ""),
            anonymizeByDefault = json.optBoolean("anonymizeByDefault", false)
        )
    }

    @Synchronized
    fun saveSettings(settings: AppSettings) {
        val json = JSONObject()
        json.put("orgName", settings.orgName)
        json.put("orgAddress", settings.orgAddress)
        json.put("orgLogoPath", settings.orgLogoPath ?: JSONObject.NULL)
        json.put("headerTemplatePath", settings.headerTemplatePath ?: JSONObject.NULL)
        json.put("userName", settings.userName)
        json.put("anonymizeByDefault", settings.anonymizeByDefault)
        settingsFile.writeText(json.toString(2))
    }

    private fun reunionToJson(reunion: Reunion): JSONObject {
        val json = JSONObject()
        json.put("id", reunion.id)
        json.put("title", reunion.title)
        json.put("dateEpochMs", reunion.dateEpochMs)
        json.put("audioFilePath", reunion.audioFilePath ?: JSONObject.NULL)
        json.put("durationMs", reunion.durationMs)
        json.put("dossierId", reunion.dossierId ?: JSONObject.NULL)
        json.put("exportee", reunion.exportee)
        json.put("participants", JSONArray(reunion.participants))
        val speakers = JSONArray()
        reunion.speakers.forEach { speaker ->
            speakers.put(JSONObject().apply {
                put("id", speaker.id)
                put("name", speaker.name)
            })
        }
        json.put("speakers", speakers)
        val segments = JSONArray()
        reunion.segments.forEach { segment ->
            segments.put(JSONObject().apply {
                put("id", segment.id)
                put("speakerId", segment.speakerId ?: JSONObject.NULL)
                put("text", segment.text)
                put("timestampMs", segment.timestampMs)
                put("isDecision", segment.isDecision)
                put("decisionResponsible", segment.decisionResponsible)
                put("decisionDueDate", segment.decisionDueDate)
            })
        }
        json.put("segments", segments)
        return json
    }

    private fun reunionFromJson(json: JSONObject): Reunion {
        val speakers = mutableListOf<Speaker>()
        val speakersJson = json.optJSONArray("speakers")
        if (speakersJson != null) {
            for (index in 0 until speakersJson.length()) {
                val speaker = speakersJson.getJSONObject(index)
                speakers.add(Speaker(id = speaker.optString("id"), name = speaker.optString("name")))
            }
        }
        val segments = mutableListOf<TranscriptSegment>()
        val segmentsJson = json.optJSONArray("segments")
        if (segmentsJson != null) {
            for (index in 0 until segmentsJson.length()) {
                val segment = segmentsJson.getJSONObject(index)
                segments.add(
                    TranscriptSegment(
                        id = segment.optString("id"),
                        speakerId = segment.optString("speakerId").takeIf { it.isNotBlank() && it != "null" },
                        text = segment.optString("text"),
                        timestampMs = segment.optLong("timestampMs"),
                        isDecision = segment.optBoolean("isDecision"),
                        decisionResponsible = segment.optString("decisionResponsible"),
                        decisionDueDate = segment.optString("decisionDueDate")
                    )
                )
            }
        }
        val participants = mutableListOf<String>()
        val participantsJson = json.optJSONArray("participants")
        if (participantsJson != null) {
            for (index in 0 until participantsJson.length()) {
                participants.add(participantsJson.optString(index))
            }
        }
        return Reunion(
            id = json.optString("id"),
            title = json.optString("title"),
            dateEpochMs = json.optLong("dateEpochMs"),
            audioFilePath = json.optString("audioFilePath").takeIf { it.isNotBlank() && it != "null" },
            durationMs = json.optLong("durationMs"),
            participants = participants,
            speakers = speakers,
            segments = segments,
            dossierId = json.optString("dossierId").takeIf { it.isNotBlank() && it != "null" },
            exportee = json.optBoolean("exportee", false)
        )
    }

    @Synchronized
    fun loadDossiers(): List<Dossier> {
        if (!dossiersFile.exists()) return emptyList()
        val array = JSONArray(dossiersFile.readText())
        val result = mutableListOf<Dossier>()
        for (index in 0 until array.length()) {
            val json = array.getJSONObject(index)
            result.add(
                Dossier(
                    id = json.optString("id"),
                    nom = json.optString("nom"),
                    parentId = json.optString("parentId").takeIf { it.isNotBlank() && it != "null" }
                )
            )
        }
        return result
    }

    @Synchronized
    fun saveDossiers(dossiers: List<Dossier>) {
        val array = JSONArray()
        dossiers.forEach { dossier ->
            array.put(
                JSONObject().apply {
                    put("id", dossier.id)
                    put("nom", dossier.nom)
                    put("parentId", dossier.parentId ?: JSONObject.NULL)
                }
            )
        }
        dossiersFile.writeText(array.toString(2))
    }
}
