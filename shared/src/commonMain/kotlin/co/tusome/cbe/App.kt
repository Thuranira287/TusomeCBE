package co.tusome.cbe

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.tusome.cbe.di.appModule
import co.tusome.cbe.domain.model.SeniorSchoolCurriculum
import co.tusome.cbe.domain.model.SeniorSchoolPathway
import co.tusome.cbe.i18n.AppLanguage
import co.tusome.cbe.platform.BackPressHandler
import co.tusome.cbe.ui.admin.AdminDashboardScreen
import co.tusome.cbe.ui.auth.AuthScreen
import co.tusome.cbe.ui.curriculum.CurriculumViewerScreen
import co.tusome.cbe.ui.curriculum.AuthoredLessonScreen
import co.tusome.cbe.ui.dashboard.DashboardScreen
import co.tusome.cbe.ui.dashboard.GuardianLinkScreen
import co.tusome.cbe.ui.dashboard.GuardianRequestsScreen
import co.tusome.cbe.ui.discussion.ThreadListScreen
import co.tusome.cbe.ui.discussion.ThreadScreen
import co.tusome.cbe.ui.entry.WelcomeScreen
import co.tusome.cbe.ui.entry.AppLoadingScreen
import co.tusome.cbe.ui.exam.ExamResultScreen
import co.tusome.cbe.ui.exam.ExamTakingScreen
import co.tusome.cbe.ui.gamification.CareerGuidanceScreen
import co.tusome.cbe.ui.learner.LearnerHomeScreen
import co.tusome.cbe.ui.learner.LearnerProfileScreen
import co.tusome.cbe.ui.offline.OfflineDownloadsScreen
import co.tusome.cbe.ui.onboarding.OnboardingScreen
import co.tusome.cbe.ui.practice.PracticeScreen
import co.tusome.cbe.ui.subscription.PaywallSignal
import co.tusome.cbe.ui.subscription.SubscriptionScreen
import co.tusome.cbe.ui.teacher.TeacherDashboardScreen
import co.tusome.cbe.ui.teacher.ModerationQueueScreen
import co.tusome.cbe.ui.teacher.SchemeOfWorkScreen
import co.tusome.cbe.ui.theme.TusomeTheme
import co.tusome.cbe.ui.tutor.TutorScreen
import kotlinx.coroutines.launch
import org.koin.compose.KoinApplication

data class LearnerContext(
    val learnerProfileId: String,
    val grade: String,
    val pathway: String? = null,
    val electives: List<String> = emptyList(),
    val language: String = "en",
    val displayHandle: String = "Learner"
) {
    fun enrolledSubjects(): List<String> =
        if (SeniorSchoolCurriculum.isSeniorSchool(grade)) {
            val coreNames = pathway?.let { value ->
                runCatching { SeniorSchoolPathway.valueOf(value) }.getOrNull()
                    ?.let { SeniorSchoolCurriculum.coreSubjectsFor(it).map { subject -> subject.name } }
            } ?: listOf("English", "Kiswahili", "Community Service Learning")
            val electiveNames = electives.map { idOrName ->
                SeniorSchoolCurriculum.allSubjects().find { it.id == idOrName || it.name.equals(idOrName, ignoreCase = true) }?.name ?: idOrName
            }
            (coreNames + electiveNames).distinct()
        } else {
            emptyList()
        }

    fun appLanguage(): AppLanguage = if (language == "sw") AppLanguage.KISWAHILI else AppLanguage.ENGLISH
}

