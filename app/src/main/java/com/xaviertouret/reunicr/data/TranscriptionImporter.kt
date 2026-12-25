package com.xaviertouret.reunicr.data

object TranscriptionImporter {

    private val ligneAvecLocuteur = Regex("^([A-ZÀ-Þ][\\wÀ-ÿ'’ -]{0,40}?)\\s*:\\s+(.+)$")

    fun importerTexte(titre: String, contenu: String, dossierId: String? = null): Reunion {
        val reunion = Reunion(
            title = titre.ifBlank { "Import transcription" },
            dossierId = dossierId
        )
        contenu.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { ligne ->
                val correspondance = ligneAvecLocuteur.matchEntire(ligne)
                if (correspondance != null) {
                    val nom = correspondance.groupValues[1].trim()
                    val texte = correspondance.groupValues[2].trim()
                    val locuteur = reunion.speakers.firstOrNull { it.name.equals(nom, ignoreCase = true) }
                        ?: Speaker(name = nom).also { reunion.speakers.add(it) }
                    if (reunion.participants.none { it.equals(nom, ignoreCase = true) }) {
                        reunion.participants.add(nom)
                    }
                    reunion.segments.add(
                        TranscriptSegment(speakerId = locuteur.id, text = texte)
                    )
                } else if (reunion.segments.isNotEmpty()) {
                    val precedent = reunion.segments.last()
                    precedent.text = (precedent.text + " " + ligne).trim()
                } else {
                    reunion.segments.add(TranscriptSegment(text = ligne))
                }
            }
        return reunion
    }
}
