package co.tusome.cbe.di

import co.tusome.cbe.data.local.*
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.dashboard.DashboardViewModel
import co.tusome.cbe.ui.discussion.ThreadListViewModel
import co.tusome.cbe.ui.discussion.ThreadViewModel
import co.tusome.cbe.ui.exam.ExamResultViewModel
import co.tusome.cbe.ui.exam.ExamTakingViewModel
import co.tusome.cbe.ui.gamification.GamificationViewModel
import co.tusome.cbe.ui.onboarding.OnboardingViewModel
import co.tusome.cbe.ui.tutor.TutorViewModel
import org.koin.dsl.module

/**
 * TUTOR_BACKEND_BASE_URL and CONTENT_BASE_URL are supplied per-platform at app
 * startup — see each platform app's entry point. Never hardcode a real URL here.
 * They're deliberately separate: one is the live tutor/discussion/exam backend
 * (dynamic, needs auth), the other is the static, human-approved curriculum content
 * distribution point (see ContentSyncService's doc comment for the full reasoning).
 */
fun appModule(backendBaseUrl: String, contentBaseUrl: String) = module {
    single { TusomeApiClient(baseUrl = backendBaseUrl, engine = co.tusome.cbe.platform.platformHttpEngine()) }
    single { co.tusome.cbe.data.remote.ContentSyncService(contentBaseUrl, co.tusome.cbe.platform.platformHttpEngine(), get(), get()) }
    single { co.tusome.cbe.data.remote.AuthoredLessonSyncService(contentBaseUrl, co.tusome.cbe.platform.platformHttpEngine(), get()) }
    single { buildDatabase() }
    single { get<TusomeDatabase>().curriculumDao() }
    single { get<TusomeDatabase>().progressDao() }
    single { get<TusomeDatabase>().pathwaySelectionDao() }
    single { get<TusomeDatabase>().discussionCacheDao() }
    single { get<TusomeDatabase>().examResultDao() }
    single { get<TusomeDatabase>().gamificationDao() }
    single { get<TusomeDatabase>().authoredLessonDao() }
    single { get<TusomeDatabase>().lessonCompletionDao() }
    single { get<TusomeDatabase>().pendingSyncDao() }

    factory { TutorViewModel(get()) }
    factory { co.tusome.cbe.ui.practice.PracticeViewModel(get()) }
    factory { ThreadListViewModel(get(), get()) }
    factory { ThreadViewModel(get()) }
    factory { ExamTakingViewModel(get()) }
    factory { ExamResultViewModel(get()) }
    single { co.tusome.cbe.platform.SecureSessionStorage() }
    factory { OnboardingViewModel(get(), get(), get()) }
    factory { GamificationViewModel(get(), get()) }
    factory { DashboardViewModel(get()) }
    single { co.tusome.cbe.ui.gamification.CareerGuidanceService(contentBaseUrl, co.tusome.cbe.platform.platformHttpEngine()) }
    factory { co.tusome.cbe.ui.gamification.CareerGuidanceViewModel(get()) }
    factory { co.tusome.cbe.ui.teacher.SchemeOfWorkViewModel(get(), get()) }
    factory { co.tusome.cbe.ui.subscription.SubscriptionViewModel(get()) }
}
