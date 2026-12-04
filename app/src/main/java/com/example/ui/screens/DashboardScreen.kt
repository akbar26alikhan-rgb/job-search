package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AgentLog
import com.example.data.model.ApplicationMode
import com.example.data.model.CandidateProfile
import com.example.data.model.JobApplication
import com.example.data.model.JobListing
import com.example.data.model.UserSettings
import com.example.ui.components.HumanControlBanner
import com.example.ui.components.ScoreBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusExcellent
import com.example.ui.theme.StatusPotential
import com.example.ui.theme.StatusStrong
import com.example.util.LocalizedCopy
import com.example.viewmodel.CareerAnalytics

@Composable
fun DashboardScreen(
    activeProfile: CandidateProfile?,
    analytics: CareerAnalytics,
    jobs: List<JobListing>,
    applications: List<JobApplication>,
    agentLogs: List<AgentLog>,
    settings: UserSettings,
    executiveBriefing: String,
    copy: LocalizedCopy,
    aiBusy: Boolean,
    onRefreshBriefing: () -> Unit,
    onNavigate: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Executive Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_career_hub_1796378271446),
                    contentDescription = "Career intelligence command hub",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xE8090E1A), Color(0x99090E1A))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = ApplicationMode.safeValueOf(settings.applicationMode).label,
                            color = StatusExcellent
                        )
                        StatusPill(
                            label = "Profile ${activeProfile?.completenessPercent() ?: 0}%",
                            color = StatusStrong
                        )
                    }
                    Column {
                        Text(
                            text = if (!activeProfile?.fullName.isNullOrBlank()) {
                                "Welcome, ${activeProfile?.fullName}"
                            } else {
                                "Set Up Your Candidate Profile"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = activeProfile?.currentDesignation?.ifBlank { "10 AI Agents Ready • Candidate Owns Final Approval" }
                                ?: "Import a PDF/DOCX CV or enter details to unlock tailored AI job matching.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }

        // Quick Action Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Filled.Person,
                    label = "Profile",
                    modifier = Modifier.weight(1f).testTag("quick_profile_btn"),
                    onClick = { onNavigate("profile") }
                )
                QuickActionTile(
                    icon = Icons.Filled.Description,
                    label = "Build CV",
                    modifier = Modifier.weight(1f).testTag("quick_cv_btn"),
                    onClick = { onNavigate("resume_builder") }
                )
                QuickActionTile(
                    icon = Icons.Filled.Search,
                    label = "Find Jobs",
                    modifier = Modifier.weight(1f).testTag("quick_search_btn"),
                    onClick = { onNavigate("job_search") }
                )
                QuickActionTile(
                    icon = Icons.Filled.Gavel,
                    label = "Approve (${analytics.awaitingApprovalCount})",
                    modifier = Modifier.weight(1f).testTag("quick_approve_btn"),
                    onClick = { onNavigate("approval_queue") }
                )
            }
        }

        item {
            HumanControlBanner(copy.humanControlBanner)
        }

        // 8 Mandatory Dashboard KPI Widgets
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Career Pipeline Metrics", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard("Jobs Discovered", "${analytics.totalDiscovered}", Icons.Filled.WorkOutline, StatusStrong, Modifier.weight(1f)) { onNavigate("job_search") }
                    KpiCard("Matching Profile", "${analytics.strongOrBetterMatches}", Icons.Filled.CheckCircle, StatusExcellent, Modifier.weight(1f)) { onNavigate("recommended_jobs") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard("Excellent Matches", "${analytics.excellentMatches}", Icons.Filled.Star, StatusExcellent, Modifier.weight(1f)) { onNavigate("recommended_jobs") }
                    KpiCard("Apps Prepared", "${analytics.preparedCount}", Icons.Filled.Description, StatusStrong, Modifier.weight(1f)) { onNavigate("approval_queue") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard("Awaiting Approval", "${analytics.awaitingApprovalCount}", Icons.Filled.Gavel, StatusPotential, Modifier.weight(1f)) { onNavigate("approval_queue") }
                    KpiCard("Submitted", "${analytics.submittedCount}", Icons.Filled.CheckCircle, StatusStrong, Modifier.weight(1f)) { onNavigate("tracker") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard("Interviews", "${analytics.interviewsCount}", Icons.Filled.Event, StatusExcellent, Modifier.weight(1f)) { onNavigate("tracker") }
                    KpiCard("Offers Received", "${analytics.offersCount}", Icons.Filled.Star, StatusExcellent, Modifier.weight(1f)) { onNavigate("tracker") }
                }
            }
        }

        // Agent 10: Final Decision Agent Executive Recommendations
        item {
            SectionCard(
                title = "Agent 10: Final Decision Recommendations",
                subtitle = "Synthesized from all 10 specialized agents",
                icon = Icons.Filled.AutoAwesome,
                trailing = {
                    OutlinedButton(
                        onClick = onRefreshBriefing,
                        enabled = !aiBusy,
                        modifier = Modifier.testTag("refresh_briefing_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Synthesize", style = MaterialTheme.typography.labelSmall)
                    }
                }
            ) {
                if (executiveBriefing.isBlank()) {
                    Text(
                        "Tap Synthesize to let Agent 10 combine your profile, job matches, approval queue, and CV versions into prioritized next steps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(executiveBriefing, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Top Recent Job Matches
        item {
            val topMatches = jobs.sortedByDescending { it.matchScore }.take(3)
            SectionCard(
                title = "Top Ranked Job Matches",
                subtitle = if (topMatches.isEmpty()) "Run Live Job Search to discover roles" else "Highest weighted suitability scores",
                icon = Icons.Filled.Star,
                trailing = {
                    OutlinedButton(
                        onClick = { onNavigate("recommended_jobs") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("View All", style = MaterialTheme.typography.labelSmall) }
                }
            ) {
                if (topMatches.isEmpty()) {
                    Button(onClick = { onNavigate("job_search") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Start Live Job Discovery")
                    }
                } else {
                    topMatches.forEach { job ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate("recommended_jobs") }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(job.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${job.company} • ${job.location}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ScoreBadge(job.matchScore.toInt())
                        }
                    }
                }
            }
        }

        // Upcoming Follow-Ups & Activity Timeline
        item {
            val upcomingFollowUps = applications.filter { it.followUpDate.isNotBlank() }.take(3)
            SectionCard(
                title = "Upcoming Follow-Ups & Activity Timeline",
                subtitle = "${agentLogs.size} audited events logged",
                icon = Icons.Filled.Timeline,
                trailing = {
                    OutlinedButton(
                        onClick = { onNavigate("agent_activity") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Audit Log", style = MaterialTheme.typography.labelSmall) }
                }
            ) {
                if (upcomingFollowUps.isNotEmpty()) {
                    Text("Scheduled Follow-Ups", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(4.dp))
                    upcomingFollowUps.forEach { app ->
                        Text(
                            "• ${app.company} (${app.position}) — ${app.followUpDate}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (agentLogs.isEmpty()) {
                    Text(
                        "Multi-agent activity and approval records will appear here in real time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    agentLogs.take(4).forEach { log ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(log.agentName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
        }
    }
}
