package com.fulfillment.app.service

import com.fulfillment.app.data.local.BreakJournalEntryEntity
import com.fulfillment.app.domain.DateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class NotionSyncResult(
    val success: Boolean,
    val pageId: String = "",
    val message: String = ""
)

object NotionJournalClient {

    private const val NOTION_VERSION = "2022-06-28"
    private const val BASE_URL = "https://api.notion.com/v1"

    fun dailyPageTitle(dateKey: String): String = "Fulfillment Journal — $dateKey"

    suspend fun testConnection(token: String, parentId: String): NotionSyncResult = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            return@withContext NotionSyncResult(false, message = "Enter a Notion integration token first.")
        }
        runCatching {
            val (meCode, meBody) = getRequest("$BASE_URL/users/me", token.trim())
            if (meCode !in 200..299) {
                val msg = runCatching { JSONObject(meBody).optString("message") }.getOrDefault(meBody)
                return@withContext NotionSyncResult(false, message = "Notion auth failed ($meCode): $msg")
            }
            if (parentId.isBlank()) {
                return@withContext NotionSyncResult(true, message = "Token valid! Add a Parent Page/Database ID.")
            }
            val cleanId = normalizeNotionId(parentId)
            val (pageCode, _) = getRequest("$BASE_URL/pages/$cleanId", token.trim())
            if (pageCode in 200..299) {
                return@withContext NotionSyncResult(true, pageId = cleanId, message = "Connected to Notion Parent Page!")
            }
            val (dbCode, dbBody) = getRequest("$BASE_URL/databases/$cleanId", token.trim())
            if (dbCode in 200..299) {
                NotionSyncResult(true, pageId = cleanId, message = "Connected to Notion Database!")
            } else {
                val msg = runCatching { JSONObject(dbBody).optString("message") }.getOrDefault("Parent ID not shared with integration")
                NotionSyncResult(false, message = "Token valid, but parent check failed ($dbCode): $msg")
            }
        }.getOrElse {
            NotionSyncResult(false, message = it.message ?: "Notion connection check failed")
        }
    }

    suspend fun appendOrCreateDailyJournalPage(
        token: String,
        parentId: String,
        existingPageId: String,
        entry: BreakJournalEntryEntity
    ): NotionSyncResult = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            return@withContext NotionSyncResult(false, message = "Notion integration token is not set.")
        }

        val pageTitle = dailyPageTitle(entry.dateKey)
        val blocks = buildEntryBlocks(entry)

        // 1. Reuse cached pageId for this date if available
        if (existingPageId.isNotBlank()) {
            val appended = appendBlocksToPage(token, existingPageId, blocks)
            if (appended.success) return@withContext appended
        }

        // 2. Search Notion workspace for an existing page with today's date title
        val foundPageId = searchPageByTitle(token, pageTitle)
        if (!foundPageId.isNullOrBlank()) {
            val appended = appendBlocksToPage(token, foundPageId, blocks)
            if (appended.success) return@withContext appended
        }

        // 3. Otherwise create a new page for this date (supports either page_id or database_id)
        if (parentId.isBlank()) {
            return@withContext NotionSyncResult(
                false,
                message = "Notion Parent Page/Database ID is required to create today's journal page."
            )
        }

        val cleanParentId = normalizeNotionId(parentId)
        val createAsPageResult = createDailyPage(
            token = token,
            parentKey = "page_id",
            parentId = cleanParentId,
            title = pageTitle,
            children = blocks
        )
        if (createAsPageResult.success) return@withContext createAsPageResult

        // Fallback: user may have supplied a Database ID instead of a Page ID
        createDailyPage(
            token = token,
            parentKey = "database_id",
            parentId = cleanParentId,
            title = pageTitle,
            children = blocks
        )
    }

    fun buildEntryBlocks(entry: BreakJournalEntryEntity): JSONArray {
        val timeLabel = DateTimeUtils.formatEpochTime(entry.timestampMs)
        val headingText = "Break at $timeLabel (${entry.breakMinutes}m) — ${entry.reason}"
        val metaText = "Session: ${entry.focusLabel.ifBlank { "Focus Mode" }}"

        return JSONArray().apply {
            put(heading3Block(headingText))
            put(paragraphBlock(metaText))
            if (entry.reflectionNote.isNotBlank()) {
                put(quoteBlock(entry.reflectionNote))
            }
            put(dividerBlock())
        }
    }

    private fun searchPageByTitle(token: String, title: String): String? {
        return runCatching {
            val body = JSONObject().apply {
                put("query", title)
                put("filter", JSONObject().apply {
                    put("value", "page")
                    put("property", "object")
                })
                put("page_size", 5)
            }
            val (code, resp) = request("POST", "$BASE_URL/search", token, body.toString())
            if (code !in 200..299) return null
            val results = JSONObject(resp).optJSONArray("results") ?: return null
            for (i in 0 until results.length()) {
                val page = results.getJSONObject(i)
                val extracted = extractPageTitle(page)
                if (extracted.equals(title, ignoreCase = true)) {
                    return page.optString("id")
                }
            }
            null
        }.getOrNull()
    }

    private fun createDailyPage(
        token: String,
        parentKey: String,
        parentId: String,
        title: String,
        children: JSONArray
    ): NotionSyncResult {
        return runCatching {
            val titleProp = JSONObject().apply {
                put("title", JSONArray().put(textRun(title)))
            }
            val properties = JSONObject().apply {
                put(if (parentKey == "database_id") "Name" else "title", titleProp)
            }
            val payload = JSONObject().apply {
                put("parent", JSONObject().put(parentKey, parentId))
                put("properties", properties)
                put("children", children)
            }
            val (code, resp) = request("POST", "$BASE_URL/pages", token, payload.toString())
            if (code in 200..299) {
                val id = JSONObject(resp).optString("id")
                NotionSyncResult(true, pageId = id, message = "Created Notion page for $title")
            } else {
                val msg = runCatching { JSONObject(resp).optString("message") }.getOrDefault(resp)
                NotionSyncResult(false, message = "Notion API ($code): $msg")
            }
        }.getOrElse {
            NotionSyncResult(false, message = it.message ?: "Notion request failed")
        }
    }

    private fun appendBlocksToPage(
        token: String,
        pageId: String,
        children: JSONArray
    ): NotionSyncResult {
        return runCatching {
            val payload = JSONObject().put("children", children)
            val (code, resp) = request(
                "PATCH",
                "$BASE_URL/blocks/${normalizeNotionId(pageId)}/children",
                token,
                payload.toString()
            )
            if (code in 200..299) {
                NotionSyncResult(true, pageId = pageId, message = "Appended to today's Notion journal page")
            } else {
                val msg = runCatching { JSONObject(resp).optString("message") }.getOrDefault(resp)
                NotionSyncResult(false, message = "Notion append ($code): $msg")
            }
        }.getOrElse {
            NotionSyncResult(false, message = it.message ?: "Notion append failed")
        }
    }

    private fun getRequest(urlStr: String, token: String): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Notion-Version", NOTION_VERSION)
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        return code to body
    }

    private fun request(method: String, urlStr: String, token: String, jsonBody: String): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Notion-Version", NOTION_VERSION)
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            doOutput = true
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        return code to body
    }

    internal fun normalizeNotionId(raw: String): String {
        val trimmed = raw.trim().substringAfterLast("/").substringBefore("?")
        val hex = trimmed.substringAfterLast("-").takeIf { it.length == 32 } ?: trimmed.replace("-", "")
        if (hex.length == 32) {
            return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20, 32)}"
        }
        return raw.trim()
    }

    private fun extractPageTitle(page: JSONObject): String {
        val props = page.optJSONObject("properties") ?: return ""
        val keys = props.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val prop = props.optJSONObject(key) ?: continue
            if (prop.optString("type") == "title" || key.equals("title", true)) {
                val arr = prop.optJSONArray("title") ?: continue
                return buildString {
                    for (i in 0 until arr.length()) {
                        append(arr.getJSONObject(i).optString("plain_text"))
                    }
                }
            }
        }
        return ""
    }

    private fun textRun(text: String): JSONObject = JSONObject().apply {
        put("type", "text")
        put("text", JSONObject().put("content", text))
    }

    private fun heading3Block(text: String): JSONObject = JSONObject().apply {
        put("object", "block")
        put("type", "heading_3")
        put("heading_3", JSONObject().put("rich_text", JSONArray().put(textRun(text))))
    }

    private fun paragraphBlock(text: String): JSONObject = JSONObject().apply {
        put("object", "block")
        put("type", "paragraph")
        put("paragraph", JSONObject().put("rich_text", JSONArray().put(textRun(text))))
    }

    private fun quoteBlock(text: String): JSONObject = JSONObject().apply {
        put("object", "block")
        put("type", "quote")
        put("quote", JSONObject().put("rich_text", JSONArray().put(textRun(text))))
    }

    private fun dividerBlock(): JSONObject = JSONObject().apply {
        put("object", "block")
        put("type", "divider")
        put("divider", JSONObject())
    }
}
