package com.xaviertouret.reunicr.cr

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.xaviertouret.reunicr.data.AppSettings
import com.xaviertouret.reunicr.data.ExportMode
import com.xaviertouret.reunicr.data.Reunion
import com.xaviertouret.reunicr.data.TranscriptSegment
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxExporter {

    const val DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val R_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val MAX_HEADER_WIDTH_EMU = 5943600

    private data class DocxImage(
        val bytes: ByteArray,
        val widthEmu: Int,
        val heightEmu: Int
    )

    fun exportDocx(
        reunion: Reunion,
        settings: AppSettings,
        anonymize: Boolean,
        outFile: File,
        mode: ExportMode = ExportMode.COMPLET
    ) {
        val document = if (anonymize) Anonymizer.anonymize(reunion) else reunion
        val logo = loadImage(settings.orgLogoPath, 300)
        val headerImage = loadImage(settings.headerTemplatePath, 1600)
        val contenuDocument = if (mode == ExportMode.SYNTHESE) {
            documentSyntheseXml(ExecutiveSummarizer.resumer(document), anonymize)
        } else {
            documentXml(document, anonymize)
        }
        ZipOutputStream(FileOutputStream(outFile).buffered()).use { zip ->
            fun write(name: String, content: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }

            fun write(name: String, content: String) = write(name, content.toByteArray(Charsets.UTF_8))

            write("[Content_Types].xml", contentTypesXml())
            write("_rels/.rels", rootRelsXml())
            write("word/document.xml", contenuDocument)
            write("word/styles.xml", stylesXml())
            write("word/_rels/document.xml.rels", documentRelsXml())
            write("word/header1.xml", headerXml(settings, logo, headerImage))
            write("word/_rels/header1.xml.rels", headerRelsXml(logo != null, headerImage != null))
            logo?.let { write("word/media/logo.png", it.bytes) }
            headerImage?.let { write("word/media/header.png", it.bytes) }
        }
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = DOCX_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Partager le compte rendu")
        )
    }

    fun saveToDocuments(context: Context, file: File, displayName: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, DOCX_MIME)
            put("relation", Environment.DIRECTORY_DOCUMENTS)
        }
        val uri = context.contentResolver.insert(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            values
        ) ?: return false
        val output = context.contentResolver.openOutputStream(uri) ?: return false
        output.use { out ->
            file.inputStream().use { input -> input.copyTo(out) }
        }
        return true
    }

    private fun loadImage(path: String?, maxWidthPx: Int): DocxImage? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        val bitmap = try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: Exception) {
            null
        } ?: return null
        val scaled = if (bitmap.width > maxWidthPx) {
            val ratio = maxWidthPx.toFloat() / bitmap.width
            Bitmap.createScaledBitmap(
                bitmap,
                maxWidthPx,
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val widthPx = scaled.width
        val heightPx = scaled.height
        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 90, stream)
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        return DocxImage(
            bytes = stream.toByteArray(),
            widthEmu = widthPx * 9525,
            heightEmu = heightPx * 9525
        )
    }

    private fun documentXml(reunion: Reunion, anonymized: Boolean): String {
        val body = StringBuilder()
        body.append(paragraph("Compte rendu de réunion", bold = true, sizeHalfPoints = 36, after = 240))
        if (anonymized) {
            body.append(
                paragraph(
                    "Version anonymisée : les identités ont été remplacées par des pseudonymes.",
                    bold = true,
                    sizeHalfPoints = 20,
                    after = 240
                )
            )
        }
        body.append(paragraph(reunion.title.ifBlank { "Réunion sans titre" }, bold = true, sizeHalfPoints = 28, after = 120))
        body.append(paragraph("Date : ${formatDate(reunion.dateEpochMs)}", after = 120))
        body.append(paragraph("Durée : ${formatDuration(reunion.durationMs)}", after = 120))
        body.append(
            paragraph(
                "Participants : ${reunion.participants.joinToString(", ").ifBlank { "Non renseignés" }}",
                after = 240
            )
        )

        body.append(paragraph("Relevé de décisions", bold = true, sizeHalfPoints = 28, after = 120))
        val decisions = reunion.segments.filter { it.isDecision }
        if (decisions.isEmpty()) {
            body.append(paragraph("Aucune décision relevée.", after = 240))
        } else {
            body.append(decisionsTable(decisions))
        }

        body.append(paragraph("Transcription", bold = true, sizeHalfPoints = 28, after = 120))
        if (reunion.segments.isEmpty()) {
            body.append(paragraph("Aucune transcription.", after = 120))
        }
        reunion.segments.forEach { segment ->
            val speaker = reunion.speakers.firstOrNull { it.id == segment.speakerId }?.name
                ?: "Intervention"
            val prefix = if (segment.isDecision) "[$speaker — Décision] " else "$speaker : "
            body.append(paragraphWithBoldPrefix(prefix, segment.text))
        }

        return envelope(body)
    }

    private fun envelope(body: CharSequence): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="$W_NS" xmlns:r="$R_NS">
