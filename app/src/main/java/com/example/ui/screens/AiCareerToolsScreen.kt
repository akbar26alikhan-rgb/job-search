package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.JobApplication
import com.example.data.model.JobListing
import com.example.ui.components.HumanControlBanner
import com.example.ui.components.SectionCard
import com.example.util.DocumentExportImportUtil
import com.example.viewmodel.CareerViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCareerToolsScreen(
    initialTab: Int = 0, // 0 = Cover Letters, 1 = Interview Prep, 2 = Follow-Up, 3 = Skill Gaps
    jobs: List<JobListing>,
    applications: List<JobApplication>,
    coverLetterDraft: String,
    interviewPrepOutput: String,
    followUpOutput: String,
    skillGapOutput: String,
    viewModel: CareerViewModel,
    aiBusy: Boolean
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    // Cover Letter inputs
    var clCompany by remember { mutableStateOf(jobs.firstOrNull()?.company.orEmpty()) }
    var clRole by remember { mutableStateOf(jobs.firstOrNull()?.title.orEmpty()) }
    var clJd by remember { mutableStateOf(jobs.firstOrNull()?.description?.take(1500).orEmpty()) }
    var clTone by remember { mutableStateOf("Confident & Concise") }

    // Interview Prep inputs
    var intCompany by remember { mutableStateOf(applications.firstOrNull()?.company ?: jobs.firstOrNull()?.company.orEmpty()) }
    var intRole by remember { mutableStateOf(applications.firstOrNull()?.position ?: jobs.firstOrNull()?.title.orEmpty()) }
    var intJd by remember { mutableStateOf(jobs.firstOrNull()?.description?.take(1500).orEmpty()) }

    // Follow-Up inputs
    var selectedAppId by remember { mutableStateOf(applications.firstOrNull()?.id) }
    var followUpType by remember { mutableStateOf("Application Follow-Up Email") }
    var confirmSendFollowUp by remember { mutableStateOf(false) }

    val selectedApp = applications.firstOrNull { it.id == selectedAppId } ?: applications.firstOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Cover Letter", style = MaterialTheme.typography.labelSmall) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Interview", style = MaterialTheme.typography.labelSmall) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Follow-Up", style = MaterialTheme.typography.labelSmall) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Skill Gaps", style = MaterialTheme.typography.labelSmall) })
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        SectionCard(
                            title = "Agent 6: Cover Letter Generator",
                            subtitle = "Tailored strictly to your verified profile & target role",
                            icon = Icons.Filled.AutoAwesome
                        ) {
                            if (jobs.isNotEmpty()) {
                                Text("Quick-fill from Saved Jobs", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(jobs.take(8)) { job ->
                                        FilterChip(
                                            selected = clCompany == job.company && clRole == job.title,
                                            onClick = {
                                                clCompany = job.company
                                                clRole = job.title
                                                clJd = job.description.take(2000)
                                            },
                                            label = { Text("${job.title} @ ${job.company}") }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                            OutlinedTextField(
                                value = clCompany,
                                onValueChange = { clCompany = it },
                                label = { Text("Company Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = clRole,
                                onValueChange = { clRole = it },
                                label = { Text("Target Role") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Confident & Concise", "Executive Formal", "Technical Impact", "Warm & Enthusiastic").forEach { t ->
                                    FilterChip(selected = clTone == t, onClick = { clTone = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = clJd,
                                onValueChange = { clJd = it },
                                label = { Text("Job Description / Key Requirements") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.generateCoverLetter(clCompany, clRole, clJd, clTone) },
                                enabled = !aiBusy && clCompany.isNotBlank() && clRole.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("generate_cover_letter_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Generate Cover Letter")
                            }
                        }
                    }

                    if (coverLetterDraft.isNotBlank()) {
                        item {
                            SectionCard(
                                title = "Generated Cover Letter",
                                trailing = {
                                    OutlinedButton(onClick = {
                                        val f = DocumentExportImportUtil.exportTextFile(context, "CoverLetter_${clCompany}", coverLetterDraft, "txt")
                                        DocumentExportImportUtil.shareFile(context, f, "text/plain", "Share Cover Letter")
                                    }) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Export")
                                    }
                                }
                            ) {
                                Text(coverLetterDraft, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        SectionCard(
                            title = "Agent 9: AI Interview Preparation",
                            subtitle = "Likely questions + STAR answers grounded strictly in your real experience",
                            icon = Icons.Filled.RecordVoiceOver
                        ) {
                            OutlinedTextField(
                                value = intRole,
                                onValueChange = { intRole = it },
                                label = { Text("Interview Role") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = intCompany,
                                onValueChange = { intCompany = it },
                                label = { Text("Company") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = intJd,
                                onValueChange = { intJd = it },
                                label = { Text("Job Description / Topics") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.generateInterviewPrep(intRole, intCompany, intJd, selectedApp) },
                                enabled = !aiBusy && intRole.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("generate_interview_prep_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Generate Verified STAR Interview Prep")
                            }
                        }
                    }

                    if (interviewPrepOutput.isNotBlank()) {
                        item {
                            SectionCard(title = "Interview Questions & Verified Answers") {
                                Text(interviewPrepOutput, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        HumanControlBanner("Every follow-up, confirmation, or thank-you message requires your explicit review before opening your email client.")
                    }
                    item {
                        SectionCard(
                            title = "Agent 9: AI Follow-Up Assistant",
                            subtitle = "Draft polite recruiter follow-ups, interview confirmations & thank-you emails",
                            icon = Icons.Filled.Email
                        ) {
                            if (applications.isEmpty()) {
                                Text(
                                    "Prepare or track an application first to generate context-aware follow-up emails.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text("Select Application", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(applications) { app ->
                                        FilterChip(
                                            selected = selectedApp?.id == app.id,
                                            onClick = { selectedAppId = app.id },
                                            label = { Text("${app.company} (${app.position.take(18)})") }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("Message Type", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "Application Follow-Up Email",
                                        "Interview Thank-You Email",
                                        "Interview Confirmation Message",
                                        "Recruiter Outreach Message"
                                    ).forEach { mType ->
                                        FilterChip(
                                            selected = followUpType == mType,
                                            onClick = { followUpType = mType },
                                            label = { Text(mType, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        if (selectedApp != null) {
                                            viewModel.generateFollowUp(selectedApp, followUpType)
                                        }
                                    },
                                    enabled = !aiBusy && selectedApp != null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("generate_followup_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Draft Follow-Up Message")
                                }
                            }
                        }
                    }

                    val activeDraft = followUpOutput.ifBlank { selectedApp?.followUpDraft.orEmpty() }
                    if (activeDraft.isNotBlank()) {
                        item {
                            SectionCard(
                                title = "Review Follow-Up Draft",
                                subtitle = selectedApp?.let { "For ${it.company} • Suggested: ${it.followUpDate.ifBlank { "7 days" }}" }
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(activeDraft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { confirmSendFollowUp = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Approve & Open Email App")
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        SectionCard(
                            title = "Skill Gap Analyzer & Upskilling Roadmap",
                            subtitle = "Compares your profile against ${jobs.size} discovered jobs to pinpoint high-ROI learning paths",
                            icon = Icons.Filled.TrendingUp
                        ) {
                            Button(
                                onClick = { viewModel.runSkillGapAnalysis() },
                                enabled = !aiBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("analyze_skill_gaps_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Run AI Skill Gap Analysis")
                            }
                        }
                    }

                    if (skillGapOutput.isNotBlank()) {
                        item {
                            SectionCard(title = "Personalized Learning Roadmap") {
                                Text(skillGapOutput, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmSendFollowUp && selectedApp != null) {
        val draft = followUpOutput.ifBlank { selectedApp.followUpDraft }
        AlertDialog(
            onDismissRequest = { confirmSendFollowUp = false },
            title = { Text("Confirm Follow-Up Email") },
            text = {
                Text("Open your email client addressed to ${selectedApp.recruiterEmail.ifBlank { "recruiter" }} with this reviewed follow-up message?")
            },
            confirmButton = {
                Button(onClick = {
                    confirmSendFollowUp = false
                    DocumentExportImportUtil.launchPreparedEmail(
                        context = context,
                        recipient = selectedApp.recruiterEmail,
                        subject = "Following up: ${selectedApp.position} Application",
                        body = draft,
                        attachmentFile = null
                    )
                }) { Text("Open Email App") }
            },
            dismissButton = { TextButton(onClick = { confirmSendFollowUp = false }) { Text("Cancel") } }
        )
    }
}
