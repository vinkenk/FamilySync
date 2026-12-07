package com.familyhub.app.calls

import java.net.URI

/** The video-call apps we recognise from a link, for the button label. Any other https link works too. */
enum class CallApp(val label: String) {
    MESSENGER("Messenger"),
    WHATSAPP("WhatsApp"),
    MEET("Google Meet"),
    ZOOM("Zoom"),
    TEAMS("Teams"),
    OTHER("video call");
}

/**
 * Video calls happen in an app the family already uses (Messenger, WhatsApp, Meet, Zoom…):
 * FamilySync keeps the links and opens them. These checks match the database's
 * (supabase/schema.sql), so a link the app accepts is one the database accepts.
 */
object CallLinks {
    const val MAX_LINK_LENGTH = 500
    const val MAX_USERNAME_LENGTH = 50

    private val URL_IN_TEXT = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val USERNAME = Regex("""[A-Za-z0-9.]{1,$MAX_USERNAME_LENGTH}""")

    /**
     * Turns what someone pasted into a clean https link, or null if it isn't one.
     * Copied invites often come with words around them ("Join my call: https://…"),
     * so the first link in the text is used. "" stays "" (no call link).
     */
    fun cleanLink(input: String): String? {
        val text = input.trim()
        if (text.isEmpty()) return ""
        var link = URL_IN_TEXT.find(text)?.value ?: text.takeUnless { it.any(Char::isWhitespace) } ?: return null
        link = link.trimEnd('.', ',', ')', '!', '?')
        if (!link.contains("://")) link = "https://$link"
        if (link.startsWith("http://", ignoreCase = true)) link = "https://" + link.substring("http://".length)
        val uri = runCatching { URI(link) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        return when {
            !uri.scheme.equals("https", ignoreCase = true) -> null
            uri.rawUserInfo != null -> null
            !host.contains('.') -> null
            link.length > MAX_LINK_LENGTH -> null
            else -> link
        }
    }

    /** Which app a call link opens, from its web address. */
    fun appFor(link: String): CallApp {
        val host = runCatching { URI(link).host }.getOrNull()?.lowercase()?.removePrefix("www.") ?: return CallApp.OTHER
        fun on(domain: String) = host == domain || host.endsWith(".$domain")
        return when {
            on("m.me") || on("messenger.com") -> CallApp.MESSENGER
            on("wa.me") || on("whatsapp.com") -> CallApp.WHATSAPP
            host == "meet.google.com" -> CallApp.MEET
            on("zoom.us") -> CallApp.ZOOM
            host == "teams.microsoft.com" || host == "teams.live.com" -> CallApp.TEAMS
            else -> CallApp.OTHER
        }
    }

    /**
     * A Messenger username from what someone typed or pasted: "ana.garcia", "@ana.garcia",
     * "m.me/ana.garcia", a facebook.com profile link or a messenger.com chat link.
     * "" stays "" (not set); null means it isn't a username.
     */
    fun cleanMessengerName(input: String): String? {
        val text = input.trim().removePrefix("@")
        if (text.isEmpty()) return ""
        if (USERNAME.matches(text) && !text.contains("..") && text.any(Char::isLetterOrDigit) &&
            !text.endsWith(".com", ignoreCase = true) && !text.equals("m.me", ignoreCase = true)
        ) {
            return text
        }
        val link = cleanLink(text) ?: return null
        val uri = runCatching { URI(link) }.getOrNull() ?: return null
        val host = uri.host.lowercase().removePrefix("www.").removePrefix("m.").removePrefix("web.")
        val parts = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        val name = when (host) {
            "me", "m.me" -> parts.firstOrNull()?.takeUnless { it == "j" }
            "messenger.com" -> if (parts.firstOrNull() == "t") parts.getOrNull(1) else null
            "facebook.com", "fb.com" ->
                if (parts.firstOrNull() == "profile.php") {
                    uri.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("id=") }?.removePrefix("id=")
                } else {
                    parts.firstOrNull()
                }
            else -> null
        }
        return name?.takeIf { USERNAME.matches(it) && it.any(Char::isLetterOrDigit) }
    }

    /** Opens a chat with this person in Messenger, where the video button starts the call. */
    fun messengerLink(username: String): String = "https://m.me/$username"
}
