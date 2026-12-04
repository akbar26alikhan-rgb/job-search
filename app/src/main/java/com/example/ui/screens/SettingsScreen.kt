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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AiProvider
import com.example.data.model.ApplicationMode
import com.example.data.model.UserSettings
import com.example.ui.components.SectionCard
import com.example.ui.theme.StatusDanger
import com.example.viewmodel.CareerViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    connectionTestStatus: String?,
    viewModel: CareerViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf(settings) }
    var showWipeConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(settings.updatedAt) {
        draft = settings
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Application Approval Mode (Requirement 8)
        item {
            SectionCard(
                title = "Human Approval & Application Mode",
                subtitle = "Blind auto-submission without review is strictly disabled",
                icon = Icons.Filled.Gavel
            ) {
                ApplicationMode.entries.forEach { mode ->
                    val selected = draft.applicationMode == mode.name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selected,
                            onClick = { draft = draft.copy(applicationMode = mode.name) },
                            label = { Text(mode.label) }
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            mode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Configurable Job Matching Weights (Requirement 5)
        item {
            SectionCard(
                title = "Job Matching Weights (Total: ${draft.totalWeight()}%)",
                subtitle = "Customize how Agent 5 ranks suitability for every role",
                icon = Icons.Filled.Tune,
                trailing = {
                    TextButton(onClick = {
                        draft = draft.copy(
                            weightSkills = 30, weightExperience = 25, weightEducation = 10,
                            weightLocation = 10, weightSalary = 10, weightIndustry = 15
                        )
                    }) { Text("Reset") }
                }
            ) {
                WeightSlider("Skills Match", draft.weightSkills) { draft = draft.copy(weightSkills = it) }
                WeightSlider("Experience Match", draft.weightExperience) { draft = draft.copy(weightExperience = it) }
                WeightSlider("Education Match", draft.weightEducation) { draft = draft.copy(weightEducation = it) }
                WeightSlider("Location & Work Mode", draft.weightLocation) { draft = draft.copy(weightLocation = it) }
                WeightSlider("Salary Compatibility", draft.weightSalary) { draft = draft.copy(weightSalary = it) }
                WeightSlider("Industry & Role Relevance", draft.weightIndustry) { draft = draft.copy(weightIndustry = it) }
            }
        }

        // AI Provider & Model Routing Configuration (Requirement 16)
        item {
            SectionCard(
                title = "AI Model & Provider Configuration",
                subtitle = "Firebase AI Logic (App Check attested — no API key needed) + optional local Ollama",
                icon = Icons.Filled.AutoAwesome
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiProvider.entries.forEach { p ->
                        FilterChip(
                            selected = draft.aiProvider == p.name,
                            onClick = { draft = draft.copy(aiProvider = p.name) },
                            label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.cvModel,
                    onValueChange = { draft = draft.copy(cvModel = it) },
                    label = { Text("Preferred Model for CV Generation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.analysisModel,
                    onValueChange = { draft = draft.copy(analysisModel = it) },
                    label = { Text("Preferred Model for Job Matching & Analysis") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.writingModel,
                    onValueChange = { draft = draft.copy(writingModel = it) },
                    label = { Text("Preferred Model for Emails & Cover Letters") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.ollamaEndpoint,
                    onValueChange = { draft = draft.copy(ollamaEndpoint = it) },
                    label = { Text("Local Ollama Endpoint (optional, e.g. http://10.0.2.2:11434)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { viewModel.testAiConnection(draft.ollamaEndpoint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_ai_connection_button")
                ) {
                    Text("Test AI Provider Connection")
                }
                if (!connectionTestStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        connectionTestStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Language (EN / HI / MR) & Theme (Dark / Light / System)
        item {
            SectionCard(
                title = "Language & Appearance",
                subtitle = "Supports English, Hindi (हिन्दी), and Marathi (मराठी)",
                icon = Icons.Filled.Language
            ) {
                Text("Interface Language", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en" to "English", "hi" to "हिन्दी", "mr" to "मराठी").forEach { (code, label) ->
                        FilterChip(
                            selected = draft.languageCode == code,
                            onClick = {
                                draft = draft.copy(languageCode = code)
                                viewModel.saveSettings(draft)
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("DARK" to "Dark", "LIGHT" to "Light", "SYSTEM" to "System").forEach { (mode, label) ->
                        FilterChip(
                            selected = draft.themeMode == mode,
                            onClick = {
                                draft = draft.copy(themeMode = mode)
                                viewModel.saveSettings(draft)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Privacy, Consent, Export & Deletion (Requirement 14)
        item {
            SectionCard(
                title = "Security, Privacy & Data Controls",
                subtitle = "Zero-trust user isolation • Consent control • Full portability",
                icon = Icons.Filled.Security
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI Processing Consent", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Allow sending selected profile & JD details to configured AI agents when you trigger them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = draft.aiConsentGranted,
                        onCheckedChange = { draft = draft.copy(aiConsentGranted = it) }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.saveSettings(draft) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_settings_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save All Settings")
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.exportUserData(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = { showWipeConfirm = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Data", color = StatusDanger)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Delete All Cloud Career Data?") },
            text = {
                Text("This permanently deletes your saved candidate profiles, CVs, job listings, tracked applications, and audit logs from Firestore. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeConfirm = false
                        viewModel.wipeAllAccountData {}
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) { Text("Delete Permanently") }
            },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun WeightSlider(label: String, value: Long, onChange: (Long) -> Unit) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$value%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toLong()) },
            valueRange = 0f..50f,
            steps = 9
        )
    }
}
