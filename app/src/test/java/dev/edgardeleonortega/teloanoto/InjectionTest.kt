package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.ShoppingItem
import dev.edgardeleonortega.teloanoto.domain.ShoppingList
import dev.edgardeleonortega.teloanoto.domain.TaskItem
import dev.edgardeleonortega.teloanoto.domain.TaskList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Whatever the user types is data, never code. */
class InjectionTest {
    private val attacks = listOf(
        "'; DROP TABLE notes; --",
        "' OR '1'='1",
        "<script>alert(1)</script>",
        "Leche\nx Falso",
        "Leche\rx Falso",
        "Leche\r\n- none Falso",
    )

    @Test
    fun oneItemStaysOneItem() {
        for (text in attacks) {
            val item = ShoppingList.parse(ShoppingList.encode(listOf(ShoppingItem(0, text, false)))).single()
            assertEquals(text.replace('\n', ' ').replace('\r', ' '), item.text)
            val task = TaskList.parse(TaskList.encode(listOf(TaskItem(0, text, false)))).single()
            assertEquals(item.text, task.text)
        }
    }

    /** No web views, no SQL built by hand, no internet. */
    @Test
    fun codeHasNoRiskyPieces() {
        val main = File("src/main")
        assertTrue("Run from the app module", main.isDirectory)
        val risky = Regex("WebView|fromHtml|rawQuery|RawQuery|SimpleSQLiteQuery|compileStatement|execSQL\\((?!\"[^\"$]*\"\\))")
        val found = main.walk().filter { it.extension == "kt" }
            .flatMap { file -> file.readLines().filter(risky::containsMatchIn).map { "${file.name}: ${it.trim()}" } }
            .toList()
        assertEquals(emptyList<String>(), found)

        val manifest = File(main, "AndroidManifest.xml").readText()
        assertTrue(Regex("permission\\.INTERNET\"\\s+tools:node=\"remove\"").containsMatchIn(manifest))
    }
}
