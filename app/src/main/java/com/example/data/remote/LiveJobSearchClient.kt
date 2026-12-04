package com.example.data.remote

import android.net.Uri
import android.util.Log
import com.example.data.model.JobListing
import com.example.data.model.MatchCategory
import com.example.data.model.ScamRiskLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class PortalDeepLink(
    val sourceName: String,
    val url: String,
    val badge: String
)

data class LiveSearchResponse(
    val jobs: List<JobListing>,
    val sourcesQueried: List<String>,
    val portalLinks: List<PortalDeepLink>,
    val warningNote: String? = null
)

enum class IndiaRegionTier(val label: String, val priority: Int) {
    MUMBAI_MMR("Mumbai & MMR", 0),
    MAHARASHTRA("Maharashtra", 1),
    INDIA_OTHER("India", 2),
    INDIA_REMOTE("India-Eligible Remote", 3),
    GLOBAL_OTHER("Outside India", 4)
}

data class IndiaLocationPreset(
    val label: String,
    val queryValue: String,
    val portalCity: String,
    val cities: List<String>
)

object IndiaRegionHelper {
    const val DEFAULT_LOCATION = "Mumbai, Navi Mumbai, Thane, Pune, Maharashtra, India"

    val MUMBAI_MMR_KEYWORDS = listOf(
        "mumbai", "bombay", "navi mumbai", "thane", "kalyan", "dombivli", "dombivali",
        "vasai", "virar", "mira-bhayandar", "mira bhayandar", "mira road", "panvel",
        "bhiwandi", "ulhasnagar", "ambernath", "badlapur", "palghar", "raigad",
        "powai", "andheri", "bkc", "bandra", "lower parel", "goregaon", "malad",
        "airoli", "vashi", "belapur", "ghansoli", "kharghar", "borivali", "dadar",
        "worli", "chembur", "kandivali", "mulund", "vikhroli", "ghatkopar", "santacruz",
        "mahape", "nerul", "seawoods", "rabale", "mmr"
    )

    val MAHARASHTRA_KEYWORDS = listOf(
        "maharashtra", "pune", "pimpri", "chinchwad", "hinjawadi", "hinjewadi",
        "kharadi", "magarpatta", "wakad", "baner", "nashik", "nagpur",
        "sambhajinagar", "aurangabad", "kolhapur", "solapur", "satara", "sangli",
        "ahmednagar", "ahilyanagar", "jalgaon", "amravati", "lonavala", "alibag",
        "ratnagiri", "nanded", "akola", "latur", "dhule"
    )

    val INDIA_OTHER_KEYWORDS = listOf(
        "india", "bengaluru", "bangalore", "hyderabad", "delhi", "ncr", "gurugram",
        "gurgaon", "noida", "faridabad", "ghaziabad", "chennai", "kolkata",
        "ahmedabad", "gandhinagar", "surat", "vadodara", "jaipur", "indore", "kochi",
        "coimbatore", "chandigarh", "mohali", "thiruvananthapuram", "trivandrum",
        "visakhapatnam", "vizag", "bhubaneswar", "lucknow", "bhopal", "mysuru",
        "mysore", "mangalore", "goa", "panaji", "guwahati", "patna", "ranchi"
    )

    private val NON_INDIA_RESTRICTIONS = listOf(
        "usa only", "us only", "united states only", "u.s. only", "north america only",
        "europe only", "eu only", "uk only", "united kingdom only", "canada only",
        "germany only", "latam only", "latin america only", "emea only",
        "australia only", "berlin", "munich", "hamburg", "frankfurt", "stuttgart",
        "cologne", "dusseldorf", "düsseldorf", "leipzig", "dresden", "hannover",
        "london", "manchester", "new york", "san francisco", "austin", "seattle",
        "chicago", "boston", "los angeles", "toronto", "vancouver", "montreal",
        "amsterdam", "paris", "madrid", "barcelona", "dublin", "zurich", "sydney",
        "melbourne", "singapore only", "poland", "spain", "france", "netherlands",
        "germany", "austria", "switzerland", "united states", "united kingdom", "canada"
    )

