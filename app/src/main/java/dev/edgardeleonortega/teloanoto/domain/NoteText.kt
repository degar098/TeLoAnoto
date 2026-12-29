package dev.edgardeleonortega.teloanoto.domain

import java.time.format.DateTimeFormatter

/** Plain text version of a note, for exporting. */
object NoteText {
    private val DueFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    /** [detail] goes under the title, e.g. the reminder's time. */
    fun build(type: NoteType, title: String, detail: String?, body: String): String {
        require(type.canExport) { "$type can't be exported" }
        val content = when (type) {
            NoteType.SHOPPING -> ShoppingList.parse(body).joinToString("\n") { mark(it.done) + it.text }
            NoteType.TASKS -> TaskList.parse(body).joinToString("\n") {
                mark(it.done) + it.text + (it.due?.let { due -> " (${due.format(DueFormat)})" } ?: "")
            }
            else -> body.trim()
        }
        val header = listOfNotNull(title.trim(), detail).filter { it.isNotEmpty() }.joinToString("\n")
        return listOf(header, content).filter { it.isNotEmpty() }.joinToString("\n\n") + "\n"
    }

    private fun mark(done: Boolean) = if (done) "[x] " else "[ ] "

    /** A file name that works on Android and Windows, without extension. */
    fun fileName(title: String, fallback: String): String = title
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim(' ', '.')
        .limitedTo(60)
        .trim(' ', '.')
        .ifEmpty { fallback }
}
