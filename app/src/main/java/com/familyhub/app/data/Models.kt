package com.familyhub.app.data

/** The signed-in person's own record (users/{uid}). */
data class UserProfile(
    val uid: String,
    val name: String,
    val email: String,
    val familyId: String?,
)

data class Family(
    val id: String,
    val name: String,
    val inviteCode: String,
    val ownerId: String,
)

enum class Role(val label: String) {
    PARENT("Parent"),
    CHILD("Child"),
    OTHER("Other");

    companion object {
        fun from(value: String?): Role = entries.firstOrNull { it.name == value } ?: OTHER
    }
}

/** A family member (families/{fid}/members/{uid}). */
data class Member(
    val uid: String,
    val name: String,
    val role: Role,
    val colorIndex: Int,
    /** Animal avatar, e.g. "🦊". Empty = show initials. */
    val emoji: String = "",
    /** Stars earned by finishing jobs, spent on rewards. */
    val stars: Int = 0,
)

/** Something stars can be swapped for (families/{fid}/rewards/{id}). */
data class Reward(
    val id: String,
    val title: String,
    val emoji: String,
    val cost: Int,
)

/** Emoji choices used across the app. */
object Emojis {
    val avatars = listOf("🦁", "🐼", "🦊", "🐸", "🦄", "🐙", "🐯", "🐨", "🐵", "🐧", "🦖", "🐝", "🐶", "🐱", "🐰", "🐻", "🐳", "🦉", "🐢", "🦋")
    val events = listOf("📅", "🎂", "⚽", "🏊", "🎹", "🏫", "🦷", "🩺", "🎉", "✈️", "🏕️", "🎬", "🍕", "🛒", "🎨", "📚", "🐶", "💼")
    val lists = listOf("🛒", "✅", "🧹", "🧺", "🍳", "🐾", "🌱", "📚", "🎒", "🎁", "🧸", "🚗")
    val rewards = listOf("🍦", "🎮", "📺", "🍕", "🎬", "🧸", "🛝", "🍫", "🎨", "🌙", "🚲", "💰")
    val stickers = listOf("👍", "❤️", "😂", "🎉", "🥳", "😍", "🍕", "🏠", "👋", "🙏", "😴", "🤗")
}

/** A calendar entry (families/{fid}/events/{id}). */
data class FamilyEvent(
    val id: String,
    val title: String,
    val notes: String,
    val startMillis: Long,
    val allDay: Boolean,
    val createdBy: String,
    val createdByName: String,
    val emoji: String = "📅",
)

enum class ListType(val label: String) {
    SHOPPING("Shopping"),
    TODO("To-do");

    companion object {
        fun from(value: String?): ListType = entries.firstOrNull { it.name == value } ?: TODO
    }
}

/** A shared list (families/{fid}/lists/{id}). */
data class FamilyList(
    val id: String,
    val name: String,
    val type: ListType,
    val createdAt: Long,
    val emoji: String = "",
) {
    val displayEmoji: String get() = emoji.ifEmpty { if (type == ListType.SHOPPING) "🛒" else "✅" }
}

/** One line of a list (families/{fid}/lists/{listId}/items/{id}). */
data class ListItem(
    val id: String,
    val text: String,
    val done: Boolean,
    val createdByName: String,
    val createdAt: Long,
    val assigneeId: String? = null,
    val assigneeName: String = "",
    /** Stars earned by whoever ticks it off. */
    val stars: Int = 1,
    /** Who ticked it off, so un-ticking takes their star back. */
    val doneBy: String? = null,
)

/** A family chat message (families/{fid}/messages/{id}). */
data class Message(
    val id: String,
    val text: String,
    val senderId: String,
    val senderName: String,
    val sentAt: Long,
    /** Emoji -> uids of the people who reacted with it. */
    val reactions: Map<String, List<String>> = emptyMap(),
    /** Set in shared-event chats, where several families talk. */
    val familyName: String = "",
)

/**
 * A plan several families share, like a staycation or a party
 * (sharedEvents/{id}). Each joined family sees it in its own calendar.
 */
data class SharedEvent(
    val id: String,
    val title: String,
    val emoji: String,
    val notes: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val inviteCode: String,
    val familyIds: List<String>,
    /** familyId -> family name, for the families taking part. */
    val familyNames: Map<String, String>,
    val createdByFamily: String,
    val createdByName: String,
)

/** Whether one person is coming to a shared event (sharedEvents/{id}/attendees/{uid}). */
data class Attendee(
    val uid: String,
    val familyId: String,
    val familyName: String,
    val name: String,
    val emoji: String,
    val colorIndex: Int,
    val going: Boolean,
)

/** A line on a shared event's packing/to-do list (sharedEvents/{id}/items/{itemId}). */
data class SharedItem(
    val id: String,
    val text: String,
    val done: Boolean,
    val createdByName: String,
    val familyName: String,
    val createdAt: Long,
    val stars: Int = 1,
    val doneBy: String? = null,
    val doneByFamily: String? = null,
)
