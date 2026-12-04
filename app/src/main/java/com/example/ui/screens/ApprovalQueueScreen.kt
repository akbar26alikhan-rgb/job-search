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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ApplicationMethod
import com.example.data.model.ApplicationStatus
import com.example.data.model.GeneratedResume
import com.example.data.model.JobApplication
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.HumanControlBanner
import com.example.ui.components.ScoreBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusExcellent
import com.example.ui.theme.StatusPotential
import com.example.util.LocalizedCopy
import com.example.viewmodel.CareerViewModel

@Composable
fun ApprovalQueueScreen(
    applications: List<JobApplication>,
    resumes: List<GeneratedResume>,
    copy: LocalizedCopy,
    viewModel: CareerViewModel,
    onNavigateToJobs: () -> Unit
) {
    val context = LocalContext.current
    val pendingQueue = applications.filter {
        it.status == ApplicationStatus.AWAITING_APPROVAL.name ||
            it.status == ApplicationStatus.APPLICATION_PREPARED.name
    }

    var editingApp by remember { mutableStateOf<JobApplication?>(null) }
    var changingCvApp by remember { mutableStateOf<JobApplication?>(null) }
    var confirmingApp by remember { mutableStateOf<JobApplication?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HumanControlBanner(text = copy.humanControlBanner)
        }

        if (pendingQueue.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Filled.Gavel,
                    title = "Approval Queue Is Clear",
                    description = "Select any ranked job and tap 'Prepare Apply' to let Agents 6, 7 & 8 assemble a verified application for your sign-off.",
                    action = {
                        Button(onClick = onNavigateToJobs) {
                            Text("Browse Recommended Jobs")
                        }
                    }
                )
            }
        } else {
            items(pendingQueue, key = { it.id }) { app ->
                val method = ApplicationMethod.safeValueOf(app.applicationMethod)
                val attachedResume = resumes.firstOrNull { it.id == app.resumeId } ?: resumes.firstOrNull()

                SectionCard(
                    title = app.position,
                    subtitle = "${app.company} • ${app.jobSource.ifBlank { "Direct" }} • Mode: ${app.applicationMode}",
                    icon = if (method == ApplicationMethod.EMAIL) Icons.Filled.Email else Icons.Filled.Language,
                    trailing = { ScoreBadge(app.matchScore.toInt()) }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            label = method.label,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        StatusPill(
                            label = if (app.verificationPassed) "Agent 8 Verified" else "Needs Review",
                            color = if (app.verificationPassed) StatusExcellent else StatusPotential
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    DetailLine(
                        "Destination",
                        if (app.recruiterEmail.isNotBlank()) app.recruiterEmail
                        else app.jobUrl.ifBlank { "Portal URL not provided — add via Edit" }
                    )
                    DetailLine("Selected CV", attachedResume?.let { "${it.title} (${it.versionLabel})" } ?: app.resumeTitle)

                    if (app.verificationChecklist.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StatusExcellent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Agent 8 Quality Checks", style = MaterialTheme.typography.labelLarge)
                                }
                                Spacer(Modifier.height(4.dp))
                                app.verificationChecklist.take(5).forEach { check ->
                                    Text("✓ $check", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    if (app.emailSubject.isNotBlank() || app.emailBody.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Prepared Email Preview", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Subject: ${app.emailSubject}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            app.emailBody.take(280) + if (app.emailBody.length > 280) "..." else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (app.coverLetter.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Cover Letter Excerpt", style = MaterialTheme.typography.labelLarge)
                        Text(
                            app.coverLetter.take(260) + if (app.coverLetter.length > 260) "..." else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (app.applicationAnswers.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Prepared Screening Answers", style = MaterialTheme.typography.labelLarge)
                        Text(
                            app.applicationAnswers.take(240) + if (app.applicationAnswers.length > 240) "..." else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (attachedResume != null) "Attachment ready: ${attachedResume.title}.pdf" else "No CV file attached yet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Explicit Human Approval Action Bar (4 mandatory actions)
                    Button(
                        onClick = { confirmingApp = app },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("approve_submit_button_${app.id}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(copy.approveAndSubmit, style = MaterialTheme.typography.titleSmall)
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { editingApp = app },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(copy.editApplication, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { changingCvApp = app },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(copy.changeCv, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.skipQueuedApplication(app) },
                            modifier = Modifier.weight(0.85f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(copy.skipJob, style = MaterialTheme.typography.labelSmall, color = StatusDanger, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // Final Explicit Confirmation Dialog before launching Email or Portal
    confirmingApp?.let { app ->
        val attachedResume = resumes.firstOrNull { it.id == app.resumeId } ?: resumes.firstOrNull()
        AlertDialog(
            onDismissRequest = { confirmingApp = null },
            title = { Text("Final Human Confirmation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("You are approving submission for:", style = MaterialTheme.typography.bodySmall)
                    Text("${app.position} at ${app.company}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Destination: ${app.recruiterEmail.ifBlank { app.jobUrl.ifBlank { "Manual portal" } }}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "CV Attached: ${attachedResume?.title ?: app.resumeTitle}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "This approval will be recorded in your immutable Audit Log and will open your email client or browser to complete final sending.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val target = app
                    confirmingApp = null
                    viewModel.approveAndLaunchApplication(context, target, attachedResume)
                }) { Text("Confirm & Proceed") }
            },
            dismissButton = {
                TextButton(onClick = { confirmingApp = null }) { Text("Cancel") }
            }
        )
    }

    // Edit Application Dialog
    editingApp?.let { app ->
        var email by remember(app.id) { mutableStateOf(app.recruiterEmail) }
        var subject by remember(app.id) { mutableStateOf(app.emailSubject) }
        var body by remember(app.id) { mutableStateOf(app.emailBody) }
        var cover by remember(app.id) { mutableStateOf(app.coverLetter) }
        var answers by remember(app.id) { mutableStateOf(app.applicationAnswers) }

        AlertDialog(
            onDismissRequest = { editingApp = null },
            title = { Text("Edit Prepared Application") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Recruiter Email") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Email Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Email Message") }, minLines = 3, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = cover, onValueChange = { cover = it }, label = { Text("Cover Letter") }, minLines = 4, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = answers, onValueChange = { answers = it }, label = { Text("Application Answers") }, minLines = 3, modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val newMethod = if (email.isNotBlank()) ApplicationMethod.EMAIL.name else ApplicationMethod.WEBSITE.name
                    viewModel.updateApplicationDetails(
                        app,
                        mapOf(
                            "recruiterEmail" to email.trim().take(160),
                            "applicationMethod" to newMethod,
                            "emailSubject" to subject.trim().take(250),
                            "emailBody" to body.trim().take(12000),
                            "coverLetter" to cover.trim().take(12000),
                            "applicationAnswers" to answers.trim().take(12000)
                        )
                    )
                    editingApp = null
                }) { Text("Save Draft") }
            },
            dismissButton = { TextButton(onClick = { editingApp = null }) { Text("Cancel") } }
        )
    }

    // Change CV Dialog
    changingCvApp?.let { app ->
        AlertDialog(
            onDismissRequest = { changingCvApp = null },
            title = { Text("Select CV Version") },
            text = {
                if (resumes.isEmpty()) {
                    Text("No saved CV versions yet. Generate a CV in the Resume Builder first.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(resumes) { res ->
                            Surface(
                                onClick = {
                                    viewModel.updateApplicationDetails(
                                        app,
                                        mapOf("resumeId" to res.id, "resumeTitle" to res.title.take(160))
                                    )
                                    changingCvApp = null
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("${res.title} (${res.versionLabel})", style = MaterialTheme.typography.titleSmall)
                                    Text("ATS Review: ${res.atsScore}/100 • ${res.templateId}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { changingCvApp = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
