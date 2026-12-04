package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CandidateProfile
import com.example.data.model.EducationRecord
import com.example.data.model.WorkExperienceRecord
import com.example.data.model.WorkModePreference
import com.example.ui.components.SectionCard
import com.example.viewmodel.CareerViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profiles: List<CandidateProfile>,
    activeProfile: CandidateProfile?,
    viewModel: CareerViewModel,
    aiBusy: Boolean
) {
    val context = LocalContext.current
    var draft by remember(activeProfile?.id) {
        mutableStateOf(activeProfile ?: CandidateProfile())
    }

    LaunchedEffect(activeProfile?.id, activeProfile?.updatedAt) {
        if (activeProfile != null && draft.id != activeProfile.id) {
            draft = activeProfile
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showPasteCvDialog by remember { mutableStateOf(false) }
    var pasteCvText by remember { mutableStateOf("") }
    var showAddEduDialog by remember { mutableStateOf(false) }
    var showAddExpDialog by remember { mutableStateOf(false) }

    // Zero-permission SAF Document Picker for PDF, DOCX, TXT
    val cvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCvFromUri(context, uri, draft) { parsed ->
                draft = parsed
            }
        }
    }

    // Zero-permission Android Photo Picker for optional profile photo
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            draft = draft.copy(photoUri = uri.toString())
        }
    }

    val tabs = listOf("Personal", "Career", "Education", "Experience", "Skills", "Additional")

    Column(modifier = Modifier.fillMaxSize()) {
        // Multi-profile switcher bar
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(profiles) { prof ->
                FilterChip(
                    selected = prof.id == draft.id,
                    onClick = {
                        viewModel.selectProfile(prof.id)
                        draft = prof
                    },
                    label = { Text(prof.profileName.ifBlank { prof.fullName.ifBlank { "Profile" } }) },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            item {
                OutlinedButton(
                    onClick = {
                        draft = CandidateProfile(
                            profileName = "Profile #${profiles.size + 1}",
                            activeProfile = profiles.isEmpty()
                        )
                    },
                    modifier = Modifier.testTag("new_profile_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Profile")
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Completeness & AI CV Import Card
            item {
                val pct = draft.completenessPercent()
                SectionCard(
                    title = "Candidate Profile & AI CV Import",
                    subtitle = "Profile Completeness: $pct% • Factual verification enforced",
                    icon = Icons.Filled.AutoAwesome
                ) {
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                cvPicker.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "text/plain"
                                    )
                                )
                            },
                            enabled = !aiBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_cv_file_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import PDF/DOCX")
                        }
                        OutlinedButton(
                            onClick = { showPasteCvDialog = true },
                            enabled = !aiBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("paste_cv_text_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Parse CV Text")
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> item {
                    SectionCard(
                        title = "Personal Information",
                        subtitle = "Strictly private to your account — never exposed publicly",
                        icon = Icons.Filled.Badge
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (draft.photoUri.isNotBlank()) {
                                    AsyncImage(
                                        model = draft.photoUri,
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(32.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Select Photo (Optional)")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        ProfileField("Profile Label (e.g. Android Lead)", draft.profileName, "profile_label_input") {
                            draft = draft.copy(profileName = it)
                        }
                        ProfileField("Full Name *", draft.fullName, "full_name_input") {
                            draft = draft.copy(fullName = it)
                        }
                        ProfileField("Email Address", draft.email, "email_input") {
                            draft = draft.copy(email = it)
                        }
                        ProfileField("Mobile Number", draft.mobile, "mobile_input") {
                            draft = draft.copy(mobile = it)
                        }
                        ProfileField("WhatsApp Number (Optional)", draft.whatsapp) {
                            draft = draft.copy(whatsapp = it)
                        }
                        ProfileField("Current Location (City, Country)", draft.currentLocation) {
                            draft = draft.copy(currentLocation = it)
                        }
                        ProfileField("Permanent Address (Optional)", draft.permanentAddress) {
                            draft = draft.copy(permanentAddress = it)
                        }
                        ProfileField("Nationality", draft.nationality) {
                            draft = draft.copy(nationality = it)
                        }
                        ProfileField("LinkedIn Profile URL", draft.linkedinUrl) {
                            draft = draft.copy(linkedinUrl = it)
                        }
                        ProfileField("GitHub Profile URL", draft.githubUrl) {
                            draft = draft.copy(githubUrl = it)
                        }
                        ProfileField("Portfolio Website", draft.portfolioUrl) {
                            draft = draft.copy(portfolioUrl = it)
                        }
                        ProfileField("Personal Website", draft.personalWebsite) {
                            draft = draft.copy(personalWebsite = it)
                        }
                    }
                }

                1 -> item {
                    SectionCard(
                        title = "Career Preferences & Summary",
                        subtitle = "Used by Agent 2 (CV) & Agent 5 (Job Matching)",
                        icon = Icons.Filled.BusinessCenter
                    ) {
                        ProfileField("Current Designation", draft.currentDesignation) {
                            draft = draft.copy(currentDesignation = it)
                        }
                        ProfileField("Current Employer", draft.currentEmployer) {
                            draft = draft.copy(currentEmployer = it)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = if (draft.totalExperienceYears == 0.0) "" else draft.totalExperienceYears.toString(),
                                onValueChange = { draft = draft.copy(totalExperienceYears = it.toDoubleOrNull() ?: 0.0) },
                                label = { Text("Total Exp (Yrs)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = if (draft.relevantExperienceYears == 0.0) "" else draft.relevantExperienceYears.toString(),
                                onValueChange = { draft = draft.copy(relevantExperienceYears = it.toDoubleOrNull() ?: 0.0) },
                                label = { Text("Relevant Exp (Yrs)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        ProfileField("Current Salary / CTC", draft.currentSalary) {
                            draft = draft.copy(currentSalary = it)
                        }
                        ProfileField("Expected Salary / CTC", draft.expectedSalary) {
                            draft = draft.copy(expectedSalary = it)
                        }
                        ProfileField("Notice Period (e.g. 30 Days / Immediate)", draft.noticePeriod) {
                            draft = draft.copy(noticePeriod = it)
                        }
                        ProfileField("Employment Type (Full-time / Contract)", draft.employmentType) {
                            draft = draft.copy(employmentType = it)
                        }
                        ProfileField(
                            "Preferred Locations (comma-separated)",
                            draft.preferredLocations.joinToString(", ")
                        ) {
                            draft = draft.copy(preferredLocations = splitCsv(it))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Work Mode Preference", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WorkModePreference.entries.forEach { mode ->
                                FilterChip(
                                    selected = draft.workModePreference == mode.name,
                                    onClick = { draft = draft.copy(workModePreference = mode.name) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Willing to Relocate", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = draft.willingToRelocate,
                                onCheckedChange = { draft = draft.copy(willingToRelocate = it) }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        ProfileField(
                            "Preferred Industries (comma-separated)",
                            draft.preferredIndustries.joinToString(", ")
                        ) {
                            draft = draft.copy(preferredIndustries = splitCsv(it))
                        }
                        ProfileField(
                            "Preferred Companies (comma-separated)",
                            draft.preferredCompanies.joinToString(", ")
                        ) {
                            draft = draft.copy(preferredCompanies = splitCsv(it))
                        }
                        ProfileField("Career Objective", draft.careerObjective, singleLine = false) {
                            draft = draft.copy(careerObjective = it)
                        }
                        ProfileField("Professional Summary", draft.professionalSummary, singleLine = false) {
                            draft = draft.copy(professionalSummary = it)
                        }
                    }
                }

                2 -> item {
                    SectionCard(
                        title = "Educational Qualifications",
                        subtitle = "${draft.educationList.size} records",
                        icon = Icons.Filled.School,
                        trailing = {
                            OutlinedButton(onClick = { showAddEduDialog = true }) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    ) {
                        if (draft.educationList.isEmpty()) {
                            Text(
                                "No education records yet. Tap Add or import your existing CV.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            draft.educationList.forEachIndexed { idx, edu ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${edu.degree} ${edu.specialization}".trim().ifBlank { edu.qualification },
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                "${edu.institution} • ${edu.passingYear} • ${edu.score}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = {
                                            draft = draft.copy(
                                                educationList = draft.educationList.filterIndexed { i, _ -> i != idx }
                                            )
                                        }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove education")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> item {
                    SectionCard(
                        title = "Work Experience",
                        subtitle = "${draft.workExperienceList.size} employment records",
                        icon = Icons.Filled.BusinessCenter,
                        trailing = {
                            OutlinedButton(onClick = { showAddExpDialog = true }) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    ) {
                        if (draft.workExperienceList.isEmpty()) {
                            Text(
                                "Add your employment history with measurable accomplishments for high-impact CVs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            draft.workExperienceList.forEachIndexed { idx, exp ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${exp.designation} @ ${exp.company}", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${exp.startDate} – ${if (exp.currentRole) "Present" else exp.endDate}" +
                                                    if (exp.teamSize.isNotBlank()) " • Team: ${exp.teamSize}" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (exp.responsibilities.isNotBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(exp.responsibilities, style = MaterialTheme.typography.bodySmall)
                                            }
                                            if (exp.quantifiableImpact.isNotBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    "Impact: ${exp.quantifiableImpact}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                        IconButton(onClick = {
                                            draft = draft.copy(
                                                workExperienceList = draft.workExperienceList.filterIndexed { i, _ -> i != idx }
                                            )
                                        }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove experience")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> item {
                    SectionCard(
                        title = "Skills Matrix",
                        subtitle = "Comma-separated verified skills — never fabricated by AI",
                        icon = Icons.Filled.Code
                    ) {
                        ProfileField("Technical Skills", draft.technicalSkills.joinToString(", ")) {
                            draft = draft.copy(technicalSkills = splitCsv(it))
                        }
                        ProfileField("Programming Languages", draft.programmingLanguages.joinToString(", ")) {
                            draft = draft.copy(programmingLanguages = splitCsv(it))
                        }
                        ProfileField("Frameworks & Libraries", draft.frameworks.joinToString(", ")) {
                            draft = draft.copy(frameworks = splitCsv(it))
                        }
                        ProfileField("Software Tools & Platforms", draft.softwareTools.joinToString(", ")) {
                            draft = draft.copy(softwareTools = splitCsv(it))
                        }
                        ProfileField("Soft Skills", draft.softSkills.joinToString(", ")) {
                            draft = draft.copy(softSkills = splitCsv(it))
                        }
                        ProfileField("Management & Leadership Skills", draft.managementSkills.joinToString(", ")) {
                            draft = draft.copy(managementSkills = splitCsv(it))
                        }
                        ProfileField("Industry-Specific Skills", draft.industrySkills.joinToString(", ")) {
                            draft = draft.copy(industrySkills = splitCsv(it))
                        }
                        ProfileField("Spoken Languages", draft.languages.joinToString(", ")) {
                            draft = draft.copy(languages = splitCsv(it))
                        }
                    }
                }

                5 -> item {
                    SectionCard(
                        title = "Additional Credentials",
                        subtitle = "Certifications, Projects, Awards, Publications & References",
                        icon = Icons.Filled.EmojiEvents
                    ) {
                        ProfileField("Professional Certifications (comma-separated)", draft.certifications.joinToString(", ")) {
                            draft = draft.copy(certifications = splitCsv(it))
                        }
                        ProfileField("Key Projects / Internships (comma-separated)", draft.projects.joinToString(", "), singleLine = false) {
                            draft = draft.copy(projects = splitCsv(it))
                        }
                        ProfileField("Awards & Honors (comma-separated)", draft.awards.joinToString(", ")) {
                            draft = draft.copy(awards = splitCsv(it))
                        }
                        ProfileField("Publications (comma-separated)", draft.publications.joinToString(", ")) {
                            draft = draft.copy(publications = splitCsv(it))
                        }
                        ProfileField("Volunteer Experience (comma-separated)", draft.volunteerExperience.joinToString(", ")) {
                            draft = draft.copy(volunteerExperience = splitCsv(it))
                        }
                        ProfileField("References (Optional)", draft.references, singleLine = false) {
                            draft = draft.copy(references = it)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.saveProfile(draft) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("save_profile_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Profile to Cloud")
                    }
                    if (draft.id.isNotBlank() && profiles.size > 1) {
                        OutlinedButton(
                            onClick = { viewModel.deleteProfile(draft.id) },
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete profile")
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showPasteCvDialog) {
        AlertDialog(
            onDismissRequest = { showPasteCvDialog = false },
            title = { Text("Agent 1: Parse Existing CV Text") },
            text = {
                Column {
                    Text(
                        "Paste your CV text below. Agent 1 will extract only verified facts for you to review before saving.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pasteCvText,
                        onValueChange = { pasteCvText = it },
                        label = { Text("Paste Resume Content") },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showPasteCvDialog = false
                    viewModel.extractProfileFromRawText(pasteCvText, draft) { parsed ->
                        draft = parsed
                    }
                }) {
                    Text("Extract with AI")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteCvDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddEduDialog) {
        var degree by remember { mutableStateOf("") }
        var spec by remember { mutableStateOf("") }
        var inst by remember { mutableStateOf("") }
        var year by remember { mutableStateOf("") }
        var score by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddEduDialog = false },
            title = { Text("Add Education Record") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = degree, onValueChange = { degree = it }, label = { Text("Degree (e.g. B.Tech)") }, singleLine = true)
                    OutlinedTextField(value = spec, onValueChange = { spec = it }, label = { Text("Specialization (e.g. Computer Science)") }, singleLine = true)
                    OutlinedTextField(value = inst, onValueChange = { inst = it }, label = { Text("College / University") }, singleLine = true)
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Passing Year") }, singleLine = true)
                    OutlinedTextField(value = score, onValueChange = { score = it }, label = { Text("CGPA / Percentage") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (degree.isNotBlank() || inst.isNotBlank()) {
                        draft = draft.copy(
                            educationList = draft.educationList + EducationRecord(
                                qualification = degree,
                                degree = degree,
                                specialization = spec,
                                institution = inst,
                                passingYear = year,
                                score = score
                            )
                        )
                    }
                    showAddEduDialog = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddEduDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddExpDialog) {
        var company by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("") }
        var start by remember { mutableStateOf("") }
        var end by remember { mutableStateOf("") }
        var current by remember { mutableStateOf(false) }
        var resp by remember { mutableStateOf("") }
        var impact by remember { mutableStateOf("") }
        var tech by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddExpDialog = false },
            title = { Text("Add Work Experience") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company Name") }, singleLine = true)
                    OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Job Designation") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Start") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("End") }, modifier = Modifier.weight(1f), enabled = !current, singleLine = true)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = current, onCheckedChange = { current = it })
                        Text("Currently employed here")
                    }
                    OutlinedTextField(value = resp, onValueChange = { resp = it }, label = { Text("Key Responsibilities") }, minLines = 2)
                    OutlinedTextField(value = impact, onValueChange = { impact = it }, label = { Text("Quantifiable Accomplishments") }, minLines = 2)
                    OutlinedTextField(value = tech, onValueChange = { tech = it }, label = { Text("Technologies Used") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (company.isNotBlank() || role.isNotBlank()) {
                        draft = draft.copy(
                            workExperienceList = draft.workExperienceList + WorkExperienceRecord(
                                company = company,
                                designation = role,
                                startDate = start,
                                endDate = if (current) "Present" else end,
                                currentRole = current,
                                responsibilities = resp,
                                quantifiableImpact = impact,
                                technologies = tech
                            )
                        )
                    }
                    showAddExpDialog = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddExpDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    testTag: String? = null,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    )
}

private fun splitCsv(raw: String): List<String> =
    raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
