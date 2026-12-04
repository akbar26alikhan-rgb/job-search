package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.MultiAgentOrchestrator
import com.example.data.model.AgentLog
import com.example.data.model.ApplicationMethod
import com.example.data.model.ApplicationMode
import com.example.data.model.ApplicationStatus
import com.example.data.model.CandidateProfile
import com.example.data.model.GeneratedResume
import com.example.data.model.JobApplication
import com.example.data.model.JobListing
import com.example.data.model.MatchCategory
import com.example.data.model.ResumeMode
import com.example.data.model.ResumeTemplate
import com.example.data.model.ScamRiskLevel
import com.example.data.model.SearchProfile
import com.example.data.model.UserNotification
import com.example.data.model.UserSettings
import com.example.data.remote.IndiaRegionHelper
import com.example.data.remote.LiveJobSearchClient
import com.example.data.remote.PortalDeepLink
import com.example.data.repository.CareerRepository
import com.example.util.DocumentExportImportUtil
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "CareerViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class AiOperationState(
    val busy: Boolean = false,
    val activeAgent: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class CareerAnalytics(
    val totalDiscovered: Int = 0,
    val strongOrBetterMatches: Int = 0,
    val excellentMatches: Int = 0,
    val preparedCount: Int = 0,
    val awaitingApprovalCount: Int = 0,
    val submittedCount: Int = 0,
    val interviewsCount: Int = 0,
    val offersCount: Int = 0,
    val applicationToInterviewRate: Int = 0,
    val interviewToOfferRate: Int = 0,
    val topJobSource: String = "N/A",
    val topCvVersion: String = "N/A"
)

