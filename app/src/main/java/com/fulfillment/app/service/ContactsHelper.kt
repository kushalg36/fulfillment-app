package com.fulfillment.app.service

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import com.fulfillment.app.domain.LeaderboardSorter

data class DeviceContact(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val normalizedPhone: String
)

object ContactsHelper {

    fun loadContacts(context: Context, limit: Int = 150): List<DeviceContact> {
        if (!PermissionHelper.hasContactsPermission(context)) return emptyList()

        val contacts = LinkedHashMap<String, DeviceContact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idxId = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val idxName = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val idxNum = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext() && contacts.size < limit) {
                    val id = cursor.getString(idxId) ?: continue
                    val name = cursor.getString(idxName)?.takeIf { it.isNotBlank() } ?: continue
                    val rawNumber = cursor.getString(idxNum)?.takeIf { it.isNotBlank() } ?: continue
                    val normalized = LeaderboardSorter.normalizePhone(rawNumber)
                    if (normalized.isEmpty()) continue
                    contacts.putIfAbsent(
                        normalized,
                        DeviceContact(
                            id = id,
                            name = name,
                            phoneNumber = rawNumber,
                            normalizedPhone = normalized
                        )
                    )
                }
            }
        }
        return contacts.values.toList()
    }

    fun sendStudyGroupInvite(
        context: Context,
        contact: DeviceContact,
        groupName: String,
        inviteCode: String
    ) {
        val message = "Join my Study Focus Group \"$groupName\" on Fulfillment! " +
            "Let's stay off Reels & Shorts and track our focus together. " +
            "Use invite code: $inviteCode"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            putExtra("address", contact.phoneNumber)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Invite ${contact.name} to $groupName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun shareGroupInviteCode(
        context: Context,
        groupName: String,
        inviteCode: String
    ) {
        val message = "Join my Study Focus Group \"$groupName\" on Fulfillment! " +
            "Let's stay off Reels & Shorts and track our focus together. " +
            "Invite code: $inviteCode"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Share $groupName invite code").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