sealed class Screen {
    data object RoleSelect : Screen()
    data object LearnerAuth : Screen()
    data object Onboarding : Screen()
    data class Home(val ctx: LearnerContext) : Screen()
    data class Tutor(val ctx: LearnerContext) : Screen()
    data class SubjectHub(val ctx: LearnerContext, val subjectName: String) : Screen()
    data class AuthoredLessons(val ctx: LearnerContext, val learningArea: String) : Screen()
    data class Practice(val ctx: LearnerContext, val unitId: String) : Screen()
    data class DiscussionList(val ctx: LearnerContext) : Screen()
    data class Thread(val threadId: String, val grade: String) : Screen()
    data class ExamTaking(val ctx: LearnerContext, val term: String) : Screen()
    data class ExamResult(val examId: String, val grade: String, val term: String, val learnerProfileId: String) : Screen()
    data object GuardianAuth : Screen()
    data class GuardianLink(val guardianProfileId: String) : Screen()
    data class Dashboard(val guardianProfileId: String) : Screen()
    data class CareerGuidance(val ctx: LearnerContext) : Screen()
    data class GuardianRequests(val ctx: LearnerContext) : Screen()
    data class LearnerProfile(val ctx: LearnerContext) : Screen()
    data object TeacherHome : Screen()
    data object TeacherScheme : Screen()
    data class TeacherModeration(val grade: String) : Screen()
    data object TeacherAuth : Screen()
    data object AdminAuth : Screen()
    data object AdminDashboard : Screen()
    data object OfflineDownloads : Screen()
    data class Subscription(val payingForLearnerProfileId: String? = null) : Screen()
}

private enum class MainTab { HOME, TUTOR, DISCUSS, EXAM, CAREERS }

