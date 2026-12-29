package dev.edgardeleonortega.teloanoto.domain

import java.security.SecureRandom

data class PasswordOptions(
    val length: Int = 20,
    val uppercase: Boolean = true,
    val digits: Boolean = true,
    val symbols: Boolean = true,
    /** Skip characters that are easy to mix up when typing by hand. */
    val avoidSimilar: Boolean = false,
)

object PasswordGenerator {
    val LENGTHS = 8..64

    private const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
    private const val DIGITS = "0123456789"

    /** Accepted by nearly every site. */
    private const val SYMBOLS = "!@#$%&*-_=+?."
    private const val SIMILAR = "0Oo1lI"

    private val random = SecureRandom()

    fun generate(options: PasswordOptions): String {
        val groups = buildList {
            add(LOWERCASE)
            if (options.uppercase) add(LOWERCASE.uppercase())
            if (options.digits) add(DIGITS)
            if (options.symbols) add(SYMBOLS)
        }.map { group -> if (options.avoidSimilar) group.filter { it !in SIMILAR } else group }
        val all = groups.joinToString("")
        val length = options.length.coerceIn(LENGTHS)
        // Sites want at least one of each kind. Retrying keeps every valid password equally likely,
        // forcing one into place wouldn't.
        while (true) {
            val password = String(CharArray(length) { all[random.nextInt(all.length)] })
            if (groups.all { group -> password.any { it in group } }) return password
        }
    }
}
