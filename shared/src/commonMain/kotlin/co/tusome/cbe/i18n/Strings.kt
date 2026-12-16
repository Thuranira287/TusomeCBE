package co.tusome.cbe.i18n

/**
 * Bilingual English & Kiswahili string catalog for Tusome CBE UI chrome.
 * Official KICD curriculum unit content maintains its own `language` field.
 */
enum class AppLanguage(val code: String) { ENGLISH("en"), KISWAHILI("sw") }

object Strings {
    private val en = mapOf(
        // Brand & Entry
        "app_name" to "TUSOME CBE",
        "tagline" to "Learn. Explore. Practice. Grow.",
        "splash_checking_db" to "Checking local curriculum library...",
        "splash_checking_session" to "Restoring your session...",
        "splash_syncing" to "Checking for curriculum updates...",
        "splash_ready" to "Ready to learn",
        "welcome_title" to "Welcome to Tusome CBE",
        "welcome_subtitle" to "Kenyan Competency-Based Curriculum learning for Grades 2–12",
        "role_learner" to "I'm a learner",
        "role_learner_desc" to "Explore subjects, read lessons, practice, and learn with Tusome AI Tutor.",
        "role_teacher" to "I'm a teacher",
        "role_teacher_desc" to "Generate CBE schemes of work, review class progress, and moderate discussions.",
        "role_guardian" to "I'm a parent/guardian",
        "role_guardian_desc" to "Follow linked learners' progress, manage consent, and support subscriptions.",
        "sign_in" to "Sign in",
        "create_account" to "Create account",
        "admin_sign_in" to "Administrator sign in",

        // Auth
        "email" to "Email address",
        "password" to "Password",
        "confirm_password" to "Confirm password",
        "display_name" to "Display name",
        "forgot_password" to "Forgot password?",
        "reset_password" to "Reset password",
        "change_password" to "Change password",
        "sign_out" to "Sign out",
        "session_expired_title" to "Session expired",
        "session_expired_desc" to "Please sign in again to keep your learning progress secure.",
        "retry" to "Retry",
        "back" to "Back",
        "cancel" to "Cancel",
        "save" to "Save",
        "continue_label" to "Continue",

        // Onboarding
        "onboarding_welcome" to "Set up your learner profile",
        "onboarding_handle_prompt" to "Pick a nickname other learners will see",
        "onboarding_handle_note" to "Your nickname is shown instead of your real name to protect your privacy.",
        "onboarding_language_prompt" to "Choose your preferred language",
        "onboarding_grade_prompt" to "Select your grade (Grades 2–12)",
        "onboarding_pathway_prompt" to "Choose your Senior School pathway",
        "onboarding_review_prompt" to "Review your setup",
        "start_learning" to "Start learning",

        // Navigation
        "nav_home" to "Home",
        "nav_learn" to "Learn",
        "nav_tutor" to "AI Tutor",
        "nav_progress" to "Progress",
        "nav_profile" to "Profile",
        "nav_dashboard" to "Dashboard",
        "nav_classes" to "Classes",
        "nav_tools" to "Tools",
        "nav_reports" to "Reports",
        "nav_overview" to "Overview",
        "nav_learners" to "Learners",
        "nav_notifications" to "Alerts",

        // Learner Home & Curriculum
        "continue_learning" to "Continue Learning",
        "my_subjects" to "My Subjects",
        "daily_goal" to "Daily Learning Goal",
        "learning_streak" to "Learning Streak",
        "points_badges" to "Points & Badges",
        "upcoming_assessments" to "Upcoming Assessments",
        "recent_activity" to "Recent Activity",
        "offline_status" to "Offline Library",
        "available_offline" to "Available offline",
        "online_only" to "Online only",
        "waiting_sync" to "Waiting to sync",
        "synced" to "Synchronized",

        // Tutor & Lesson
        "tutor_title" to "Tusome AI Tutor",
        "tutor_input_hint" to "Ask a question about this topic...",
        "send" to "Send",
        "lesson_official_badge" to "Official KICD Curriculum",
        "lesson_teaching_badge" to "Guided Teaching Explanation",
        "mark_complete" to "Mark activity complete",
        "completed" to "Completed",
        "ask_tutor" to "Ask AI Tutor",
        "read_aloud" to "Read aloud",
        "stop_reading" to "Stop",

        // Discussions & Exams
        "discussions_title" to "Discussions",
        "post" to "Post",
        "new_discussion" to "Start a new discussion",
        "moderation_notice" to "Posts are checked before others can see them, to keep this space friendly and safe.",
        "exam_title" to "Challenge Exam",
        "next_question" to "Next question",
        "finish_exam" to "Finish exam",
        "dashboard_title" to "Progress Dashboard",

        // Common states
        "loading" to "Loading...",
        "empty_title" to "Nothing here yet",
        "offline_banner" to "You're offline. Downloaded lessons remain available; progress will sync when reconnected.",
        "settings_title" to "Settings & Account"
    )

