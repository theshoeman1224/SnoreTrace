package org.snoretrace.app.domain

const val DAY_MS = 86400000L
const val BAND_BYTES = 512L * 1024 * 1024
val audioChoices = listOf(1, 7, 30, 90, 365, 0)
val statsChoices = listOf(7, 30, 90, 365, 0)

enum class Expiry { Keep, Audio, Session }

data class RetentionPolicy(val audio: Int = 7, val stats: Int = 365) {
    init { require(audio in audioChoices && stats in statsChoices) }
    fun expiry(start: Long, now: Long): Expiry = when {
        stats > 0 && start <= now - stats * DAY_MS -> Expiry.Session
        audio > 0 && start <= now - audio * DAY_MS -> Expiry.Audio
        else -> Expiry.Keep
    }
}

data class Storage(val bytes: Long = 0, val warn: Boolean = false) {
    val band get() = bytes / BAND_BYTES
    fun measured(actual: Long): Storage {
        val current = actual / BAND_BYTES
        return Storage(actual, current > band || (warn && current == band))
    }
}

fun csvRow(values: List<Any?>) = values.joinToString(",") {
    val text = it?.toString().orEmpty()
    val safe = if (it is String && text.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$text" else text
    "\"" + safe.replace("\"", "\"\"") + "\""
} + "\r\n"

enum class Appearance { System, Light, Dark }
