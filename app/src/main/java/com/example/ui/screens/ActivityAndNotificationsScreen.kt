package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentLog
import com.example.data.model.UserNotification
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusExcellent
import com.example.ui.theme.StatusPotential
import com.example.ui.theme.StatusStrong
import com.example.viewmodel.CareerViewModel

@Composable
fun NotificationsScreen(
    notifications: List<UserNotification>,
    viewModel: CareerViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (notifications.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Filled.Notifications,
                    title = "No Notifications Yet",
                    description = "High-match job alerts, approval reminders, and scam warnings will show up here automatically."
                )
            }
        } else {
            items(notifications, key = { it.id }) { notif ->
                val accent = when (notif.category) {
                    "SCAM_WARNING" -> StatusDanger
                    "APPROVAL_NEEDED" -> StatusPotential
                    "MATCH_ALERT" -> StatusExcellent
                    else -> StatusStrong
                }
                SectionCard(
                    title = notif.title,
                    subtitle = notif.category.replace("_", " "),
                    icon = if (notif.category == "SCAM_WARNING") Icons.Filled.Warning else Icons.Filled.Notifications,
                    trailing = {
                        if (!notif.readFlag) {
                            TextButton(onClick = { viewModel.markNotificationRead(notif.id) }) {
                                Text("Mark Read")
                            }
                        } else {
                            StatusPill("Read", MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                ) {
                    Text(notif.message, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    StatusPill(if (notif.readFlag) "Reviewed" else "New", accent)
                }
            }
        }
    }
}

@Composable
fun AgentActivityScreen(
    logs: List<AgentLog>
) {
    val agents = listOf(
        "Agent 1: Candidate Profile Agent" to "Parses uploaded CVs & verifies factual profile completeness.",
        "Agent 2: CV Generation Agent" to "Generates ATS-friendly resumes across 8 modes & 10 templates.",
        "Agent 3: Job Search Agent" to "Discovers deduplicated openings via live public APIs & portal links.",
        "Agent 4: Job Description Analysis Agent" to "Extracts required skills, experience & detects job scam red flags.",
        "Agent 5: Job Matching Agent" to "Scores jobs across 6 configurable dimensions & explains gaps.",
        "Agent 6: Cover Letter Agent" to "Drafts truthful, role-specific cover letters.",
        "Agent 7: Application Agent" to "Prepares recruiter emails, attachments & screening answers.",
        "Agent 8: Verification Agent" to "Checks CV-JD alignment, attachments & factual consistency.",
        "Agent 9: Tracking, Follow-Up & Interview Agent" to "Drafts follow-ups, thank-you emails & verified STAR interview prep.",
        "Agent 10: Final Decision Agent" to "Synthesizes cross-agent intelligence into executive career actions."
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "10-Agent Multi-Agent Architecture",
                subtitle = "Orchestrated via Firebase AI Logic with automatic transient failover",
                icon = Icons.Filled.AutoAwesome
            ) {
                agents.forEach { (name, role) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = StatusExcellent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(15.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(name, style = MaterialTheme.typography.labelLarge)
                            Text(role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Text("Immutable Agent & Approval Audit Log (${logs.size})", style = MaterialTheme.typography.titleLarge)
        }

        if (logs.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Filled.Security,
                    title = "Audit Log Ready",
                    description = "Every AI agent execution, human approval decision, and submission launch is permanently logged here."
                )
            }
        } else {
            items(logs, key = { it.id }) { log ->
                val color = when (log.status) {
                    "ERROR" -> StatusDanger
                    "WARNING", "PENDING_APPROVAL" -> StatusPotential
                    else -> StatusExcellent
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(log.agentName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            StatusPill(log.status, color)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${log.actionType}  •  Engine: ${log.modelUsed.ifBlank { "System" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
