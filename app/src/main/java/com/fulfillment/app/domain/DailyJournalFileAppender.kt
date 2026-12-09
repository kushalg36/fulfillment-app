package com.fulfillment.app.domain

import com.fulfillment.app.data.local.BreakJournalEntryEntity
import java.io.File

/**
 * Pure-file helper that appends Break Journal entries into one markdown file per date
 * (`fulfillment-journal-yyyy-MM-dd.md`), so multiple breaks on the same day are stored
 * sequentially in the same file.
 */
object DailyJournalFileAppender {

    fun fileForDate(journalsDir: File, dateKey: String): File {
        if (!journalsDir.exists()) journalsDir.mkdirs()
        return File(journalsDir, "fulfillment-journal-$dateKey.md")
    }

    fun appendEntry(journalsDir: File, entry: BreakJournalEntryEntity): File {
        val target = fileForDate(journalsDir, entry.dateKey)
        val needsHeader = !target.exists() || target.length() == 0L
        val timeLabel = DateTimeUtils.formatEpochTime(entry.timestampMs)

        val block = buildString {
            if (needsHeader) {
                appendLine("# Fulfillment Break Journal — ${entry.dateKey}")
                appendLine()
            }
            appendLine("## $timeLabel • ${entry.reason} (${entry.breakMinutes} min break)")
            appendLine("- **Focus Session:** ${entry.focusLabel.ifBlank { "Focus Mode" }}")
            appendLine("- **Destination:** ${entry.destination.name}")
            if (entry.reflectionNote.isNotBlank()) {
                appendLine("- **Reflection:** ${entry.reflectionNote}")
            }
            appendLine()
        }

        target.appendText(block, Charsets.UTF_8)
        return target
    }
}
