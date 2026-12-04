package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class WorkModePreference(val label: String) {
    REMOTE("Remote"),
    HYBRID("Hybrid"),
    ONSITE("Onsite"),
    ANY("Any");

    companion object {
        fun safeValueOf(raw: String?): WorkModePreference =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ANY
    }
}

enum class ResumeMode(val label: String, val guidance: String) {
    GENERAL("General Professional", "Balanced all-purpose ATS resume"),
    JOB_SPECIFIC("Job-Specific Tailored", "Targeted closely to a selected job description"),
    FRESHER("Fresher / Entry-Level", "Highlights education, projects, internships, and skills"),
    EXPERIENCED("Experienced Professional", "Impact-driven chronology with metrics"),
    TECHNICAL("Technical / Engineering", "Systems, stack, architecture, and technical depth"),
    MANAGEMENT("Management", "Team leadership, delivery, KPIs, and stakeholder ownership"),
    EXECUTIVE("Executive", "Strategic leadership, P&L, transformation, and board impact"),
    INTERNATIONAL("International CV", "Global formatting standards with clear mobility details");

    companion object {
        fun safeValueOf(raw: String?): ResumeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GENERAL
    }
}

enum class ResumeTemplate(val label: String, val subtitle: String, val accentHex: Long) {
    MODERN_PROFESSIONAL("Modern Professional", "Clean indigo-emerald accents, crisp hierarchy", 0xFF0F766E),
    CORPORATE("Corporate", "Classic navy header and structured sections", 0xFF1E3A8A),
    MINIMALIST("Minimalist", "Ultra-clean monochrome whitespace focus", 0xFF334155),
    TECHNICAL("Technical", "Skills-first matrix with engineering highlights", 0xFF0284C7),
    EXECUTIVE("Executive", "Board-ready serif-inspired leadership layout", 0xFF7C2D12),
    CREATIVE("Creative", "Distinctive teal sidebar rhythm for product/design", 0xFF0D9488),
    FRESHER("Fresher", "Education, projects & certifications elevated", 0xFF059669),
    INTERNATIONAL("International", "EU/Global clean standard with languages", 0xFF4338CA),
    ACADEMIC("Academic", "Publications, research, awards & credentials", 0xFF6D28D9),
    MANAGEMENT("Management", "KPI impact blocks & cross-functional scope", 0xFFB45309);

    companion object {
        fun safeValueOf(raw: String?): ResumeTemplate =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MODERN_PROFESSIONAL
    }
}

enum class MatchCategory(val label: String) {
    EXCELLENT_MATCH("Excellent Match"),
    STRONG_MATCH("Strong Match"),
    POTENTIAL_MATCH("Potential Match"),
    LOW_MATCH("Low Match"),
    NOT_RECOMMENDED("Not Recommended"),
    UNSCORED("Not Analyzed");

    companion object {
        fun fromScore(score: Int): MatchCategory = when {
            score >= 90 -> EXCELLENT_MATCH
            score >= 75 -> STRONG_MATCH
            score >= 60 -> POTENTIAL_MATCH
            score >= 40 -> LOW_MATCH
            else -> NOT_RECOMMENDED
        }

        fun safeValueOf(raw: String?): MatchCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNSCORED
    }
}

enum class ScamRiskLevel(val label: String) {
    LOW("Low Risk"),
    MEDIUM("Review Carefully"),
    HIGH("Suspicious / High Risk"),
    UNKNOWN("Unchecked");

    companion object {
        fun safeValueOf(raw: String?): ScamRiskLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNKNOWN
    }
}

enum class ApplicationMethod(val label: String) {
    EMAIL("Email Application"),
    WEBSITE("Website Application");

    companion object {
        fun safeValueOf(raw: String?): ApplicationMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WEBSITE
    }
}

enum class ApplicationMode(val label: String, val description: String) {
    MANUAL("Manual", "AI discovers & prepares drafts; you complete submission manually."),
    ASSISTED("Assisted", "AI prepares email/portal details; you confirm every submission."),
    SUPERVISED("Supervised Automation", "AI queues multiple prepared applications; you individually approve every final submission.");

    companion object {
        fun safeValueOf(raw: String?): ApplicationMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SUPERVISED
    }
}

enum class ApplicationStatus(val label: String, val stageGroup: String) {
    JOB_DISCOVERED("Job Discovered", "Discovery"),
    JOB_ANALYZED("Job Analyzed", "Discovery"),
    APPLICATION_PREPARED("Application Prepared", "Queue"),
    AWAITING_APPROVAL("Awaiting Approval", "Queue"),
    SUBMITTED("Submitted", "Applied"),
    ACKNOWLEDGMENT_RECEIVED("Acknowledgment", "Applied"),
    INTERVIEW_SCHEDULED("Interview Scheduled", "Interview"),
    INTERVIEW_COMPLETED("Interview Completed", "Interview"),
    OFFER_RECEIVED("Offer Received", "Outcome"),
    OFFER_ACCEPTED("Offer Accepted", "Outcome"),
    REJECTED("Rejected", "Outcome"),
    WITHDRAWN("Withdrawn", "Outcome"),
    EXPIRED("Expired", "Outcome");

