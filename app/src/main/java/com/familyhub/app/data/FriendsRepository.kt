package com.familyhub.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Friend families: two families linked with a friend code. Each family's
 * events marked "Away" or "Everything" are copied into
 * friendships/{a_b}/events, which only those two families can read.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FriendsRepository(
    private val db: FirebaseFirestore,
    private val calendar: CalendarRepository,
) {
    private val friendships = db.collection("friendships")
    private val invites = db.collection("friendInvites")
    private fun events(friendshipId: String) = friendships.document(friendshipId).collection("events")

    private fun toFriend(myFid: String, doc: DocumentSnapshot): FriendFamily? {
        @Suppress("UNCHECKED_CAST")
        val ids = doc.get("familyIds") as? List<String> ?: return null
        val other = ids.firstOrNull { it != myFid } ?: return null
        @Suppress("UNCHECKED_CAST")
        val names = doc.get("familyNames") as? Map<String, String> ?: emptyMap()
        return FriendFamily(doc.id, other, names[other] ?: "Friends")
    }

    fun observeFriends(fid: String): Flow<List<FriendFamily>> =
        friendships.whereArrayContains("familyIds", fid).observe { toFriend(fid, it) }
            .map { list -> list.sortedBy(FriendFamily::name) }

    suspend fun getFriends(fid: String): List<FriendFamily> =
        friendships.whereArrayContains("familyIds", fid).get().await().documents
            .mapNotNull { toFriend(fid, it) }

    /** Every friend family's shared events, live. */
    fun observeFriendEvents(fid: String): Flow<List<FriendEvent>> =
        observeFriends(fid).flatMapLatest { friends ->
            if (friends.isEmpty()) flowOf(emptyList())
            else combine(friends.map { f ->
                events(f.friendshipId).whereEqualTo("familyId", f.familyId).observe(::toFriendEvent)
            }) { lists -> lists.flatMap { it }.sortedBy(FriendEvent::startMillis) }
        }

    private fun toFriendEvent(doc: DocumentSnapshot) = FriendEvent(
        id = doc.reference.path,
        familyId = doc.str("familyId"),
        familyName = doc.str("familyName"),
        visibility = Visibility.from(doc.getString("visibility")),
        startMillis = doc.long("startMillis"),
        endMillis = doc.long("endMillis"),
        allDay = doc.bool("allDay"),
        title = doc.str("title"),
        emoji = doc.str("emoji"),
        notes = doc.str("notes"),
    )

    /** Our family's friend code, made the first time a parent asks for it. */
    suspend fun friendCode(family: Family, me: UserProfile): String {
        if (family.friendCode.isNotEmpty()) return family.friendCode
        val code = FamilyRepository.newInviteCode()
        invites.document(code).set(
            mapOf("familyId" to family.id, "familyName" to family.name, "createdBy" to me.uid),
        ).await()
        db.collection("families").document(family.id).update("friendCode", code).await()
        return code
    }

    /** A new code; the old one stops working (families already linked stay linked). */
    suspend fun newFriendCode(family: Family, me: UserProfile): String {
        if (family.friendCode.isNotEmpty()) runCatching { invites.document(family.friendCode).delete().await() }
        return friendCode(family.copy(friendCode = ""), me)
    }

    /** Link with the family whose friend code this is. Returns their name. */
    suspend fun link(code: String, family: Family): String {
        val normalized = code.trim().uppercase()
        require(normalized.isNotEmpty()) { "Type the other family's friend code" }
        val invite = invites.document(normalized).get().await()
        val other = invite.getString("familyId") ?: throw IllegalArgumentException("No family has that friend code")
        require(other != family.id) { "That's your own family's code" }
        val otherName = invite.getString("familyName").orEmpty().ifEmpty { "Friends" }
        val ids = listOf(family.id, other).sorted()
        val id = friendshipId(family.id, other)
        try {
            friendships.document(id).set(
                mapOf(
                    "familyIds" to ids,
                    "familyNames" to mapOf(family.id to family.name, other to otherName),
                    "code" to normalized,
                    "linkedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            throw IllegalStateException("You're already friends with $otherName, or only a parent can link families")
        }
        syncMyEvents(family.id, family.name)
        return otherName
    }

    /** Stop being friends: both families' copies go, then the link. */
    suspend fun unlink(friend: FriendFamily) {
        val docs = events(friend.friendshipId).get().await().documents
        docs.chunked(400).forEach { chunk ->
            db.batch().apply { chunk.forEach { delete(it.reference) } }.commit().await()
        }
        friendships.document(friend.friendshipId).delete().await()
    }

    /**
     * Makes every friendship hold exactly our upcoming "Away"/"Everything"
     * events. Run after adding or deleting an event and whenever friends change.
     */
    suspend fun syncMyEvents(fid: String, familyName: String) {
        val friends = getFriends(fid)
        if (friends.isEmpty()) return
        val now = System.currentTimeMillis()
        val day = 24 * 3_600_000L
        val mine = calendar.getEvents(fid, now - 62 * day, now + 400 * day).forFriends(now)
        val wanted = mine.associate { "${fid}_${it.id}" to it.friendCopy(fid, familyName) }
        for (friend in friends) {
            val existing = events(friend.friendshipId).whereEqualTo("familyId", fid).get().await().documents
            val batch = db.batch()
            existing.filter { it.id !in wanted }.forEach { batch.delete(it.reference) }
            wanted.forEach { (id, data) -> batch.set(events(friend.friendshipId).document(id), data) }
            batch.commit().await()
        }
    }
}
