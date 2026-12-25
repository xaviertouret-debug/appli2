package com.xaviertouret.reunicr.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDate(epochMs: Long): String =
    SimpleDateFormat("EEEE d MMMM yyyy 'à' HH:mm", Locale.FRANCE).format(Date(epochMs))

fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%02d:%02d:%02d".format(
        totalSeconds / 3600,
        (totalSeconds % 3600) / 60,
        totalSeconds % 60
    )
}

fun docxFileName(title: String): String {
    val safe = title
        .replace(Regex("[^A-Za-z0-9À-ÿ_-]+"), "_")
        .trim('_')
        .ifBlank { "reunion" }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.FRANCE).format(Date())
    return "CR_${safe}_$stamp.docx"
}
