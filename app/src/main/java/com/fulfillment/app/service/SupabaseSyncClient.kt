package com.fulfillment.app.service

import com.fulfillment.app.data.local.InviteStatus
import com.fulfillment.app.data.local.LeaderboardEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SupabaseResult<T>(
    val success: Boolean,
    val data: T? = null,
    val message: String = ""
)

data class RemoteUserRecord(
    val userId: String,
    val displayName: String,
    val phoneHash: String,
    val focusMinutesToday: Int,
    val screenMinutesToday: Int,
    val focusStreakDays: Int,
    val isFocusingNow: Boolean,
    val currentStatusLabel: String,
    val isActiveUser: Boolean,
    val lastActiveDate: String
)

data class RemoteGroupRecord(
    val id: String,
    val name: String,
    val subject: String,
    val inviteCode: String,
    val dailyGoalMinutes: Int
)

data class RemoteGroupMemberRecord(
    val groupId: String,
    val userId: String,
    val displayName: String,
    val phoneHash: String,
    val inviteStatus: InviteStatus,
    val todayFocusMinutes: Int,
    val todayScreenMinutes: Int,
    val isFocusingNow: Boolean
)

data class RemoteGroupWithMembers(
    val group: RemoteGroupRecord,
    val members: List<RemoteGroupMemberRecord>
)

/**
 * Lightweight PostgREST client for Supabase Study Focus Groups and Active Users Leaderboard.
 */
object SupabaseSyncClient {

    suspend fun testConnection(url: String, anonKey: String): SupabaseResult<String> =
        withContext(Dispatchers.IO) {
            if (url.isBlank() || anonKey.isBlank()) {
                return@withContext SupabaseResult(false, message = "Supabase URL and Anon Key are required.")
            }
            val cleanUrl = url.trim().trimEnd('/')
            runCatching {
                val (code, body) = request(
                    method = "GET",
                    fullUrl = "$cleanUrl/rest/v1/fulfillment_users?select=user_id&limit=1",
                    anonKey = anonKey.trim()
                )
                if (code in 200..299) {
                    SupabaseResult(true, data = "Connected", message = "Supabase connection verified!")
                } else {
                    SupabaseResult(false, message = "Supabase ($code): ${extractError(body)}")
                }
            }.getOrElse {
                SupabaseResult(false, message = it.message ?: "Supabase connection failed")
            }
        }

    suspend fun upsertUserStats(
        url: String,
        anonKey: String,
        user: RemoteUserRecord
    ): SupabaseResult<Unit> = withContext(Dispatchers.IO) {
        if (url.isBlank() || anonKey.isBlank()) {
            return@withContext SupabaseResult(false, message = "Supabase not configured")
        }
        val cleanUrl = url.trim().trimEnd('/')
        val payload = JSONObject().apply {
            put("user_id", user.userId)
            put("display_name", user.displayName)
            put("phone_hash", user.phoneHash)
            put("focus_minutes_today", user.focusMinutesToday)
            put("screen_minutes_today", user.screenMinutesToday)
            put("focus_streak_days", user.focusStreakDays)
            put("is_focusing_now", user.isFocusingNow)
            put("current_status_label", user.currentStatusLabel)
            put("is_active_user", user.isActiveUser)
            put("last_active_date", user.lastActiveDate)
        }
        runCatching {
            val (code, body) = request(
                method = "POST",
                fullUrl = "$cleanUrl/rest/v1/fulfillment_users?on_conflict=user_id",
                anonKey = anonKey.trim(),
                jsonBody = payload.toString(),
                prefer = "resolution=merge-duplicates,return=minimal"
            )
            if (code in 200..299) {
                SupabaseResult(true, Unit, "Synced user stats")
            } else {
                SupabaseResult(false, message = "Supabase upsert ($code): ${extractError(body)}")
            }
        }.getOrElse {
            SupabaseResult(false, message = it.message ?: "Supabase upsert failed")
        }
    }

    suspend fun fetchActiveLeaderboard(
        url: String,
        anonKey: String,
        limit: Int = 100
    ): SupabaseResult<List<RemoteUserRecord>> = withContext(Dispatchers.IO) {
        if (url.isBlank() || anonKey.isBlank()) {
            return@withContext SupabaseResult(false, message = "Supabase not configured")
        }
        val cleanUrl = url.trim().trimEnd('/')
        runCatching {
            val (code, body) = request(
                method = "GET",
                fullUrl = "$cleanUrl/rest/v1/fulfillment_users?is_active_user=eq.true&order=focus_minutes_today.desc&limit=$limit",
                anonKey = anonKey.trim()
            )
            if (code in 200..299) {
                SupabaseResult(true, data = parseUsersArray(body))
            } else {
                SupabaseResult(false, message = "Supabase fetch ($code): ${extractError(body)}")
            }
        }.getOrElse {
            SupabaseResult(false, message = it.message ?: "Supabase fetch failed")
        }
    }

