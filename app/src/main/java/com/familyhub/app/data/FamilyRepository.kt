package com.familyhub.app.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Families, membership and profiles. Joining, profile changes and stars go
 * through database functions (supabase/schema.sql) that check the rules.
 */
class FamilyRepository {
    private val db get() = Supa.client

    fun userProfile(uid: String): Flow<UserProfile?> = live(Watch("profiles", "id", uid)) {
        db.from("profiles").select { filter { eq("id", uid) } }.decodeSingleOrNull<ProfileRow>()?.let {
            UserProfile(uid = it.id, name = it.name, email = it.email, familyId = it.familyId, theme = it.theme)
        }
    }

    fun observeFamily(fid: String): Flow<Family?> = live(Watch("families", "id", fid)) {
        db.from("families").select { filter { eq("id", fid) } }.decodeSingleOrNull<FamilyRow>()?.let {
            Family(
                id = it.id,
                name = it.name,
                inviteCode = it.inviteCode,
                ownerId = it.ownerId,
                friendCode = it.friendCode.orEmpty(),
                callLink = it.callLink,
            )
        }
    }

    fun members(fid: String): Flow<List<Member>> = live(Watch("members", "family_id", fid)) {
        db.from("members").select {
            filter { eq("family_id", fid) }
            order("joined_at", Order.ASCENDING)
        }.decodeList<MemberRow>().map {
            Member(
                uid = it.userId,
                name = it.name,
                role = Role.from(it.role),
                colorIndex = it.colorIndex,
                emoji = it.emoji,
                stars = it.stars,
                messenger = it.messenger,
            )
        }
    }

    fun observeRewards(fid: String): Flow<List<Reward>> = live(Watch("rewards", "family_id", fid)) {
        db.from("rewards").select {
            filter { eq("family_id", fid) }
            order("cost", Order.ASCENDING)
        }.decodeList<RewardRow>().map { Reward(id = it.id, title = it.title, emoji = it.emoji.ifEmpty { "🎁" }, cost = it.cost) }
    }

    suspend fun addReward(fid: String, title: String, emoji: String, cost: Int) = friendly {
        db.from("rewards").insert(buildJsonObject {
            put("family_id", fid)
            put("title", title.trim())
            put("emoji", emoji)
            put("cost", cost)
        })
    }

    suspend fun deleteReward(fid: String, rewardId: String) = friendly {
        db.from("rewards").delete { filter { eq("id", rewardId) } }
    }

    /** Spends stars on a reward and announces it in the family chat. False if there aren't enough. */
    suspend fun redeem(fid: String, me: UserProfile, reward: Reward): Boolean = friendly {
        db.postgrest.rpc("redeem_reward", buildJsonObject { put("p_reward", reward.id) }).decodeAs<Boolean>()
    }

    suspend fun createFamily(me: UserProfile, myName: String, familyName: String, role: Role, emoji: String) = friendly {
        db.postgrest.rpc("create_family", buildJsonObject {
            put("p_family_name", familyName.trim())
            put("p_my_name", myName.trim())
            put("p_role", role.name)
            put("p_emoji", emoji)
        })
    }

    /** Throws [IllegalStateException] when the code does not match a family. */
    suspend fun joinFamily(me: UserProfile, myName: String, code: String, role: Role, emoji: String) = friendly {
        db.postgrest.rpc("join_family", buildJsonObject {
            put("p_code", code.trim().uppercase())
            put("p_my_name", myName.trim())
            put("p_role", role.name)
            put("p_emoji", emoji)
        }).decodeAsOrNull<String>() ?: error("No family found for code ${code.trim().uppercase()}")
    }

    suspend fun updateMyProfile(fid: String, uid: String, name: String, role: Role, emoji: String) = friendly {
        db.postgrest.rpc("update_my_profile", buildJsonObject {
            put("p_name", name.trim())
            put("p_role", role.name)
            put("p_emoji", emoji)
        })
    }

    /** Saves the theme a person picked, so it follows them to other phones. */
    suspend fun setTheme(uid: String, theme: String) = friendly {
        db.from("profiles").update(buildJsonObject { put("theme", theme) }) { filter { eq("id", uid) } }
    }

    /** Parents only: the link the family's 📹 button opens ("" removes it). */
    suspend fun setCallLink(link: String) = friendly {
        db.postgrest.rpc("set_call_link", buildJsonObject { put("p_link", link) })
    }

    /** My own Messenger username, so the family can video call me ("" removes it). */
    suspend fun setMyMessenger(username: String) = friendly {
        db.postgrest.rpc("set_my_messenger", buildJsonObject { put("p_username", username) })
    }

    suspend fun leaveFamily(fid: String, uid: String) = friendly {
        db.postgrest.rpc("leave_family")
    }

    companion object {
        const val AVATAR_COLOR_COUNT = 8

        // No 0/O or 1/I/L, so codes are easy to read out loud (the database uses the same letters).
        private const val CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

        fun newInviteCode(): String = (1..6).map { CODE_ALPHABET.random() }.joinToString("")
    }
}
