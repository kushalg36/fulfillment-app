package com.fulfillment.app.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromAppRuleMode(value: AppRuleMode): String = value.name

    @TypeConverter
    fun toAppRuleMode(value: String): AppRuleMode =
        runCatching { AppRuleMode.valueOf(value) }.getOrDefault(AppRuleMode.ALLOW)

    @TypeConverter
    fun fromCalendarPromptStatus(value: CalendarPromptStatus): String = value.name

    @TypeConverter
    fun toCalendarPromptStatus(value: String): CalendarPromptStatus =
        runCatching { CalendarPromptStatus.valueOf(value) }.getOrDefault(CalendarPromptStatus.PENDING)

    @TypeConverter
    fun fromJournalDestination(value: JournalDestination): String = value.name

    @TypeConverter
    fun toJournalDestination(value: String): JournalDestination =
        runCatching { JournalDestination.valueOf(value) }.getOrDefault(JournalDestination.GOOGLE_KEEP)

    @TypeConverter
    fun fromJournalSyncStatus(value: JournalSyncStatus): String = value.name

    @TypeConverter
    fun toJournalSyncStatus(value: String): JournalSyncStatus =
        runCatching { JournalSyncStatus.valueOf(value) }.getOrDefault(JournalSyncStatus.LOCAL_ONLY)

    @TypeConverter
    fun fromInviteStatus(value: InviteStatus): String = value.name

    @TypeConverter
    fun toInviteStatus(value: String): InviteStatus =
        runCatching { InviteStatus.valueOf(value) }.getOrDefault(InviteStatus.INVITED_VIA_CONTACT)
}
