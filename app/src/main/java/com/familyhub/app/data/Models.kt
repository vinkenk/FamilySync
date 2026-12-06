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
)

/** A calendar entry (families/{fid}/events/{id}). */
data class FamilyEvent(
    val id: String,
    val title: String,
    val notes: String,
    val startMillis: Long,
    val allDay: Boolean,
    val createdBy: String,
    val createdByName: String,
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
)

/** One line of a list (families/{fid}/lists/{listId}/items/{id}). */
data class ListItem(
    val id: String,
    val text: String,
    val done: Boolean,
    val createdByName: String,
    val createdAt: Long,
    val assigneeId: String? = null,
    val assigneeName: String = "",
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
)