    suspend fun fetchUsersByPhoneHashes(
        url: String,
        anonKey: String,
        phoneHashes: List<String>
    ): SupabaseResult<List<RemoteUserRecord>> = withContext(Dispatchers.IO) {
        if (url.isBlank() || anonKey.isBlank() || phoneHashes.isEmpty()) {
            return@withContext SupabaseResult(true, data = emptyList())
        }
        val cleanUrl = url.trim().trimEnd('/')
        val encodedIn = phoneHashes.distinct().take(100).joinToString(",")
        val filter = URLEncoder.encode("($encodedIn)", "UTF-8")
        runCatching {
            val (code, body) = request(
                method = "GET",
                fullUrl = "$cleanUrl/rest/v1/fulfillment_users?phone_hash=in.$filter",
                anonKey = anonKey.trim()
            )
            if (code in 200..299) {
                SupabaseResult(true, data = parseUsersArray(body))
            } else {
                SupabaseResult(false, message = "Supabase contact lookup ($code): ${extractError(body)}")
            }
        }.getOrElse {
            SupabaseResult(false, message = it.message ?: "Contact lookup failed")
        }
    }

    suspend fun createStudyGroup(
        url: String,
        anonKey: String,
        name: String,
        subject: String,
        inviteCode: String,
        dailyGoalMinutes: Int,
        creator: RemoteUserRecord
    ): SupabaseResult<RemoteGroupRecord> = withContext(Dispatchers.IO) {
        if (url.isBlank() || anonKey.isBlank()) {
            return@withContext SupabaseResult(false, message = "Supabase not configured")
        }
        val cleanUrl = url.trim().trimEnd('/')
        val payload = JSONObject().apply {
            put("name", name)
            put("subject", subject)
            put("invite_code", inviteCode)
            put("daily_goal_minutes", dailyGoalMinutes)
            put("created_by", creator.userId)
        }
        runCatching {
            val (code, body) = request(
                method = "POST",
                fullUrl = "$cleanUrl/rest/v1/study_groups",
                anonKey = anonKey.trim(),
                jsonBody = payload.toString(),
                prefer = "return=representation"
            )
            if (code !in 200..299) {
                return@withContext SupabaseResult(false, message = "Create group ($code): ${extractError(body)}")
            }
            val arr = JSONArray(body)
            val group = parseGroupObject(arr.getJSONObject(0))
            upsertGroupMember(cleanUrl, anonKey.trim(), group.id, creator, InviteStatus.JOINED)
            SupabaseResult(true, data = group)
        }.getOrElse {
            SupabaseResult(false, message = it.message ?: "Create group failed")
        }
    }

    suspend fun joinStudyGroupByCode(
        url: String,
        anonKey: String,
        inviteCode: String,
        user: RemoteUserRecord
    ): SupabaseResult<RemoteGroupWithMembers?> = withContext(Dispatchers.IO) {
        if (url.isBlank() || anonKey.isBlank()) {
            return@withContext SupabaseResult(false, message = "Supabase not configured")
        }
        val cleanUrl = url.trim().trimEnd('/')
        val encodedCode = URLEncoder.encode(inviteCode.trim().uppercase(), "UTF-8")
        runCatching {
            val (code, body) = request(
                method = "GET",
                fullUrl = "$cleanUrl/rest/v1/study_groups?invite_code=eq.$encodedCode&limit=1",
                anonKey = anonKey.trim()
            )
            if (code !in 200..299) {
                return@withContext SupabaseResult(false, message = "Join group ($code): ${extractError(body)}")
            }
            val arr = JSONArray(body)
            if (arr.length() == 0) {
                return@withContext SupabaseResult(false, message = "No study group found for code $inviteCode")
            }
            val group = parseGroupObject(arr.getJSONObject(0))
            upsertGroupMember(cleanUrl, anonKey.trim(), group.id, user, InviteStatus.JOINED)
            val members = fetchMembersForGroup(cleanUrl, anonKey.trim(), group.id)
            SupabaseResult<RemoteGroupWithMembers?>(true, data = RemoteGroupWithMembers(group, members))
        }.getOrElse {
            SupabaseResult(false, message = it.message ?: "Join group failed")
        }
    }

