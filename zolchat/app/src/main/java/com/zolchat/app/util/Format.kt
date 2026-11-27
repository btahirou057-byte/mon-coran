package com.zolchat.app.util

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val timeFormat get() = SimpleDateFormat("HH:mm", Locale.FRANCE)
private val dateFormat get() = SimpleDateFormat("dd/MM/yy", Locale.FRANCE)
private val dayFormat get() = SimpleDateFormat("EEEE d MMMM yyyy", Locale.FRANCE)

fun formatTime(ts: Timestamp?): String = ts?.let { timeFormat.format(it.toDate()) } ?: ""

private fun isSameDay(a: Date, b: Date): Boolean {
    val ca = Calendar.getInstance().apply { time = a }
    val cb = Calendar.getInstance().apply { time = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

private fun isYesterday(d: Date): Boolean {
    val y = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time
    return isSameDay(d, y)
}

/** "14:05", "Hier" ou "12/03/25" pour la liste des discussions. */
fun formatChatDate(ts: Timestamp?): String {
    val d = ts?.toDate() ?: return ""
    return when {
        isSameDay(d, Date()) -> timeFormat.format(d)
        isYesterday(d) -> "Hier"
        else -> dateFormat.format(d)
    }
}

/** En-tête de jour dans une discussion : "Aujourd'hui", "Hier", "lundi 3 mars 2025". */
fun formatDayHeader(ts: Timestamp?): String {
    val d = ts?.toDate() ?: return "Aujourd'hui"
    return when {
        isSameDay(d, Date()) -> "Aujourd'hui"
        isYesterday(d) -> "Hier"
        else -> dayFormat.format(d).replaceFirstChar { it.uppercase() }
    }
}

fun sameDay(a: Timestamp?, b: Timestamp?): Boolean {
    if (a == null || b == null) return a == b
    return isSameDay(a.toDate(), b.toDate())
}

fun formatLastSeen(ts: Timestamp?): String {
    val d = ts?.toDate() ?: return ""
    return when {
        isSameDay(d, Date()) -> "vu(e) aujourd'hui à ${timeFormat.format(d)}"
        isYesterday(d) -> "vu(e) hier à ${timeFormat.format(d)}"
        else -> "vu(e) le ${dateFormat.format(d)}"
    }
}

fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.FRANCE, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.FRANCE, "%d:%02d", m, s)
}

fun formatFileSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 -> "$bytes o"
    bytes < 1024 * 1024 -> String.format(Locale.FRANCE, "%.0f Ko", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.FRANCE, "%.1f Mo", bytes / (1024.0 * 1024))
    else -> String.format(Locale.FRANCE, "%.1f Go", bytes / (1024.0 * 1024 * 1024))
}
