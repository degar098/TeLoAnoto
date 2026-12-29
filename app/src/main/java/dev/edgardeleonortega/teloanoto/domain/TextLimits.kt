package dev.edgardeleonortega.teloanoto.domain

/**
 * In characters. Android can't read database rows over 2 MB, so without a limit a huge paste would
 * crash the app every time it opened.
 */
object TextLimits {
    const val TITLE = 200
    const val BODY = 300_000

    /** Shopping and task lists. */
    const val LINE = 500
    const val LINES = 500

    /** Passwords. */
    const val FIELD = 500
    const val FIELD_NOTE = 1_000
    const val ENTRIES = 200
}

/** Cuts without splitting an emoji in half. */
fun String.limitedTo(max: Int): String = when {
    length <= max -> this
    max > 0 && this[max - 1].isHighSurrogate() -> substring(0, max - 1)
    else -> substring(0, max)
}

/**
 * Same length, no line breaks. Lists are saved one item per line, so a pasted "\n" (or "\r") would
 * create fake items.
 */
fun String.singleLine(): String = replace('\n', ' ').replace('\r', ' ')