    fun terminalLocked(): Boolean = this == OFFER_ACCEPTED || this == WITHDRAWN

    companion object {
        fun safeValueOf(raw: String?): ApplicationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: APPLICATION_PREPARED
    }
}

enum class SearchFrequency(val label: String) {
    DAILY("Daily"),
    TWICE_DAILY("Twice Daily"),
    WEEKLY("Weekly"),
    CUSTOM("Custom");

    companion object {
        fun safeValueOf(raw: String?): SearchFrequency =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DAILY
    }
}

enum class AiProvider(val label: String) {
    FIREBASE_GEMINI("Firebase AI Logic (Gemini)"),
    OLLAMA_LOCAL("Local Ollama Endpoint"),
    HYBRID("Hybrid (Local + Gemini Cloud)");

    companion object {
        fun safeValueOf(raw: String?): AiProvider =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FIREBASE_GEMINI
    }
}

@Keep
@IgnoreExtraProperties
data class EducationRecord(
    val qualification: String = "",
    val degree: String = "",
    val specialization: String = "",
    val institution: String = "",
    val passingYear: String = "",
    val score: String = "",
    val certifications: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "qualification" to qualification.take(100),
        "degree" to degree.take(100),
        "specialization" to specialization.take(120),
        "institution" to institution.take(160),
        "passingYear" to passingYear.take(20),
        "score" to score.take(40),
        "certifications" to certifications.take(250)
    )
}

@Keep
@IgnoreExtraProperties
data class WorkExperienceRecord(
    val company: String = "",
    val designation: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val currentRole: Boolean = false,
    val responsibilities: String = "",
    val achievements: String = "",
    val projects: String = "",
    val technologies: String = "",
    val teamSize: String = "",
    val quantifiableImpact: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "company" to company.take(140),
        "designation" to designation.take(140),
        "startDate" to startDate.take(40),
        "endDate" to endDate.take(40),
        "currentRole" to currentRole,
        "responsibilities" to responsibilities.take(1500),
        "achievements" to achievements.take(1500),
        "projects" to projects.take(1000),
        "technologies" to technologies.take(500),
        "teamSize" to teamSize.take(40),
        "quantifiableImpact" to quantifiableImpact.take(1000)
    )
}

@Keep
@IgnoreExtraProperties
data class CandidateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileName: String = "Primary Profile",
    val fullName: String = "",
    val email: String = "",
    val mobile: String = "",
    val whatsapp: String = "",
    val currentLocation: String = "",
    val permanentAddress: String = "",
    val nationality: String = "",
    val linkedinUrl: String = "",
    val githubUrl: String = "",
    val portfolioUrl: String = "",
    val personalWebsite: String = "",
    val photoUri: String = "",
    val currentDesignation: String = "",
    val currentEmployer: String = "",
    val totalExperienceYears: Double = 0.0,
    val relevantExperienceYears: Double = 0.0,
    val currentSalary: String = "",
    val expectedSalary: String = "",
    val noticePeriod: String = "",
    val employmentType: String = "Full-time",
    val preferredLocations: List<String> = emptyList(),
    val workModePreference: String = WorkModePreference.HYBRID.name,
    val willingToRelocate: Boolean = true,
    val preferredIndustries: List<String> = emptyList(),
    val preferredCompanies: List<String> = emptyList(),
    val careerObjective: String = "",
    val professionalSummary: String = "",
    val educationList: List<EducationRecord> = emptyList(),
    val workExperienceList: List<WorkExperienceRecord> = emptyList(),
    val technicalSkills: List<String> = emptyList(),
    val programmingLanguages: List<String> = emptyList(),
    val softwareTools: List<String> = emptyList(),
    val frameworks: List<String> = emptyList(),
    val softSkills: List<String> = emptyList(),
    val managementSkills: List<String> = emptyList(),
    val industrySkills: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val certifications: List<String> = emptyList(),
    val projects: List<String> = emptyList(),
    val awards: List<String> = emptyList(),
    val publications: List<String> = emptyList(),
    val volunteerExperience: List<String> = emptyList(),
    val references: String = "",
    val activeProfile: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun allSkills(): List<String> = (
        technicalSkills + programmingLanguages + frameworks + softwareTools +
            softSkills + managementSkills + industrySkills
        ).map { it.trim() }.filter { it.isNotBlank() }.distinct()

    fun completenessPercent(): Int {
        var score = 0
        if (fullName.isNotBlank()) score += 15
        if (email.isNotBlank() && mobile.isNotBlank()) score += 10
        if (currentDesignation.isNotBlank() || professionalSummary.isNotBlank()) score += 15
        if (allSkills().size >= 3) score += 20
        if (workExperienceList.isNotEmpty()) score += 20
        if (educationList.isNotEmpty()) score += 10
        if (expectedSalary.isNotBlank() || preferredLocations.isNotEmpty()) score += 10
        return score.coerceIn(0, 100)
    }
}

