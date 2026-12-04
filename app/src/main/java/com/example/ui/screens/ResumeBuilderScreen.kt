package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GeneratedResume
import com.example.data.model.JobListing
import com.example.data.model.ResumeMode
import com.example.data.model.ResumeTemplate
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.ScoreBadge
import com.example.ui.components.SectionCard
import com.example.util.DocumentExportImportUtil
import com.example.viewmodel.CareerViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResumeBuilderScreen(
    resumes: List<GeneratedResume>,
    jobs: List<JobListing>,
    viewModel: CareerViewModel,
    aiBusy: Boolean
) {
    val context = LocalContext.current
    var selectedMode by remember { mutableStateOf(ResumeMode.GENERAL) }
    var selectedTemplate by remember { mutableStateOf(ResumeTemplate.MODERN_PROFESSIONAL) }
    var selectedJobId by remember { mutableStateOf<String?>(null) }
    var editingResume by remember { mutableStateOf<GeneratedResume?>(null) }
    var previewResume by remember { mutableStateOf<GeneratedResume?>(null) }

    val targetJob = jobs.firstOrNull { it.id == selectedJobId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = "Agent 2: AI CV Generator",
                subtitle = "8 generation modes • 10 ATS-ready templates • Strictly factual",
                icon = Icons.Filled.AutoAwesome
            ) {
                Text("1. CV Generation Mode", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ResumeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("2. Select Template (10 Professional Designs)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ResumeTemplate.entries) { tpl ->
                        val isSelected = selectedTemplate == tpl
                        Surface(
                            onClick = { selectedTemplate = tpl },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(150.dp)
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(tpl.accentHex))
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(tpl.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    tpl.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                if (jobs.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text("3. Optional: Customize for Target Job", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedJobId == null,
                                onClick = { selectedJobId = null },
                                label = { Text("General (No Target Job)") }
                            )
                        }
                        items(jobs.take(10)) { job ->
                            FilterChip(
                                selected = selectedJobId == job.id,
                                onClick = {
                                    selectedJobId = job.id
                                    selectedMode = ResumeMode.JOB_SPECIFIC
                                },
                                label = { Text("${job.title} @ ${job.company}") }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { viewModel.generateResume(selectedMode, selectedTemplate, targetJob) },
                    enabled = !aiBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("generate_cv_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate ATS Resume with AI")
                }
            }
        }

        item {
            Text(
                "Saved CV Versions (${resumes.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (resumes.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Filled.Description,
                    title = "No Generated CVs Yet",
                    description = "Save your Candidate Profile, pick one of 10 templates above, and let Agent 2 build an ATS-ready CV."
                )
            }
        } else {
            items(resumes, key = { it.id }) { resume ->
                val tpl = ResumeTemplate.safeValueOf(resume.templateId)
                SectionCard(
                    title = resume.title,
                    subtitle = "${resume.versionLabel} • ${tpl.label} • ${ResumeMode.safeValueOf(resume.mode).label}",
                    icon = Icons.Filled.Style,
                    trailing = { ScoreBadge(resume.atsScore.toInt()) }
                ) {
                    if (resume.targetJobTitle.isNotBlank()) {
                        Text(
                            text = "Tailored for: ${resume.targetJobTitle}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    if (resume.keywordCoverage.isNotBlank()) {
                        Text(
                            text = "ATS Review (Estimate Only): ${resume.keywordCoverage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    if (resume.recommendations.isNotEmpty()) {
                        Text(
                            text = "Top tip: ${resume.recommendations.first()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    // Export Row: PDF, DOCX, TXT
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val file = DocumentExportImportUtil.exportResumeToPdf(context, resume)
                                DocumentExportImportUtil.shareFile(context, file, "application/pdf", "Export PDF Resume")
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                val file = DocumentExportImportUtil.exportResumeToDocx(context, resume)
                                DocumentExportImportUtil.shareFile(
                                    context,
                                    file,
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "Export DOCX Resume"
                                )
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("DOCX", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                val file = DocumentExportImportUtil.exportTextFile(context, resume.title, resume.contentMarkdown, "txt")
                                DocumentExportImportUtil.shareFile(context, file, "text/plain", "Export TXT Resume")
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("TXT", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { previewResume = resume }) {
                            Text("Preview & ATS Report")
                        }
                        Row {
                            IconButton(onClick = { editingResume = resume }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit CV")
                            }
                            IconButton(onClick = { viewModel.duplicateResume(resume) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate CV")
                            }
                            IconButton(onClick = { viewModel.deleteResume(resume.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete CV")
                            }
                        }
                    }
                }
            }
        }
    }

    previewResume?.let { res ->
        AlertDialog(
            onDismissRequest = { previewResume = null },
            title = { Text("${res.title} (${res.versionLabel})") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text(
                            "ATS Informational Estimate: ${res.atsScore}/100 (No automated tool can guarantee ATS passage or interviews).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (res.readabilityNote.isNotBlank()) {
                        item { Text("Readability: ${res.readabilityNote}", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (res.skillsAlignmentNote.isNotBlank()) {
                        item { Text("Skills Alignment: ${res.skillsAlignmentNote}", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (res.formattingIssues.isNotEmpty()) {
                        item { Text("Formatting Checks: ${res.formattingIssues.joinToString("; ")}", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (res.missingInfo.isNotEmpty()) {
                        item { Text("Missing Info: ${res.missingInfo.joinToString("; ")}", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (res.recommendations.isNotEmpty()) {
                        item { Text("Recommendations:\n• ${res.recommendations.joinToString("\n• ")}", style = MaterialTheme.typography.bodySmall) }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = res.contentMarkdown,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { previewResume = null }) { Text("Close") }
            }
        )
    }

    editingResume?.let { res ->
        var editTitle by remember(res.id) { mutableStateOf(res.title) }
        var editContent by remember(res.id) { mutableStateOf(res.contentMarkdown) }
        AlertDialog(
            onDismissRequest = { editingResume = null },
            title = { Text("Edit CV Version") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("CV Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editContent,
                        onValueChange = { editContent = it },
                        label = { Text("CV Markdown Content") },
                        minLines = 8,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateResume(res.copy(title = editTitle, contentMarkdown = editContent))
                    editingResume = null
                }) { Text("Save Changes") }
            },
            dismissButton = {
                TextButton(onClick = { editingResume = null }) { Text("Cancel") }
            }
        )
    }
}
