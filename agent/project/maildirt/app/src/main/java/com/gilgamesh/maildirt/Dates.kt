package com.gilgamesh.maildirt

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_TIME: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm").withZone(ZoneId.systemDefault())

/** The one date format used by lists, message headers and quotes. */
internal fun formatDateTime(timestamp: Long): String = DATE_TIME.format(Instant.ofEpochMilli(timestamp))