@Composable
fun App(backendBaseUrl: String, contentBaseUrl: String, onOpenExternalUrl: (String) -> Unit) {
    if (backendBaseUrl.isBlank()) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                ) {
                    Text(
                        "Backend URL Not Configured",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "TUTOR_BACKEND_BASE_URL is blank. To connect your phone or device to your PC backend:\n\n" +
                        "1. Find your PC's local network IP (e.g. http://192.168.1.50:8080) or use an ngrok tunnel (https://xxx.ngrok-free.app).\n" +
                        "2. Add `tutor.backend.base.url=http://192.168.1.50:8080` to `local.properties` in your project root.\n" +
                        "3. Rebuild and reinstall the APK on your phone.\n\n" +
                        "Note: Physical phones cannot reach `localhost:8080`. They require your PC's Wi-Fi IP and firewall permission on port 8080.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
        return
    }

    KoinApplication(application = { modules(appModule(backendBaseUrl, contentBaseUrl)) }) {
        var currentLanguage by remember { mutableStateOf(AppLanguage.ENGLISH) }
        TusomeTheme(language = currentLanguage) {
            val contentSync: co.tusome.cbe.data.remote.ContentSyncService = org.koin.compose.koinInject()
            val authoredLessonSync: co.tusome.cbe.data.remote.AuthoredLessonSyncService = org.koin.compose.koinInject()
            val apiClient: co.tusome.cbe.data.remote.TusomeApiClient = org.koin.compose.koinInject()
            val sessionStorage: co.tusome.cbe.platform.SecureSessionStorage = org.koin.compose.koinInject()
            val syncScope = rememberCoroutineScope()

            val backStack = remember { mutableStateListOf<Screen>(Screen.RoleSelect) }
            val currentScreen = backStack.lastOrNull() ?: Screen.RoleSelect

            BackPressHandler(enabled = backStack.size > 1) {
                backStack.removeAt(backStack.size - 1)
            }

            // Whenever any gated call anywhere hits a 402, jump to the subscription screen
            LaunchedEffect(Unit) {
                PaywallSignal.events.collect { backStack.add(Screen.Subscription()) }
            }
            var isRestoringSession by remember { mutableStateOf(true) }
            var restoredLearnerContext by remember { mutableStateOf<LearnerContext?>(null) }
            var lastLearnerContext by remember { mutableStateOf<LearnerContext?>(null) }

            LaunchedEffect(Unit) {
                val raw = sessionStorage.load()
                val payload = raw?.let { co.tusome.cbe.platform.SessionCodec.decode(it) }
                if (payload != null) {
                    apiClient.sessionToken = payload.sessionToken
                    val cachedContext = LearnerContext(
                        payload.learnerProfileId,
                        payload.grade,
                        payload.pathway,
                        payload.electives,
                        payload.language,
                        payload.displayHandle.ifBlank { "Learner" }
                    )
                    try {
                        val account = apiClient.getMe()
                        val profileId = account.learnerProfileId
                        val grade = account.grade
                        if (
                            account.role == "LEARNER" &&
                            !profileId.isNullOrBlank() &&
                            profileId == payload.learnerProfileId &&
                            !grade.isNullOrBlank()
                        ) {
                            val verifiedContext = LearnerContext(
                                learnerProfileId = profileId,
                                grade = grade,
                                pathway = account.pathway ?: payload.pathway,
                                electives = account.electiveSubjects,
                                language = account.language,
                                displayHandle = account.displayHandle.ifBlank { payload.displayHandle.ifBlank { "Learner" } }
                            )
                            restoredLearnerContext = verifiedContext
                            lastLearnerContext = verifiedContext
                        } else {
                            apiClient.logout()
                            sessionStorage.clear()
                        }
                    } catch (error: Exception) {
                        val unauthorized = (error as? io.ktor.client.plugins.ClientRequestException)
                            ?.response?.status?.value == 401
                        if (unauthorized) {
                            apiClient.logout()
                            sessionStorage.clear()
                        } else {
                            restoredLearnerContext = cachedContext
                            lastLearnerContext = cachedContext
                        }
                    }
                }
                isRestoringSession = false
            }

            LaunchedEffect(isRestoringSession, restoredLearnerContext) {
                if (!isRestoringSession && restoredLearnerContext != null) {
                    contentSync.syncIfNeeded(apiClient)
                    if (contentSync.status.value is co.tusome.cbe.data.remote.ContentSyncStatus.Complete) {
                        authoredLessonSync.sync()
                    }
                }
            }

            if (isRestoringSession) {
                AppLoadingScreen()
                return@TusomeTheme
            }

            when (val screen = currentScreen) {
                is Screen.RoleSelect -> WelcomeScreen(
                    resumedLearnerContext = restoredLearnerContext,
                    onResumeLearner = {
                        restoredLearnerContext?.let { ctx ->
                            lastLearnerContext = ctx
                            backStack.add(Screen.Home(ctx))
                        }
                    },
                    onNewLearner = { backStack.add(Screen.LearnerAuth) },
                    onTeacherSelected = { backStack.add(Screen.TeacherAuth) },
                    onGuardianSelected = { backStack.add(Screen.GuardianAuth) },
                    onAdminSelected = { backStack.add(Screen.AdminAuth) },
                    onLanguageChange = { lang -> currentLanguage = lang }
                )
                is Screen.LearnerAuth -> AuthScreen(
                    initialRole = "LEARNER",
                    onAuthenticated = { _, _ -> backStack.add(Screen.Onboarding) },
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) }
                )
                is Screen.TeacherAuth -> AuthScreen(
                    initialRole = "TEACHER",
                    onAuthenticated = { _, _ ->
                        syncScope.launch { contentSync.syncIfNeeded(apiClient) }
                        backStack.add(Screen.TeacherHome)
                    },
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) }
                )
                is Screen.GuardianAuth -> AuthScreen(
                    initialRole = "GUARDIAN",
                    onAuthenticated = { userId, _ -> backStack.add(Screen.GuardianLink(userId)) },
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) }
                )
                is Screen.AdminAuth -> AuthScreen(
                    initialRole = "ADMIN",
                    onAuthenticated = { _, _ ->
                        syncScope.launch { contentSync.syncIfNeeded(apiClient) }
                        backStack.add(Screen.AdminDashboard)
                    },
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) }
                )
                is Screen.AdminDashboard -> AdminDashboardScreen(
                    apiClient = apiClient,
                    onLogout = {
                        syncScope.launch {
                            try {
                                apiClient.logoutRemote()
                            } finally {
                                sessionStorage.clear()
                                restoredLearnerContext = null
                                lastLearnerContext = null
                                backStack.clear()
                                backStack.add(Screen.RoleSelect)
                            }
                        }
                    }
                )
                is Screen.TeacherHome -> TeacherDashboardScreen(
                    onSchemeOfWork = { backStack.add(Screen.TeacherScheme) },
                    onModerateGrade = { grade -> backStack.add(Screen.TeacherModeration(grade)) }
                )
                is Screen.TeacherScheme -> SchemeOfWorkScreen()
                is Screen.GuardianLink -> GuardianLinkScreen(screen.guardianProfileId) {
                    backStack.add(Screen.Dashboard(screen.guardianProfileId))
                }
                is Screen.Dashboard -> DashboardScreen(screen.guardianProfileId, onPayForLearner = { learnerId ->
                    backStack.add(Screen.Subscription(payingForLearnerProfileId = learnerId))
                })
                is Screen.TeacherModeration -> ModerationQueueScreen(screen.grade)
                is Screen.Onboarding -> OnboardingScreen { profileId, grade, pathway, electives, language, handle ->
                    val ctx = LearnerContext(profileId, grade, pathway, electives, language, handle.ifBlank { "Learner" })
                    lastLearnerContext = ctx
                    syncScope.launch {
                        contentSync.syncIfNeeded(apiClient)
                        if ((contentSync.status.value as? co.tusome.cbe.data.remote.ContentSyncStatus.Failed)?.accessDenied != true) {
                            authoredLessonSync.sync()
                        }
                    }
                    backStack.add(Screen.Home(ctx))
                }
                is Screen.Home -> MainShellWithNav(screen.ctx, MainTab.HOME, backStack)
                is Screen.Tutor -> MainShellWithNav(screen.ctx, MainTab.TUTOR, backStack)
                is Screen.SubjectHub -> CurriculumViewerScreen(
                    grade = screen.ctx.grade,
                    subject = screen.subjectName,
                    learnerProfileId = screen.ctx.learnerProfileId,
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                    onStartPractice = { unitId -> backStack.add(Screen.Practice(screen.ctx, unitId)) },
                    onAskAiTutor = { _ -> backStack.add(Screen.Tutor(screen.ctx)) },
                    onOpenAuthoredLessons = { backStack.add(Screen.AuthoredLessons(screen.ctx, screen.subjectName)) }
                )
                is Screen.AuthoredLessons -> AuthoredLessonScreen(
                    grade = screen.ctx.grade,
                    learningArea = screen.learningArea,
                    learnerProfileId = screen.ctx.learnerProfileId,
                    language = screen.ctx.language,
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) }
                )
                is Screen.Practice -> PracticeScreen(screen.unitId, screen.ctx.learnerProfileId) { _, _ ->
                    if (backStack.size > 1) backStack.removeAt(backStack.size - 1)
                }
                is Screen.GuardianRequests -> GuardianRequestsScreen(screen.ctx.learnerProfileId)
                is Screen.LearnerProfile -> LearnerProfileScreen(
                    ctx = screen.ctx,
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                    onLogout = {
                        syncScope.launch {
                            try {
                                apiClient.logoutRemote()
                            } finally {
                                sessionStorage.clear()
                                restoredLearnerContext = null
                                lastLearnerContext = null
                                backStack.clear()
                                backStack.add(Screen.RoleSelect)
                            }
                        }
                    }
                )
                is Screen.DiscussionList -> MainShellWithNav(screen.ctx, MainTab.DISCUSS, backStack)
                is Screen.ExamTaking -> MainShellWithNav(screen.ctx, MainTab.EXAM, backStack, examTerm = screen.term)
                is Screen.CareerGuidance -> MainShellWithNav(screen.ctx, MainTab.CAREERS, backStack)
                is Screen.Thread -> ThreadScreen(screen.threadId, screen.grade)
                is Screen.ExamResult -> ExamResultScreen(screen.examId, screen.grade, screen.term, onOpenExternalUrl, screen.learnerProfileId)
                is Screen.OfflineDownloads -> OfflineDownloadsScreen {
                    if (backStack.size > 1) backStack.removeAt(backStack.size - 1)
                }
                is Screen.Subscription -> SubscriptionScreen(
                    payingForLearnerProfileId = screen.payingForLearnerProfileId,
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) }
                )
            }
        }
    }
}