    suspend fun inviteMemberToGroup(
        url: String,
        anonKey: String,
        remoteGroupId: String,
        memberUserId: String,
        displayName: String,
        phoneHash: String
    ): SupabaseResult<Unit> = withContext(Dispatchers.IO) {
        if (url.isBlank() || anonKey.isBlank() || remoteGroupId.isBlank()) {
            return@withContext SupabaseResult(false, message = "Remote group not synced")
        }
        val cleanUrl = url.trim().trimEnd('/')
        val payload = JSONObject().apply {
            put("group_id", remoteGroupId)
            put("user_id", memberUserId)
            put("display_name", displayName)
            put("phone_hash", phoneHash)
            put("invite_status", InviteStatus.INVITED_VIA_CONTACT.name)
            put("today_focus_minutes", 0)
            put("today_screen_minutes", 0)
            put("is_focusing_now", false)
        }
        runCatching {
            val (code, body) = request(
                method = "POST",
                fullUrl = "$cleanUrl/rest/v1/study_group_members?on_conflict=group_id,user_id",
                anonKey = anonKey.trim(),
                jsonBody = payload.toString(),
                prefer = "resolution=merge-duplicates,return=minimal"
            )
            if (code in 200..299) SupabaseResult(true, Unit)
            else SupabaseResult(false, message = "Invite ($code): ${extractError(body)}")
        }.getOrElse {
            SupabaseResult(false, message = it.message ?: "Invite failed")
        }
    }

    suspend fun fetchGroupsForUser(
        url: String,
        anonKey: String,
        userId: String
    ): SupabaseResult<List<RemoteGroupWithMembers>> = withContext(Dispatchers.IO) {
        if (url.isBlank() || anonKey.isBlank()) {
            return@withContext SupabaseResult(false, message = "Supabase not configured")
        }
        val cleanUrl = url.trim().trimEnd('/')
        val encodedUser = URLEncoder.encode(userId, "UTF-8")
        runCatching {
            val (code, body) = request(
                method = "GET",
                fullUrl = "$cleanUrl/rest/v1/study_group_members?user_id=eq.$encodedUser&select=group_id",
                anonKey = anonKey.trim()
            )
            if (code !in 200..299) {
                return@withContext SupabaseResult(false, message = "Fetch groups ($code): ${extractError(body)}")
            }
            val membershipArr = JSONArray(body)
            if (membershipArr.length() == 0) {
                return@withContext SupabaseResult(true, data = emptyList())
            }
            val groupIds = (0 until membershipArr.length())
                .map { membershipArr.getJSONObject(it).optString("group_id") }
                .filter { it.isNotBlank() }
                .distinct()
            if (groupIds.isEmpty()) return@withContext SupabaseResult(true, data = emptyList())

            val inClause = URLEncoder.encode("(${groupIds.joinToString(",")})", "UTF-8")
            val (gCode, gBody) = request(
                method = "GET",
                fullUrl = "$cleanUrl/rest/v1/study_groups?id=in.$inClause",
                anonKey = anonKey.trim()
            )
            if (gCode !in 200..299) {
                return@withContext SupabaseResult(false, message = "Fetch group details ($gCode): ${extractError(gBody)}")
            }
            val gArr = JSONArray(gBody)
            val result = mutableListOf<RemoteGroupWithMembers>()
            for (i in 0 until gArr.length()) {
                val grp = parseGroupObject(gArr.getJSONObject(i))
                val members = fetchMembersForGroup(cleanUrl, anonKey.trim(), grp.id)
                result.add(RemoteGroupWithMembers(grp, members))
            }
            SupabaseResult<List<RemoteGroupWithMembers>>(true, data = result.toList())
        }.getOrElse {
            SupabaseResult(false, message = it.message ?: "Fetch groups failed")
        }
    }

    private fun upsertGroupMember(
        cleanUrl: String,
        anonKey: String,
        groupId: String,
        user: RemoteUserRecord,
        status: InviteStatus
    ) {
        val payload = JSONObject().apply {
            put("group_id", groupId)
            put("user_id", user.userId)
            put("display_name", user.displayName)
            put("phone_hash", user.phoneHash)
            put("invite_status", status.name)
            put("today_focus_minutes", user.focusMinutesToday)
            put("today_screen_minutes", user.screenMinutesToday)
            put("is_focusing_now", user.isFocusingNow)
        }
        request(
            method = "POST",
            fullUrl = "$cleanUrl/rest/v1/study_group_members?on_conflict=group_id,user_id",
            anonKey = anonKey,
            jsonBody = payload.toString(),
            prefer = "resolution=merge-duplicates,return=minimal"
        )
    }

