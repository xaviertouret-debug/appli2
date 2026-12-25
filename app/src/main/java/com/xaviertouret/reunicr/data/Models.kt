package com.xaviertouret.reunicr.data

import java.util.UUID

data class Speaker(
    val id: String = UUID.randomUUID().toString(),
    var name: String = ""
)

data class TranscriptSegment(
    val id: String = UUID.randomUUID().toString(),
    var speakerId: String? = null,
    var text: String = "",
    var timestampMs: Long = 0,
    var isDecision: Boolean = false,
    var decisionResponsible: String = "",
    var decisionDueDate: String = ""
)

data class Reunion(
    val id: String = UUID.randomUUID().toString(),
    var title: String = "",
    var dateEpochMs: Long = System.currentTimeMillis(),
    var audioFilePath: String? = null,
    var durationMs: Long = 0,
    var participants: MutableList<String> = mutableListOf(),
    var speakers: MutableList<Speaker> = mutableListOf(),
    var segments: MutableList<TranscriptSegment> = mutableListOf(),
    var dossierId: String? = null,
    var exportee: Boolean = false
)

data class Dossier(
    val id: String = UUID.randomUUID().toString(),
    var nom: String = "",
    var parentId: String? = null
)

data class AppSettings(
    var orgName: String = "",
    var orgAddress: String = "",
    var orgLogoPath: String? = null,
    var headerTemplatePath: String? = null,
    var userName: String = "",
    var anonymizeByDefault: Boolean = false
)

enum class ExportMode {
    COMPLET,
    SYNTHESE
}

data class RecordingState(
    val active: Boolean = false,
    val reunionId: String? = null,
    val elapsedMs: Long = 0,
    val partialText: String = "",
    val error: String? = null,
    val currentSpeakerId: String? = null
)
