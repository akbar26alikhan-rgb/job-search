package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ApplicationStatus
import com.example.data.model.JobApplication
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.ScoreBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusExcellent
import com.example.ui.theme.StatusPotential
import com.example.ui.theme.StatusStrong
import com.example.viewmodel.CareerAnalytics
import com.example.viewmodel.CareerViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackerScreen(
    applications: List<JobApplication>,
    analytics: CareerAnalytics,
    viewModel: CareerViewModel,
    onNavigateToFollowUp: () -> Unit
) {
    var kanbanMode by remember { mutableStateOf(false) }
    var stageFilter by remember { mutableStateOf("All") }
    var editingApp by remember { mutableStateOf<JobApplication?>(null) }

    val stages = listOf("All", "Queue", "Applied", "Interview", "Outcome")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Application Analytics Strip (Requirement 17H)
        item {
            SectionCard(
                title = "Application Pipeline Analytics",
                subtitle = "Real-time conversion metrics & best performing assets",
                icon = Icons.Filled.Analytics
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniStat("App → Interview", "${analytics.applicationToInterviewRate}%", Modifier.weight(1f))
                    MiniStat("Int → Offer", "${analytics.interviewToOfferRate}%", Modifier.weight(1f))
                    MiniStat("Submitted", "${analytics.submittedCount}", Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Top Source: ${analytics.topJobSource}  •  Top CV: ${analytics.topCvVersion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // View Toggle: Kanban vs Table/List
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tracked Applications (${applications.size})", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !kanbanMode,
                        onClick = { kanbanMode = false },
                        label = { Text("Table") },
                        leadingIcon = { Icon(Icons.Filled.TableRows, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("tracker_table_toggle")
                    )
                    FilterChip(
                        selected = kanbanMode,
                        onClick = { kanbanMode = true },
                        label = { Text("Kanban") },
                        leadingIcon = { Icon(Icons.Filled.ViewColumn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("tracker_kanban_toggle")
                    )
                }
            }
        }

        if (applications.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Filled.TrackChanges,
                    title = "No Applications Tracked Yet",
                    description = "Applications prepared by AI and approved by you appear here across all 13 lifecycle stages."
                )
            }
        } else if (kanbanMode) {
            item {
                val columns = listOf("Queue", "Applied", "Interview", "Outcome")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(columns) { colStage ->
                        val colApps = applications.filter {
                            ApplicationStatus.safeValueOf(it.status).stageGroup == colStage
                        }
                        Surface(
                            modifier = Modifier.width(280.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(colStage, style = MaterialTheme.typography.titleMedium)
                                    StatusPill("${colApps.size}", MaterialTheme.colorScheme.primary)
                                }
                                if (colApps.isEmpty()) {
                                    Text(
                                        "No items in $colStage",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    colApps.forEach { app ->
                                        val st = ApplicationStatus.safeValueOf(app.status)
                                        Surface(
                                            onClick = { editingApp = app },
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(app.position, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                                    ScoreBadge(app.matchScore.toInt())
                                                }
                                                Text(app.company, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Spacer(Modifier.height(6.dp))
                                                StatusPill(st.label, statusColor(st))
                                                if (app.followUpDate.isNotBlank()) {
                                                    Spacer(Modifier.height(4.dp))
                                                    Text("Follow-up: ${app.followUpDate}", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(stages) { st ->
                        FilterChip(
                            selected = stageFilter == st,
                            onClick = { stageFilter = st },
                            label = { Text(st) }
                        )
                    }
                }
            }

            val filtered = applications.filter {
                stageFilter == "All" || ApplicationStatus.safeValueOf(it.status).stageGroup == stageFilter
            }

            items(filtered, key = { it.id }) { app ->
                val st = ApplicationStatus.safeValueOf(app.status)
                SectionCard(
                    title = app.position,
                    subtitle = "${app.company} • ${app.jobSource.ifBlank { "Direct" }}",
                    trailing = { ScoreBadge(app.matchScore.toInt()) }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(st.label, statusColor(st))
                        if (app.approvedByUser) {
                            StatusPill("Approved ${app.approvedAtLabel.take(10)}", StatusExcellent)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("CV Used: ${app.resumeTitle.ifBlank { "Primary Profile" }}", style = MaterialTheme.typography.bodySmall)
                    if (app.recruiterContact.isNotBlank() || app.recruiterEmail.isNotBlank()) {
                        Text(
                            "Recruiter: ${app.recruiterContact.ifBlank { app.recruiterEmail }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (app.followUpDate.isNotBlank()) {
                        Text("Follow-Up: ${app.followUpDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    if (app.interviewDetails.isNotBlank()) {
                        Text("Interview: ${app.interviewDetails}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (app.notes.isNotBlank()) {
                        Text("Notes: ${app.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { editingApp = app },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Update Status & Notes")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.generateFollowUp(app, "Polite Application Follow-Up Email")
                                onNavigateToFollowUp()
                            }
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Follow-Up")
                        }
                    }
                }
            }
        }
    }

    editingApp?.let { app ->
        val currentStatus = ApplicationStatus.safeValueOf(app.status)
        var chosenStatus by remember(app.id) { mutableStateOf(currentStatus) }
        var recruiter by remember(app.id) { mutableStateOf(app.recruiterContact.ifBlank { app.recruiterEmail }) }
        var followUp by remember(app.id) { mutableStateOf(app.followUpDate) }
        var interview by remember(app.id) { mutableStateOf(app.interviewDetails) }
        var notes by remember(app.id) { mutableStateOf(app.notes) }

        AlertDialog(
            onDismissRequest = { editingApp = null },
            title = { Text("Update: ${app.company}") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (currentStatus.terminalLocked()) {
                        item {
                            Text(
                                "Status '${currentStatus.label}' is terminal and locked for audit integrity. You may still update notes and interview details.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusPotential
                            )
                        }
                    } else {
                        item {
                            Text("Application Status (13 Stages)", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ApplicationStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = chosenStatus == st,
                                        onClick = { chosenStatus = st },
                                        label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = recruiter,
                                onValueChange = { recruiter = it },
                                label = { Text("Recruiter Contact / Email") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = followUp,
                                onValueChange = { followUp = it },
                                label = { Text("Follow-Up Date (e.g. 2026-12-12)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = interview,
                            onValueChange = { interview = it },
                            label = { Text("Interview Details & Schedule") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val map = if (currentStatus.terminalLocked()) {
                        mapOf("interviewDetails" to interview.take(3000), "notes" to notes.take(4000))
                    } else {
                        mapOf(
                            "status" to chosenStatus.name,
                            "recruiterContact" to recruiter.take(200),
                            "followUpDate" to followUp.take(60),
                            "interviewDetails" to interview.take(3000),
                            "notes" to notes.take(4000)
                        )
                    }
                    viewModel.updateApplicationDetails(app, map)
                    editingApp = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingApp = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun statusColor(st: ApplicationStatus) = when (st) {
    ApplicationStatus.OFFER_RECEIVED, ApplicationStatus.OFFER_ACCEPTED -> StatusExcellent
    ApplicationStatus.INTERVIEW_SCHEDULED, ApplicationStatus.INTERVIEW_COMPLETED -> StatusStrong
    ApplicationStatus.AWAITING_APPROVAL, ApplicationStatus.APPLICATION_PREPARED -> StatusPotential
    ApplicationStatus.REJECTED, ApplicationStatus.WITHDRAWN, ApplicationStatus.EXPIRED -> StatusDanger
    else -> StatusStrong
}
