package com.example.data.ai

import android.util.Log
import com.example.data.model.CandidateProfile
import com.example.data.model.EducationRecord
import com.example.data.model.GeneratedResume
import com.example.data.model.JobApplication
import com.example.data.model.JobListing
import com.example.data.model.MatchCategory
import com.example.data.model.ResumeMode
import com.example.data.model.ResumeTemplate
import com.example.data.model.ScamRiskLevel
import com.example.data.model.UserSettings
import com.example.data.model.WorkExperienceRecord
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "MultiAgentAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ResumeGenerationOutput(
    val title: String,
    val contentMarkdown: String,
    val atsScore: Int,
    val keywordCoverage: String,
    val formattingIssues: List<String>,
    val missingInfo: List<String>,
    val readabilityNote: String,
    val skillsAlignmentNote: String,
    val recommendations: List<String>,
    val modelUsed: String
)

data class JobEvaluationOutput(
    val requiredSkills: List<String>,
    val preferredQualifications: List<String>,
    val experienceRequired: String,
    val salaryRange: String,
    val skillsScore: Int,
    val experienceScore: Int,
    val educationScore: Int,
    val locationScore: Int,
    val salaryScore: Int,
    val industryScore: Int,
    val weightedScore: Int,
    val matchCategory: MatchCategory,
    val matchSummary: String,
    val missingSkills: List<String>,
    val challenges: String,
    val recommendedToApply: Boolean,
    val scamRiskLevel: ScamRiskLevel,
    val scamWarnings: List<String>,
    val companyIntel: String,
    val salaryIntel: String,
    val modelUsed: String
)

data class PreparedApplicationOutput(
    val coverLetter: String,
    val emailSubject: String,
    val emailBody: String,
    val applicationAnswers: String,
    val verificationChecklist: List<String>,
    val verificationPassed: Boolean,
    val suggestedFollowUpDate: String,
    val modelUsed: String
)