class CareerViewModel(
    private val repository: CareerRepository,
    private val orchestrator: MultiAgentOrchestrator = MultiAgentOrchestrator(),
    private val liveSearchClient: LiveJobSearchClient = LiveJobSearchClient()
) : ViewModel() {

    private fun <T> Flow<T>.toSafeState(initial: DataUiState<T>, fallbackLabel: String): StateFlow<DataUiState<T>> =
        this.map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                emit(DataUiState.Error(root.message ?: "Failed to load $fallbackLabel"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val profilesState: StateFlow<DataUiState<List<CandidateProfile>>> =
        repository.observeProfiles().toSafeState(DataUiState.Loading, "profiles")

    val resumesState: StateFlow<DataUiState<List<GeneratedResume>>> =
        repository.observeResumes().toSafeState(DataUiState.Loading, "resumes")

    val jobsState: StateFlow<DataUiState<List<JobListing>>> =
        repository.observeJobs().toSafeState(DataUiState.Loading, "jobs")

    val applicationsState: StateFlow<DataUiState<List<JobApplication>>> =
        repository.observeApplications().toSafeState(DataUiState.Loading, "applications")

    val searchProfilesState: StateFlow<DataUiState<List<SearchProfile>>> =
        repository.observeSearchProfiles().toSafeState(DataUiState.Loading, "search schedules")

    val agentLogsState: StateFlow<DataUiState<List<AgentLog>>> =
        repository.observeAgentLogs().toSafeState(DataUiState.Loading, "agent logs")

    val notificationsState: StateFlow<DataUiState<List<UserNotification>>> =
        repository.observeNotifications().toSafeState(DataUiState.Loading, "notifications")

    val settingsState: StateFlow<UserSettings> = repository.observeSettings()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UserSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    private val _selectedProfileId = MutableStateFlow<String?>(null)
    val selectedProfileId: StateFlow<String?> = _selectedProfileId.asStateFlow()

    val activeProfile: StateFlow<CandidateProfile?> = combine(profilesState, _selectedProfileId) { state, selectedId ->
        val list = (state as? DataUiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId }
            ?: list.firstOrNull { it.activeProfile }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val analytics: StateFlow<CareerAnalytics> = combine(jobsState, applicationsState) { jState, aState ->
        val jobs = (jState as? DataUiState.Success)?.data.orEmpty()
        val apps = (aState as? DataUiState.Success)?.data.orEmpty()
        val submitted = apps.count {
            it.status in setOf(
                ApplicationStatus.SUBMITTED.name,
                ApplicationStatus.ACKNOWLEDGMENT_RECEIVED.name,
                ApplicationStatus.INTERVIEW_SCHEDULED.name,
                ApplicationStatus.INTERVIEW_COMPLETED.name,
                ApplicationStatus.OFFER_RECEIVED.name,
                ApplicationStatus.OFFER_ACCEPTED.name,
                ApplicationStatus.REJECTED.name
            )
        }
        val interviews = apps.count {
            it.status in setOf(
                ApplicationStatus.INTERVIEW_SCHEDULED.name,
                ApplicationStatus.INTERVIEW_COMPLETED.name,
                ApplicationStatus.OFFER_RECEIVED.name,
                ApplicationStatus.OFFER_ACCEPTED.name
            )
        }
        val offers = apps.count {
            it.status in setOf(ApplicationStatus.OFFER_RECEIVED.name, ApplicationStatus.OFFER_ACCEPTED.name)
        }
        val topSource = apps.map { it.jobSource }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: "N/A"
        val topCv = apps.map { it.resumeTitle }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: "N/A"

        CareerAnalytics(
            totalDiscovered = jobs.size,
            strongOrBetterMatches = jobs.count { it.matchScore >= 75 },
            excellentMatches = jobs.count { it.matchScore >= 90 },
            preparedCount = apps.count { it.status == ApplicationStatus.APPLICATION_PREPARED.name },
            awaitingApprovalCount = apps.count { it.status == ApplicationStatus.AWAITING_APPROVAL.name },
            submittedCount = submitted,
            interviewsCount = interviews,
            offersCount = offers,
            applicationToInterviewRate = if (submitted > 0) (interviews * 100 / submitted) else 0,
            interviewToOfferRate = if (interviews > 0) (offers * 100 / interviews) else 0,
            topJobSource = topSource,
            topCvVersion = topCv
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CareerAnalytics())

    private val _aiState = MutableStateFlow(AiOperationState())
    val aiState: StateFlow<AiOperationState> = _aiState.asStateFlow()

    private val _portalLinks = MutableStateFlow<List<PortalDeepLink>>(
        liveSearchClient.buildOfficialPortalLinks(
            title = "Software Engineer",
            location = IndiaRegionHelper.DEFAULT_LOCATION,
            indiaOnly = true
        )
    )
    val portalLinks: StateFlow<List<PortalDeepLink>> = _portalLinks.asStateFlow()

    fun refreshPortalLinks(title: String, location: String, indiaOnly: Boolean = true) {
        _portalLinks.value = liveSearchClient.buildOfficialPortalLinks(
            title = title,
            location = location,
            indiaOnly = indiaOnly
        )
    }

    private val _executiveBriefing = MutableStateFlow("")
    val executiveBriefing: StateFlow<String> = _executiveBriefing.asStateFlow()

    private val _coverLetterDraft = MutableStateFlow("")
    val coverLetterDraft: StateFlow<String> = _coverLetterDraft.asStateFlow()

    private val _interviewPrepOutput = MutableStateFlow("")
    val interviewPrepOutput: StateFlow<String> = _interviewPrepOutput.asStateFlow()

    private val _skillGapOutput = MutableStateFlow("")
    val skillGapOutput: StateFlow<String> = _skillGapOutput.asStateFlow()

    private val _followUpOutput = MutableStateFlow("")
    val followUpOutput: StateFlow<String> = _followUpOutput.asStateFlow()

    private val _connectionTestStatus = MutableStateFlow<String?>(null)
    val connectionTestStatus: StateFlow<String?> = _connectionTestStatus.asStateFlow()

    private fun nowStamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    fun clearBannerMessages() {
        _aiState.value = _aiState.value.copy(statusMessage = null, errorMessage = null)
    }

    fun selectProfile(profileId: String) {
        _selectedProfileId.value = profileId
    }

    private fun requireAiConsent(): Boolean {
        if (!settingsState.value.aiConsentGranted) {
            _aiState.value = AiOperationState(
                errorMessage = "AI data processing consent is disabled in Settings. Enable AI Consent to run agents."
            )
            return false
        }
        return true
    }

    // --- PROFILE CRUD & AGENT 1 CV EXTRACTION ---

    fun saveProfile(profile: CandidateProfile, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.saveProfile(profile)
            result.onSuccess { id ->
                _selectedProfileId.value = id
                _aiState.value = AiOperationState(statusMessage = "Candidate profile saved securely.")
                repository.logAgentActivity(
                    agentName = "Agent 1: Candidate Profile Agent",
                    actionType = "PROFILE_IMPORT",
                    summary = "Saved profile '${profile.profileName}' (${profile.fullName}).",
                    relatedEntityId = id,
                    modelUsed = "Firestore"
                )
                onSaved(id)
            }.onFailure { e ->
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Failed to save profile.")
            }
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteProfile(profileId)
                .onSuccess { _aiState.value = AiOperationState(statusMessage = "Profile deleted.") }
                .onFailure { e -> _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Delete failed.") }
        }
    }

    fun importCvFromUri(context: Context, uri: Uri, currentProfile: CandidateProfile, onExtracted: (CandidateProfile) -> Unit) {
        val extracted = DocumentExportImportUtil.extractTextFromDocumentUri(context, uri)
        extracted.onSuccess { rawText ->
            extractProfileFromRawText(rawText, currentProfile, onExtracted)
        }.onFailure { e ->
            _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Could not read file.")
        }
    }

    fun extractProfileFromRawText(rawCvText: String, currentProfile: CandidateProfile, onExtracted: (CandidateProfile) -> Unit) {
        if (!requireAiConsent()) return
        if (rawCvText.trim().length < 20) {
            _aiState.value = AiOperationState(errorMessage = "Please provide more CV text to extract.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agent 1: Candidate Profile Agent")
            try {
                val (parsed, modelUsed) = orchestrator.extractProfileFromCvText(rawCvText, currentProfile)
                repository.logAgentActivity(
                    agentName = "Agent 1: Candidate Profile Agent",
                    actionType = "PROFILE_IMPORT",
                    summary = "Extracted verified candidate fields from uploaded CV for review.",
                    modelUsed = modelUsed
                )
                _aiState.value = AiOperationState(
                    statusMessage = "CV parsed by Agent 1 ($modelUsed). Review and verify every field before saving."
                )
                onExtracted(parsed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "CV extraction timed out", e)
                _aiState.value = AiOperationState(errorMessage = "AI CV extraction timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "CV extraction failed", e)
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "CV extraction failed.")
            }
        }
    }

    // --- AGENT 2: AI CV BUILDER ---

    fun generateResume(mode: ResumeMode, template: ResumeTemplate, targetJob: JobListing?) {
        if (!requireAiConsent()) return
        val profile = activeProfile.value
        if (profile == null || profile.fullName.isBlank()) {
            _aiState.value = AiOperationState(errorMessage = "Please complete and save a Candidate Profile first.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agent 2: CV Generation Agent")
            try {
                val out = orchestrator.generateTailoredResume(profile, mode, template, targetJob)
                val existingCount = ((resumesState.value as? DataUiState.Success)?.data?.size ?: 0) + 1
                val resume = GeneratedResume(
                    profileId = profile.id,
                    title = out.title,
                    versionLabel = "v$existingCount.0",
                    mode = mode.name,
                    templateId = template.name,
                    targetJobId = targetJob?.id.orEmpty(),
                    targetJobTitle = targetJob?.let { "${it.title} @ ${it.company}" }.orEmpty(),
                    contentMarkdown = out.contentMarkdown,
                    atsScore = out.atsScore.toLong(),
                    keywordCoverage = out.keywordCoverage,
                    formattingIssues = out.formattingIssues,
                    missingInfo = out.missingInfo,
                    readabilityNote = out.readabilityNote,
                    skillsAlignmentNote = out.skillsAlignmentNote,
                    recommendations = out.recommendations
                )
                repository.saveResume(resume).onSuccess { id ->
                    repository.logAgentActivity(
                        agentName = "Agent 2: CV Generation Agent",
                        actionType = "RESUME_GENERATED",
                        summary = "Generated '${resume.title}' (${template.label}, ATS est: ${resume.atsScore}/100).",
                        relatedEntityId = id,
                        modelUsed = out.modelUsed
                    )
                    _aiState.value = AiOperationState(statusMessage = "CV '${resume.title}' generated & saved!")
                }.onFailure { e ->
                    _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Failed to save CV.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "CV generation timed out", e)
                _aiState.value = AiOperationState(errorMessage = "CV generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "CV generation failed", e)
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "CV generation failed.")
            }
        }
    }

    fun updateResume(resume: GeneratedResume) {
        viewModelScope.launch {
            repository.saveResume(resume)
                .onSuccess { _aiState.value = AiOperationState(statusMessage = "CV updated.") }
                .onFailure { e -> _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Update failed.") }
        }
    }

    fun duplicateResume(resume: GeneratedResume) {
        viewModelScope.launch {
            val copy = resume.copy(
                id = "",
                title = "${resume.title} (Copy)".take(140),
                versionLabel = "${resume.versionLabel}-copy".take(40)
            )
            repository.saveResume(copy)
                .onSuccess { _aiState.value = AiOperationState(statusMessage = "CV duplicated.") }
                .onFailure { e -> _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Duplicate failed.") }
        }
    }

    fun deleteResume(resumeId: String) {
        viewModelScope.launch {
            repository.deleteResume(resumeId)
                .onSuccess { _aiState.value = AiOperationState(statusMessage = "CV deleted.") }
                .onFailure { e -> _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Delete failed.") }
        }
    }

    // --- AGENTS 3, 4, 5: LIVE JOB SEARCH + JD ANALYSIS + MATCHING + SCAM DETECTION ---

    fun runLiveJobSearch(
        title: String,
        skills: String,
        location: String,
        workMode: String,
        indiaOnly: Boolean = true,
        preferredCities: List<String> = emptyList()
    ) {
        val profileId = activeProfile.value?.id.orEmpty().ifBlank { "default_profile" }
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agent 3: Job Search Agent")
            try {
                val response = liveSearchClient.searchLiveJobs(
                    queryTitle = title,
                    skills = skills,
                    location = location,
                    workMode = workMode,
                    profileId = profileId,
                    indiaOnly = indiaOnly,
                    preferredCities = preferredCities
                )
                _portalLinks.value = response.portalLinks

                val existingJobs = (jobsState.value as? DataUiState.Success)?.data.orEmpty()
                val existingHashes = existingJobs.map { it.dedupeHash }.toSet()

                var newSaved = 0
                var duplicatesSkipped = 0
                for (job in response.jobs) {
                    if (job.dedupeHash in existingHashes) {
                        duplicatesSkipped++
                        continue
                    }
                    val saved = repository.saveJob(job)
                    if (saved.isSuccess) newSaved++
                }

                val regionNote = if (indiaOnly) "India / Maharashtra & MMR" else "Global"
                val summary = "[$regionNote] Queried ${response.sourcesQueried.joinToString().ifBlank { "public sources" }}: " +
                    "$newSaved new jobs saved, $duplicatesSkipped duplicates skipped."
                repository.logAgentActivity(
                    agentName = "Agent 3: Job Search Agent",
                    actionType = "JOB_DISCOVERY",
                    summary = summary,
                    modelUsed = "Live Public APIs"
                )
                if (newSaved > 0) {
                    repository.addNotification(
                        title = "$newSaved New Jobs Discovered",
                        message = "Run AI Match Scoring to rank these listings against your profile.",
                        category = "MATCH_ALERT"
                    )
                }
                _aiState.value = AiOperationState(
                    statusMessage = response.warningNote?.let { "$summary ($it)" } ?: summary
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live job search failed", e)
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Job search failed.")
            }
        }
    }

    fun addManualJobAndAnalyze(
        title: String,
        company: String,
        location: String,
        workMode: String,
        salary: String,
        url: String,
        recruiterEmail: String,
        sourceSite: String,
        description: String
    ) {
        val profile = activeProfile.value
        val profileId = profile?.id.orEmpty().ifBlank { "default_profile" }
        val hash = liveSearchClient.buildDedupeHash(company, title, url)
        val existingJobs = (jobsState.value as? DataUiState.Success)?.data.orEmpty()
        if (existingJobs.any { it.dedupeHash == hash }) {
            _aiState.value = AiOperationState(errorMessage = "Duplicate listing detected: this job is already saved.")
            return
        }

        viewModelScope.launch {
            val draft = JobListing(
                profileId = profileId,
                dedupeHash = hash,
                title = title.trim(),
                company = company.trim(),
                location = location.trim().ifBlank { "Remote / Flexible" },
                workMode = workMode.trim().ifBlank { "Hybrid" },
                salaryRange = salary.trim().ifBlank { "Not disclosed" },
                applicationUrl = url.trim(),
                recruiterEmail = recruiterEmail.trim(),
                sourceSite = sourceSite.trim().ifBlank { "Company Career Page" },
                description = description.trim(),
                datePosted = nowStamp().take(10)
            )
            repository.saveJob(draft).onSuccess { newId ->
                if (profile != null && settingsState.value.aiConsentGranted) {
                    analyzeJob(draft.copy(id = newId))
                } else {
                    _aiState.value = AiOperationState(statusMessage = "Job listing saved.")
                }
            }.onFailure { e ->
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Failed to save job.")
            }
        }
    }

    fun analyzeJob(job: JobListing) {
        if (!requireAiConsent()) return
        val profile = activeProfile.value
        if (profile == null) {
            _aiState.value = AiOperationState(errorMessage = "Create a Candidate Profile first to compute job match scores.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agents 4 & 5: JD Analysis & Matching")
            try {
                val eval = orchestrator.evaluateJobMatch(profile, job, settingsState.value)
                val updated = job.copy(
                    profileId = profile.id,
                    requiredSkills = eval.requiredSkills,
                    preferredQualifications = eval.preferredQualifications,
                    experienceRequired = eval.experienceRequired,
                    salaryRange = eval.salaryRange,
                    skillsScore = eval.skillsScore.toLong(),
                    experienceScore = eval.experienceScore.toLong(),
                    educationScore = eval.educationScore.toLong(),
                    locationScore = eval.locationScore.toLong(),
                    salaryScore = eval.salaryScore.toLong(),
                    industryScore = eval.industryScore.toLong(),
                    matchScore = eval.weightedScore.toLong(),
                    matchCategory = eval.matchCategory.name,
                    matchSummary = eval.matchSummary,
                    missingSkills = eval.missingSkills,
                    challenges = eval.challenges,
                    recommendedToApply = eval.recommendedToApply,
                    scamRiskLevel = eval.scamRiskLevel.name,
                    scamWarnings = eval.scamWarnings,
                    companyIntel = eval.companyIntel,
                    salaryIntel = eval.salaryIntel
                )
                repository.saveJob(updated).onSuccess {
                    repository.logAgentActivity(
                        agentName = "Agents 4 & 5: JD Analysis & Matching",
                        actionType = "AGENT_EXECUTION",
                        summary = "Scored '${job.title}' @ ${job.company}: ${eval.weightedScore}/100 (${eval.matchCategory.label}), Scam Risk: ${eval.scamRiskLevel.label}.",
                        relatedEntityId = job.id,
                        modelUsed = eval.modelUsed
                    )
                    if (eval.scamRiskLevel == ScamRiskLevel.HIGH) {
                        repository.addNotification(
                            title = "Scam Warning: ${job.company}",
                            message = eval.scamWarnings.firstOrNull() ?: "Suspicious signals flagged on '${job.title}'.",
                            category = "SCAM_WARNING",
                            relatedEntityId = job.id
                        )
                    } else if (eval.weightedScore >= 85) {
                        repository.addNotification(
                            title = "High Match (${eval.weightedScore}%): ${job.title}",
                            message = "${job.company} is a ${eval.matchCategory.label} for your profile.",
                            category = "MATCH_ALERT",
                            relatedEntityId = job.id
                        )
                    }
                    _aiState.value = AiOperationState(
                        statusMessage = "Match Score: ${eval.weightedScore}% (${eval.matchCategory.label}) • Scam Risk: ${eval.scamRiskLevel.label}"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Job analysis timed out", e)
                _aiState.value = AiOperationState(errorMessage = "Job analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Job analysis failed", e)
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Job analysis failed.")
            }
        }
    }

    fun deleteJob(jobId: String) {
        viewModelScope.launch {
            repository.deleteJob(jobId)
                .onSuccess { _aiState.value = AiOperationState(statusMessage = "Job listing removed.") }
        }
    }

    // --- AGENTS 6, 7, 8: PREPARE APPLICATION FOR HUMAN APPROVAL QUEUE ---

    fun prepareApplicationForApproval(job: JobListing, chosenResume: GeneratedResume?) {
        if (!requireAiConsent()) return
        val profile = activeProfile.value
        if (profile == null) {
            _aiState.value = AiOperationState(errorMessage = "Complete a Candidate Profile before preparing applications.")
            return
        }

        // Duplicate application prevention check (Requirement 17I)
        val existingApps = (applicationsState.value as? DataUiState.Success)?.data.orEmpty()
        val dedupeKey = liveSearchClient.buildDedupeHash(job.company, job.title, job.applicationUrl)
        val duplicate = existingApps.firstOrNull {
            it.jobId == job.id || it.dedupeKey == dedupeKey ||
                (it.company.equals(job.company, true) && it.position.equals(job.title, true))
        }
        if (duplicate != null) {
            _aiState.value = AiOperationState(
                errorMessage = "Duplicate prevented: An application for '${job.title}' at ${job.company} already exists (${duplicate.status})."
            )
            return
        }

        val resumes = (resumesState.value as? DataUiState.Success)?.data.orEmpty()
        val selectedResume = chosenResume ?: resumes.firstOrNull { it.targetJobId == job.id } ?: resumes.firstOrNull()

        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agents 6, 7 & 8: Application Prep & Verification")
            try {
                val prep = orchestrator.prepareApplicationPackage(profile, job, selectedResume)
                val method = if (job.recruiterEmail.isNotBlank()) ApplicationMethod.EMAIL else ApplicationMethod.WEBSITE
                val app = JobApplication(
                    profileId = profile.id,
                    jobId = job.id,
                    dedupeKey = dedupeKey,
                    company = job.company,
                    position = job.title,
                    jobSource = job.sourceSite,
                    jobUrl = job.applicationUrl,
                    recruiterEmail = job.recruiterEmail,
                    applicationMethod = method.name,
                    applicationMode = settingsState.value.applicationMode,
                    status = ApplicationStatus.AWAITING_APPROVAL.name,
                    matchScore = job.matchScore,
                    resumeId = selectedResume?.id.orEmpty(),
                    resumeTitle = selectedResume?.title ?: "Primary Profile Summary",
                    coverLetter = prep.coverLetter,
                    emailSubject = prep.emailSubject,
                    emailBody = prep.emailBody,
                    applicationAnswers = prep.applicationAnswers,
                    verificationChecklist = prep.verificationChecklist,
                    verificationPassed = prep.verificationPassed,
                    approvedByUser = false,
                    followUpDate = prep.suggestedFollowUpDate
                )

                repository.createApplication(app).onSuccess { appId ->
                    repository.logAgentActivity(
                        agentName = "Agents 6, 7 & 8: Application & Verification",
                        actionType = "AGENT_EXECUTION",
                        summary = "Prepared application for '${job.title}' @ ${job.company}. Queued for explicit human approval.",
                        status = "PENDING_APPROVAL",
                        relatedEntityId = appId,
                        modelUsed = prep.modelUsed
                    )
                    repository.addNotification(
                        title = "Approval Required: ${job.company}",
                        message = "Application for ${job.title} is ready for your review and explicit sign-off.",
                        category = "APPROVAL_NEEDED",
                        relatedEntityId = appId
                    )
                    _aiState.value = AiOperationState(
                        statusMessage = "Application prepared & verified! Review it in Approval Queue before submitting."
                    )
                }.onFailure { e ->
                    _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Failed to queue application.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Application prep timed out", e)
                _aiState.value = AiOperationState(errorMessage = "Application preparation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Application prep failed", e)
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Application prep failed.")
            }
        }
    }

    /**
     * Explicit human approval handler. NEVER called automatically.
     * Records audit log, marks approved & submitted, and launches either Email Intent (with attached PDF CV)
     * or Browser Portal Intent for user completion.
     */
    fun approveAndLaunchApplication(
        context: Context,
        application: JobApplication,
        selectedResume: GeneratedResume?
    ) {
        viewModelScope.launch {
            val stamp = nowStamp()
            val updateResult = repository.updateApplication(
                applicationId = application.id,
                fields = mapOf(
                    "status" to ApplicationStatus.SUBMITTED.name,
                    "approvedByUser" to true,
                    "approvedAtLabel" to stamp,
                    "submittedAtLabel" to stamp
                ),
                currentStatus = ApplicationStatus.safeValueOf(application.status)
            )
            updateResult.onSuccess {
                repository.logAgentActivity(
                    agentName = "Human Approval Gate",
                    actionType = "USER_APPROVAL",
                    summary = "Candidate explicitly approved '${application.position}' @ ${application.company} via ${application.applicationMethod}.",
                    relatedEntityId = application.id,
                    modelUsed = "Human-in-the-Loop"
                )
                repository.logAgentActivity(
                    agentName = "Agent 7: Application Agent",
                    actionType = "APPLICATION_SUBMITTED",
                    summary = "Launched ${application.applicationMethod} workflow for '${application.position}' @ ${application.company}.",
                    relatedEntityId = application.id,
                    modelUsed = "Native Intent"
                )
                _aiState.value = AiOperationState(
                    statusMessage = "Approved & recorded in Tracker! Complete final send in your ${if (application.applicationMethod == ApplicationMethod.EMAIL.name) "email app" else "browser"}."
                )

                if (application.applicationMethod == ApplicationMethod.EMAIL.name || application.recruiterEmail.isNotBlank()) {
                    val pdfFile = selectedResume?.let {
                        runCatching { DocumentExportImportUtil.exportResumeToPdf(context, it) }.getOrNull()
                    }
                    DocumentExportImportUtil.launchPreparedEmail(
                        context = context,
                        recipient = application.recruiterEmail,
                        subject = application.emailSubject.ifBlank { "Application for ${application.position}" },
                        body = application.emailBody.ifBlank { application.coverLetter },
                        attachmentFile = pdfFile
                    )
                } else if (application.jobUrl.isNotBlank()) {
                    DocumentExportImportUtil.openExternalUrl(context, application.jobUrl)
                }
            }.onFailure { e ->
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Failed to record approval.")
            }
        }
    }

    fun updateApplicationDetails(application: JobApplication, updates: Map<String, Any>) {
        viewModelScope.launch {
            repository.updateApplication(
                applicationId = application.id,
                fields = updates,
                currentStatus = ApplicationStatus.safeValueOf(application.status)
            ).onSuccess {
                _aiState.value = AiOperationState(statusMessage = "Application updated.")
            }.onFailure { e ->
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Update blocked or failed.")
            }
        }
    }

    fun skipQueuedApplication(application: JobApplication) {
        viewModelScope.launch {
            repository.updateApplication(
                applicationId = application.id,
                fields = mapOf("status" to ApplicationStatus.WITHDRAWN.name),
                currentStatus = ApplicationStatus.safeValueOf(application.status)
            ).onSuccess {
                repository.logAgentActivity(
                    agentName = "Human Approval Gate",
                    actionType = "USER_APPROVAL",
                    summary = "User skipped/withdrew '${application.position}' @ ${application.company}.",
                    relatedEntityId = application.id,
                    modelUsed = "Human-in-the-Loop"
                )
                _aiState.value = AiOperationState(statusMessage = "Job skipped and marked Withdrawn.")
            }
        }
    }

    // --- STANDALONE AI TOOLS (COVER LETTER, FOLLOW-UP, INTERVIEW PREP, SKILL GAP, EXECUTIVE BRIEFING) ---

    fun generateCoverLetter(company: String, role: String, jd: String, tone: String) {
        if (!requireAiConsent()) return
        val profile = activeProfile.value ?: run {
            _aiState.value = AiOperationState(errorMessage = "Please save a Candidate Profile first.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agent 6: Cover Letter Agent")
            try {
                val (text, model) = orchestrator.generateStandaloneCoverLetter(profile, company, role, jd, tone)
                _coverLetterDraft.value = text
                repository.logAgentActivity(
                    agentName = "Agent 6: Cover Letter Agent",
                    actionType = "AGENT_EXECUTION",
                    summary = "Generated $tone cover letter for $role @ $company.",
                    modelUsed = model
                )
                _aiState.value = AiOperationState(statusMessage = "Cover letter generated ($model).")
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiOperationState(errorMessage = "Cover letter generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Cover letter failed.")
            }
        }
    }

    fun generateFollowUp(application: JobApplication, messageType: String) {
        if (!requireAiConsent()) return
        val profile = activeProfile.value ?: run {
            _aiState.value = AiOperationState(errorMessage = "Please save a Candidate Profile first.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agent 9: Follow-Up Agent")
            try {
                val (text, model) = orchestrator.generateFollowUpMessage(profile, application, messageType)
                _followUpOutput.value = text
                if (!ApplicationStatus.safeValueOf(application.status).terminalLocked()) {
                    repository.updateApplication(
                        applicationId = application.id,
                        fields = mapOf("followUpDraft" to text.take(8000)),
                        currentStatus = ApplicationStatus.safeValueOf(application.status)
                    )
                }
                repository.logAgentActivity(
                    agentName = "Agent 9: Application Tracking & Follow-Up",
                    actionType = "AGENT_EXECUTION",
                    summary = "Drafted '$messageType' for ${application.company} (awaiting user review).",
                    relatedEntityId = application.id,
                    modelUsed = model
                )
                _aiState.value = AiOperationState(statusMessage = "Follow-up draft ready for your review.")
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiOperationState(errorMessage = "Follow-up generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Follow-up failed.")
            }
        }
    }

    fun generateInterviewPrep(role: String, company: String, jd: String, appToAttach: JobApplication? = null) {
        if (!requireAiConsent()) return
        val profile = activeProfile.value ?: run {
            _aiState.value = AiOperationState(errorMessage = "Please save a Candidate Profile first.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agent 9: Interview Preparation")
            try {
                val (text, model) = orchestrator.generateInterviewPrep(profile, role, company, jd)
                _interviewPrepOutput.value = text
                if (appToAttach != null && !ApplicationStatus.safeValueOf(appToAttach.status).terminalLocked()) {
                    repository.updateApplication(
                        appToAttach.id,
                        mapOf("interviewPrepNotes" to text.take(12000)),
                        ApplicationStatus.safeValueOf(appToAttach.status)
                    )
                }
                repository.logAgentActivity(
                    agentName = "Agent 9: Interview Preparation",
                    actionType = "AGENT_EXECUTION",
                    summary = "Prepared verified STAR interview Q&A for $role @ $company.",
                    modelUsed = model
                )
                _aiState.value = AiOperationState(statusMessage = "Interview prep generated ($model).")
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiOperationState(errorMessage = "Interview prep timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Interview prep failed.")
            }
        }
    }

    fun runSkillGapAnalysis() {
        if (!requireAiConsent()) return
        val profile = activeProfile.value ?: run {
            _aiState.value = AiOperationState(errorMessage = "Please save a Candidate Profile first.")
            return
        }
        val jobs = (jobsState.value as? DataUiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agents 5 & 10: Skill Gap Analyzer")
            try {
                val (text, model) = orchestrator.analyzeSkillGaps(profile, jobs)
                _skillGapOutput.value = text
                repository.logAgentActivity(
                    agentName = "Agent 10: Skill Gap Analyzer",
                    actionType = "AGENT_EXECUTION",
                    summary = "Analyzed skill gaps across ${jobs.size} job listings.",
                    modelUsed = model
                )
                _aiState.value = AiOperationState(statusMessage = "Skill gap roadmap ready!")
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiOperationState(errorMessage = "Skill gap analysis timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Skill gap analysis failed.")
            }
        }
    }

    fun generateDashboardBriefing() {
        if (!requireAiConsent()) return
        val jobs = (jobsState.value as? DataUiState.Success)?.data.orEmpty()
        val apps = (applicationsState.value as? DataUiState.Success)?.data.orEmpty()
        val resumes = (resumesState.value as? DataUiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _aiState.value = AiOperationState(busy = true, activeAgent = "Agent 10: Final Decision Agent")
            try {
                val (text, model) = orchestrator.generateExecutiveBriefing(activeProfile.value, jobs, apps, resumes)
                _executiveBriefing.value = text
                repository.logAgentActivity(
                    agentName = "Agent 10: Final Decision Agent",
                    actionType = "AGENT_EXECUTION",
                    summary = "Synthesized executive job-search recommendations.",
                    modelUsed = model
                )
                _aiState.value = AiOperationState(statusMessage = "Executive AI briefing updated.")
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiOperationState(errorMessage = "Briefing timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Briefing failed.")
            }
        }
    }

    // --- SMART SEARCH PROFILES, NOTIFICATIONS, SETTINGS & PRIVACY ---

    fun saveSearchProfile(sp: SearchProfile) {
        viewModelScope.launch {
            repository.saveSearchProfile(sp.copy(profileId = activeProfile.value?.id.orEmpty().ifBlank { "default_profile" }))
                .onSuccess { _aiState.value = AiOperationState(statusMessage = "Search profile '${sp.name}' saved.") }
                .onFailure { e -> _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Failed to save schedule.") }
        }
    }

    fun deleteSearchProfile(id: String) {
        viewModelScope.launch { repository.deleteSearchProfile(id) }
    }

    fun runSavedSearchNow(sp: SearchProfile) {
        val combinedLocations = sp.locations.joinToString(", ").ifBlank { IndiaRegionHelper.DEFAULT_LOCATION }
        runLiveJobSearch(
            title = sp.jobTitle,
            skills = sp.skills.joinToString(", "),
            location = combinedLocations,
            workMode = sp.workMode,
            indiaOnly = true,
            preferredCities = sp.locations
        )
        viewModelScope.launch {
            repository.saveSearchProfile(sp.copy(lastRunLabel = nowStamp()))
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun saveSettings(settings: UserSettings) {
        viewModelScope.launch {
            repository.saveSettings(settings)
                .onSuccess { _aiState.value = AiOperationState(statusMessage = "Settings saved.") }
                .onFailure { e -> _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Failed to save settings.") }
        }
    }

    fun testAiConnection(ollamaEndpoint: String) {
        viewModelScope.launch {
            _connectionTestStatus.value = "Testing AI connection..."
            if (ollamaEndpoint.isNotBlank()) {
                val res = liveSearchClient.testOllamaConnection(ollamaEndpoint)
                _connectionTestStatus.value = res.fold(
                    onSuccess = { "Ollama OK: $it" },
                    onFailure = { "Ollama check failed: ${it.localizedMessage}" }
                )
            } else {
                try {
                    val (_, model) = orchestrator.generateExecutiveBriefing(null, emptyList(), emptyList(), emptyList())
                    _connectionTestStatus.value = "Firebase AI Logic connected ($model with App Check)."
                } catch (e: Exception) {
                    _connectionTestStatus.value = "Firebase AI check failed: ${e.localizedMessage}"
                }
            }
        }
    }

    fun exportUserData(context: Context) {
        viewModelScope.launch {
            repository.exportAllUserDataJson().onSuccess { json ->
                val file = DocumentExportImportUtil.exportTextFile(context, "AI_Job_Hunter_Export", json, "json")
                DocumentExportImportUtil.shareFile(context, file, "application/json", "Export My Career Data")
                repository.logAgentActivity(
                    agentName = "Security & Privacy Guard",
                    actionType = "SECURITY_AUDIT",
                    summary = "User exported all private Firestore career data as JSON.",
                    modelUsed = "Local Export"
                )
            }.onFailure { e ->
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Data export failed.")
            }
        }
    }

    fun wipeAllAccountData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData().onSuccess {
                _aiState.value = AiOperationState(statusMessage = "All cloud career data deleted.")
                onComplete()
            }.onFailure { e ->
                _aiState.value = AiOperationState(errorMessage = e.localizedMessage ?: "Failed to delete data.")
            }
        }
    }
}
