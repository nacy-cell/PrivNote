package com.privnote.app.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun formatTimestamp(epochMillis: Long, now: Long = System.currentTimeMillis()): String {
    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli(epochMillis).atZone(zone)
    val nowDateTime = Instant.ofEpochMilli(now).atZone(zone)
    return when {
        dateTime.toLocalDate() == nowDateTime.toLocalDate() -> dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))
        dateTime.year == nowDateTime.year -> dateTime.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
        else -> dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    }
}
