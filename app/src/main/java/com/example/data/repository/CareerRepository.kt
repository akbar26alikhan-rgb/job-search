package com.example.data.repository

import android.content.Context
import com.example.R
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
import com.example.data.model.SearchFrequency
import com.example.data.model.SearchProfile
import com.example.data.model.UserNotification
import com.example.data.model.UserSettings
import com.example.data.model.WorkModePreference
import com.example.security.OperationType
import com.example.security.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class CareerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T : Any> observeSubcollection(
        subcollection: String,
        orderByField: String = "createdAt"
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subcollection"
        emitAll(
            userDoc(uid).collection(subcollection)
                .orderBy(orderByField, Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfiles(): Flow<List<CandidateProfile>> = observeSubcollection("profiles")
    fun observeResumes(): Flow<List<GeneratedResume>> = observeSubcollection("resumes")
    fun observeJobs(): Flow<List<JobListing>> = observeSubcollection("jobs")
    fun observeApplications(): Flow<List<JobApplication>> = observeSubcollection("applications")
    fun observeSearchProfiles(): Flow<List<SearchProfile>> = observeSubcollection("search_profiles")
    fun observeAgentLogs(): Flow<List<AgentLog>> = observeSubcollection("agent_logs")
    fun observeNotifications(): Flow<List<UserNotification>> = observeSubcollection("notifications")

    fun observeSettings(): Flow<UserSettings> = flow {
        val uid = requireUserId()
        val path = "users/$uid/settings/preferences"
        emitAll(
            userDoc(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: UserSettings(userId = uid)
                    } else {
                        UserSettings(userId = uid)
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // --- CANDIDATE PROFILES ---

    suspend fun saveProfile(profile: CandidateProfile): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/profiles"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("profiles")
            val isNew = profile.id.isBlank()
            val docRef = if (isNew) col.document() else col.document(profile.id)
            path = docRef.path

            val safeProfileName = profile.profileName.trim().ifBlank { "Primary Profile" }.take(100)
            val safeFullName = profile.fullName.trim().ifBlank { "Candidate" }.take(120)

            val mutableFields = mapOf<String, Any?>(
                "profileName" to safeProfileName,
                "fullName" to safeFullName,
                "email" to profile.email.trim().take(160),
                "mobile" to profile.mobile.trim().take(40),
                "whatsapp" to profile.whatsapp.trim().take(40),
                "currentLocation" to profile.currentLocation.trim().take(120),
                "permanentAddress" to profile.permanentAddress.trim().take(250),
                "nationality" to profile.nationality.trim().take(80),
                "linkedinUrl" to profile.linkedinUrl.trim().take(250),
                "githubUrl" to profile.githubUrl.trim().take(250),
                "portfolioUrl" to profile.portfolioUrl.trim().take(250),
                "personalWebsite" to profile.personalWebsite.trim().take(250),
                "photoUri" to profile.photoUri.trim().take(500),
                "currentDesignation" to profile.currentDesignation.trim().take(120),
                "currentEmployer" to profile.currentEmployer.trim().take(120),
                "totalExperienceYears" to profile.totalExperienceYears.coerceIn(0.0, 60.0),
                "relevantExperienceYears" to profile.relevantExperienceYears.coerceIn(0.0, 60.0),
                "currentSalary" to profile.currentSalary.trim().take(80),
                "expectedSalary" to profile.expectedSalary.trim().take(80),
                "noticePeriod" to profile.noticePeriod.trim().take(60),
                "employmentType" to profile.employmentType.trim().take(60),
                "preferredLocations" to profile.preferredLocations.map { it.trim() }.filter { it.isNotBlank() }.take(20),
                "workModePreference" to WorkModePreference.safeValueOf(profile.workModePreference).name,
                "willingToRelocate" to profile.willingToRelocate,
                "preferredIndustries" to profile.preferredIndustries.map { it.trim() }.filter { it.isNotBlank() }.take(20),
                "preferredCompanies" to profile.preferredCompanies.map { it.trim() }.filter { it.isNotBlank() }.take(20),
                "careerObjective" to profile.careerObjective.trim().take(1200),
                "professionalSummary" to profile.professionalSummary.trim().take(2500),
                "educationList" to profile.educationList.take(15).map { it.toMap() },
                "workExperienceList" to profile.workExperienceList.take(25).map { it.toMap() },
                "technicalSkills" to profile.technicalSkills.map { it.trim() }.filter { it.isNotBlank() }.take(60),
                "programmingLanguages" to profile.programmingLanguages.map { it.trim() }.filter { it.isNotBlank() }.take(40),
                "softwareTools" to profile.softwareTools.map { it.trim() }.filter { it.isNotBlank() }.take(40),
                "frameworks" to profile.frameworks.map { it.trim() }.filter { it.isNotBlank() }.take(40),
                "softSkills" to profile.softSkills.map { it.trim() }.filter { it.isNotBlank() }.take(30),
                "managementSkills" to profile.managementSkills.map { it.trim() }.filter { it.isNotBlank() }.take(30),
                "industrySkills" to profile.industrySkills.map { it.trim() }.filter { it.isNotBlank() }.take(30),
                "languages" to profile.languages.map { it.trim() }.filter { it.isNotBlank() }.take(15),
                "certifications" to profile.certifications.map { it.trim() }.filter { it.isNotBlank() }.take(30),
                "projects" to profile.projects.map { it.trim() }.filter { it.isNotBlank() }.take(25),
                "awards" to profile.awards.map { it.trim() }.filter { it.isNotBlank() }.take(20),
                "publications" to profile.publications.map { it.trim() }.filter { it.isNotBlank() }.take(20),
                "volunteerExperience" to profile.volunteerExperience.map { it.trim() }.filter { it.isNotBlank() }.take(20),
                "references" to profile.references.trim().take(1000),
                "activeProfile" to profile.activeProfile,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            if (isNew) {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                docRef.update(mutableFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (profile.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProfile(profileId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/profiles/$profileId"
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank())
            val docRef = userDoc(uid).collection("profiles").document(profileId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- GENERATED RESUMES ---

    suspend fun saveResume(resume: GeneratedResume): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/resumes"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("resumes")
            val isNew = resume.id.isBlank()
            val docRef = if (isNew) col.document() else col.document(resume.id)
            path = docRef.path

            val safeTitle = resume.title.trim().ifBlank { "Tailored Resume" }.take(140)
            val safeVersion = resume.versionLabel.trim().ifBlank { "v1.0" }.take(40)
            val safeProfileId = resume.profileId.ifBlank { "default_profile" }.take(128)

            val mutableFields = mapOf<String, Any>(
                "title" to safeTitle,
                "versionLabel" to safeVersion,
                "mode" to ResumeMode.safeValueOf(resume.mode).name,
                "templateId" to ResumeTemplate.safeValueOf(resume.templateId).name,
                "targetJobId" to resume.targetJobId.take(128),
                "targetJobTitle" to resume.targetJobTitle.take(140),
                "contentMarkdown" to resume.contentMarkdown.take(25000),
                "atsScore" to resume.atsScore.coerceIn(0L, 100L),
                "keywordCoverage" to resume.keywordCoverage.take(1000),
                "formattingIssues" to resume.formattingIssues.take(25),
                "missingInfo" to resume.missingInfo.take(25),
                "readabilityNote" to resume.readabilityNote.take(500),
                "skillsAlignmentNote" to resume.skillsAlignmentNote.take(1000),
                "recommendations" to resume.recommendations.take(25),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (isNew) {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "profileId" to safeProfileId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                docRef.update(mutableFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (resume.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteResume(resumeId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/resumes/$resumeId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("resumes").document(resumeId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- JOB LISTINGS ---

    suspend fun saveJob(job: JobListing): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/jobs"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("jobs")
            val isNew = job.id.isBlank()
            val docRef = if (isNew) col.document() else col.document(job.id)
            path = docRef.path

            val safeTitle = job.title.trim().ifBlank { "Untitled Role" }.take(160)
            val safeCompany = job.company.trim().ifBlank { "Company" }.take(140)
            val safeProfileId = job.profileId.ifBlank { "default_profile" }.take(128)
            val safeHash = job.dedupeHash.ifBlank {
                "${safeCompany.lowercase()}_${safeTitle.lowercase()}".replace(Regex("[^a-z0-9_]"), "_").take(120)
            }

            if (isNew) {
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "profileId" to safeProfileId,
                    "dedupeHash" to safeHash,
                    "title" to safeTitle,
                    "company" to safeCompany,
                    "companyWebsite" to job.companyWebsite.take(300),
                    "description" to job.description.take(15000),
                    "requiredSkills" to job.requiredSkills.take(40),
                    "preferredQualifications" to job.preferredQualifications.take(30),
                    "experienceRequired" to job.experienceRequired.take(100),
                    "salaryRange" to job.salaryRange.take(120),
                    "location" to job.location.take(140),
                    "workMode" to job.workMode.take(40),
                    "employmentType" to job.employmentType.take(60),
                    "datePosted" to job.datePosted.take(60),
                    "applicationDeadline" to job.applicationDeadline.take(60),
                    "applicationUrl" to job.applicationUrl.take(500),
                    "recruiterEmail" to job.recruiterEmail.take(160),
                    "sourceSite" to job.sourceSite.take(100),
                    "matchScore" to job.matchScore.coerceIn(0L, 100L),
                    "matchCategory" to MatchCategory.safeValueOf(job.matchCategory).name,
                    "skillsScore" to job.skillsScore.coerceIn(0L, 100L),
                    "experienceScore" to job.experienceScore.coerceIn(0L, 100L),
                    "educationScore" to job.educationScore.coerceIn(0L, 100L),
                    "locationScore" to job.locationScore.coerceIn(0L, 100L),
                    "salaryScore" to job.salaryScore.coerceIn(0L, 100L),
                    "industryScore" to job.industryScore.coerceIn(0L, 100L),
                    "matchSummary" to job.matchSummary.take(2500),
                    "missingSkills" to job.missingSkills.take(30),
                    "challenges" to job.challenges.take(1500),
                    "recommendedToApply" to job.recommendedToApply,
                    "scamRiskLevel" to ScamRiskLevel.safeValueOf(job.scamRiskLevel).name,
                    "scamWarnings" to job.scamWarnings.take(15),
                    "companyIntel" to job.companyIntel.take(2000),
                    "salaryIntel" to job.salaryIntel.take(1000),
                    "expired" to job.expired,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updatePayload = mapOf<String, Any>(
                    "profileId" to safeProfileId,
                    "description" to job.description.take(15000),
                    "requiredSkills" to job.requiredSkills.take(40),
                    "preferredQualifications" to job.preferredQualifications.take(30),
                    "experienceRequired" to job.experienceRequired.take(100),
                    "salaryRange" to job.salaryRange.take(120),
                    "location" to job.location.take(140),
                    "workMode" to job.workMode.take(40),
                    "employmentType" to job.employmentType.take(60),
                    "applicationUrl" to job.applicationUrl.take(500),
                    "recruiterEmail" to job.recruiterEmail.take(160),
                    "matchScore" to job.matchScore.coerceIn(0L, 100L),
                    "matchCategory" to MatchCategory.safeValueOf(job.matchCategory).name,
                    "skillsScore" to job.skillsScore.coerceIn(0L, 100L),
                    "experienceScore" to job.experienceScore.coerceIn(0L, 100L),
                    "educationScore" to job.educationScore.coerceIn(0L, 100L),
                    "locationScore" to job.locationScore.coerceIn(0L, 100L),
                    "salaryScore" to job.salaryScore.coerceIn(0L, 100L),
                    "industryScore" to job.industryScore.coerceIn(0L, 100L),
                    "matchSummary" to job.matchSummary.take(2500),
                    "missingSkills" to job.missingSkills.take(30),
                    "challenges" to job.challenges.take(1500),
                    "recommendedToApply" to job.recommendedToApply,
                    "scamRiskLevel" to ScamRiskLevel.safeValueOf(job.scamRiskLevel).name,
                    "scamWarnings" to job.scamWarnings.take(15),
                    "companyIntel" to job.companyIntel.take(2000),
                    "salaryIntel" to job.salaryIntel.take(1000),
                    "expired" to job.expired,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (job.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteJob(jobId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/jobs/$jobId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("jobs").document(jobId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- APPLICATIONS & HUMAN APPROVAL ---

    suspend fun createApplication(app: JobApplication): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/applications"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("applications").document()
            path = docRef.path
            val safeCompany = app.company.trim().ifBlank { "Company" }.take(140)
            val safePos = app.position.trim().ifBlank { "Role" }.take(160)
            val safeDedupe = app.dedupeKey.ifBlank {
                "${safeCompany.lowercase()}_${safePos.lowercase()}".replace(Regex("[^a-z0-9_]"), "_").take(150)
            }
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "profileId" to app.profileId.ifBlank { "default_profile" }.take(128),
                "jobId" to app.jobId.ifBlank { "manual_job" }.take(128),
                "dedupeKey" to safeDedupe,
                "company" to safeCompany,
                "position" to safePos,
                "jobSource" to app.jobSource.take(100),
                "jobUrl" to app.jobUrl.take(500),
                "recruiterEmail" to app.recruiterEmail.take(160),
                "recruiterContact" to app.recruiterContact.take(200),
                "applicationMethod" to ApplicationMethod.safeValueOf(app.applicationMethod).name,
                "applicationMode" to ApplicationMode.safeValueOf(app.applicationMode).name,
                "status" to ApplicationStatus.safeValueOf(app.status).name,
                "matchScore" to app.matchScore.coerceIn(0L, 100L),
                "resumeId" to app.resumeId.take(128),
                "resumeTitle" to app.resumeTitle.take(160),
                "coverLetter" to app.coverLetter.take(12000),
                "emailSubject" to app.emailSubject.take(250),
                "emailBody" to app.emailBody.take(12000),
                "applicationAnswers" to app.applicationAnswers.take(12000),
                "verificationChecklist" to app.verificationChecklist.take(20),
                "verificationPassed" to app.verificationPassed,
                "approvedByUser" to app.approvedByUser,
                "approvedAtLabel" to app.approvedAtLabel.take(80),
                "submittedAtLabel" to app.submittedAtLabel.take(80),
                "followUpDate" to app.followUpDate.take(60),
                "followUpDraft" to app.followUpDraft.take(8000),
                "interviewDetails" to app.interviewDetails.take(3000),
                "interviewPrepNotes" to app.interviewPrepNotes.take(12000),
                "notes" to app.notes.take(4000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateApplication(
        applicationId: String,
        fields: Map<String, Any>,
        currentStatus: ApplicationStatus
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/applications/$applicationId"
        return try {
            val uid = requireUserId()
            require(applicationId.isNotBlank())
            val docRef = userDoc(uid).collection("applications").document(applicationId)
            path = docRef.path
            val safeFields = if (currentStatus.terminalLocked()) {
                fields.filterKeys { it in setOf("notes", "interviewDetails") } +
                    mapOf("updatedAt" to FieldValue.serverTimestamp())
            } else {
                fields + mapOf("updatedAt" to FieldValue.serverTimestamp())
            }
            docRef.update(safeFields).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteApplication(applicationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/applications/$applicationId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("applications").document(applicationId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SEARCH PROFILES ---

    suspend fun saveSearchProfile(sp: SearchProfile): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/search_profiles"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("search_profiles")
            val isNew = sp.id.isBlank()
            val docRef = if (isNew) col.document() else col.document(sp.id)
            path = docRef.path

            val mutableFields = mapOf<String, Any>(
                "name" to sp.name.trim().ifBlank { "Saved Search" }.take(120),
                "jobTitle" to sp.jobTitle.trim().ifBlank { "Software Engineer" }.take(120),
                "skills" to sp.skills.take(30),
                "industry" to sp.industry.take(100),
                "experienceYears" to sp.experienceYears.take(40),
                "expectedSalary" to sp.expectedSalary.take(80),
                "locations" to sp.locations.take(15),
                "employmentType" to sp.employmentType.take(50),
                "workMode" to sp.workMode.take(40),
                "preferredCompanies" to sp.preferredCompanies.take(200),
                "frequency" to SearchFrequency.safeValueOf(sp.frequency).name,
                "enabled" to sp.enabled,
                "lastRunLabel" to sp.lastRunLabel.take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                docRef.set(
                    mutableFields + mapOf(
                        "userId" to uid,
                        "profileId" to sp.profileId.ifBlank { "default_profile" }.take(128),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(mutableFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (sp.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSearchProfile(id: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/search_profiles/$id"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("search_profiles").document(id)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- APPEND-ONLY AGENT & AUDIT LOGS ---

    suspend fun logAgentActivity(
        agentName: String,
        actionType: String,
        summary: String,
        status: String = "SUCCESS",
        relatedEntityId: String = "",
        modelUsed: String = "gemini-4-hydrogen"
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/agent_logs"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("agent_logs").document()
            path = docRef.path
            val safeAction = if (actionType in setOf(
                    "AGENT_EXECUTION", "USER_APPROVAL", "APPLICATION_SUBMITTED",
                    "PROFILE_IMPORT", "RESUME_GENERATED", "JOB_DISCOVERY", "SECURITY_AUDIT"
                )
            ) actionType else "AGENT_EXECUTION"
            val safeStatus = if (status in setOf("SUCCESS", "WARNING", "ERROR", "PENDING_APPROVAL")) {
                status
            } else "SUCCESS"

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "agentName" to agentName.trim().ifBlank { "Orchestrator" }.take(100),
                    "actionType" to safeAction,
                    "summary" to summary.trim().ifBlank { "Completed" }.take(1000),
                    "status" to safeStatus,
                    "relatedEntityId" to relatedEntityId.take(128),
                    "modelUsed" to modelUsed.take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    suspend fun addNotification(
        title: String,
        message: String,
        category: String = "SYSTEM",
        relatedEntityId: String = ""
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/notifications"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("notifications").document()
            path = docRef.path
            val safeCategory = if (category in setOf(
                    "MATCH_ALERT", "APPROVAL_NEEDED", "FOLLOW_UP", "SCAM_WARNING", "SYSTEM"
                )
            ) category else "SYSTEM"

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "Update" }.take(160),
                    "message" to message.trim().ifBlank { "Notification" }.take(1000),
                    "category" to safeCategory,
                    "relatedEntityId" to relatedEntityId.take(128),
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(id: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/notifications/$id"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("notifications").document(id)
            path = docRef.path
            docRef.update(mapOf("readFlag" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SETTINGS ---

    suspend fun saveSettings(settings: UserSettings): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("settings").document("preferences")
            path = docRef.path
            val exists = docRef.get().await().exists()
            val safeLang = if (settings.languageCode in setOf("en", "hi", "mr")) settings.languageCode else "en"
            val safeTheme = if (settings.themeMode in setOf("SYSTEM", "DARK", "LIGHT")) settings.themeMode else "DARK"
            val safeProvider = if (settings.aiProvider in setOf("FIREBASE_GEMINI", "OLLAMA_LOCAL", "HYBRID")) {
                settings.aiProvider
            } else "FIREBASE_GEMINI"

            val mutableFields = mapOf<String, Any>(
                "applicationMode" to ApplicationMode.safeValueOf(settings.applicationMode).name,
                "weightSkills" to settings.weightSkills.coerceIn(0L, 100L),
                "weightExperience" to settings.weightExperience.coerceIn(0L, 100L),
                "weightEducation" to settings.weightEducation.coerceIn(0L, 100L),
                "weightLocation" to settings.weightLocation.coerceIn(0L, 100L),
                "weightSalary" to settings.weightSalary.coerceIn(0L, 100L),
                "weightIndustry" to settings.weightIndustry.coerceIn(0L, 100L),
                "languageCode" to safeLang,
                "themeMode" to safeTheme,
                "aiConsentGranted" to settings.aiConsentGranted,
                "aiProvider" to safeProvider,
                "cvModel" to settings.cvModel.take(80),
                "analysisModel" to settings.analysisModel.take(80),
                "writingModel" to settings.writingModel.take(80),
                "ollamaEndpoint" to settings.ollamaEndpoint.trim().take(250),
                "temperature" to settings.temperature.coerceIn(0.0, 2.0),
                "maxTokens" to settings.maxTokens.coerceIn(256L, 8192L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                docRef.set(
                    mutableFields + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(mutableFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PRIVACY: DATA EXPORT & FULL ACCOUNT DATA DELETION ---

    suspend fun exportAllUserDataJson(): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            val root = JSONObject()
            root.put("exportedForUid", uid)
            val collections = listOf(
                "profiles", "resumes", "jobs", "applications",
                "search_profiles", "agent_logs", "notifications", "settings"
            )
            for (name in collections) {
                path = "users/$uid/$name"
                val snap = userDoc(uid).collection(name).get().await()
                val arr = JSONArray()
                for (doc in snap.documents) {
                    val obj = JSONObject()
                    obj.put("id", doc.id)
                    doc.data?.forEach { (k, v) -> obj.put(k, v?.toString() ?: JSONObject.NULL) }
                    arr.put(obj)
                }
                root.put(name, arr)
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            val collections = listOf(
                "profiles", "resumes", "jobs", "applications",
                "search_profiles", "agent_logs", "notifications", "settings"
            )
            for (name in collections) {
                path = "users/$uid/$name"
                val snap = userDoc(uid).collection(name).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
