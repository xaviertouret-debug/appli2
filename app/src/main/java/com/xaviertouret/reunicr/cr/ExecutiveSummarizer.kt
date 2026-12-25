package com.xaviertouret.reunicr.cr

import com.xaviertouret.reunicr.data.Reunion
import com.xaviertouret.reunicr.data.TranscriptSegment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PointCle(
    val locuteur: String,
    val texte: String
)

data class ActionSuivre(
    val decision: String,
    val responsable: String,
    val echeance: String
)

data class SyntheseExecutive(
    val titre: String,
    val dateLabel: String,
    val dureeLabel: String,
    val participantsLabel: String,
    val pointsCles: List<PointCle>,
    val decisions: List<TranscriptSegment>,
    val actions: List<ActionSuivre>,
    val nombreMots: Int,
    val nombrePagesEstime: Int
)

object ExecutiveSummarizer {

    private const val MAX_POINTS_CLES = 5
    private const val MAX_DECISIONS = 10
    private const val MAX_ACTIONS = 8
    private const val MAX_CARACTERES_POINT = 300
    private const val MOTS_PAR_PAGE = 450

    private val MOTS_CLES = listOf(
        "décid", "valid", "approuv", "acte", "actons", "responsable", "échéance",
        "budget", "planning", "délai", "action", "prochain", "conclus", "lancer",
        "reprendre", "suivre", "point d'étape"
    )

    fun resumer(reunion: Reunion): SyntheseExecutive {
        val decisions = reunion.segments.filter { it.isDecision && it.text.isNotBlank() }
        val candidats = reunion.segments.filter { !it.isDecision && it.text.isNotBlank() }

        val segmentsRetenus = candidats
            .map { segment -> segment to score(segment.text) }
            .sortedWith(
                compareByDescending<Pair<TranscriptSegment, Int>> { it.second }
                    .thenByDescending { it.first.text.length }
            )
            .take(MAX_POINTS_CLES)
            .map { it.first }

        val pointsCles = segmentsRetenus.map { segment ->
            PointCle(
                locuteur = reunion.speakers.firstOrNull { it.id == segment.speakerId }?.name
                    ?: "Intervention",
                texte = tronquer(segment.text, MAX_CARACTERES_POINT)
            )
        }

        val decisionsRetenues = decisions.take(MAX_DECISIONS)
        val actions = decisions
            .filter { it.decisionResponsible.isNotBlank() || it.decisionDueDate.isNotBlank() }
            .take(MAX_ACTIONS)
            .map { ActionSuivre(it.text, it.decisionResponsible, it.decisionDueDate) }

        val nombreMots = pointsCles.sumOf { compterMots(it.texte) }
            + decisionsRetenues.sumOf { compterMots(it.text) }
            + actions.sumOf { action ->
                compterMots("${action.decision} ${action.responsable} ${action.echeance}")
            } + 60

        return SyntheseExecutive(
            titre = reunion.title.ifBlank { "Réunion sans titre" },
            dateLabel = formatDate(reunion.dateEpochMs),
            dureeLabel = formatDuree(reunion.durationMs),
            participantsLabel = reunion.participants.joinToString(", ").ifBlank { "Non renseignés" },
            pointsCles = pointsCles,
            decisions = decisionsRetenues,
            actions = actions,
            nombreMots = nombreMots,
            nombrePagesEstime = maxOf(1, (nombreMots + MOTS_PAR_PAGE - 1) / MOTS_PAR_PAGE)
        )
    }

    private fun score(texte: String): Int {
        val bas = texte.lowercase(Locale.FRANCE)
        val occurrences = MOTS_CLES.count { bas.contains(it) }
        return occurrences * 2 + if (texte.length >= 120) 1 else 0
    }

    private fun tronquer(texte: String, max: Int): String {
        if (texte.length <= max) return texte
        val coupe = texte.take(max)
        val dernierEspacement = coupe.lastIndexOf(' ')
        return (if (dernierEspacement > 0) coupe.take(dernierEspacement) else coupe) + "…"
    }

    private fun compterMots(texte: String): Int =
        texte.split(Regex("\\s+")).count { it.isNotBlank() }

    private fun formatDate(epochMs: Long): String =
        SimpleDateFormat("EEEE d MMMM yyyy 'à' HH:mm", Locale.FRANCE).format(Date(epochMs))

    private fun formatDuree(ms: Long): String {
        val totalSecondes = ms / 1000
        return "%02d:%02d:%02d".format(
            totalSecondes / 3600,
            (totalSecondes % 3600) / 60,
            totalSecondes % 60
        )
    }
}
