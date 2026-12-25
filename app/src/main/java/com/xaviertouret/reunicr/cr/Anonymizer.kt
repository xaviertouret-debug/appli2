package com.xaviertouret.reunicr.cr

import com.xaviertouret.reunicr.data.Reunion
import com.xaviertouret.reunicr.data.Speaker
import com.xaviertouret.reunicr.data.TranscriptSegment

object Anonymizer {

    fun anonymize(reunion: Reunion): Reunion {
        val mapping = linkedMapOf<String, String>()

        fun pseudonym(name: String): String =
            mapping.getOrPut(name) { "Intervenant ${mapping.size + 1}" }

        reunion.speakers.forEach { pseudonym(it.name) }
        reunion.participants.forEach { pseudonym(it) }

        val anonymousSpeakers = reunion.speakers.map { speaker ->
            Speaker(id = speaker.id, name = pseudonym(speaker.name))
        }.toMutableList()

        val anonymousParticipants = reunion.participants.map { participant ->
            pseudonym(participant)
        }.toMutableList()

        val anonymousSegments = reunion.segments.map { segment ->
            var text = segment.text
            mapping.forEach { (realName, fakeName) ->
                if (realName.isNotBlank()) {
                    text = text.replace(
                        Regex(Regex.escape(realName), RegexOption.IGNORE_CASE),
                        fakeName
                    )
                }
            }
            TranscriptSegment(
                id = segment.id,
                speakerId = segment.speakerId,
                text = text,
                timestampMs = segment.timestampMs,
                isDecision = segment.isDecision,
                decisionResponsible = segment.decisionResponsible
                    .takeIf { it.isNotBlank() }
                    ?.let { pseudonym(it) }
                    .orEmpty(),
                decisionDueDate = segment.decisionDueDate
            )
        }.toMutableList()

        return Reunion(
            id = reunion.id,
            title = reunion.title,
            dateEpochMs = reunion.dateEpochMs,
            audioFilePath = null,
            durationMs = reunion.durationMs,
            participants = anonymousParticipants,
            speakers = anonymousSpeakers,
            segments = anonymousSegments
        )
    }
}
