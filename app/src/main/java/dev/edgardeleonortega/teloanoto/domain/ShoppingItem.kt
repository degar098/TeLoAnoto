package dev.edgardeleonortega.teloanoto.domain

/** [id] is only for the UI, it isn't saved. */
data class ShoppingItem(val id: Long, val text: String, val done: Boolean)

/** One item per line: "x milk" (bought) or "- bread". */
object ShoppingList {
    private const val DONE = "x "
    private const val PENDING = "- "

    fun parse(body: String): List<ShoppingItem> = body.lines()
        .filter { it.length > 2 }
        .mapIndexed { i, line -> ShoppingItem(i.toLong(), line.substring(2), line.startsWith(DONE)) }

    /**
     * For the widget. The list may have changed since it was drawn, so the text has to match too.
     */
    fun withDone(body: String, index: Int, text: String, done: Boolean): String {
        val items = parse(body)
        val target = items.getOrNull(index)?.takeIf { it.text == text } ?: items.firstOrNull { it.text == text } ?: return body
        return encode(items.map { if (it.id == target.id) it.copy(done = done) else it })
    }

    fun encode(items: List<ShoppingItem>): String = items
        .map { it.copy(text = it.text.singleLine().trim()) }
        .filter { it.text.isNotEmpty() }
        .joinToString("\n") { (if (it.done) DONE else PENDING) + it.text }
}