@Keep
@IgnoreExtraProperties
data class GeneratedResume(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileId: String = "",
    val title: String = "",
    val versionLabel: String = "v1.0",
    val mode: String = ResumeMode.GENERAL.name,
    val templateId: String = ResumeTemplate.MODERN_PROFESSIONAL.name,
    val targetJobId: String = "",
    val targetJobTitle: String = "",
    val contentMarkdown: String = "",
    val atsScore: Long = 0L,
    val keywordCoverage: String = "",
    val formattingIssues: List<String> = emptyList(),
    val missingInfo: List<String> = emptyList(),
    val readabilityNote: String = "",
    val skillsAlignmentNote: String = "",
    val recommendations: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JobListing(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileId: String = "",
    val dedupeHash: String = "",
    val title: String = "",
    val company: String = "",
    val companyWebsite: String = "",
    val description: String = "",
    val requiredSkills: List<String> = emptyList(),
    val preferredQualifications: List<String> = emptyList(),
    val experienceRequired: String = "",
    val salaryRange: String = "",
    val location: String = "",
    val workMode: String = "",
    val employmentType: String = "",
    val datePosted: String = "",
    val applicationDeadline: String = "",
    val applicationUrl: String = "",
    val recruiterEmail: String = "",
    val sourceSite: String = "",
    val matchScore: Long = 0L,
    val matchCategory: String = MatchCategory.UNSCORED.name,
    val skillsScore: Long = 0L,
    val experienceScore: Long = 0L,
    val educationScore: Long = 0L,
    val locationScore: Long = 0L,
    val salaryScore: Long = 0L,
    val industryScore: Long = 0L,
    val matchSummary: String = "",
    val missingSkills: List<String> = emptyList(),
    val challenges: String = "",
    val recommendedToApply: Boolean = false,
    val scamRiskLevel: String = ScamRiskLevel.UNKNOWN.name,
    val scamWarnings: List<String> = emptyList(),
    val companyIntel: String = "",
    val salaryIntel: String = "",
    val expired: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JobApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileId: String = "",
    val jobId: String = "",
    val dedupeKey: String = "",
    val company: String = "",
    val position: String = "",
    val jobSource: String = "",
    val jobUrl: String = "",
    val recruiterEmail: String = "",
    val recruiterContact: String = "",
    val applicationMethod: String = ApplicationMethod.WEBSITE.name,
    val applicationMode: String = ApplicationMode.SUPERVISED.name,
    val status: String = ApplicationStatus.AWAITING_APPROVAL.name,
    val matchScore: Long = 0L,
    val resumeId: String = "",
    val resumeTitle: String = "",
    val coverLetter: String = "",
    val emailSubject: String = "",
    val emailBody: String = "",
    val applicationAnswers: String = "",
    val verificationChecklist: List<String> = emptyList(),
    val verificationPassed: Boolean = false,
    val approvedByUser: Boolean = false,
    val approvedAtLabel: String = "",
    val submittedAtLabel: String = "",
    val followUpDate: String = "",
    val followUpDraft: String = "",
    val interviewDetails: String = "",
    val interviewPrepNotes: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SearchProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileId: String = "",
    val name: String = "",
    val jobTitle: String = "",
    val skills: List<String> = emptyList(),
    val industry: String = "",
    val experienceYears: String = "",
    val expectedSalary: String = "",
    val locations: List<String> = emptyList(),
    val employmentType: String = "Full-time",
    val workMode: String = "Hybrid or Remote",
    val preferredCompanies: String = "",
    val frequency: String = SearchFrequency.DAILY.name,
    val enabled: Boolean = true,
    val lastRunLabel: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgentLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val agentName: String = "",
    val actionType: String = "AGENT_EXECUTION",
    val summary: String = "",
    val status: String = "SUCCESS",
    val relatedEntityId: String = "",
    val modelUsed: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "SYSTEM",
    val relatedEntityId: String = "",
    val readFlag: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "preferences",
    val userId: String = "",
    val applicationMode: String = ApplicationMode.SUPERVISED.name,
    val weightSkills: Long = 30L,
    val weightExperience: Long = 25L,
    val weightEducation: Long = 10L,
    val weightLocation: Long = 10L,
    val weightSalary: Long = 10L,
    val weightIndustry: Long = 15L,
    val languageCode: String = "en",
    val themeMode: String = "DARK",
    val aiConsentGranted: Boolean = true,
    val aiProvider: String = AiProvider.FIREBASE_GEMINI.name,
    val cvModel: String = "gemini-4-hydrogen",
    val analysisModel: String = "gemini-4-hydrogen",
    val writingModel: String = "gemini-3.5-flash-lite",
    val ollamaEndpoint: String = "",
    val temperature: Double = 0.4,
    val maxTokens: Long = 4096L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun totalWeight(): Long =
        weightSkills + weightExperience + weightEducation + weightLocation + weightSalary + weightIndustry
}
