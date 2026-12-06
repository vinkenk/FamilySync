package com.familyhub.app.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/**
 * Families, membership and profiles.
 *
 * Joining works through invites/{code} documents: anyone signed in can read one
 * invite by its code (never list them), and the security rules only let a
 * person add themselves as a member when they present a matching code.
 */
class FamilyRepository(private val db: FirebaseFirestore) {

    private fun family(fid: String) = db.collection("families").document(fid)
    private fun user(uid: String) = db.collection("users").document(uid)

    fun userProfile(uid: String): Flow<UserProfile?> = user(uid).observe { doc ->
        UserProfile(
            uid = uid,
            name = doc.str("name"),
            email = doc.str("email"),
            familyId = doc.getString("familyId"),
            theme = doc.str("theme"),
        )
    }

    fun observeFamily(fid: String): Flow<Family?> = family(fid).observe { doc ->
        Family(
            id = doc.id,
            name = doc.str("name"),
            inviteCode = doc.str("inviteCode"),
            friendCode = doc.str("friendCode"),
            ownerId = doc.str("ownerId"),
        )
    }

    fun members(fid: String): Flow<List<Member>> =
        family(fid).collection("members").orderBy("joinedAt").observe { doc ->
            Member(
                uid = doc.id,
                name = doc.str("name"),
                role = Role.from(doc.getString("role")),
                colorIndex = doc.long("colorIndex").toInt(),
                emoji = doc.str("emoji"),
                stars = doc.long("stars").toInt(),
            )
        }

    fun observeRewards(fid: String): Flow<List<Reward>> =
        family(fid).collection("rewards").orderBy("cost").observe { doc ->
            Reward(id = doc.id, title = doc.str("title"), emoji = doc.str("emoji").ifEmpty { "🎁" }, cost = doc.long("cost").toInt())
        }

    suspend fun addReward(fid: String, title: String, emoji: String, cost: Int) {
        family(fid).collection("rewards").add(mapOf("title" to title.trim(), "emoji" to emoji, "cost" to cost)).await()
    }

    suspend fun deleteReward(fid: String, rewardId: String) {
        family(fid).collection("rewards").document(rewardId).delete().await()
    }

    /**
     * Spends stars on a reward and announces it in the family chat.
     * Returns false if [me] doesn't have enough stars.
     */
    suspend fun redeem(fid: String, me: UserProfile, reward: Reward): Boolean {
        val memberRef = family(fid).collection("members").document(me.uid)
        val ok = db.runTransaction { tx ->
            val stars = tx.get(memberRef).getLong("stars") ?: 0L
            if (stars < reward.cost) {
                false
            } else {
                tx.update(memberRef, "stars", stars - reward.cost)
                true
            }
        }.await()
        if (ok) {
            family(fid).collection("messages").add(
                mapOf(
                    "text" to "🎉 I swapped ${reward.cost} ⭐ for ${reward.emoji} ${reward.title}!",
                    "senderId" to me.uid,
                    "senderName" to me.name,
                    "sentAt" to System.currentTimeMillis(),
                ),
            ).await()
        }
        return ok
    }

    suspend fun createFamily(me: UserProfile, myName: String, familyName: String, role: Role, emoji: String) {
        val familyRef = db.collection("families").document()
        val code = newInviteCode()
        db.batch()
            .set(
                familyRef,
                mapOf(
                    "name" to familyName.trim(),
                    "inviteCode" to code,
                    "ownerId" to me.uid,
                    "createdAt" to System.currentTimeMillis(),
                ),
            )
            .set(db.collection("invites").document(code), mapOf("familyId" to familyRef.id))
            .set(familyRef.collection("members").document(me.uid), memberData(myName, role, emoji, null))
            .set(user(me.uid), userData(me, myName, familyRef.id), SetOptions.merge())
            .commit()
            .await()
    }

    /** Throws [IllegalArgumentException] when the code does not match a family. */
    suspend fun joinFamily(me: UserProfile, myName: String, code: String, role: Role, emoji: String) {
        val normalized = code.trim().uppercase()
        val invite = db.collection("invites").document(normalized).get().await()
        val fid = invite.getString("familyId")
            ?: throw IllegalArgumentException("No family found for code $normalized")
        db.batch()
            .set(family(fid).collection("members").document(me.uid), memberData(myName, role, emoji, normalized))
            .set(user(me.uid), userData(me, myName, fid), SetOptions.merge())
            .commit()
            .await()
    }

    suspend fun updateMyProfile(fid: String, uid: String, name: String, role: Role, emoji: String) {
        db.batch()
            .update(
                family(fid).collection("members").document(uid),
                mapOf("name" to name.trim(), "role" to role.name, "emoji" to emoji),
            )
            .set(user(uid), mapOf("name" to name.trim()), SetOptions.merge())
            .commit()
            .await()
    }

    /** Saves the theme a person picked, so it follows them to other phones. */
    suspend fun setTheme(uid: String, theme: String) {
        user(uid).set(mapOf("theme" to theme), SetOptions.merge()).await()
    }

    suspend fun leaveFamily(fid: String, uid: String) {
        db.batch()
            .delete(family(fid).collection("members").document(uid))
            .update(user(uid), mapOf("familyId" to FieldValue.delete()))
            .commit()
            .await()
    }

    private fun memberData(name: String, role: Role, emoji: String, inviteCode: String?) = buildMap<String, Any> {
        put("name", name.trim())
        put("role", role.name)
        put("emoji", emoji)
        put("stars", 0)
        put("colorIndex", Random.nextInt(AVATAR_COLOR_COUNT))
        put("joinedAt", System.currentTimeMillis())
        if (inviteCode != null) put("inviteCode", inviteCode)
    }

    private fun userData(me: UserProfile, name: String, fid: String) =
        mapOf("name" to name.trim(), "email" to me.email, "familyId" to fid)

    companion object {
        const val AVATAR_COLOR_COUNT = 8

        // No 0/O or 1/I/L, so codes are easy to read out loud.
        private const val CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

        fun newInviteCode(): String = (1..6).map { CODE_ALPHABET.random() }.joinToString("")
    }
}
