const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_candidate_01";
const BOB_UID = "bob_candidate_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/profiles`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/profiles/prof_1`).set({
      userId: ALICE_UID,
      profileName: "Primary",
      fullName: "Alice Dev",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/applications`).get());
});

test("Cross-user PII isolation prevents Bob from reading or writing Alice's data", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}/profiles/prof_1`).set({
      userId: ALICE_UID,
      profileName: "Android Lead",
      fullName: "Alice Sharma",
      email: "alice@example.com",
      mobile: "+91-9999999999",
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}/profiles/prof_1`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/profiles`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/profiles/prof_1`).update({
      fullName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("CandidateProfile: FULL 48-field Kotlin create & update succeed; shadow fields, @DocumentId & future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const fullProfileMutable = {
    profileName: "Senior Kotlin Engineer",
    fullName: "Alice Sharma",
    email: "alice@example.com",
    mobile: "+91-9999999999",
    whatsapp: "+91-9999999999",
    currentLocation: "Pune, India",
    permanentAddress: "123 Tech Park, Pune",
    nationality: "Indian",
    linkedinUrl: "https://linkedin.com/in/alicesharma",
    githubUrl: "https://github.com/alicesharma",
    portfolioUrl: "https://alicesharma.dev",
    personalWebsite: "https://alicesharma.dev",
    photoUri: "content://media/picker/0/photo/123",
    currentDesignation: "Senior Android Engineer",
    currentEmployer: "Acme Tech",
    totalExperienceYears: 6.5,
    relevantExperienceYears: 5.0,
    currentSalary: "20 LPA",
    expectedSalary: "28 LPA",
    noticePeriod: "30 Days",
    employmentType: "Full-time",
    preferredLocations: ["Pune", "Bengaluru", "Remote"],
    workModePreference: "HYBRID",
    willingToRelocate: true,
    preferredIndustries: ["FinTech", "SaaS"],
    preferredCompanies: ["Google", "Atlassian"],
    careerObjective: "Build resilient mobile architectures.",
    professionalSummary: "6.5 years designing production Kotlin and Jetpack Compose apps.",
    educationList: [
      {
        qualification: "B.Tech",
        degree: "B.Tech",
        specialization: "Computer Science",
        institution: "COEP Pune",
        passingYear: "2019",
        score: "8.8 CGPA",
        certifications: "Associate Android Developer",
      },
    ],
    workExperienceList: [
      {
        company: "Acme Tech",
        designation: "Senior Android Engineer",
        startDate: "2022-01",
        endDate: "Present",
        currentRole: true,
        responsibilities: "Led Compose migration",
        achievements: "Reduced cold start by 35%",
        projects: "Consumer Banking App",
        technologies: "Kotlin, Compose, Coroutines",
        teamSize: "6",
        quantifiableImpact: "99.8% crash-free sessions",
      },
    ],
    technicalSkills: ["Android Architecture", "Clean Architecture"],
    programmingLanguages: ["Kotlin", "Java"],
    softwareTools: ["Android Studio", "Git"],
    frameworks: ["Jetpack Compose", "Coroutines"],
    softSkills: ["Communication", "Mentoring"],
    managementSkills: ["Sprint Planning"],
    industrySkills: ["FinTech Payments"],
    languages: ["English", "Marathi", "Hindi"],
    certifications: ["Google Associate Android Developer"],
    projects: ["AI Job Hunter"],
    awards: ["Employee of the Quarter"],
    publications: ["Compose Performance Guide"],
    volunteerExperience: ["GDG Mentor"],
    references: "Available on request",
    activeProfile: true,
    updatedAt: created,
  };

  // Full 48-field create
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profiles/prof_full_1`).set({
      userId: ALICE_UID,
      createdAt: created,
      ...fullProfileMutable,
    })
  );

  // Query matching repository observeProfiles()
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/profiles`).orderBy("createdAt", "desc").get()
  );

  // Full 46-field update (exact CareerRepository.saveProfile update payload)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profiles/prof_full_1`).update({
      ...fullProfileMutable,
      expectedSalary: "30 LPA",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profiles/prof_full_1`).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost/shadow field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profiles/prof_2`).set({
      userId: ALICE_UID,
      profileName: "Shadow",
      fullName: "Alice",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId "id" key inside document
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profiles/prof_3`).set({
      id: "prof_3",
      userId: ALICE_UID,
      profileName: "Bad ID",
      fullName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profiles/prof_4`).set({
      userId: ALICE_UID,
      profileName: "Future",
      fullName: "Alice",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("GeneratedResume & JobListing: FULL Kotlin-mirrored create & update payloads succeed and bounds enforce", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const fullResumeMutable = {
    title: "Android Architect CV v1",
    versionLabel: "v1.0",
    mode: "TECHNICAL",
    templateId: "MODERN_PROFESSIONAL",
    targetJobId: "job_1",
    targetJobTitle: "Senior Android Engineer @ Acme Corp",
    contentMarkdown: "# Alice Sharma\nSenior Android Engineer",
    atsScore: 86,
    keywordCoverage: "92% coverage",
    formattingIssues: ["None"],
    missingInfo: ["Portfolio link"],
    readabilityNote: "Clean ATS structure",
    skillsAlignmentNote: "Strong Kotlin alignment",
    recommendations: ["Quantify crash-free rate impact"],
    updatedAt: now,
  };

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/resumes/res_1`).set({
      userId: ALICE_UID,
      profileId: "prof_full_1",
      createdAt: now,
      ...fullResumeMutable,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/resumes/res_1`).update({
      ...fullResumeMutable,
      title: "Android Architect CV v2",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const fullJobMutable = {
    profileId: "prof_full_1",
    description: "Build Kotlin Compose apps at scale.",
    requiredSkills: ["Kotlin", "Compose"],
    preferredQualifications: ["Coroutines"],
    experienceRequired: "5+ years",
    salaryRange: "25-32 LPA",
    location: "Bengaluru",
    workMode: "Hybrid",
    employmentType: "Full-time",
    applicationUrl: "https://acme.example.com/jobs/1",
    recruiterEmail: "jobs@acme.example.com",
    matchScore: 88,
    matchCategory: "STRONG_MATCH",
    skillsScore: 90,
    experienceScore: 88,
    educationScore: 85,
    locationScore: 90,
    salaryScore: 84,
    industryScore: 89,
    matchSummary: "Strong fit for Android architecture.",
    missingSkills: ["GraphQL"],
    challenges: "Relocation to Bengaluru",
    recommendedToApply: true,
    scamRiskLevel: "LOW",
    scamWarnings: [],
    companyIntel: "Established SaaS product company.",
    salaryIntel: "Competitive market band.",
    expired: false,
    updatedAt: now,
  };

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/jobs/job_1`).set({
      userId: ALICE_UID,
      dedupeHash: "acme_senior_android",
      title: "Senior Android Engineer",
      company: "Acme Corp",
      companyWebsite: "https://acme.example.com",
      datePosted: "2026-12-01",
      applicationDeadline: "2026-12-31",
      sourceSite: "Remotive",
      createdAt: now,
      ...fullJobMutable,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/jobs/job_1`).update({
      ...fullJobMutable,
      matchScore: 92,
      matchCategory: "EXCELLENT_MATCH",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid score > 100 rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/jobs/job_bad`).set({
      userId: ALICE_UID,
      profileId: "prof_1",
      dedupeHash: "bad_score",
      title: "Engineer",
      company: "Acme",
      matchScore: 150,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("JobApplication: FULL payload create, human approval workflow and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/applications/app_1`).set({
      userId: ALICE_UID,
      profileId: "prof_full_1",
      jobId: "job_1",
      dedupeKey: "acme_senior_android",
      company: "Acme Corp",
      position: "Senior Android Engineer",
      jobSource: "Remotive",
      jobUrl: "https://acme.example.com/jobs/1",
      recruiterEmail: "jobs@acme.example.com",
      recruiterContact: "HR Team",
      applicationMethod: "EMAIL",
      applicationMode: "SUPERVISED",
      status: "AWAITING_APPROVAL",
      matchScore: 88,
      resumeId: "res_1",
      resumeTitle: "Android Architect CV v1",
      coverLetter: "Dear Hiring Manager...",
      emailSubject: "Application: Senior Android Engineer",
      emailBody: "Please find my tailored CV attached.",
      applicationAnswers: "Notice period: 30 days",
      verificationChecklist: ["Factual check passed", "No invented skills"],
      verificationPassed: true,
      approvedByUser: false,
      approvedAtLabel: "",
      submittedAtLabel: "",
      followUpDate: "2026-12-11",
      followUpDraft: "",
      interviewDetails: "",
      interviewPrepNotes: "",
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Approve and submit
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/applications/app_1`).update({
      status: "SUBMITTED",
      approvedByUser: true,
      approvedAtLabel: "2026-12-04 10:00",
      submittedAtLabel: "2026-12-04 10:00",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Move to terminal OFFER_ACCEPTED
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/applications/app_1`).update({
      status: "OFFER_ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Status regression out of terminal state must fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/applications/app_1`).update({
      status: "SUBMITTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Notes update in terminal state still allowed
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/applications/app_1`).update({
      notes: "Joining date confirmed!",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("AgentLog (append-only), Notifications, SearchProfiles, and Settings FULL payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // AgentLog is append-only (no update allowed)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/agent_logs/log_1`).set({
      userId: ALICE_UID,
      agentName: "Agent 5: Job Matching Agent",
      actionType: "AGENT_EXECUTION",
      summary: "Scored Senior Android Engineer at 88/100",
      status: "SUCCESS",
      relatedEntityId: "job_1",
      modelUsed: "gemini-4-hydrogen",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/agent_logs/log_1`).update({
      summary: "Tampered log",
    })
  );

  // Notifications
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/notifications/notif_1`).set({
      userId: ALICE_UID,
      title: "Strong Match Found",
      message: "Acme Corp matches 88% of your profile.",
      category: "MATCH_ALERT",
      relatedEntityId: "job_1",
      readFlag: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/notifications/notif_1`).update({
      readFlag: true,
    })
  );

  // Search Profile (full payload)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/search_profiles/sp_1`).set({
      userId: ALICE_UID,
      profileId: "prof_full_1",
      name: "Senior Android Remote",
      jobTitle: "Android Engineer",
      skills: ["Kotlin", "Compose"],
      industry: "FinTech",
      experienceYears: "5+",
      expectedSalary: "28 LPA",
      locations: ["Remote", "Pune"],
      employmentType: "Full-time",
      workMode: "Remote",
      preferredCompanies: "Google, Atlassian",
      frequency: "DAILY",
      enabled: true,
      lastRunLabel: "2026-12-04 10:00",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Settings (full payload create + update)
  const fullSettingsMutable = {
    applicationMode: "SUPERVISED",
    weightSkills: 30,
    weightExperience: 25,
    weightEducation: 10,
    weightLocation: 10,
    weightSalary: 10,
    weightIndustry: 15,
    languageCode: "en",
    themeMode: "DARK",
    aiConsentGranted: true,
    aiProvider: "FIREBASE_GEMINI",
    cvModel: "gemini-4-hydrogen",
    analysisModel: "gemini-4-hydrogen",
    writingModel: "gemini-3.5-flash-lite",
    ollamaEndpoint: "",
    temperature: 0.4,
    maxTokens: 4096,
    updatedAt: now,
  };

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).set({
      userId: ALICE_UID,
      createdAt: now,
      ...fullSettingsMutable,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).update({
      ...fullSettingsMutable,
      languageCode: "mr",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