@Composable
private fun MainShellWithNav(ctx: LearnerContext, activeTab: MainTab, backStack: MutableList<Screen>, examTerm: String? = null) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            when (activeTab) {
                MainTab.HOME -> LearnerHomeScreen(
                    ctx = ctx,
                    onOpenTutor = { backStack.add(Screen.Tutor(ctx)) },
                    onOpenSubject = { subjectName -> backStack.add(Screen.SubjectHub(ctx, subjectName)) },
                    onOpenExam = { term -> backStack.add(Screen.ExamTaking(ctx, term)) },
                    onOpenCareers = { backStack.add(Screen.CareerGuidance(ctx)) },
                    onOpenOfflineDownloads = { backStack.add(Screen.OfflineDownloads) }
                )
                MainTab.TUTOR -> TutorScreen(ctx.learnerProfileId, ctx.grade, ctx.language) { unitId ->
                    backStack.add(Screen.Practice(ctx, unitId))
                }
                MainTab.DISCUSS -> ThreadListScreen(ctx.grade, ctx.enrolledSubjects()) { threadId ->
                    backStack.add(Screen.Thread(threadId, ctx.grade))
                }
                MainTab.EXAM -> {
                    val selectedTerm = examTerm ?: "Practice Assessment"
                    ExamTakingScreen(ctx.learnerProfileId, ctx.grade, term = selectedTerm) { examId ->
                        backStack.add(Screen.ExamResult(examId, ctx.grade, selectedTerm, ctx.learnerProfileId))
                    }
                }
                MainTab.CAREERS -> CareerGuidanceScreen(ctx.pathway, ctx.electives)
            }
        }
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp
        ) {
            NavigationBarItem(
                modifier = Modifier.weight(1f),
                selected = activeTab == MainTab.HOME,
                onClick = { backStack.add(Screen.Home(ctx)) },
                icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                label = { Text("Home", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)) },
                alwaysShowLabel = false
            )
            NavigationBarItem(
                modifier = Modifier.weight(1f),
                selected = activeTab == MainTab.TUTOR,
                onClick = { backStack.add(Screen.Tutor(ctx)) },
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "AI Tutor") },
                label = { Text("Tutor", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)) },
                alwaysShowLabel = false
            )
            NavigationBarItem(
                modifier = Modifier.weight(1f),
                selected = activeTab == MainTab.DISCUSS,
                onClick = { backStack.add(Screen.DiscussionList(ctx)) },
                icon = { Icon(Icons.Default.Forum, contentDescription = "Discussions") },
                label = { Text("Talk", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)) },
                alwaysShowLabel = false
            )
            NavigationBarItem(
                modifier = Modifier.weight(1f),
                selected = false,
                onClick = { backStack.add(Screen.LearnerProfile(ctx)) },
                icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                label = { Text("Profile", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)) },
                alwaysShowLabel = false
            )
            NavigationBarItem(
                modifier = Modifier.weight(1f),
                selected = false,
                onClick = { backStack.add(Screen.GuardianRequests(ctx)) },
                icon = { Icon(Icons.Default.FamilyRestroom, contentDescription = "Family") },
                label = { Text("Family", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)) },
                alwaysShowLabel = false
            )
            NavigationBarItem(
                modifier = Modifier.weight(1f),
                selected = false,
                onClick = { backStack.add(Screen.Subscription()) },
                icon = { Icon(Icons.Default.CreditCard, contentDescription = "Subscription") },
                label = { Text("Plan", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)) },
                alwaysShowLabel = false
            )
        }
    }
}
