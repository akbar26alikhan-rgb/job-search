package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.CareerRepository
import com.example.security.configureAppCheck
import com.example.security.signOutUser
import com.example.ui.components.AiStatusBanner
import com.example.ui.screens.AgentActivityScreen
import com.example.ui.screens.AiCareerToolsScreen
import com.example.ui.screens.ApprovalQueueScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.JobSearchScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ResumeBuilderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrackerScreen
import com.example.ui.theme.AIJobHunterTheme
import com.example.util.AppStrings
import com.example.viewmodel.CareerViewModel
import com.example.viewmodel.DataUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            AppRoot()
        }
    }
}

private data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AIJobHunterTheme(themeMode = "DARK") {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedCareerApp(currentUserId = uid)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedCareerApp(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: CareerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer { CareerViewModel(CareerRepository(context.applicationContext)) }
        }
    )

    val settings by vm.settingsState.collectAsStateWithLifecycle()
    val profilesState by vm.profilesState.collectAsStateWithLifecycle()
    val resumesState by vm.resumesState.collectAsStateWithLifecycle()
    val jobsState by vm.jobsState.collectAsStateWithLifecycle()
    val applicationsState by vm.applicationsState.collectAsStateWithLifecycle()
    val searchProfilesState by vm.searchProfilesState.collectAsStateWithLifecycle()
    val agentLogsState by vm.agentLogsState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val activeProfile by vm.activeProfile.collectAsStateWithLifecycle()
    val analytics by vm.analytics.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val portalLinks by vm.portalLinks.collectAsStateWithLifecycle()
    val executiveBriefing by vm.executiveBriefing.collectAsStateWithLifecycle()
    val coverLetterDraft by vm.coverLetterDraft.collectAsStateWithLifecycle()
    val interviewPrepOutput by vm.interviewPrepOutput.collectAsStateWithLifecycle()
    val skillGapOutput by vm.skillGapOutput.collectAsStateWithLifecycle()
    val followUpOutput by vm.followUpOutput.collectAsStateWithLifecycle()
    val connectionTestStatus by vm.connectionTestStatus.collectAsStateWithLifecycle()

    val profiles = (profilesState as? DataUiState.Success)?.data.orEmpty()
    val resumes = (resumesState as? DataUiState.Success)?.data.orEmpty()
    val jobs = (jobsState as? DataUiState.Success)?.data.orEmpty()
    val applications = (applicationsState as? DataUiState.Success)?.data.orEmpty()
    val searchProfiles = (searchProfilesState as? DataUiState.Success)?.data.orEmpty()
    val agentLogs = (agentLogsState as? DataUiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? DataUiState.Success)?.data.orEmpty()
    val unreadNotifs = notifications.count { !it.readFlag }

    val copy = remember(settings.languageCode) { AppStrings.forLanguage(settings.languageCode) }

    // All 12 Main Navigation Sections
    val allDestinations = listOf(
        NavDestination("dashboard", copy.dashboard, Icons.Filled.Dashboard),
        NavDestination("profile", copy.profile, Icons.Filled.Person),
        NavDestination("resume_builder", copy.resumeBuilder, Icons.Filled.Description),
        NavDestination("job_search", copy.jobSearch, Icons.Filled.Search),
        NavDestination("recommended_jobs", copy.recommended, Icons.Filled.Star),
        NavDestination("approval_queue", copy.approvalQueue, Icons.Filled.Gavel, analytics.awaitingApprovalCount),
        NavDestination("tracker", copy.tracker, Icons.Filled.TrackChanges),
        NavDestination("cover_letters", copy.coverLetters, Icons.Filled.MailOutline),
        NavDestination("interview_assistant", copy.interviewAssistant, Icons.Filled.RecordVoiceOver),
        NavDestination("notifications", copy.notifications, Icons.Filled.Notifications, unreadNotifs),
        NavDestination("agent_activity", copy.agentActivity, Icons.Filled.AutoAwesome),
        NavDestination("settings", copy.settings, Icons.Filled.Settings)
    )

    val primaryBottomRoutes = listOf("dashboard", "job_search", "resume_builder", "approval_queue", "tracker")
    var currentRoute by remember { mutableStateOf("dashboard") }
    var aiToolsInitialTab by remember { mutableStateOf(0) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    BackHandler(enabled = currentRoute != "dashboard") {
        currentRoute = "dashboard"
    }

    val activeTitle = allDestinations.firstOrNull { it.route == currentRoute }?.label ?: copy.appTitle

    AIJobHunterTheme(themeMode = settings.themeMode) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = copy.appTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Text(
                            text = Firebase.auth.currentUser?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))
                        allDestinations.forEach { dest ->
                            NavigationDrawerItem(
                                selected = currentRoute == dest.route,
                                onClick = {
                                    currentRoute = dest.route
                                    if (dest.route == "cover_letters") aiToolsInitialTab = 0
                                    if (dest.route == "interview_assistant") aiToolsInitialTab = 1
                                    scope.launch { drawerState.close() }
                                },
                                icon = {
                                    if (dest.badgeCount > 0) {
                                        BadgedBox(badge = { Badge { Text("${dest.badgeCount}") } }) {
                                            Icon(dest.icon, contentDescription = dest.label)
                                        }
                                    } else {
                                        Icon(dest.icon, contentDescription = dest.label)
                                    }
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("drawer_nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 720.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            Spacer(Modifier.height(12.dp))
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Filled.Menu, contentDescription = "Open full navigation menu")
                            }
                            Spacer(Modifier.height(8.dp))
                            allDestinations.filter { it.route in primaryBottomRoutes || it.route == "profile" || it.route == "settings" }.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { currentRoute = dest.route },
                                    icon = {
                                        if (dest.badgeCount > 0) {
                                            BadgedBox(badge = { Badge { Text("${dest.badgeCount}") } }) {
                                                Icon(dest.icon, contentDescription = dest.label)
                                            }
                                        } else {
                                            Icon(dest.icon, contentDescription = dest.label)
                                        }
                                    },
                                    label = { Text(dest.label.take(10), maxLines = 1) }
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        topBar = {
                            TopAppBar(
                                title = { Text(activeTitle, style = MaterialTheme.typography.titleLarge) },
                                navigationIcon = {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_drawer_button")
                                    ) {
                                        Icon(Icons.Filled.Menu, contentDescription = "Open navigation drawer")
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { currentRoute = "notifications" },
                                        modifier = Modifier.testTag("top_notifications_button")
                                    ) {
                                        if (unreadNotifs > 0) {
                                            BadgedBox(badge = { Badge { Text("$unreadNotifs") } }) {
                                                Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                                            }
                                        } else {
                                            Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                                        }
                                    }
                                    IconButton(
                                        onClick = { currentRoute = "settings" },
                                        modifier = Modifier.testTag("top_settings_button")
                                    ) {
                                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background
                                )
                            )
                        },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    windowInsets = WindowInsets.navigationBars,
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    allDestinations.filter { it.route in primaryBottomRoutes }.forEach { dest ->
                                        NavigationBarItem(
                                            selected = currentRoute == dest.route,
                                            onClick = { currentRoute = dest.route },
                                            icon = {
                                                if (dest.badgeCount > 0) {
                                                    BadgedBox(badge = { Badge { Text("${dest.badgeCount}") } }) {
                                                        Icon(dest.icon, contentDescription = dest.label)
                                                    }
                                                } else {
                                                    Icon(dest.icon, contentDescription = dest.label)
                                                }
                                            },
                                            label = {
                                                Text(
                                                    when (dest.route) {
                                                        "job_search" -> "Jobs"
                                                        "resume_builder" -> "CV"
                                                        "approval_queue" -> "Queue"
                                                        "tracker" -> "Track"
                                                        else -> "Home"
                                                    },
                                                    maxLines = 1
                                                )
                                            },
                                            modifier = Modifier.testTag("bottom_nav_${dest.route}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 840.dp)
                                        .fillMaxSize()
                                ) {
                                    AiStatusBanner(
                                        aiState = aiState,
                                        onDismiss = { vm.clearBannerMessages() }
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        when (currentRoute) {
                                            "dashboard" -> DashboardScreen(
                                                activeProfile = activeProfile,
                                                analytics = analytics,
                                                jobs = jobs,
                                                applications = applications,
                                                agentLogs = agentLogs,
                                                settings = settings,
                                                executiveBriefing = executiveBriefing,
                                                copy = copy,
                                                aiBusy = aiState.busy,
                                                onRefreshBriefing = { vm.generateDashboardBriefing() },
                                                onNavigate = { route -> currentRoute = route }
                                            )
                                            "profile" -> ProfileScreen(
                                                profiles = profiles,
                                                activeProfile = activeProfile,
                                                viewModel = vm,
                                                aiBusy = aiState.busy
                                            )
                                            "resume_builder" -> ResumeBuilderScreen(
                                                resumes = resumes,
                                                jobs = jobs,
                                                viewModel = vm,
                                                aiBusy = aiState.busy
                                            )
                                            "job_search" -> JobSearchScreen(
                                                initialTab = 0,
                                                activeProfile = activeProfile,
                                                jobs = jobs,
                                                resumes = resumes,
                                                searchProfiles = searchProfiles,
                                                portalLinks = portalLinks,
                                                viewModel = vm,
                                                aiBusy = aiState.busy,
                                                onNavigateToQueue = { currentRoute = "approval_queue" }
                                            )
                                            "recommended_jobs" -> JobSearchScreen(
                                                initialTab = 1,
                                                activeProfile = activeProfile,
                                                jobs = jobs,
                                                resumes = resumes,
                                                searchProfiles = searchProfiles,
                                                portalLinks = portalLinks,
                                                viewModel = vm,
                                                aiBusy = aiState.busy,
                                                onNavigateToQueue = { currentRoute = "approval_queue" }
                                            )
                                            "approval_queue" -> ApprovalQueueScreen(
                                                applications = applications,
                                                resumes = resumes,
                                                copy = copy,
                                                viewModel = vm,
                                                onNavigateToJobs = { currentRoute = "recommended_jobs" }
                                            )
                                            "tracker" -> TrackerScreen(
                                                applications = applications,
                                                analytics = analytics,
                                                viewModel = vm,
                                                onNavigateToFollowUp = {
                                                    aiToolsInitialTab = 2
                                                    currentRoute = "interview_assistant"
                                                }
                                            )
                                            "cover_letters" -> AiCareerToolsScreen(
                                                initialTab = 0,
                                                jobs = jobs,
                                                applications = applications,
                                                coverLetterDraft = coverLetterDraft,
                                                interviewPrepOutput = interviewPrepOutput,
                                                followUpOutput = followUpOutput,
                                                skillGapOutput = skillGapOutput,
                                                viewModel = vm,
                                                aiBusy = aiState.busy
                                            )
                                            "interview_assistant" -> AiCareerToolsScreen(
                                                initialTab = aiToolsInitialTab,
                                                jobs = jobs,
                                                applications = applications,
                                                coverLetterDraft = coverLetterDraft,
                                                interviewPrepOutput = interviewPrepOutput,
                                                followUpOutput = followUpOutput,
                                                skillGapOutput = skillGapOutput,
                                                viewModel = vm,
                                                aiBusy = aiState.busy
                                            )
                                            "notifications" -> NotificationsScreen(
                                                notifications = notifications,
                                                viewModel = vm
                                            )
                                            "agent_activity" -> AgentActivityScreen(
                                                logs = agentLogs
                                            )
                                            "settings" -> SettingsScreen(
                                                settings = settings,
                                                connectionTestStatus = connectionTestStatus,
                                                viewModel = vm,
                                                onSignOut = { signOutUser(credentialManager, scope) }
                                            )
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
