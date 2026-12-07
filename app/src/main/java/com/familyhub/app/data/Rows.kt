package com.familyhub.app.data

import kotlinx.serialization.Serializable

// Rows as they come from the database (column names in snake_case are mapped
// to these camelCase names). Kept separate from the app's own models.

@Serializable
data class ProfileRow(val id: String, val name: String = "", val email: String = "", val familyId: String? = null, val theme: String = "")

@Serializable
data class FamilyRow(
    val id: String,
    val name: String,
    val inviteCode: String,
    val friendCode: String? = null,
    val ownerId: String,
    val callLink: String = "",
)

@Serializable
data class MemberRow(
    val familyId: String,
    val userId: String,
    val name: String,
    val role: String,
    val colorIndex: Int = 0,
    val emoji: String = "",
    val stars: Int = 0,
    val messenger: String = "",
)

@Serializable
data class EventRow(
    val id: String,
    val familyId: String,
    val title: String,
    val notes: String = "",
    val startMillis: Long,
    val endMillis: Long = 0,
    val allDay: Boolean = false,
    val emoji: String = "📅",
    val visibility: String = "private",
    val createdBy: String? = null,
    val createdByName: String = "",
)

@Serializable
data class ListRow(val id: String, val familyId: String, val name: String, val type: String, val emoji: String = "", val createdAt: Long = 0)

@Serializable
data class ItemRow(
    val id: String,
    val listId: String,
    val familyId: String,
    val text: String,
    val done: Boolean = false,
    val createdBy: String? = null,
    val createdByName: String = "",
    val createdAt: Long = 0,
    val assigneeId: String? = null,
    val assigneeName: String = "",
    val assignedBy: String? = null,
    val assignedByName: String = "",
    val assignedAt: Long = 0,
    val stars: Int = 1,
    val doneBy: String? = null,
)

@Serializable
data class MessageRow(
    val id: String,
    val familyId: String,
    val senderId: String? = null,
    val senderName: String = "",
    val text: String,
    val reactions: Map<String, List<String>> = emptyMap(),
    val sentAt: Long = 0,
)

@Serializable
data class RewardRow(val id: String, val familyId: String, val title: String, val emoji: String = "🎁", val cost: Int)

@Serializable
data class SharedEventRow(
    val id: String,
    val title: String,
    val emoji: String = "🏖️",
    val notes: String = "",
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean = true,
    val inviteCode: String,
    val createdByFamily: String,
    val createdByName: String = "",
)

@Serializable
data class SharedFamilyRow(val eventId: String, val familyId: String, val familyName: String)

@Serializable
data class AttendeeRow(
    val eventId: String,
    val userId: String,
    val familyId: String,
    val familyName: String = "",
    val name: String = "",
    val emoji: String = "",
    val colorIndex: Int = 0,
    val going: Boolean = true,
)

@Serializable
data class SharedItemRow(
    val id: String,
    val eventId: String,
    val text: String,
    val done: Boolean = false,
    val createdByName: String = "",
    val familyName: String = "",
    val createdAt: Long = 0,
    val stars: Int = 1,
    val doneBy: String? = null,
    val doneByFamily: String? = null,
)

@Serializable
data class SharedMessageRow(
    val id: String,
    val eventId: String,
    val senderId: String? = null,
    val senderName: String = "",
    val familyName: String = "",
    val text: String,
    val sentAt: Long = 0,
)

@Serializable
data class FriendshipRow(val familyA: String, val familyB: String, val nameA: String, val nameB: String)

@Serializable
data class FriendEventRow(
    val id: String,
    val familyId: String,
    val familyName: String,
    val visibility: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val title: String = "",
    val notes: String = "",
    val emoji: String = "",
)

@Serializable
data class IdRow(val id: String)
