package com.familyhub.app.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Friend families: two families linked with a friend code. The database's
 * friend_events() function hands out only what each family chose to show
 * ("Away" events as dates only), so nothing needs copying.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FriendsRepository {
    private val db get() = Supa.client

    private suspend fun friendsOf(fid: String): List<FriendFamily> =
        db.from("friendships").select().decodeList<FriendshipRow>().mapNotNull { f ->
            when (fid) {
                f.familyA -> FriendFamily("${f.familyA}_${f.familyB}", f.familyB, f.nameB)
                f.familyB -> FriendFamily("${f.familyA}_${f.familyB}", f.familyA, f.nameA)
                else -> null
            }
        }.sortedBy { it.name }

    fun observeFriends(fid: String): Flow<List<FriendFamily>> = live(Watch("friendships")) { friendsOf(fid) }

    suspend fun getFriends(fid: String): List<FriendFamily> = friendsOf(fid)

    /** Friend families' events from two months ago to a year ahead, refreshed every minute. */
    fun observeFriendEvents(fid: String): Flow<List<FriendEvent>> =
        observeFriends(fid).flatMapLatest { friends ->
            if (friends.isEmpty()) flowOf(emptyList()) else polling(60_000) { fetchFriendEvents() }
        }

    private suspend fun fetchFriendEvents(): List<FriendEvent> {
        val day = 24 * 3_600_000L
        val now = System.currentTimeMillis()
        return db.postgrest.rpc("friend_events", buildJsonObject {
            put("p_from", now - 62 * day)
            put("p_to", now + 400 * day)
        }).decodeList<FriendEventRow>().map {
            FriendEvent(
                id = it.id,
                familyId = it.familyId,
                familyName = it.familyName,
                visibility = Visibility.from(it.visibility),
                startMillis = it.startMillis,
                endMillis = it.endMillis,
                allDay = it.allDay,
                title = it.title,
                emoji = it.emoji,
                notes = it.notes,
            )
        }
    }

    /** Our family's friend code (parents only), made the first time it's asked for. */
    suspend fun friendCode(family: Family, me: UserProfile): String = friendly {
        db.postgrest.rpc("friend_code", buildJsonObject { put("p_new", false) }).decodeAs<String>()
    }

    /** A new code; the old one stops working (families already linked stay linked). */
    suspend fun newFriendCode(family: Family, me: UserProfile): String = friendly {
        db.postgrest.rpc("friend_code", buildJsonObject { put("p_new", true) }).decodeAs<String>()
    }

    /** Link with the family whose friend code this is. Returns their name. */
    suspend fun link(code: String, family: Family): String = friendly {
        require(code.isNotBlank()) { "Type the other family's friend code" }
        db.postgrest.rpc("link_friend", buildJsonObject { put("p_code", code.trim().uppercase()) }).decodeAsOrNull<String>()
            ?: error("No family has that friend code")
    }

    /** Stop being friends: neither family sees the other's events any more. */
    suspend fun unlink(friend: FriendFamily) = friendly {
        db.postgrest.rpc("unlink_friend", buildJsonObject { put("p_family", friend.familyId) })
    }
}