    private val INDIA_ELIGIBLE_REMOTE_KEYWORDS = listOf(
        "worldwide", "anywhere", "global", "apac", "asia", "india", "remote - global",
        "work from anywhere", "international", "all countries"
    )

    val QUICK_PRESETS: List<IndiaLocationPreset> = listOf(
        IndiaLocationPreset(
            label = "Mumbai & MMR",
            queryValue = "Mumbai, Navi Mumbai, Thane, Kalyan-Dombivli, Panvel",
            portalCity = "Mumbai",
            cities = listOf("Mumbai", "Navi Mumbai", "Thane", "Kalyan", "Dombivli", "Vasai", "Virar", "Panvel")
        ),
        IndiaLocationPreset(
            label = "Mumbai",
            queryValue = "Mumbai, Maharashtra, India",
            portalCity = "Mumbai",
            cities = listOf("Mumbai")
        ),
        IndiaLocationPreset(
            label = "Navi Mumbai",
            queryValue = "Navi Mumbai, Maharashtra, India",
            portalCity = "Navi Mumbai",
            cities = listOf("Navi Mumbai", "Vashi", "Airoli", "Belapur", "Panvel")
        ),
        IndiaLocationPreset(
            label = "Thane",
            queryValue = "Thane, Maharashtra, India",
            portalCity = "Thane",
            cities = listOf("Thane", "Kalyan", "Dombivli", "Mira-Bhayandar")
        ),
        IndiaLocationPreset(
            label = "Pune",
            queryValue = "Pune, Maharashtra, India",
            portalCity = "Pune",
            cities = listOf("Pune", "Pimpri-Chinchwad", "Hinjawadi")
        ),
        IndiaLocationPreset(
            label = "Nashik",
            queryValue = "Nashik, Maharashtra, India",
            portalCity = "Nashik",
            cities = listOf("Nashik")
        ),
        IndiaLocationPreset(
            label = "Nagpur",
            queryValue = "Nagpur, Maharashtra, India",
            portalCity = "Nagpur",
            cities = listOf("Nagpur")
        ),
        IndiaLocationPreset(
            label = "All Maharashtra",
            queryValue = "Maharashtra, India",
            portalCity = "Maharashtra",
            cities = listOf("Mumbai", "Navi Mumbai", "Thane", "Pune", "Nashik", "Nagpur", "Maharashtra")
        ),
        IndiaLocationPreset(
            label = "Remote (India)",
            queryValue = "Remote, India",
            portalCity = "India",
            cities = listOf("India", "Remote")
        ),
        IndiaLocationPreset(
            label = "All India",
            queryValue = "India",
            portalCity = "India",
            cities = listOf("India")
        )
    )

    fun classifyLocation(location: String, workMode: String = ""): IndiaRegionTier {
        val loc = location.lowercase().trim()
        val mode = workMode.lowercase().trim()

        if (MUMBAI_MMR_KEYWORDS.any { it in loc }) return IndiaRegionTier.MUMBAI_MMR
        if (MAHARASHTRA_KEYWORDS.any { it in loc }) return IndiaRegionTier.MAHARASHTRA
        if (INDIA_OTHER_KEYWORDS.any { it in loc }) return IndiaRegionTier.INDIA_OTHER

        val explicitlyNonIndia = NON_INDIA_RESTRICTIONS.any { it in loc }
        if (explicitlyNonIndia) return IndiaRegionTier.GLOBAL_OTHER

        val isRemoteEligible = INDIA_ELIGIBLE_REMOTE_KEYWORDS.any { it in loc } ||
            loc.isBlank() ||
            loc == "remote" ||
            loc == "flexible" ||
            loc == "flexible / remote" ||
            (mode.contains("remote") && !explicitlyNonIndia && loc.length <= 24)

        return if (isRemoteEligible) IndiaRegionTier.INDIA_REMOTE else IndiaRegionTier.GLOBAL_OTHER
    }

    fun isIndiaEligible(location: String, workMode: String = ""): Boolean =
        classifyLocation(location, workMode) != IndiaRegionTier.GLOBAL_OTHER

