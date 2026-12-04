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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CandidateProfile
import com.example.data.model.GeneratedResume
import com.example.data.model.JobListing
import com.example.data.model.MatchCategory
import com.example.data.model.ScamRiskLevel
import com.example.data.model.SearchFrequency
import com.example.data.model.SearchProfile
import com.example.data.remote.IndiaRegionHelper
import com.example.data.remote.IndiaRegionTier
import com.example.data.remote.PortalDeepLink
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.ScamBadge
import com.example.ui.components.ScoreBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.SkillChipGroup
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusExcellent
import com.example.ui.theme.StatusStrong
import com.example.util.DocumentExportImportUtil
import com.example.viewmodel.CareerViewModel

private enum class RegionFilterOption(val label: String) {
    ALL("All Regions"),
    MUMBAI_MMR("Mumbai & MMR"),
    MAHARASHTRA("Maharashtra"),
    INDIA("All India"),
    INDIA_REMOTE("Remote (India)")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobSearchScreen(
    initialTab: Int = 0,
    activeProfile: CandidateProfile?,
    jobs: List<JobListing>,
    resumes: List<GeneratedResume>,
    searchProfiles: List<SearchProfile>,
    portalLinks: List<PortalDeepLink>,
    viewModel: CareerViewModel,
    aiBusy: Boolean,
    onNavigateToQueue: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    var queryTitle by remember(activeProfile?.currentDesignation) {
        mutableStateOf(activeProfile?.currentDesignation.orEmpty().ifBlank { "Software Engineer" })
    }
    var querySkills by remember(activeProfile?.id) {
        mutableStateOf(activeProfile?.allSkills()?.take(5)?.joinToString(", ").orEmpty())
    }
    var queryLocation by remember(activeProfile?.id) {
        val profileLoc = activeProfile?.preferredLocations?.takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: activeProfile?.currentLocation?.takeIf { it.isNotBlank() }
        mutableStateOf(profileLoc ?: IndiaRegionHelper.DEFAULT_LOCATION)
    }
    var selectedPresetLabel by remember { mutableStateOf("Mumbai & MMR") }
    var selectedPreferredCities by remember {
        mutableStateOf(IndiaRegionHelper.QUICK_PRESETS.first().cities)
    }
    var indiaOnly by remember { mutableStateOf(true) }
    var queryWorkMode by remember { mutableStateOf("Any") }

    var minScoreFilter by remember { mutableIntStateOf(0) }
    var regionFilter by remember { mutableStateOf(RegionFilterOption.ALL) }
    var showManualJobDialog by remember { mutableStateOf(false) }
    var showAddScheduleDialog by remember { mutableStateOf(false) }
    var detailJob by remember { mutableStateOf<JobListing?>(null) }

    LaunchedEffect(queryTitle, queryLocation, indiaOnly) {
        viewModel.refreshPortalLinks(queryTitle, queryLocation, indiaOnly)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Discover") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Ranked (${jobs.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Schedules") })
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
                            title = "Agent 3: India & Maharashtra Job Search",
                            subtitle = "Prefers Mumbai, Navi Mumbai, Thane, MMR & Maharashtra; queries India-eligible live APIs & portals",
                            icon = Icons.Filled.Search
                        ) {
                            // India-Only Scope Toggle
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                "Within India Only (Maharashtra & MMR Priority)",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                if (indiaOnly) "Filters out non-India roles & ranks Mumbai/MMR and Maharashtra first"
                                                else "Includes global opportunities worldwide",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = indiaOnly,
                                        onCheckedChange = { indiaOnly = it },
                                        modifier = Modifier.testTag("india_only_toggle")
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            // Quick Maharashtra / Mumbai & Nearby Cities Presets
                            Text(
                                "Preferred City / Region (Maharashtra & India)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(IndiaRegionHelper.QUICK_PRESETS) { preset ->
                                    FilterChip(
                                        selected = selectedPresetLabel == preset.label,
                                        onClick = {
                                            selectedPresetLabel = preset.label
                                            queryLocation = preset.queryValue
                                            selectedPreferredCities = preset.cities
                                            indiaOnly = true
                                            if (preset.label == "Remote (India)") {
                                                queryWorkMode = "Remote"
                                            }
                                        },
                                        label = { Text(preset.label) },
                                        modifier = Modifier.testTag("region_preset_${preset.label.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = queryTitle,
                                onValueChange = { queryTitle = it },
                                label = { Text("Target Job Title") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("job_search_title_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = querySkills,
                                onValueChange = { querySkills = it },
                                label = { Text("Required Skills (comma-separated)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = queryLocation,
                                onValueChange = {
                                    queryLocation = it
                                    selectedPresetLabel = ""
                                    selectedPreferredCities = it.split(",").map { s -> s.trim() }.filter { s -> s.isNotBlank() }
                                },
                                label = { Text("Preferred Locations (Mumbai, Navi Mumbai, Thane, Pune...)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("job_search_location_input")
                            )

                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Work Mode",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val modes = listOf("Any", "Hybrid", "Onsite", "Remote")
                                items(modes) { mode ->
                                    FilterChip(
                                        selected = queryWorkMode.equals(mode, ignoreCase = true),
                                        onClick = { queryWorkMode = mode },
                                        label = { Text(mode) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        viewModel.runLiveJobSearch(
                                            title = queryTitle,
                                            skills = querySkills,
                                            location = queryLocation,
                                            workMode = queryWorkMode,
                                            indiaOnly = indiaOnly,
                                            preferredCities = selectedPreferredCities
                                        )
                                        selectedTab = 1
                                    },
                                    enabled = !aiBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("run_live_job_search_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (indiaOnly) "Search India Jobs" else "Search Live Jobs")
                                }
                                OutlinedButton(
                                    onClick = { showManualJobDialog = true },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("paste_jd_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Import JD")
                                }
                            }
                        }
                    }

                    item {
                        val activeCity = IndiaRegionHelper.extractPrimaryCityForPortal(queryLocation)
                        SectionCard(
                            title = "Official India & Maharashtra Job Portals ($activeCity)",
                            subtitle = "Pre-filtered for \"$queryTitle\" in $activeCity / Maharashtra — open directly & paste any JD to analyze",
                            icon = Icons.AutoMirrored.Filled.OpenInNew
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                portalLinks.forEach { link ->
                                    OutlinedButton(
                                        onClick = { DocumentExportImportUtil.openExternalUrl(context, link.url) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(link.sourceName, style = MaterialTheme.typography.labelMedium)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(RegionFilterOption.entries) { opt ->
                                    val count = jobs.count { job -> matchesRegionFilter(job, opt) }
                                    FilterChip(
                                        selected = regionFilter == opt,
                                        onClick = { regionFilter = opt },
                                        label = { Text("${opt.label} ($count)") },
                                        modifier = Modifier.testTag("region_filter_${opt.name.lowercase()}")
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val filters = listOf(0 to "All Scores", 90 to "Excellent 90+", 75 to "Strong 75+", 60 to "Potential 60+")
                                items(filters) { (threshold, label) ->
                                    FilterChip(
                                        selected = minScoreFilter == threshold,
                                        onClick = { minScoreFilter = threshold },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }

                    val ranked = jobs
                        .filter { it.matchScore >= minScoreFilter && matchesRegionFilter(it, regionFilter) }
                        .sortedWith(
                            compareByDescending<JobListing> { it.matchScore }
                                .thenBy { IndiaRegionHelper.classifyLocation(it.location, it.workMode).priority }
                        )

                    if (ranked.isEmpty()) {
                        item {
                            EmptyPlaceholderCard(
                                icon = Icons.Filled.WorkOutline,
                                title = "No Matching Jobs in This Filter",
                                description = "Run an India / Maharashtra Live Search, switch region chips, or import a JD from Naukri / LinkedIn India.",
                                action = {
                                    Button(onClick = { selectedTab = 0 }) {
                                        Text("Go to Discover")
                                    }
                                }
                            )
                        }
                    } else {
                        items(ranked, key = { it.id }) { job ->
                            JobListingCard(
                                job = job,
                                aiBusy = aiBusy,
                                onAnalyze = { viewModel.analyzeJob(job) },
                                onPrepare = {
                                    viewModel.prepareApplicationForApproval(job, resumes.firstOrNull())
                                    onNavigateToQueue()
                                },
                                onViewDetails = { detailJob = job },
                                onOpenUrl = {
                                    if (job.applicationUrl.isNotBlank()) {
                                        DocumentExportImportUtil.openExternalUrl(context, job.applicationUrl)
                                    }
                                },
                                onDelete = { viewModel.deleteJob(job.id) }
                            )
                        }
                    }
                }

                2 -> {
                    item {
                        SectionCard(
                            title = "Smart Job Search Profiles",
                            subtitle = "Save targeted Maharashtra & India search profiles for one-tap deduplicated discovery",
                            icon = Icons.Filled.Schedule,
                            trailing = {
                                OutlinedButton(onClick = { showAddScheduleDialog = true }) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New")
                                }
                            }
                        ) {
                            if (searchProfiles.isEmpty()) {
                                Text(
                                    "Create a saved search profile (e.g., Senior Android Engineer • Mumbai, Navi Mumbai, Thane, Pune • Daily) to run one-tap India discovery.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                searchProfiles.forEach { sp ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 5.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(sp.name, style = MaterialTheme.typography.titleSmall)
                                                    val locsLabel = sp.locations.take(3).joinToString(", ").ifBlank { "Mumbai / Maharashtra" }
                                                    Text(
                                                        "${sp.jobTitle} • $locsLabel • ${SearchFrequency.safeValueOf(sp.frequency).label}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = sp.enabled,
                                                    onCheckedChange = { viewModel.saveSearchProfile(sp.copy(enabled = it)) }
                                                )
                                            }
                                            if (sp.skills.isNotEmpty()) {
                                                Spacer(Modifier.height(6.dp))
                                                SkillChipGroup(sp.skills, maxShow = 6)
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (sp.lastRunLabel.isNotBlank()) "Last run: ${sp.lastRunLabel}" else "Never run",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row {
                                                    TextButton(onClick = {
                                                        viewModel.runSavedSearchNow(sp)
                                                        selectedTab = 1
                                                    }) {
                                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Run Now")
                                                    }
                                                    IconButton(onClick = { viewModel.deleteSearchProfile(sp.id) }) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Delete schedule")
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
            }
        }
    }

    // Manual JD Import Dialog
    if (showManualJobDialog) {
        var jTitle by remember { mutableStateOf("") }
        var jCompany by remember { mutableStateOf("") }
        var jLoc by remember { mutableStateOf("Mumbai, Maharashtra, India") }
        var jWorkMode by remember { mutableStateOf("Hybrid") }
        var jSalary by remember { mutableStateOf("") }
        var jUrl by remember { mutableStateOf("") }
        var jEmail by remember { mutableStateOf("") }
        var jSource by remember { mutableStateOf("Naukri / LinkedIn India") }
        var jDesc by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showManualJobDialog = false },
            title = { Text("Import Job Description for AI Analysis") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { OutlinedTextField(value = jTitle, onValueChange = { jTitle = it }, label = { Text("Job Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = jCompany, onValueChange = { jCompany = it }, label = { Text("Company Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = jLoc, onValueChange = { jLoc = it }, label = { Text("Location (Mumbai, Navi Mumbai, Thane, Pune...)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = jWorkMode, onValueChange = { jWorkMode = it }, label = { Text("Work Mode (Onsite/Hybrid/Remote)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = jSalary, onValueChange = { jSalary = it }, label = { Text("Salary / CTC (e.g. 12-18 LPA)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = jUrl, onValueChange = { jUrl = it }, label = { Text("Application URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = jEmail, onValueChange = { jEmail = it }, label = { Text("Recruiter Email (if publicly listed)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = jSource, onValueChange = { jSource = it }, label = { Text("Source (Naukri, LinkedIn India, Foundit, Career Page)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = jDesc, onValueChange = { jDesc = it }, label = { Text("Full Job Description *") }, minLines = 4, modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (jTitle.isNotBlank() && jCompany.isNotBlank()) {
                        viewModel.addManualJobAndAnalyze(
                            title = jTitle, company = jCompany, location = jLoc, workMode = jWorkMode,
                            salary = jSalary, url = jUrl, recruiterEmail = jEmail, sourceSite = jSource, description = jDesc
                        )
                        showManualJobDialog = false
                        selectedTab = 1
                    }
                }) { Text("Save & Analyze") }
            },
            dismissButton = {
                TextButton(onClick = { showManualJobDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Add Smart Search Profile Dialog
    if (showAddScheduleDialog) {
        var spName by remember { mutableStateOf("") }
        var spTitle by remember { mutableStateOf(queryTitle) }
        var spSkills by remember { mutableStateOf(querySkills) }
        var spLoc by remember { mutableStateOf(queryLocation.ifBlank { "Mumbai, Navi Mumbai, Thane, Pune" }) }
        var spSalary by remember { mutableStateOf(activeProfile?.expectedSalary.orEmpty()) }
        var spFreq by remember { mutableStateOf(SearchFrequency.DAILY) }
        AlertDialog(
            onDismissRequest = { showAddScheduleDialog = false },
            title = { Text("New India / Maharashtra Search Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = spName, onValueChange = { spName = it }, label = { Text("Profile Name (e.g. Mumbai & MMR Roles)") }, singleLine = true)
                    OutlinedTextField(value = spTitle, onValueChange = { spTitle = it }, label = { Text("Job Title") }, singleLine = true)
                    OutlinedTextField(value = spSkills, onValueChange = { spSkills = it }, label = { Text("Skills (comma-separated)") }, singleLine = true)
                    OutlinedTextField(value = spLoc, onValueChange = { spLoc = it }, label = { Text("Preferred Cities (Mumbai, Thane, Navi Mumbai, Pune)") }, singleLine = true)
                    OutlinedTextField(value = spSalary, onValueChange = { spSalary = it }, label = { Text("Expected Salary (e.g. 15-22 LPA)") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SearchFrequency.entries.forEach { f ->
                            FilterChip(selected = spFreq == f, onClick = { spFreq = f }, label = { Text(f.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveSearchProfile(
                        SearchProfile(
                            name = spName.ifBlank { "$spTitle (Mumbai / MH)" },
                            jobTitle = spTitle.ifBlank { "Engineer" },
                            skills = spSkills.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            locations = spLoc.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            expectedSalary = spSalary,
                            workMode = queryWorkMode,
                            frequency = spFreq.name,
                            enabled = true
                        )
                    )
                    showAddScheduleDialog = false
                }) { Text("Save Profile") }
            },
            dismissButton = { TextButton(onClick = { showAddScheduleDialog = false }) { Text("Cancel") } }
        )
    }

    // Job Full Intelligence Dialog
    detailJob?.let { job ->
        AlertDialog(
            onDismissRequest = { detailJob = null },
            title = { Text("${job.title} @ ${job.company}") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScoreBadge(job.matchScore.toInt())
                            ScamBadge(ScamRiskLevel.safeValueOf(job.scamRiskLevel))
                        }
                    }
                    if (job.matchSummary.isNotBlank()) {
                        item { Text("AI Match Assessment:\n${job.matchSummary}", style = MaterialTheme.typography.bodySmall) }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SubScoreBar("Skills", job.skillsScore.toInt())
                            SubScoreBar("Experience", job.experienceScore.toInt())
                            SubScoreBar("Education", job.educationScore.toInt())
                            SubScoreBar("Location/Mode", job.locationScore.toInt())
                            SubScoreBar("Salary Fit", job.salaryScore.toInt())
                            SubScoreBar("Industry/Role", job.industryScore.toInt())
                        }
                    }
                    if (job.missingSkills.isNotEmpty()) {
                        item { Text("Missing Required Skills: ${job.missingSkills.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = StatusDanger) }
                    }
                    if (job.scamWarnings.isNotEmpty()) {
                        item { Text("Scam Warnings: ${job.scamWarnings.joinToString("; ")}", style = MaterialTheme.typography.bodySmall, color = StatusDanger) }
                    }
                    if (job.companyIntel.isNotBlank()) {
                        item { Text("Company Intelligence: ${job.companyIntel}", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (job.salaryIntel.isNotBlank()) {
                        item { Text("Salary Intelligence: ${job.salaryIntel}", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (job.challenges.isNotBlank()) {
                        item { Text("Application Challenges: ${job.challenges}", style = MaterialTheme.typography.bodySmall) }
                    }
                    item {
                        Text("Description:\n${job.description.take(2000)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val target = job
                    detailJob = null
                    viewModel.prepareApplicationForApproval(target, resumes.firstOrNull())
                    onNavigateToQueue()
                }) { Text("Prepare Application") }
            },
            dismissButton = {
                TextButton(onClick = { detailJob = null }) { Text("Close") }
            }
        )
    }
}

private fun matchesRegionFilter(job: JobListing, filter: RegionFilterOption): Boolean {
    val tier = IndiaRegionHelper.classifyLocation(job.location, job.workMode)
    return when (filter) {
        RegionFilterOption.ALL -> true
        RegionFilterOption.MUMBAI_MMR -> tier == IndiaRegionTier.MUMBAI_MMR
        RegionFilterOption.MAHARASHTRA -> tier == IndiaRegionTier.MUMBAI_MMR || tier == IndiaRegionTier.MAHARASHTRA
        RegionFilterOption.INDIA -> tier != IndiaRegionTier.GLOBAL_OTHER
        RegionFilterOption.INDIA_REMOTE -> tier == IndiaRegionTier.INDIA_REMOTE
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JobListingCard(
    job: JobListing,
    aiBusy: Boolean,
    onAnalyze: () -> Unit,
    onPrepare: () -> Unit,
    onViewDetails: () -> Unit,
    onOpenUrl: () -> Unit,
    onDelete: () -> Unit
) {
    val cat = MatchCategory.safeValueOf(job.matchCategory)
    val scam = ScamRiskLevel.safeValueOf(job.scamRiskLevel)
    val regionTier = IndiaRegionHelper.classifyLocation(job.location, job.workMode)
    val regionColor = when (regionTier) {
        IndiaRegionTier.MUMBAI_MMR -> StatusExcellent
        IndiaRegionTier.MAHARASHTRA -> MaterialTheme.colorScheme.primary
        IndiaRegionTier.INDIA_OTHER -> StatusStrong
        IndiaRegionTier.INDIA_REMOTE -> MaterialTheme.colorScheme.secondary
        IndiaRegionTier.GLOBAL_OTHER -> MaterialTheme.colorScheme.outline
    }

    SectionCard(
        title = job.title,
        subtitle = "${job.company} • ${job.location} (${job.workMode}) • ${job.sourceSite}",
        trailing = { ScoreBadge(job.matchScore.toInt()) }
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(label = regionTier.label, color = regionColor)
            StatusPill(
                label = cat.label,
                color = if (job.matchScore >= 75) StatusExcellent else StatusStrong
            )
            ScamBadge(scam)
            if (job.salaryRange.isNotBlank() && job.salaryRange != "Not disclosed") {
                StatusPill(job.salaryRange.take(24), MaterialTheme.colorScheme.tertiary)
            }
        }
        if (job.matchSummary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(job.matchSummary, style = MaterialTheme.typography.bodySmall, maxLines = 3)
        }
        if (job.requiredSkills.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            SkillChipGroup(job.requiredSkills, maxShow = 6)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onAnalyze,
                enabled = !aiBusy,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (job.matchScore > 0) "Re-Score" else "AI Match", style = MaterialTheme.typography.labelMedium)
            }
            Button(
                onClick = onPrepare,
                enabled = !aiBusy,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Prepare Apply", style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onViewDetails) { Text("Full Intel & Breakdown") }
            Row {
                if (job.applicationUrl.isNotBlank()) {
                    IconButton(onClick = onOpenUrl) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open job posting")
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete job")
                }
            }
        }
    }
}

@Composable
private fun SubScoreBar(label: String, score: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(96.dp))
        LinearProgressIndicator(
            progress = { score.coerceIn(0, 100) / 100f },
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
        Spacer(Modifier.width(8.dp))
        Text("$score%", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(34.dp))
    }
}
