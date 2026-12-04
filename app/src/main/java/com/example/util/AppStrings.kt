package com.example.util

data class LocalizedCopy(
    val appTitle: String,
    val dashboard: String,
    val profile: String,
    val resumeBuilder: String,
    val jobSearch: String,
    val recommended: String,
    val approvalQueue: String,
    val tracker: String,
    val coverLetters: String,
    val interviewAssistant: String,
    val notifications: String,
    val agentActivity: String,
    val settings: String,
    val humanControlBanner: String,
    val approveAndSubmit: String,
    val editApplication: String,
    val changeCv: String,
    val skipJob: String
)

object AppStrings {
    fun forLanguage(code: String): LocalizedCopy = when (code) {
        "hi" -> LocalizedCopy(
            appTitle = "एआई जॉब हंटर",
            dashboard = "डैशबोर्ड",
            profile = "उम्मीदवार प्रोफ़ाइल",
            resumeBuilder = "एआई सीवी बिल्डर",
            jobSearch = "एआई जॉब खोज",
            recommended = "अनुशंसित नौकरियाँ",
            approvalQueue = "अनुमोदन कतार",
            tracker = "आवेदन ट्रैकर",
            coverLetters = "कवर लेटर",
            interviewAssistant = "साक्षात्कार सहायक",
            notifications = "सूचनाएँ",
            agentActivity = "एआई एजेंट गतिविधि",
            settings = "सेटिंग्स",
            humanControlBanner = "अंतिम निर्णय आपका है — आपकी स्पष्ट स्वीकृति के बिना कोई आवेदन या ईमेल नहीं भेजा जाएगा।",
            approveAndSubmit = "स्वीकृत करें और भेजें",
            editApplication = "आवेदन संपादित करें",
            changeCv = "सीवी बदलें",
            skipJob = "नौकरी छोड़ें"
        )
        "mr" -> LocalizedCopy(
            appTitle = "एआय जॉब हंटर",
            dashboard = "डॅशबोर्ड",
            profile = "उमेदवार प्रोफाइल",
            resumeBuilder = "एआय सीव्ही बिल्डर",
            jobSearch = "एआय नोकरी शोध",
            recommended = "शिफारस केलेल्या नोकऱ्या",
            approvalQueue = "मंजुरी रांग",
            tracker = "अर्ज ट्रॅकर",
            coverLetters = "कव्हर लेटर",
            interviewAssistant = "मुलाखत सहाय्यक",
            notifications = "सूचना",
            agentActivity = "एआय एजंट क्रियाकलाप",
            settings = "सेटिंग्ज",
            humanControlBanner = "अंतिम निर्णय तुमचा आहे — तुमच्या स्पष्ट मंजुरीशिवाय कोणताही अर्ज किंवा ईमेल पाठवला जाणार नाही.",
            approveAndSubmit = "मंजूर करा आणि पाठवा",
            editApplication = "अर्ज संपादित करा",
            changeCv = "सीव्ही बदला",
            skipJob = "नोकरी वगळा"
        )
        else -> LocalizedCopy(
            appTitle = "AI Job Hunter",
            dashboard = "Dashboard",
            profile = "Candidate Profile",
            resumeBuilder = "Resume Builder",
            jobSearch = "AI Job Search",
            recommended = "Recommended Jobs",
            approvalQueue = "Approval Queue",
            tracker = "Application Tracker",
            coverLetters = "Cover Letters",
            interviewAssistant = "Interview & Follow-Up",
            notifications = "Notifications",
            agentActivity = "AI Agent Activity",
            settings = "Settings",
            humanControlBanner = "Candidate owns the final decision — no CV, application, or email is sent without your explicit approval.",
            approveAndSubmit = "Approve and Submit",
            editApplication = "Edit Application",
            changeCv = "Change CV",
            skipJob = "Skip Job"
        )
    }
}
