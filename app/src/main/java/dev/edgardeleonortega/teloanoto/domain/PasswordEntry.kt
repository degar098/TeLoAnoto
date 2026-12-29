package dev.edgardeleonortega.teloanoto.domain

import org.json.JSONArray
import org.json.JSONObject

/** [id] is only for the UI, it isn't saved. */
data class PasswordEntry(
    val id: Long,
    val service: String = "",
    val user: String = "",
    val password: String = "",
    val note: String = "",
) {
    val isBlank: Boolean get() = service.isBlank() && user.isBlank() && password.isEmpty() && note.isBlank()

    /** Keeps the password out of logs and crash reports. */
    override fun toString() = "PasswordEntry(id=$id)"
}

/** Entries as JSON. Only in memory, it gets encrypted before saving. */
object PasswordEntries {
    fun encode(entries: List<PasswordEntry>): ByteArray {
        val array = JSONArray()
        for (e in entries) {
            if (e.isBlank) continue
            array.put(
                JSONObject()
                    .put("service", e.service)
                    .put("user", e.user)
                    .put("password", e.password)
                    .put("note", e.note),
            )
        }
        return array.toString().toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray): List<PasswordEntry> {
        val array = JSONArray(String(bytes, Charsets.UTF_8))
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            PasswordEntry(
                id = i.toLong(),
                service = o.optString("service"),
                user = o.optString("user"),
                password = o.optString("password"),
                note = o.optString("note"),
            )
        }
    }
}