    private fun fetchMembersForGroup(
        cleanUrl: String,
        anonKey: String,
        groupId: String
    ): List<RemoteGroupMemberRecord> {
        val encoded = URLEncoder.encode(groupId, "UTF-8")
        val (code, body) = request(
            method = "GET",
            fullUrl = "$cleanUrl/rest/v1/study_group_members?group_id=eq.$encoded&order=today_focus_minutes.desc",
            anonKey = anonKey
        )
        if (code !in 200..299) return emptyList()
        return parseGroupMembersArray(body)
    }

    internal fun parseUsersArray(json: String): List<RemoteUserRecord> {
        val arr = JSONArray(json)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    RemoteUserRecord(
                        userId = obj.optString("user_id"),
                        displayName = obj.optString("display_name", "User"),
                        phoneHash = obj.optString("phone_hash", ""),
                        focusMinutesToday = obj.optInt("focus_minutes_today", 0),
                        screenMinutesToday = obj.optInt("screen_minutes_today", 0),
                        focusStreakDays = obj.optInt("focus_streak_days", 0),
                        isFocusingNow = obj.optBoolean("is_focusing_now", false),
                        currentStatusLabel = obj.optString("current_status_label", "Ready"),
                        isActiveUser = obj.optBoolean("is_active_user", true),
                        lastActiveDate = obj.optString("last_active_date", "")
                    )
                )
            }
        }
    }

    internal fun parseGroupObject(obj: JSONObject): RemoteGroupRecord = RemoteGroupRecord(
        id = obj.optString("id"),
        name = obj.optString("name", "Study Group"),
        subject = obj.optString("subject", "Focus"),
        inviteCode = obj.optString("invite_code", ""),
        dailyGoalMinutes = obj.optInt("daily_goal_minutes", 120)
    )

    internal fun parseGroupMembersArray(json: String): List<RemoteGroupMemberRecord> {
        val arr = JSONArray(json)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val status = runCatching {
                    InviteStatus.valueOf(obj.optString("invite_status", InviteStatus.JOINED.name))
                }.getOrDefault(InviteStatus.JOINED)
                add(
                    RemoteGroupMemberRecord(
                        groupId = obj.optString("group_id"),
                        userId = obj.optString("user_id"),
                        displayName = obj.optString("display_name", "Member"),
                        phoneHash = obj.optString("phone_hash", ""),
                        inviteStatus = status,
                        todayFocusMinutes = obj.optInt("today_focus_minutes", 0),
                        todayScreenMinutes = obj.optInt("today_screen_minutes", 0),
                        isFocusingNow = obj.optBoolean("is_focusing_now", false)
                    )
                )
            }
        }
    }

    fun toLeaderboardEntity(
        remote: RemoteUserRecord,
        currentUserId: String,
        contactNamesByHash: Map<String, String>
    ): LeaderboardEntryEntity {
        val isSelf = remote.userId == currentUserId
        val matchedContactName = remote.phoneHash.takeIf { it.isNotBlank() }?.let { contactNamesByHash[it] }
        return LeaderboardEntryEntity(
            userId = if (isSelf) "self" else remote.userId,
            displayName = matchedContactName ?: remote.displayName,
            phoneHash = remote.phoneHash,
            isCurrentUser = isSelf,
            isActiveUser = remote.isActiveUser,
            isInContacts = isSelf || matchedContactName != null,
            focusMinutesToday = remote.focusMinutesToday,
            screenMinutesToday = remote.screenMinutesToday,
            focusStreakDays = remote.focusStreakDays,
            currentStatusLabel = remote.currentStatusLabel
        )
    }

    private fun extractError(body: String): String {
        return runCatching { JSONObject(body).optString("message").ifBlank { body } }.getOrDefault(body)
    }

    private fun request(
        method: String,
        fullUrl: String,
        anonKey: String,
        jsonBody: String? = null,
        prefer: String? = null
    ): Pair<Int, String> {
        val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("apikey", anonKey)
            setRequestProperty("Authorization", "Bearer $anonKey")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            if (!prefer.isNullOrBlank()) {
                setRequestProperty("Prefer", prefer)
            }
        }
        if (jsonBody != null) {
            conn.doOutput = true
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        return code to body
    }
}
