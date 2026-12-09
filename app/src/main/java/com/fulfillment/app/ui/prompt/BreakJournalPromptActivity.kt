package com.fulfillment.app.ui.prompt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fulfillment.app.FulfillmentApp
import com.fulfillment.app.data.local.JournalDestination
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.ui.theme.FulfillmentColors
import com.fulfillment.app.ui.theme.FulfillmentTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BreakJournalPromptActivity : ComponentActivity() {

    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val focusLabel = intent.getStringExtra(EXTRA_FOCUS_LABEL) ?: "Focus Mode"
        val endSession = intent.getBooleanExtra(EXTRA_END_SESSION, false)
        val repo = (application as FulfillmentApp).repository

        setContent {
            val scope = rememberCoroutineScope()
            var selectedDestination by remember { mutableStateOf(JournalDestination.GOOGLE_KEEP) }
            var loadedPrefs by remember { mutableStateOf(false) }
            if (!loadedPrefs) {
                loadedPrefs = true
                scope.launch {
                    selectedDestination = repo.settingsFlow.first().journalDestination
                }
            }

            var reason by remember { mutableStateOf("Quick mental reset") }
            var reflection by remember { mutableStateOf("") }
            var breakMinutes by remember { mutableIntStateOf(5) }
            var isSubmitting by remember { mutableStateOf(false) }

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
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = FulfillmentColors.MintPrimary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Log Break Journal",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = FulfillmentColors.TextPrimary
                                )
                                Text(
                                    text = "Appends to ${DateTimeUtils.todayKey()} daily note",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FulfillmentColors.TextSecondary
                                )
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Quick mental reset", "Need a message/reply", "Tired / fatigued", "Finished task early").forEach { preset ->
                                FilterChip(
                                    selected = reason == preset,
                                    onClick = { reason = preset },
                                    label = { Text(preset) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = FulfillmentColors.MintSoft,
                                        selectedLabelColor = FulfillmentColors.MintPrimary
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = reflection,
                            onValueChange = { reflection = it },
                            label = { Text("What triggered this break? (Required)") },
                            placeholder = { Text("e.g., Stuck on a bug, taking 5m water break...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!endSession) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 10, 15).forEach { mins ->
                                    FilterChip(
                                        selected = breakMinutes == mins,
                                        onClick = { breakMinutes = mins },
                                        label = { Text("${mins}m break") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = FulfillmentColors.MintSoft,
                                            selectedLabelColor = FulfillmentColors.MintPrimary
                                        )
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Save & Append To:",
                            style = MaterialTheme.typography.labelMedium,
                            color = FulfillmentColors.TextSecondary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                JournalDestination.GOOGLE_KEEP to "Google Keep",
                                JournalDestination.NOTION to "Notion",
                                JournalDestination.LOCAL_FILE to "Daily File"
                            ).forEach { (dest, label) ->
                                FilterChip(
                                    selected = selectedDestination == dest,
                                    onClick = { selectedDestination = dest },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = FulfillmentColors.MintSoft,
                                        selectedLabelColor = FulfillmentColors.MintPrimary
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextButton(
                                onClick = { finish() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Stay Focused", color = FulfillmentColors.TextSecondary)
                            }
                            Button(
                                onClick = {
                                    isSubmitting = true
                                    scope.launch {
                                        repo.recordBreakJournalAndTakeBreak(
                                            focusLabel = focusLabel,
                                            reason = reason,
                                            reflectionNote = reflection,
                                            breakMinutes = breakMinutes,
                                            destinationOverride = selectedDestination,
                                            endSessionCompletely = endSession
                                        )
                                        finish()
                                    }
                                },
                                enabled = reflection.trim().length >= 3 && !isSubmitting,
                                modifier = Modifier.weight(1.4f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FulfillmentColors.MintPrimary,
                                    contentColor = FulfillmentColors.Background
                                )
                            ) {
                                Text(
                                    text = if (isSubmitting) "Saving..." else "Save & Take Break",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_FOCUS_LABEL = "extra_focus_label"
        const val EXTRA_END_SESSION = "extra_end_session"
    }
}
