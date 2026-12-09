package com.fulfillment.app

import com.fulfillment.app.data.local.BreakJournalEntryEntity
import com.fulfillment.app.data.local.JournalDestination
import com.fulfillment.app.domain.DailyJournalFileAppender
import com.fulfillment.app.service.GoogleKeepBridge
import com.fulfillment.app.service.NotionJournalClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class BreakJournalTest {

    @Test
    fun `multiple breaks on same date append to the exact same daily file`() {
        val tempDir = Files.createTempDirectory("fulfillment_journal_test").toFile()
        try {
            val entry1 = BreakJournalEntryEntity(
                id = 1,
                dateKey = "2026-12-07",
                timestampMs = 1_765_089_000_000L,
                focusLabel = "Morning Study",
                reason = "Water break",
                reflectionNote = "Need 5 minutes to stretch",
                breakMinutes = 5,
                destination = JournalDestination.LOCAL_FILE
            )
            val entry2 = BreakJournalEntryEntity(
                id = 2,
                dateKey = "2026-12-07",
                timestampMs = 1_765_096_200_000L,
                focusLabel = "Morning Study",
                reason = "Reply to teammate",
                reflectionNote = "Urgent message about lab partner",
                breakMinutes = 10,
                destination = JournalDestination.NOTION
            )

            val file1 = DailyJournalFileAppender.appendEntry(tempDir, entry1)
            val file2 = DailyJournalFileAppender.appendEntry(tempDir, entry2)

            assertEquals(file1.absolutePath, file2.absolutePath)
            val content = file2.readText()
            assertTrue(content.contains("# Fulfillment Break Journal — 2026-12-07"))
            assertTrue(content.contains("Water break"))
            assertTrue(content.contains("Need 5 minutes to stretch"))
            assertTrue(content.contains("Reply to teammate"))
            assertTrue(content.contains("Urgent message about lab partner"))
            // Header appears only once for the same date
            assertEquals(1, Regex("# Fulfillment Break Journal — 2026-12-07").findAll(content).count())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `google keep consolidated note combines all entries for the date`() {
        val entries = listOf(
            BreakJournalEntryEntity(
                id = 1,
                dateKey = "2026-12-07",
                timestampMs = 1_765_089_000_000L,
                focusLabel = "Deep Work",
                reason = "Coffee",
                reflectionNote = "Feeling sleepy",
                breakMinutes = 5,
                destination = JournalDestination.GOOGLE_KEEP
            ),
            BreakJournalEntryEntity(
                id = 2,
                dateKey = "2026-12-07",
                timestampMs = 1_765_092_600_000L,
                focusLabel = "Deep Work",
                reason = "Walk",
                reflectionNote = "Resetting focus",
                breakMinutes = 10,
                destination = JournalDestination.GOOGLE_KEEP
            )
        )
        val (subject, body) = GoogleKeepBridge.buildConsolidatedDailyNote("2026-12-07", entries)
        assertEquals("Fulfillment Break Journal — 2026-12-07", subject)
        assertTrue(body.contains("Total breaks logged today: 2"))
        assertTrue(body.contains("1. ["))
        assertTrue(body.contains("2. ["))
        assertTrue(body.contains("Feeling sleepy"))
        assertTrue(body.contains("Resetting focus"))
    }

    @Test
    fun `notion daily page title and id normalization are deterministic`() {
        assertEquals("Fulfillment Journal — 2026-12-07", NotionJournalClient.dailyPageTitle("2026-12-07"))
        val normalized = NotionJournalClient.normalizeNotionId("https://www.notion.so/My-Page-1234567890abcdef1234567890abcdef?pvs=4")
        assertEquals("12345678-90ab-cdef-1234-567890abcdef", normalized)
    }
}