    private val sw = mapOf(
        "app_name" to "TUSOME CBE",
        "tagline" to "Jifunze. Gundua. Fanya Mazoezi. Kua.",
        "splash_checking_db" to "Inakagua maktaba ya mtaala...",
        "splash_checking_session" to "Inarejesha kipindi chako...",
        "splash_syncing" to "Inakagua masasisho ya mtaala...",
        "splash_ready" to "Tayari kujifunza",
        "welcome_title" to "Karibu Tusome CBE",
        "welcome_subtitle" to "Jukwaa la kujifunza Mtaala wa Umilisi (CBC) Darasa la 2–12",
        "role_learner" to "Mimi ni mwanafunzi",
        "role_learner_desc" to "Gundua masomo, soma vipindi, fanya mazoezi, na uliza Mwalimu wa AI.",
        "role_teacher" to "Mimi ni mwalimu",
        "role_teacher_desc" to "Tengeneza mpango wa kazi (Scheme of Work), kagua maendeleo, na simamia majadiliano.",
        "role_guardian" to "Mimi ni mzazi au mlezi",
        "role_guardian_desc" to "Fuatilia maendeleo ya wanafunzi waliounganishwa, simamia idhini na malipo.",
        "sign_in" to "Ingia",
        "create_account" to "Fungua akaunti",
        "admin_sign_in" to "Kuingia kwa Msimamizi",

        "email" to "Barua pepe",
        "password" to "Nenosiri",
        "confirm_password" to "Thibitisha nenosiri",
        "display_name" to "Jina la kuonekana",
        "forgot_password" to "Umesahau nenosiri?",
        "reset_password" to "Weka nenosiri jipya",
        "change_password" to "Badilisha nenosiri",
        "sign_out" to "Ondoka",
        "session_expired_title" to "Kipindi kimeisha muda",
        "session_expired_desc" to "Tafadhali ingia tena ili kulinda maendeleo yako.",
        "retry" to "Jaribu tena",
        "back" to "Rudi",
        "cancel" to "Ghairi",
        "save" to "Hifadhi",
        "continue_label" to "Endelea",

        "onboarding_welcome" to "Andaa wasifu wako wa mwanafunzi",
        "onboarding_handle_prompt" to "Chagua jina la utani watakaloliona wanafunzi wengine",
        "onboarding_handle_note" to "Jina hili la utani linaonekana badala ya jina lako halisi kulinda faragha yako.",
        "onboarding_language_prompt" to "Chagua lugha unayopendelea",
        "onboarding_grade_prompt" to "Chagua darasa lako (Darasa la 2–12)",
        "onboarding_pathway_prompt" to "Chagua mkondo wako wa Shule ya Upili",
        "onboarding_review_prompt" to "Kagua maelezo yako",
        "start_learning" to "Anza kujifunza",

        "nav_home" to "Nyumbani",
        "nav_learn" to "Masomo",
        "nav_tutor" to "Mwalimu AI",
        "nav_progress" to "Maendeleo",
        "nav_profile" to "Wasifu",
        "nav_dashboard" to "Dashibodi",
        "nav_classes" to "Madarasa",
        "nav_tools" to "Vifaa",
        "nav_reports" to "Ripoti",
        "nav_overview" to "Muhtasari",
        "nav_learners" to "Wanafunzi",
        "nav_notifications" to "Arifa",

        "continue_learning" to "Endelea Kujifunza",
        "my_subjects" to "Masomo Yangu",
        "daily_goal" to "Lengo la Kila Siku",
        "learning_streak" to "Mfululizo wa Kujifunza",
        "points_badges" to "Alama na Beji",
        "upcoming_assessments" to "Mitihani Ijayo",
        "recent_activity" to "Shughuli za Hivi Karibuni",
        "offline_status" to "Maktaba ya Nje ya Mtandao",
        "available_offline" to "Inapatikana bila mtandao",
        "online_only" to "Mtandao unahitajika",
        "waiting_sync" to "Inasubiri kusawazishwa",
        "synced" to "Imesawazishwa",

        "tutor_title" to "Mwalimu wa Tusome",
        "tutor_input_hint" to "Uliza swali kuhusu mada hii...",
        "send" to "Tuma",
        "lesson_official_badge" to "Mtaala Rasmi wa KICD",
        "lesson_teaching_badge" to "Maelezo ya Kufundishia",
        "mark_complete" to "Weka alama ya kukamilisha",
        "completed" to "Imekamilika",
        "ask_tutor" to "Uliza Mwalimu AI",
        "read_aloud" to "Soma kwa sauti",
        "stop_reading" to "Simamisha",

        "discussions_title" to "Majadiliano",
        "post" to "Chapisha",
        "new_discussion" to "Anzisha majadiliano mapya",
        "moderation_notice" to "Machapisho huangaliwa kabla wengine kuyaona, ili kuweka nafasi hii salama.",
        "exam_title" to "Mtihani wa Changamoto",
        "next_question" to "Swali linalofuata",
        "finish_exam" to "Maliza mtihani",
        "dashboard_title" to "Dashibodi ya Maendeleo",

        "loading" to "Inapakia...",
        "empty_title" to "Hakuna chochote hapa bado",
        "offline_banner" to "Huna mtandao. Masomo yaliyopakuliwa yanafanya kazi; maendeleo yatasawazishwa ukirejea mtandaoni.",
        "settings_title" to "Mipangilio na Akaunti"
    )

    fun get(key: String, language: AppLanguage): String =
        (if (language == AppLanguage.KISWAHILI) sw else en)[key] ?: en[key] ?: key
}
