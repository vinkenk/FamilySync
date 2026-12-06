package com.familyhub.app.ui.chat

/** True for short messages made only of emoji (no letters, digits or punctuation), shown big. */
fun isOnlyEmoji(text: String): Boolean {
    val t = text.trim()
    return t.isNotEmpty() && t.length <= 12 && t.none { it.isLetterOrDigit() || it in ".,!?" }
}