class MultiAgentOrchestrator {

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun streamTextWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): Pair<String, String> {
        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                val sb = StringBuilder()
                primary.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString()
            }
            if (text.isNotBlank()) return text to PRIMARY_MODEL
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
            val sb = StringBuilder()
            fallback.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            sb.toString()
        }
        if (fallbackText.isBlank()) throw IllegalStateException("AI model returned an empty response.")
        return fallbackText to FALLBACK_MODEL
    }

    // --- SCHEMAS ---

    private val profileExtractSchema = Schema.obj(
        properties = mapOf(
            "fullName" to Schema.string("Candidate full name if present, else empty string"),
            "email" to Schema.string("Email address if present"),
            "mobile" to Schema.string("Mobile phone number if present"),
            "currentLocation" to Schema.string("City/country if present"),
            "linkedinUrl" to Schema.string("LinkedIn URL if present"),
            "githubUrl" to Schema.string("GitHub URL if present"),
            "portfolioUrl" to Schema.string("Portfolio URL if present"),
            "currentDesignation" to Schema.string("Current or most recent job title"),
            "currentEmployer" to Schema.string("Current or most recent employer"),
            "totalExperienceYears" to Schema.double("Total years of experience as number, 0 if unknown"),
            "professionalSummary" to Schema.string("Factual professional summary derived strictly from CV"),
            "technicalSkills" to Schema.array(Schema.string(), "Verified technical skills"),
            "programmingLanguages" to Schema.array(Schema.string(), "Verified programming languages"),
            "frameworks" to Schema.array(Schema.string(), "Verified frameworks"),
            "softwareTools" to Schema.array(Schema.string(), "Verified software tools"),
            "softSkills" to Schema.array(Schema.string(), "Verified soft skills"),
            "certifications" to Schema.array(Schema.string(), "Verified certifications"),
            "projects" to Schema.array(Schema.string(), "Verified projects"),
            "languages" to Schema.array(Schema.string(), "Spoken languages"),
            "education" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "degree" to Schema.string(),
                        "specialization" to Schema.string(),
                        "institution" to Schema.string(),
                        "passingYear" to Schema.string(),
                        "score" to Schema.string()
                    )
                )
            ),
            "workExperience" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "company" to Schema.string(),
                        "designation" to Schema.string(),
                        "startDate" to Schema.string(),
                        "endDate" to Schema.string(),
                        "responsibilities" to Schema.string(),
                        "achievements" to Schema.string(),
                        "technologies" to Schema.string()
                    )
                )
            )
        )
    )

    private val resumeOutputSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Short descriptive title for this CV version"),
            "contentMarkdown" to Schema.string("Complete ATS-friendly resume in clean Markdown. Strictly factual."),
            "atsScore" to Schema.integer("Estimated ATS readiness score 0-100 (informational estimate only, no guarantees)"),
            "keywordCoverage" to Schema.string("Summary of relevant keywords covered naturally"),
            "formattingIssues" to Schema.array(Schema.string(), "Any formatting warnings"),
            "missingInfo" to Schema.array(Schema.string(), "Important profile details missing"),
            "readabilityNote" to Schema.string("Readability and structure assessment"),
            "skillsAlignmentNote" to Schema.string("How skills align with the target role"),
            "recommendations" to Schema.array(Schema.string(), "Actionable truthful improvements")
        )
    )

    private val jobEvaluationSchema = Schema.obj(
        properties = mapOf(
            "requiredSkills" to Schema.array(Schema.string()),
            "preferredQualifications" to Schema.array(Schema.string()),
            "experienceRequired" to Schema.string(),
            "salaryRange" to Schema.string(),
            "skillsScore" to Schema.integer("0 to 100"),
            "experienceScore" to Schema.integer("0 to 100"),
            "educationScore" to Schema.integer("0 to 100"),
            "locationScore" to Schema.integer("0 to 100"),
            "salaryScore" to Schema.integer("0 to 100"),
            "industryScore" to Schema.integer("0 to 100"),
            "matchSummary" to Schema.string("Clear explanation of why candidate matches, experience & salary fit"),
            "missingSkills" to Schema.array(Schema.string(), "Required skills not present in candidate profile"),
            "challenges" to Schema.string("Potential application challenges"),
            "recommendedToApply" to Schema.boolean("Never auto-reject solely because one preferred skill is missing"),
            "scamRiskLevel" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH"), "Job scam risk assessment"),
            "scamWarnings" to Schema.array(Schema.string(), "Specific fraud/scam red flags if any"),
            "companyIntel" to Schema.string("Concise factual assessment based on listing details and public context"),
            "salaryIntel" to Schema.string("Comparison of published salary vs candidate expectation")
        )
    )

    private val applicationPrepSchema = Schema.obj(
        properties = mapOf(
            "coverLetter" to Schema.string("Tailored professional cover letter grounded strictly in candidate facts"),
            "emailSubject" to Schema.string("Concise professional application email subject line"),
            "emailBody" to Schema.string("Professional recruiter email body mentioning attached CV"),
            "applicationAnswers" to Schema.string("Prepared answers to common screening questions using verified facts only"),
            "verificationChecklist" to Schema.array(Schema.string(), "Quality & accuracy checks performed by Verification Agent"),
            "verificationPassed" to Schema.boolean("True if no critical contradictions or missing mandatory fields"),
            "suggestedFollowUpDate" to Schema.string("Suggested follow-up timeframe e.g. '7 days after submission'")
        )
    )

    // --- LAZY MODELS ---

    private fun buildJsonModel(modelName: String, level: ThinkingLevel, schema: Schema, maxTokens: Int = 4096): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are a specialized career intelligence agent inside AI Job Hunter. " +
                        "CRITICAL SAFETY RULE: NEVER invent, fabricate, or exaggerate candidate qualifications, " +
                        "employers, dates, degrees, certifications, metrics, or skills. Use ONLY facts explicitly " +
                        "provided in the candidate profile. Never guarantee ATS scores or interviews."
                )
            }
        )

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are an expert career advisor agent in AI Job Hunter. Ground all statements strictly " +
                        "in the candidate's verified profile. Never fabricate experience or promise interview outcomes."
                )
            }
        )

    private val primaryProfileModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, profileExtractSchema, 6144) }
    private val fallbackProfileModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, profileExtractSchema, 6144) }

    private val primaryResumeModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, resumeOutputSchema, 8192) }
    private val fallbackResumeModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, resumeOutputSchema, 8192) }

    private val primaryJobEvalModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, jobEvaluationSchema, 4096) }
    private val fallbackJobEvalModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, jobEvaluationSchema, 4096) }

    private val primaryAppPrepModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, applicationPrepSchema, 6144) }
    private val fallbackAppPrepModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, applicationPrepSchema, 6144) }

    private val primaryTextModel by lazy { buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackTextModel by lazy { buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // --- AGENT 1: CANDIDATE PROFILE AGENT ---

    suspend fun extractProfileFromCvText(
        rawCvText: String,
        existingProfile: CandidateProfile
    ): Pair<CandidateProfile, String> {
        val prompt = """
            [Agent 1: Candidate Profile Agent]
            Extract ONLY factual information explicitly present in the uploaded CV text below.
            Leave any field empty ("") or empty list ([]) if not explicitly present. Do NOT guess or invent anything.
            
            CV TEXT:
            ${rawCvText.take(16000)}
        """.trimIndent()

        val (jsonStr, modelUsed) = streamTextWithFallback(primaryProfileModel, fallbackProfileModel, prompt)
        val obj = JSONObject(jsonStr)

        val eduList = buildList {
            val arr = obj.optJSONArray("education") ?: JSONArray()
            for (i in 0 until minOf(arr.length(), 15)) {
                val e = arr.optJSONObject(i) ?: continue
                add(
                    EducationRecord(
                        degree = e.optString("degree"),
                        specialization = e.optString("specialization"),
                        institution = e.optString("institution"),
                        passingYear = e.optString("passingYear"),
                        score = e.optString("score")
                    )
                )
            }
        }

        val expList = buildList {
            val arr = obj.optJSONArray("workExperience") ?: JSONArray()
            for (i in 0 until minOf(arr.length(), 25)) {
                val w = arr.optJSONObject(i) ?: continue
                add(
                    WorkExperienceRecord(
                        company = w.optString("company"),
                        designation = w.optString("designation"),
                        startDate = w.optString("startDate"),
                        endDate = w.optString("endDate"),
                        currentRole = w.optString("endDate").contains("present", true),
                        responsibilities = w.optString("responsibilities"),
                        achievements = w.optString("achievements"),
                        technologies = w.optString("technologies")
                    )
                )
            }
        }

        val updated = existingProfile.copy(
            fullName = obj.optString("fullName").ifBlank { existingProfile.fullName },
            email = obj.optString("email").ifBlank { existingProfile.email },
            mobile = obj.optString("mobile").ifBlank { existingProfile.mobile },
            currentLocation = obj.optString("currentLocation").ifBlank { existingProfile.currentLocation },
            linkedinUrl = obj.optString("linkedinUrl").ifBlank { existingProfile.linkedinUrl },
            githubUrl = obj.optString("githubUrl").ifBlank { existingProfile.githubUrl },
            portfolioUrl = obj.optString("portfolioUrl").ifBlank { existingProfile.portfolioUrl },
            currentDesignation = obj.optString("currentDesignation").ifBlank { existingProfile.currentDesignation },
            currentEmployer = obj.optString("currentEmployer").ifBlank { existingProfile.currentEmployer },
            totalExperienceYears = obj.optDouble("totalExperienceYears", existingProfile.totalExperienceYears).coerceIn(0.0, 60.0),
            professionalSummary = obj.optString("professionalSummary").ifBlank { existingProfile.professionalSummary },
            technicalSkills = obj.optStringList("technicalSkills").ifEmpty { existingProfile.technicalSkills },
            programmingLanguages = obj.optStringList("programmingLanguages").ifEmpty { existingProfile.programmingLanguages },
            frameworks = obj.optStringList("frameworks").ifEmpty { existingProfile.frameworks },
            softwareTools = obj.optStringList("softwareTools").ifEmpty { existingProfile.softwareTools },
            softSkills = obj.optStringList("softSkills").ifEmpty { existingProfile.softSkills },
            certifications = obj.optStringList("certifications").ifEmpty { existingProfile.certifications },
            projects = obj.optStringList("projects").ifEmpty { existingProfile.projects },
            languages = obj.optStringList("languages").ifEmpty { existingProfile.languages },
            educationList = eduList.ifEmpty { existingProfile.educationList },
            workExperienceList = expList.ifEmpty { existingProfile.workExperienceList }
        )
        return updated to modelUsed
    }

    // --- AGENT 2: CV GENERATION AGENT ---

    suspend fun generateTailoredResume(
        profile: CandidateProfile,
        mode: ResumeMode,
        template: ResumeTemplate,
        targetJob: JobListing?
    ): ResumeGenerationOutput {
        val jobContext = if (targetJob != null) {
            """
            TARGET JOB:
            Title: ${targetJob.title}
            Company: ${targetJob.company}
            Location: ${targetJob.location} (${targetJob.workMode})
            Required Skills: ${targetJob.requiredSkills.joinToString(", ")}
            Job Description:
            ${targetJob.description.take(4000)}
            """.trimIndent()
        } else {
            "TARGET JOB: General career CV aligned to candidate's current & target designation."
        }

        val prompt = """
            [Agent 2: CV Generation Agent]
            Generate a polished, ATS-friendly CV in Markdown using ONLY the verified candidate profile below.
            Mode: ${mode.label} (${mode.guidance})
            Template Style: ${template.label} (${template.subtitle})
            
            Rules:
            - Strictly factual: NEVER invent employers, degrees, skills, certifications, or metrics.
            - Naturally align relevant keywords from the target job where the candidate truly has matching experience. Avoid keyword stuffing.
            - Reorder skills and achievements by relevance to the target role.
            - Provide an honest ATS compatibility review (keyword coverage, formatting issues, missing info, readability, skills alignment, actionable recommendations). Remind that ATS scores are estimates, not guarantees.
            
            VERIFIED CANDIDATE PROFILE:
            ${serializeProfileForPrompt(profile)}
            
            $jobContext
        """.trimIndent()

        val (jsonStr, modelUsed) = streamTextWithFallback(primaryResumeModel, fallbackResumeModel, prompt)
        val obj = JSONObject(jsonStr)
        return ResumeGenerationOutput(
            title = obj.optString("title").ifBlank { "${profile.fullName} - ${mode.label} CV" }.take(140),
            contentMarkdown = obj.optString("contentMarkdown"),
            atsScore = obj.optInt("atsScore", 70).coerceIn(0, 100),
            keywordCoverage = obj.optString("keywordCoverage"),
            formattingIssues = obj.optStringList("formattingIssues"),
            missingInfo = obj.optStringList("missingInfo"),
            readabilityNote = obj.optString("readabilityNote"),
            skillsAlignmentNote = obj.optString("skillsAlignmentNote"),
            recommendations = obj.optStringList("recommendations"),
            modelUsed = modelUsed
        )
    }

    // --- AGENTS 4 & 5: JOB DESCRIPTION ANALYSIS + JOB MATCHING + SCAM/INTEL ---

    suspend fun evaluateJobMatch(
        profile: CandidateProfile,
        job: JobListing,
        settings: UserSettings
    ): JobEvaluationOutput {
        val prompt = """
            [Agent 4: Job Description Analysis Agent + Agent 5: Job Matching Agent]
            1. Extract required skills, preferred qualifications, experience requirements, and salary range from the job.
            2. Evaluate candidate match across 6 sub-scores (0-100 each):
               - skillsScore
               - experienceScore
               - educationScore
               - locationScore
               - salaryScore
               - industryScore
            3. Regional Location Scoring (India / Maharashtra / Mumbai & MMR Priority):
               - Prioritize jobs within India, especially Maharashtra, Mumbai, and nearby Mumbai Metropolitan Region (MMR) cities (Navi Mumbai, Thane, Kalyan-Dombivli, Vasai-Virar, Mira-Bhayandar, Panvel, Powai, BKC, Andheri, Vashi, Airoli) -> locationScore 90-100.
               - Other Maharashtra hubs (Pune, Pimpri-Chinchwad, Nashik, Nagpur, Chhatrapati Sambhajinagar) -> locationScore 80-92.
               - India-eligible Remote roles (Remote India / Worldwide / APAC) -> locationScore 78-88.
               - Other major Indian cities (Bengaluru, Hyderabad, Delhi NCR, Chennai, Kolkata, Ahmedabad) -> locationScore 60-75 (higher if candidate is willing to relocate).
               - Jobs restricted outside India (e.g., US/EU/UK onsite only) -> locationScore 0-25 and flag clearly in challenges.
            4. Explain clearly in matchSummary: why candidate matches, location/commute fit (Mumbai/MMR/Maharashtra/India), experience sufficiency, and INR/LPA salary compatibility.
            5. List missing required skills truthfully. Never automatically reject a job solely because one preferred skill is missing.
            6. Run Scam Detection: flag registration fee requests, unrealistic pay, suspicious links/emails, vague recruiters.
            7. Provide concise companyIntel and salaryIntel (interpret Indian CTC/LPA and INR bands accurately).
            
            VERIFIED CANDIDATE PROFILE:
            ${serializeProfileForPrompt(profile)}
            
            JOB LISTING:
            Title: ${job.title}
            Company: ${job.company}
            Location: ${job.location} | Work Mode: ${job.workMode}
            Published Salary: ${job.salaryRange}
            Source: ${job.sourceSite} | URL: ${job.applicationUrl} | Recruiter Email: ${job.recruiterEmail}
            Description:
            ${job.description.take(5500)}
        """.trimIndent()

        val (jsonStr, modelUsed) = streamTextWithFallback(primaryJobEvalModel, fallbackJobEvalModel, prompt)
        val obj = JSONObject(jsonStr)

        val sSkills = obj.optInt("skillsScore", 60).coerceIn(0, 100)
        val sExp = obj.optInt("experienceScore", 60).coerceIn(0, 100)
        val sEdu = obj.optInt("educationScore", 70).coerceIn(0, 100)
        val sLoc = obj.optInt("locationScore", 70).coerceIn(0, 100)
        val sSal = obj.optInt("salaryScore", 65).coerceIn(0, 100)
        val sInd = obj.optInt("industryScore", 65).coerceIn(0, 100)

        val totalW = settings.totalWeight().coerceAtLeast(1L).toDouble()
        val weighted = (
            (sSkills * settings.weightSkills +
                sExp * settings.weightExperience +
                sEdu * settings.weightEducation +
                sLoc * settings.weightLocation +
                sSal * settings.weightSalary +
                sInd * settings.weightIndustry) / totalW
            ).toInt().coerceIn(0, 100)

        return JobEvaluationOutput(
            requiredSkills = obj.optStringList("requiredSkills").ifEmpty { job.requiredSkills },
            preferredQualifications = obj.optStringList("preferredQualifications"),
            experienceRequired = obj.optString("experienceRequired").ifBlank { job.experienceRequired },
            salaryRange = obj.optString("salaryRange").ifBlank { job.salaryRange },
            skillsScore = sSkills,
            experienceScore = sExp,
            educationScore = sEdu,
            locationScore = sLoc,
            salaryScore = sSal,
            industryScore = sInd,
            weightedScore = weighted,
            matchCategory = MatchCategory.fromScore(weighted),
            matchSummary = obj.optString("matchSummary"),
            missingSkills = obj.optStringList("missingSkills"),
            challenges = obj.optString("challenges"),
            recommendedToApply = obj.optBoolean("recommendedToApply", weighted >= 60),
            scamRiskLevel = ScamRiskLevel.safeValueOf(obj.optString("scamRiskLevel")),
            scamWarnings = obj.optStringList("scamWarnings"),
            companyIntel = obj.optString("companyIntel"),
            salaryIntel = obj.optString("salaryIntel"),
            modelUsed = modelUsed
        )
    }

    // --- AGENTS 6, 7, 8: COVER LETTER + APPLICATION PREP + VERIFICATION ---

    suspend fun prepareApplicationPackage(
        profile: CandidateProfile,
        job: JobListing,
        resume: GeneratedResume?
    ): PreparedApplicationOutput {
        val prompt = """
            [Agent 6: Cover Letter Agent + Agent 7: Application Agent + Agent 8: Verification Agent]
            Prepare a complete, review-ready application package for explicit human confirmation before submission.
            
            Tasks:
            1. Write a tailored cover letter grounded STRICTLY in verified candidate facts.
            2. Draft a concise professional recruiter email subject line and email body referencing the attached CV.
            3. Prepare truthful answers to standard portal screening questions (why this role, relevant experience, notice period, expected compensation, relocation/work mode).
            4. Run Agent 8 Verification Quality Checks:
               - CV matches job description
               - Cover letter aligns with company & role
               - Mandatory contact info present
               - No contradictory facts or unsupported candidate claims
            5. Suggest a sensible follow-up timeframe.
            
            CANDIDATE PROFILE:
            ${serializeProfileForPrompt(profile)}
            
            SELECTED CV (${resume?.title ?: "Primary Profile CV"}):
            ${resume?.contentMarkdown?.take(3000) ?: "Using verified candidate profile summary."}
            
            TARGET JOB:
            Title: ${job.title}
            Company: ${job.company}
            Location: ${job.location} (${job.workMode})
            Recruiter Email: ${job.recruiterEmail.ifBlank { "Portal submission" }}
            Description:
            ${job.description.take(3500)}
        """.trimIndent()

        val (jsonStr, modelUsed) = streamTextWithFallback(primaryAppPrepModel, fallbackAppPrepModel, prompt)
        val obj = JSONObject(jsonStr)
        return PreparedApplicationOutput(
            coverLetter = obj.optString("coverLetter"),
            emailSubject = obj.optString("emailSubject").ifBlank { "Application for ${job.title} - ${profile.fullName}" },
            emailBody = obj.optString("emailBody"),
            applicationAnswers = obj.optString("applicationAnswers"),
            verificationChecklist = obj.optStringList("verificationChecklist"),
            verificationPassed = obj.optBoolean("verificationPassed", true),
            suggestedFollowUpDate = obj.optString("suggestedFollowUpDate").ifBlank { "In 7 days" },
            modelUsed = modelUsed
        )
    }

    // --- AGENT 6 STANDALONE: CUSTOM COVER LETTER ---

    suspend fun generateStandaloneCoverLetter(
        profile: CandidateProfile,
        company: String,
        role: String,
        jobDescription: String,
        tone: String
    ): Pair<String, String> {
        val prompt = """
            [Agent 6: Cover Letter Agent]
            Write a $tone, ATS-clean cover letter for $role at $company.
            Use ONLY verified facts from the candidate profile. Do not invent achievements.
            
            CANDIDATE PROFILE:
            ${serializeProfileForPrompt(profile)}
            
            JOB DESCRIPTION:
            ${jobDescription.take(4000)}
        """.trimIndent()
        return streamTextWithFallback(primaryTextModel, fallbackTextModel, prompt)
    }

    // --- AGENT 9: FOLLOW-UP, INTERVIEW PREP & SKILL GAP ANALYZER ---

    suspend fun generateFollowUpMessage(
        profile: CandidateProfile,
        application: JobApplication,
        messageType: String
    ): Pair<String, String> {
        val prompt = """
            [Agent 9: Application Tracking & Follow-Up Agent]
            Draft a polite, concise "$messageType" message ready for the user to review before sending.
            Include Subject line and Body. Ground strictly in verified details below.
            
            Candidate: ${profile.fullName} (${profile.currentDesignation})
            Company: ${application.company}
            Position: ${application.position}
            Current Status: ${application.status}
            Submitted Date: ${application.submittedAtLabel.ifBlank { "Recently" }}
            Interview Details: ${application.interviewDetails.ifBlank { "None noted" }}
            Notes: ${application.notes.ifBlank { "None" }}
        """.trimIndent()
        return streamTextWithFallback(primaryTextModel, fallbackTextModel, prompt)
    }

    suspend fun generateInterviewPrep(
        profile: CandidateProfile,
        role: String,
        company: String,
        jobDescription: String
    ): Pair<String, String> {
        val prompt = """
            [Agent 9: Interview Preparation Specialist]
            Generate 8 likely technical, behavioral, and role-specific interview questions for $role at $company.
            For each question, provide a concise STAR-structured sample answer grounded STRICTLY in the candidate's REAL experience and projects below. Never invent projects or metrics.
            Also include 3 smart questions the candidate can ask the interviewer.
            
            VERIFIED CANDIDATE PROFILE:
            ${serializeProfileForPrompt(profile)}
            
            JOB DESCRIPTION:
            ${jobDescription.take(4000)}
        """.trimIndent()
        return streamTextWithFallback(primaryTextModel, fallbackTextModel, prompt)
    }

    suspend fun analyzeSkillGaps(
        profile: CandidateProfile,
        jobs: List<JobListing>
    ): Pair<String, String> {
        val missingPool = jobs.flatMap { it.missingSkills }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(15)
        val requiredPool = jobs.flatMap { it.requiredSkills }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(20)

        val prompt = """
            [Agent 5 & 10: Skill Gap Analyzer]
            Compare the candidate's verified skills against the target market job requirements below.
            Output:
            1. Top Priority Skill Gaps (ranked by market impact)
            2. 30-60-90 Day Practical Learning Plan with concrete official documentation / free & reputable learning resources
            3. Portfolio Project Ideas that truthfully extend the candidate's existing strengths
            
            Candidate Verified Skills: ${profile.allSkills().joinToString(", ")}
            Current Role: ${profile.currentDesignation} (${profile.totalExperienceYears} yrs)
            Frequently Missing Skills Across Saved Jobs: ${missingPool.joinToString { "${it.key} (${it.value}x)" }}
            Most Requested Market Skills: ${requiredPool.joinToString { "${it.key} (${it.value}x)" }}
        """.trimIndent()
        return streamTextWithFallback(primaryTextModel, fallbackTextModel, prompt)
    }

    // --- AGENT 10: FINAL DECISION AGENT (EXECUTIVE DASHBOARD RECOMMENDATIONS) ---

    suspend fun generateExecutiveBriefing(
        profile: CandidateProfile?,
        jobs: List<JobListing>,
        applications: List<JobApplication>,
        resumes: List<GeneratedResume>
    ): Pair<String, String> {
        val topJobs = jobs.sortedByDescending { it.matchScore }.take(5)
            .joinToString("\n") { "- ${it.title} at ${it.company}: ${it.matchScore}% (${it.matchCategory}), scam=${it.scamRiskLevel}" }
        val awaiting = applications.count { it.status == "AWAITING_APPROVAL" }
        val submitted = applications.count { it.status == "SUBMITTED" || it.status == "ACKNOWLEDGMENT_RECEIVED" }
        val interviews = applications.count { it.status == "INTERVIEW_SCHEDULED" }

        val prompt = """
            [Agent 10: Final Decision Agent]
            Synthesize the candidate's current job hunt pipeline into 4 concise, high-impact executive action steps.
            Remind the user where human review is needed and never guarantee outcomes.
            
            Profile completeness: ${profile?.completenessPercent() ?: 0}% (${profile?.currentDesignation.orEmpty()})
            Saved CVs: ${resumes.size}
            Discovered Jobs: ${jobs.size}
            Awaiting User Approval: $awaiting | Submitted: $submitted | Interviews: $interviews
            Top Ranked Matches:
            ${topJobs.ifBlank { "No jobs scored yet." }}
        """.trimIndent()
        return streamTextWithFallback(primaryTextModel, fallbackTextModel, prompt)
    }

    // --- HELPERS ---

    private fun serializeProfileForPrompt(p: CandidateProfile): String = buildString {
        appendLine("Name: ${p.fullName}")
        appendLine("Contact: ${p.email} | ${p.mobile} | Location: ${p.currentLocation}")
        if (p.linkedinUrl.isNotBlank()) appendLine("LinkedIn: ${p.linkedinUrl}")
        if (p.githubUrl.isNotBlank()) appendLine("GitHub: ${p.githubUrl}")
        appendLine("Current Role: ${p.currentDesignation} at ${p.currentEmployer}")
        appendLine("Experience: ${p.totalExperienceYears} yrs total, ${p.relevantExperienceYears} yrs relevant")
        appendLine("Compensation: Current=${p.currentSalary}, Expected=${p.expectedSalary}, Notice=${p.noticePeriod}")
        appendLine("Preferences: ${p.employmentType}, ${p.workModePreference}, Locations=${p.preferredLocations.joinToString()}, Relocate=${p.willingToRelocate}")
        if (p.careerObjective.isNotBlank()) appendLine("Objective: ${p.careerObjective}")
        if (p.professionalSummary.isNotBlank()) appendLine("Summary: ${p.professionalSummary}")
        appendLine("Skills: ${p.allSkills().joinToString(", ")}")
        if (p.languages.isNotEmpty()) appendLine("Languages: ${p.languages.joinToString(", ")}")
        if (p.certifications.isNotEmpty()) appendLine("Certifications: ${p.certifications.joinToString(", ")}")
        if (p.projects.isNotEmpty()) appendLine("Projects: ${p.projects.joinToString(" | ")}")
        if (p.awards.isNotEmpty()) appendLine("Awards: ${p.awards.joinToString(", ")}")
        if (p.educationList.isNotEmpty()) {
            appendLine("Education:")
            p.educationList.forEach {
                appendLine("  - ${it.degree} ${it.specialization} at ${it.institution} (${it.passingYear}, ${it.score})")
            }
        }
        if (p.workExperienceList.isNotEmpty()) {
            appendLine("Work Experience:")
            p.workExperienceList.forEach {
                appendLine("  - ${it.designation} @ ${it.company} (${it.startDate} - ${if (it.currentRole) "Present" else it.endDate})")
                if (it.responsibilities.isNotBlank()) appendLine("    Responsibilities: ${it.responsibilities}")
                if (it.achievements.isNotBlank()) appendLine("    Achievements: ${it.achievements}")
                if (it.quantifiableImpact.isNotBlank()) appendLine("    Impact: ${it.quantifiableImpact}")
                if (it.technologies.isNotBlank()) appendLine("    Tech: ${it.technologies}")
            }
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }
}
