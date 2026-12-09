package com.fulfillment.app.ui.prompt

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.receiver.CalendarReminderReceiver
import com.fulfillment.app.ui.theme.FulfillmentColors
import com.fulfillment.app.ui.theme.FulfillmentTheme

class CalendarFocusPromptActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val eventKey = intent.getStringExtra(CalendarReminderReceiver.EXTRA_EVENT_KEY) ?: ""
        val eventId = intent.getLongExtra(CalendarReminderReceiver.EXTRA_EVENT_ID, -1L)
        val title = intent.getStringExtra(CalendarReminderReceiver.EXTRA_EVENT_TITLE) ?: "Upcoming Event"
        val startMs = intent.getLongExtra(CalendarReminderReceiver.EXTRA_START_MS, System.currentTimeMillis())
        val endMs = intent.getLongExtra(CalendarReminderReceiver.EXTRA_END_MS, startMs + 30 * 60_000L)
        val notifId = ("cal_$eventKey").hashCode()

        setContent {
            FulfillmentTheme {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                    border = BorderStroke(1.dp, FulfillmentColors.MintPrimary),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = FulfillmentColors.MintPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Focus Before Your Event?",
                                style = MaterialTheme.typography.titleLarge,
                                color = FulfillmentColors.TextPrimary
                            )
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = FulfillmentColors.MintPrimary
                        )

                        Text(
                            text = "${DateTimeUtils.formatEpochTime(startMs)} – ${DateTimeUtils.formatEpochTime(endMs)} • " +
                                "Turn on Focus Mode to block Reels, Shorts, and distractions during this event?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.TextSecondary
                        )

                        Button(
                            onClick = {
                                sendAction(
                                    CalendarReminderReceiver.ACTION_ACCEPT_CALENDAR_FOCUS,
                                    eventKey, eventId, title, startMs, endMs, notifId
                                )
                                finish()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FulfillmentColors.MintPrimary,
                                contentColor = FulfillmentColors.Background
                            )
                        ) {
                            Text("Yes, Enable Focus Mode", fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    sendAction(
                                        CalendarReminderReceiver.ACTION_SNOOZE_CALENDAR_FOCUS,
                                        eventKey, eventId, title, startMs, endMs, notifId
                                    )
                                    finish()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Remind in 5m", color = FulfillmentColors.TextPrimary)
                            }
                            TextButton(
                                onClick = {
                                    sendAction(
                                        CalendarReminderReceiver.ACTION_DISMISS_CALENDAR_FOCUS,
                                        eventKey, eventId, title, startMs, endMs, notifId
                                    )
                                    finish()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Skip Event", color = FulfillmentColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun sendAction(
        action: String,
        eventKey: String,
        eventId: Long,
        title: String,
        startMs: Long,
        endMs: Long,
        notifId: Int
    ) {
        val broadcast = Intent(this, CalendarReminderReceiver::class.java).apply {
            this.action = action
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_KEY, eventKey)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_ID, eventId)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_TITLE, title)
            putExtra(CalendarReminderReceiver.EXTRA_START_MS, startMs)
            putExtra(CalendarReminderReceiver.EXTRA_END_MS, endMs)
            putExtra(CalendarReminderReceiver.EXTRA_NOTIF_ID, notifId)
        }
        sendBroadcast(broadcast)
    }
}