    fun extractPrimaryCityForPortal(location: String): String {
        val loc = location.lowercase()
        return when {
            "navi mumbai" in loc -> "Navi Mumbai"
            "thane" in loc && "mumbai" !in loc -> "Thane"
            "mumbai" in loc || "kalyan" in loc || "panvel" in loc || "vasai" in loc -> "Mumbai"
            "pune" in loc || "pimpri" in loc -> "Pune"
            "nashik" in loc -> "Nashik"
            "nagpur" in loc -> "Nagpur"
            "maharashtra" in loc -> "Maharashtra"
            "bengaluru" in loc || "bangalore" in loc -> "Bengaluru"
            "hyderabad" in loc -> "Hyderabad"
            "delhi" in loc || "ncr" in loc || "gurugram" in loc || "noida" in loc -> "Delhi NCR"
            "chennai" in loc -> "Chennai"
            location.isNotBlank() -> location.split(",").first().trim().ifBlank { "Mumbai" }
            else -> "Mumbai"
        }
    }

    fun matchesSelectedCityPreference(jobLocation: String, preferredTokens: List<String>): Boolean {
        if (preferredTokens.isEmpty()) return false
        val loc = jobLocation.lowercase()
        return preferredTokens.any { token ->
            val t = token.lowercase().trim()
            t.length >= 3 && t in loc
        }
    }
}

class LiveJobSearchClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val emailRegex = Regex("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}")

    suspend fun searchLiveJobs(
        queryTitle: String,
        skills: String,
        location: String,
        workMode: String,
        profileId: String,
        indiaOnly: Boolean = true,
        preferredCities: List<String> = emptyList()
    ): LiveSearchResponse = withContext(Dispatchers.IO) {
        val searchTerm = listOf(queryTitle.trim(), skills.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "software engineer" }

        val effectiveLocation = location.trim().ifBlank {
            if (indiaOnly) IndiaRegionHelper.DEFAULT_LOCATION else "Remote"
        }
        val queryTokens = searchTerm.lowercase()
            .split(Regex("[,\\s/]+"))
            .filter { it.length >= 2 }
            .distinct()
        val preferredTokens = (
            preferredCities + effectiveLocation.split(",").map { it.trim() }
            ).filter { it.length >= 3 }.distinct()

        val discovered = mutableListOf<JobListing>()
        val sources = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // 1. The Muse Official Public Jobs API — explicitly target Mumbai, Pune & India first
        val museLocations = buildList {
            if (indiaOnly) {
                add("Mumbai, India")
                add("Pune, India")
                add("India")
            } else {
                add(effectiveLocation)
            }
        }.distinct()

        var museSucceeded = false
        for (museLoc in museLocations) {
            runCatching {
                val encodedLoc = URLEncoder.encode(museLoc, "UTF-8")
                val req = Request.Builder()
                    .url("https://www.themuse.com/api/public/jobs?page=1&location=$encodedLoc")
                    .header("User-Agent", "AIJobHunterAndroid/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        museSucceeded = true
                        val body = resp.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val arr = json.optJSONArray("results")
                        if (arr != null) {
                            var addedForCity = 0
                            for (i in 0 until arr.length()) {
                                if (addedForCity >= 8) break
                                val item = arr.getJSONObject(i)
                                val title = item.optString("name").trim()
                                val company = item.optJSONObject("company")?.optString("name").orEmpty().trim()
                                val rawDesc = stripHtml(item.optString("contents"))
                                val landingUrl = item.optJSONObject("refs")?.optString("landing_page").orEmpty()
                                val locsArr = item.optJSONArray("locations")
                                val locStr = buildList {
                                    if (locsArr != null) {
                                        for (l in 0 until minOf(locsArr.length(), 3)) {
                                            val name = locsArr.getJSONObject(l).optString("name").trim()
                                            if (name.isNotBlank()) add(name)
                                        }
                                    }
                                }.joinToString(" / ").ifBlank { museLoc }

                                val pubDate = item.optString("publication_date", "").take(10)
                                val haystack = "$title $company $rawDesc".lowercase()
                                val matchesTokens = queryTokens.isEmpty() || queryTokens.any { it in haystack }
                                val tier = IndiaRegionHelper.classifyLocation(locStr, workMode)
                                val isPreferredRegion = tier == IndiaRegionTier.MUMBAI_MMR || tier == IndiaRegionTier.MAHARASHTRA

                                if (title.isNotBlank() && company.isNotBlank() &&
                                    (!indiaOnly || tier != IndiaRegionTier.GLOBAL_OTHER) &&
                                    (matchesTokens || (isPreferredRegion && addedForCity < 3))
                                ) {
                                    discovered.add(
                                        JobListing(
                                            profileId = profileId,
                                            dedupeHash = buildDedupeHash(company, title, landingUrl),
                                            title = title.take(160),
                                            company = company.take(140),
                                            description = rawDesc.take(12000),
                                            salaryRange = "Not disclosed",
                                            location = locStr.take(140),
                                            workMode = if (locStr.contains("Remote", true)) "Remote" else "Hybrid / Onsite",
                                            employmentType = "Full-time",
                                            datePosted = pubDate,
                                            applicationUrl = landingUrl.take(500),
                                            recruiterEmail = extractPublicEmail(rawDesc),
                                            sourceSite = "The Muse (${museLoc.substringBefore(",")})",
                                            matchCategory = MatchCategory.UNSCORED.name,
                                            scamRiskLevel = ScamRiskLevel.UNKNOWN.name
                                        )
                                    )
                                    addedForCity++
                                }
                            }
                        }
                    }
                }
            }.onFailure { e ->
                Log.w("LiveJobSearch", "The Muse query ($museLoc) failed: ${e.message}")
            }
        }
        if (museSucceeded) sources.add("The Muse India API")

        // 2. Remotive Public API — strictly filter to India-eligible (India / Worldwide / APAC) when indiaOnly=true
        runCatching {
            val encoded = URLEncoder.encode(queryTitle.trim().ifBlank { searchTerm }, "UTF-8")
            val req = Request.Builder()
                .url("https://remotive.com/api/remote-jobs?search=$encoded&limit=25")
                .header("User-Agent", "AIJobHunterAndroid/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val arr = json.optJSONArray("jobs")
                    if (arr != null) {
                        sources.add("Remotive (India-Eligible)")
                        var added = 0
                        for (i in 0 until arr.length()) {
                            if (added >= 10) break
                            val item = arr.getJSONObject(i)
                            val title = item.optString("title").trim()
                            val company = item.optString("company_name").trim()
                            val rawDesc = stripHtml(item.optString("description"))
                            val url = item.optString("url")
                            val loc = item.optString("candidate_required_location", "Worldwide")
                            val salary = item.optString("salary", "")
                            val jobType = item.optString("job_type", "Full-time")
                            val pubDate = item.optString("publication_date", "").take(10)
                            val tagsArr = item.optJSONArray("tags")
                            val tags = buildList {
                                if (tagsArr != null) {
                                    for (t in 0 until minOf(tagsArr.length(), 15)) {
                                        add(tagsArr.optString(t))
                                    }
                                }
                            }
                            val eligible = !indiaOnly || IndiaRegionHelper.isIndiaEligible(loc, "Remote")
                            if (eligible && title.isNotBlank() && company.isNotBlank()) {
                                discovered.add(
                                    JobListing(
                                        profileId = profileId,
                                        dedupeHash = buildDedupeHash(company, title, url),
                                        title = title.take(160),
                                        company = company.take(140),
                                        description = rawDesc.take(12000),
                                        requiredSkills = tags,
                                        salaryRange = salary.ifBlank { "Not disclosed" }.take(120),
                                        location = loc.ifBlank { "Remote (India-Eligible)" }.take(140),
                                        workMode = "Remote",
                                        employmentType = jobType.replace("_", " ").take(60),
                                        datePosted = pubDate,
                                        applicationUrl = url.take(500),
                                        recruiterEmail = extractPublicEmail(rawDesc),
                                        sourceSite = "Remotive",
                                        matchCategory = MatchCategory.UNSCORED.name,
                                        scamRiskLevel = ScamRiskLevel.UNKNOWN.name
                                    )
                                )
                                added++
                            }
                        }
                    }
                } else {
                    warnings.add("Remotive returned HTTP ${resp.code}")
                }
            }
        }.onFailure { e ->
            Log.w("LiveJobSearch", "Remotive query failed: ${e.message}")
            warnings.add("Remotive unreachable")
        }

        // 3. Himalayas Official Public Jobs API — check locationRestrictions for India/Maharashtra/Worldwide
        runCatching {
            val req = Request.Builder()
                .url("https://himalayas.app/jobs/api?limit=30")
                .header("User-Agent", "AIJobHunterAndroid/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val arr = json.optJSONArray("jobs")
                    if (arr != null) {
                        sources.add("Himalayas API")
                        var added = 0
                        for (i in 0 until arr.length()) {
                            if (added >= 8) break
                            val item = arr.getJSONObject(i)
                            val title = item.optString("title").trim()
                            val company = item.optString("companyName").trim()
                            val rawDesc = stripHtml(item.optString("description"))
                            val url = item.optString("applicationLink").ifBlank { item.optString("guid") }
                            val restrictionsArr = item.optJSONArray("locationRestrictions")
                            val restrictions = buildList {
                                if (restrictionsArr != null) {
                                    for (r in 0 until restrictionsArr.length()) {
                                        val entry = restrictionsArr.optString(r).trim()
                                        if (entry.isNotBlank()) add(entry)
                                    }
                                }
                            }
                            val locStr = if (restrictions.isEmpty()) "Worldwide (India-Eligible)" else restrictions.joinToString(", ")
                            val catsArr = item.optJSONArray("categories")
                            val tags = buildList {
                                if (catsArr != null) {
                                    for (c in 0 until minOf(catsArr.length(), 10)) {
                                        add(catsArr.optString(c))
                                    }
                                }
                            }
                            val minSal = item.optInt("minSalary", 0)
                            val maxSal = item.optInt("maxSalary", 0)
                            val currency = item.optString("currency", "")
                            val salaryText = if (minSal > 0 && maxSal > 0) "$currency $minSal - $maxSal".trim() else "Not disclosed"

                            val haystack = "$title $company $rawDesc ${tags.joinToString(" ")}".lowercase()
                            val matchesQuery = queryTokens.isEmpty() || queryTokens.any { it in haystack }
                            val eligible = !indiaOnly || restrictions.isEmpty() ||
                                restrictions.any { IndiaRegionHelper.isIndiaEligible(it, "Remote") }

                            if (eligible && matchesQuery && title.isNotBlank() && company.isNotBlank()) {
                                discovered.add(
                                    JobListing(
                                        profileId = profileId,
                                        dedupeHash = buildDedupeHash(company, title, url),
                                        title = title.take(160),
                                        company = company.take(140),
                                        description = rawDesc.take(12000),
                                        requiredSkills = tags,
                                        salaryRange = salaryText.take(120),
                                        location = locStr.take(140),
                                        workMode = "Remote",
                                        employmentType = item.optString("employmentType", "Full-time").take(60),
                                        datePosted = "Recent",
                                        applicationUrl = url.take(500),
                                        recruiterEmail = extractPublicEmail(rawDesc),
                                        sourceSite = "Himalayas",
                                        matchCategory = MatchCategory.UNSCORED.name,
                                        scamRiskLevel = ScamRiskLevel.UNKNOWN.name
                                    )
                                )
                                added++
                            }
                        }
                    }
                }
            }
        }.onFailure { e ->
            Log.w("LiveJobSearch", "Himalayas query failed: ${e.message}")
        }

        // 4. Arbeitnow Official Public Job Board API — strictly India/Maharashtra/Worldwide when indiaOnly=true
        runCatching {
            val req = Request.Builder()
                .url("https://www.arbeitnow.com/api/job-board-api")
                .header("User-Agent", "AIJobHunterAndroid/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val arr = json.optJSONArray("data")
                    if (arr != null) {
                        sources.add("Arbeitnow API")
                        var added = 0
                        for (i in 0 until arr.length()) {
                            if (added >= 6) break
                            val item = arr.getJSONObject(i)
                            val title = item.optString("title").trim()
                            val company = item.optString("company_name").trim()
                            val rawDesc = stripHtml(item.optString("description"))
                            val loc = item.optString("location", "")
                            val isRemote = item.optBoolean("remote", false)
                            val url = item.optString("url", "")
                            val tagsArr = item.optJSONArray("tags")
                            val tags = buildList {
                                if (tagsArr != null) {
                                    for (t in 0 until minOf(tagsArr.length(), 15)) {
                                        add(tagsArr.optString(t))
                                    }
                                }
                            }
                            val haystack = "$title $company $rawDesc ${tags.joinToString(" ")}".lowercase()
                            val matchesQuery = queryTokens.isEmpty() || queryTokens.any { it in haystack }
                            val locEligible = if (indiaOnly) {
                                IndiaRegionHelper.isIndiaEligible(loc, if (isRemote) "Remote" else "Onsite")
                            } else {
                                true
                            }
                            if (matchesQuery && locEligible && title.isNotBlank() && company.isNotBlank()) {
                                discovered.add(
                                    JobListing(
                                        profileId = profileId,
                                        dedupeHash = buildDedupeHash(company, title, url),
                                        title = title.take(160),
                                        company = company.take(140),
                                        description = rawDesc.take(12000),
                                        requiredSkills = tags,
                                        salaryRange = "Not disclosed",
                                        location = loc.ifBlank { if (isRemote) "Remote" else "India" }.take(140),
                                        workMode = if (isRemote) "Remote" else "Onsite / Hybrid",
                                        employmentType = "Full-time",
                                        datePosted = "Recent",
                                        applicationUrl = url.take(500),
                                        recruiterEmail = extractPublicEmail(rawDesc),
                                        sourceSite = "Arbeitnow",
                                        matchCategory = MatchCategory.UNSCORED.name,
                                        scamRiskLevel = ScamRiskLevel.UNKNOWN.name
                                    )
                                )
                                added++
                            }
                        }
                    }
                }
            }
        }.onFailure { e ->
            Log.w("LiveJobSearch", "Arbeitnow query failed: ${e.message}")
        }

        // Deduplicate & prioritize Mumbai/MMR -> Maharashtra -> India -> India-Eligible Remote
        val uniqueJobs = discovered
            .distinctBy { it.dedupeHash }
            .sortedWith(
                compareBy<JobListing>(
                    { if (IndiaRegionHelper.matchesSelectedCityPreference(it.location, preferredTokens)) 0 else 1 },
                    { IndiaRegionHelper.classifyLocation(it.location, it.workMode).priority }
                )
            )

        // Official browser-assisted deep links tuned for India, Maharashtra, Mumbai & nearby cities
        val portalLinks = buildOfficialPortalLinks(
            title = queryTitle.ifBlank { searchTerm },
            location = effectiveLocation,
            indiaOnly = indiaOnly
        )

        LiveSearchResponse(
            jobs = uniqueJobs,
            sourcesQueried = sources,
            portalLinks = portalLinks,
            warningNote = if (warnings.isNotEmpty() && uniqueJobs.isEmpty()) warnings.joinToString("; ") else null
        )
    }

    fun buildOfficialPortalLinks(
        title: String,
        location: String,
        indiaOnly: Boolean = true
    ): List<PortalDeepLink> {
        val cleanTitle = title.trim().ifBlank { "Software Engineer" }
        val primaryCity = IndiaRegionHelper.extractPrimaryCityForPortal(location)
        val fullIndiaLoc = when {
            !indiaOnly && location.isNotBlank() -> location.trim()
            primaryCity.equals("India", ignoreCase = true) -> "India"
            primaryCity.equals("Maharashtra", ignoreCase = true) -> "Maharashtra, India"
            else -> "$primaryCity, Maharashtra, India"
        }

        val q = Uri.encode(cleanTitle)
        val locEncoded = Uri.encode(fullIndiaLoc)
        val cityEncoded = Uri.encode(primaryCity)
        val slug = cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "software-engineer" }
        val citySlug = primaryCity.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "mumbai" }

        return listOf(
            PortalDeepLink(
                sourceName = "Naukri ($primaryCity)",
                url = "https://www.naukri.com/$slug-jobs-in-$citySlug",
                badge = "India Top Portal"
            ),
            PortalDeepLink(
                sourceName = "LinkedIn India",
                url = "https://www.linkedin.com/jobs/search/?keywords=$q&location=$locEncoded",
                badge = primaryCity
            ),
            PortalDeepLink(
                sourceName = "Indeed India",
                url = "https://in.indeed.com/jobs?q=$q&l=$locEncoded",
                badge = "in.indeed.com"
            ),
            PortalDeepLink(
                sourceName = "Foundit.in",
                url = "https://www.foundit.in/srp/results?query=$q&locations=$cityEncoded",
                badge = "India Portal"
            ),
            PortalDeepLink(
                sourceName = "Instahyre",
                url = "https://www.instahyre.com/search-jobs/?q=$q&location=$cityEncoded",
                badge = "Tech India"
            ),
            PortalDeepLink(
                sourceName = "Hirist.tech",
                url = "https://www.hirist.tech/k/$slug-jobs-in-$citySlug.html",
                badge = "Tech Hiring"
            ),
            PortalDeepLink(
                sourceName = "Cutshort",
                url = "https://cutshort.io/jobs/$slug-jobs-in-$citySlug",
                badge = "India Startups"
            ),
            PortalDeepLink(
                sourceName = "TimesJobs",
                url = "https://www.timesjobs.com/candidate/job-search.html?searchType=personalizedSearch&txtKeywords=$q&txtLocation=$cityEncoded",
                badge = "India Portal"
            ),
            PortalDeepLink(
                sourceName = "Apna ($primaryCity)",
                url = "https://apna.co/jobs?text=$q&location=$cityEncoded",
                badge = "Local Hiring"
            ),
            PortalDeepLink(
                sourceName = "Internshala",
                url = "https://internshala.com/jobs/$slug-jobs-in-$citySlug/",
                badge = "Freshers & Tech"
            ),
            PortalDeepLink(
                sourceName = "Glassdoor India",
                url = "https://www.glassdoor.co.in/Job/jobs.htm?sc.keyword=$q",
                badge = "INR Salaries"
            ),
            PortalDeepLink(
                sourceName = "Google Jobs India",
                url = "https://www.google.co.in/search?q=$q+jobs+in+$locEncoded&ibp=htl;jobs",
                badge = "Aggregator"
            )
        )
    }

    suspend fun testOllamaConnection(endpoint: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val clean = endpoint.trim().trimEnd('/')
            require(clean.startsWith("http://") || clean.startsWith("https://")) {
                "Endpoint must start with http:// or https://"
            }
            val req = Request.Builder()
                .url("$clean/api/tags")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val models = json.optJSONArray("models")
                    val names = buildList {
                        if (models != null) {
                            for (i in 0 until minOf(models.length(), 8)) {
                                add(models.getJSONObject(i).optString("name"))
                            }
                        }
                    }
                    Result.success(
                        if (names.isEmpty()) "Connected to Ollama (no models installed yet)"
                        else "Connected! Local models: ${names.joinToString(", ")}"
                    )
                } else {
                    Result.failure(Exception("Ollama returned HTTP ${resp.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildDedupeHash(company: String, title: String, url: String): String {
        val raw = "${company.lowercase().trim()}|${title.lowercase().trim()}|${url.lowercase().trim().take(80)}"
        val hash = raw.hashCode().toUInt().toString(16)
        val prefix = "${company.lowercase()}_${title.lowercase()}"
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(60)
        return "${prefix}_$hash".take(120)
    }

    private fun extractPublicEmail(text: String): String {
        return emailRegex.find(text)?.value?.take(160).orEmpty()
    }

    private fun stripHtml(html: String): String {
        return html
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>|</li>|</div>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }
}