<w:body>
$body
<w:sectPr>
<w:headerReference w:type="default" r:id="rIdHeader"/>
<w:pgSz w:w="11906" w:h="16838"/>
<w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="426" w:footer="426" w:gutter="0"/>
</w:sectPr>
</w:body>
</w:document>"""

    private fun documentSyntheseXml(synthese: SyntheseExecutive, anonymized: Boolean): String {
        val body = StringBuilder()
        body.append(paragraph("Synthèse exécutive de réunion", bold = true, sizeHalfPoints = 36, after = 240))
        if (anonymized) {
            body.append(
                paragraph(
                    "Version anonymisée : les identités ont été remplacées par des pseudonymes.",
                    bold = true,
                    sizeHalfPoints = 20,
                    after = 240
                )
            )
        }
        body.append(paragraph(synthese.titre, bold = true, sizeHalfPoints = 28, after = 120))
        body.append(paragraph("Date : ${synthese.dateLabel}", after = 120))
        body.append(paragraph("Durée : ${synthese.dureeLabel}", after = 120))
        body.append(paragraph("Participants : ${synthese.participantsLabel}", after = 240))

        body.append(paragraph("Points clés", bold = true, sizeHalfPoints = 28, after = 120))
        if (synthese.pointsCles.isEmpty()) {
            body.append(paragraph("Aucun point clé identifié.", after = 120))
        }
        synthese.pointsCles.forEach { point ->
            body.append(paragraphWithBoldPrefix("${point.locuteur} : ", point.texte))
        }

        body.append(paragraph("Relevé de décisions", bold = true, sizeHalfPoints = 28, after = 120))
        if (synthese.decisions.isEmpty()) {
            body.append(paragraph("Aucune décision relevée.", after = 240))
        } else {
            body.append(decisionsTable(synthese.decisions))
        }

        body.append(paragraph("Actions à suivre", bold = true, sizeHalfPoints = 28, after = 120))
        if (synthese.actions.isEmpty()) {
            body.append(paragraph("Aucune action identifiée.", after = 120))
        }
        synthese.actions.forEach { action ->
            val details = listOfNotNull(
                action.responsable.takeIf { it.isNotBlank() }?.let { "Responsable : $it" },
                action.echeance.takeIf { it.isNotBlank() }?.let { "Échéance : $it" }
            ).joinToString(" — ")
            val suffixe = if (details.isNotBlank()) " ($details)" else ""
            body.append(paragraph("• ${action.decision}$suffixe", after = 100))
        }

        body.append(
            paragraph(
                "Synthèse générée localement à partir de la transcription " +
                    "(${synthese.nombreMots} mots, ≈ ${synthese.nombrePagesEstime} page(s)). " +
                    "La transcription complète reste disponible dans l'application.",
                after = 120
            )
        )
        return envelope(body)
    }

    private fun decisionsTable(decisions: List<TranscriptSegment>): String {
        val widths = listOf(600, 4738, 2200, 2100)
        val headerTexts = listOf("N°", "Décision", "Responsable", "Échéance")
        val headerRow = widths.indices.joinToString("") { index ->
            cell(widths[index], headerTexts[index], bold = true)
        }
        val rows = decisions.mapIndexed { index, segment ->
            val texts = listOf(
                "${index + 1}",
                segment.text,
                segment.decisionResponsible.ifBlank { "—" },
                segment.decisionDueDate.ifBlank { "—" }
            )
            widths.indices.joinToString("") { column -> cell(widths[column], texts[column]) }
        }.joinToString("")
        val borders = listOf("top", "left", "bottom", "right", "insideH", "insideV").joinToString("") { edge ->
            "<w:$edge w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"auto\"/>"
        }
        val grid = widths.joinToString("") { "<w:gridCol w:w=\"$it\"/>" }
        return """<w:tbl>
