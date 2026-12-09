package com.fulfillment.app.service

import android.content.Context
import android.content.Intent
import com.fulfillment.app.data.local.BreakJournalEntryEntity
import com.fulfillment.app.domain.DateTimeUtils

object GoogleKeepBridge {

    private const val KEEP_PACKAGE = "com.google.android.keep"

    fun isKeepInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage(KEEP_PACKAGE) != null

    /**
     * Builds the full date-grouped note text so multiple breaks on the same day are
     * consolidated in chronological order into one daily note for Google Keep.
     */
    fun buildConsolidatedDailyNote(
        dateKey: String,
        entriesForDate: List<BreakJournalEntryEntity>
    ): Pair<String, String> {
        val subject = "Fulfillment Break Journal — $dateKey"
        val body = buildString {
            appendLine("Date: $dateKey")
            appendLine("Total breaks logged today: ${entriesForDate.size}")
            appendLine()
            entriesForDate.sortedBy { it.timestampMs }.forEachIndexed { idx, entry ->
                val time = DateTimeUtils.formatEpochTime(entry.timestampMs)
                appendLine("${idx + 1}. [$time] ${entry.reason} (${entry.breakMinutes}m break)")
                appendLine("   Session: ${entry.focusLabel.ifBlank { "Focus Mode" }}")
                if (entry.reflectionNote.isNotBlank()) {
                    appendLine("   Note: ${entry.reflectionNote}")
                }
                appendLine()
            }
        }.trim()
        return subject to body
    }

    fun launchShareToKeep(
        context: Context,
        dateKey: String,
        entriesForDate: List<BreakJournalEntryEntity>
    ) {
        val (subject, body) = buildConsolidatedDailyNote(dateKey, entriesForDate)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TITLE, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (isKeepInstalled(context)) {
            sendIntent.setPackage(KEEP_PACKAGE)
            runCatching {
                context.startActivity(sendIntent)
                return
            }
        }

        val chooser = Intent.createChooser(
            Intent(sendIntent).setPackage(null),
            "Save Break Journal to Google Keep / Notes"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
