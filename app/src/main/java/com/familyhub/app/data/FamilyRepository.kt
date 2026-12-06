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
        )
    }

    fun observeFamily(fid: String): Flow<Family?> = family(fid).observe { doc ->
        Family(
            id = doc.id,
            name = doc.str("name"),
            inviteCode = doc.str("inviteCode"),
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
            )
        }

    suspend fun createFamily(me: UserProfile, myName: String, familyName: String, role: Role) {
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
            .set(familyRef.collection("members").document(me.uid), memberData(myName, role, null))
            .set(user(me.uid), userData(me, myName, familyRef.id), SetOptions.merge())
            .commit()
            .await()
    }

    /** Throws [IllegalArgumentException] when the code does not match a family. */
    suspend fun joinFamily(me: UserProfile, myName: String, code: String, role: Role) {
        val normalized = code.trim().uppercase()
        val invite = db.collection("invites").document(normalized).get().await()
        val fid = invite.getString("familyId")
            ?: throw IllegalArgumentException("No family found for code $normalized")
        db.batch()
            .set(family(fid).collection("members").document(me.uid), memberData(myName, role, normalized))
            .set(user(me.uid), userData(me, myName, fid), SetOptions.merge())
            .commit()
            .await()
    }

    suspend fun updateMyProfile(fid: String, uid: String, name: String, role: Role) {
        db.batch()
            .update(family(fid).collection("members").document(uid), mapOf("name" to name.trim(), "role" to role.name))
            .set(user(uid), mapOf("name" to name.trim()), SetOptions.merge())
            .commit()
            .await()
    }

    suspend fun leaveFamily(fid: String, uid: String) {
        db.batch()
            .delete(family(fid).collection("members").document(uid))
            .update(user(uid), mapOf("familyId" to FieldValue.delete()))
            .commit()
            .await()
    }

    private fun memberData(name: String, role: Role, inviteCode: String?) = buildMap<String, Any> {
        put("name", name.trim())
        put("role", role.name)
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