<w:tblPr><w:tblW w:w="9638" w:type="dxa"/><w:tblBorders>$borders</w:tblBorders></w:tblPr>
<w:tblGrid>$grid</w:tblGrid>
<w:tr>$headerRow</w:tr>
$rows
</w:tbl>"""
    }

    private fun cell(width: Int, text: String, bold: Boolean = false): String =
        "<w:tc><w:tcPr><w:tcW w:w=\"$width\" w:type=\"dxa\"/></w:tcPr>${paragraph(text, bold = bold, after = 40)}</w:tc>"

    private fun paragraph(
        text: String,
        bold: Boolean = false,
        sizeHalfPoints: Int? = null,
        after: Int = 120
    ): String {
        val boldTag = if (bold) "<w:b/>" else ""
        val sizeTag = sizeHalfPoints?.let { "<w:sz w:val=\"$it\"/><w:szCs w:val=\"$it\"/>" }.orEmpty()
        return "<w:p><w:pPr><w:spacing w:after=\"$after\"/></w:pPr>" +
            "<w:r><w:rPr>$boldTag$sizeTag</w:rPr><w:t xml:space=\"preserve\">${escapeXml(text)}</w:t></w:r></w:p>"
    }

    private fun paragraphWithBoldPrefix(prefix: String, text: String): String =
        "<w:p><w:pPr><w:spacing w:after=\"120\"/></w:pPr>" +
            "<w:r><w:rPr><w:b/></w:rPr><w:t xml:space=\"preserve\">${escapeXml(prefix)}</w:t></w:r>" +
            "<w:r><w:t xml:space=\"preserve\">${escapeXml(text)}</w:t></w:r></w:p>"

    private fun headerXml(settings: AppSettings, logo: DocxImage?, headerImage: DocxImage?): String {
        val content = StringBuilder()
        if (headerImage != null) content.append(imageParagraph("rIdHeaderImage", headerImage))
        if (logo != null) content.append(imageParagraph("rIdLogo", logo))
        if (settings.orgName.isNotBlank()) {
            content.append(paragraph(settings.orgName, bold = true, after = 40))
        }
        if (settings.orgAddress.isNotBlank()) {
            content.append(paragraph(settings.orgAddress, after = 40))
        }
        if (content.isEmpty()) content.append("<w:p/>")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:hdr xmlns:w="$W_NS" xmlns:r="$R_NS">
$content
</w:hdr>"""
    }

    private fun imageParagraph(relationshipId: String, image: DocxImage): String {
        val scale = if (image.widthEmu > MAX_HEADER_WIDTH_EMU) {
            MAX_HEADER_WIDTH_EMU.toFloat() / image.widthEmu
        } else {
            1f
        }
        val cx = (image.widthEmu * scale).toInt()
        val cy = (image.heightEmu * scale).toInt()
        return """<w:p><w:r><w:drawing>
<wp:inline xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
<wp:extent cx="$cx" cy="$cy"/>
<wp:docPr id="1" name="image"/>
<a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
<a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
<pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
<pic:nvPicPr><pic:cNvPr id="1" name="image.png"/><pic:cNvPicPr/></pic:nvPicPr>
<pic:blipFill><a:blip r:embed="$relationshipId" xmlns:r="$R_NS"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>
<pic:spPr><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>
</pic:pic>
</a:graphicData>
</a:graphic>
</wp:inline>
</w:drawing></w:r></w:p>"""
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Default Extension="png" ContentType="image/png"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
<Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="$REL_NS">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private fun documentRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="$REL_NS">
<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
<Relationship Id="rIdHeader" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>
</Relationships>"""

    private fun headerRelsXml(hasLogo: Boolean, hasHeaderImage: Boolean): String {
        val relationships = StringBuilder()
        if (hasLogo) {
            relationships.append(
                "<Relationship Id=\"rIdLogo\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"media/logo.png\"/>"
            )
        }
        if (hasHeaderImage) {
            relationships.append(
                "<Relationship Id=\"rIdHeaderImage\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"media/header.png\"/>"
            )
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="$REL_NS">
$relationships
</Relationships>"""
    }

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="$W_NS">
<w:docDefaults>
<w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:sz w:val="22"/><w:szCs w:val="22"/></w:rPr></w:rPrDefault>
</w:docDefaults>
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
</w:styles>"""

    private fun escapeXml(text: String): String = buildString {
        text.forEach { char ->
            when (char) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(char)
            }
        }
    }

    private fun formatDate(epochMs: Long): String =
        SimpleDateFormat("EEEE d MMMM yyyy 'à' HH:mm", Locale.FRANCE).format(Date(epochMs))

    private fun formatDuration(ms: Long): String {
        val totalSeconds = ms / 1000
        return "%02d:%02d:%02d".format(
            totalSeconds / 3600,
            (totalSeconds % 3600) / 60,
            totalSeconds % 60
        )
    }
}
