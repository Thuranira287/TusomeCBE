package co.tusome.cbe.data.local

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "curriculum_units")
data class CurriculumUnitEntity(
    @PrimaryKey val unitId: String,
    val grade: String,
    val learningArea: String,
    val strandTitle: String,
    val subStrandTitle: String,
    val pathway: String?,
    val isCompulsoryCore: Boolean,
    val rawJson: String,
    val syncedAt: Long
)

@Dao
interface CurriculumDao {
    @Query("SELECT * FROM curriculum_units WHERE grade = :grade AND learningArea = :area")
    suspend fun getForGradeAndArea(grade: String, area: String): List<CurriculumUnitEntity>

    @Query("SELECT * FROM curriculum_units WHERE grade = :grade")
    suspend fun getForGrade(grade: String): List<CurriculumUnitEntity>

    @Query("SELECT * FROM curriculum_units")
    suspend fun getAll(): List<CurriculumUnitEntity>

    @Query("SELECT COUNT(*) FROM curriculum_units")
    suspend fun countAll(): Int

    @Query("SELECT * FROM curriculum_units WHERE unitId = :unitId LIMIT 1")
    suspend fun getByUnitId(unitId: String): CurriculumUnitEntity?

    @Query("SELECT * FROM curriculum_units WHERE grade = :grade AND (pathway = :pathway OR isCompulsoryCore = 1)")
    suspend fun getForGradeAndPathway(grade: String, pathway: String): List<CurriculumUnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(units: List<CurriculumUnitEntity>)

    @Query("DELETE FROM curriculum_units WHERE unitId = :unitId")
    suspend fun deleteByUnitId(unitId: String)

    @Query("DELETE FROM curriculum_units")
    suspend fun clearAll()

    @Query("SELECT DISTINCT grade FROM curriculum_units ORDER BY grade")
    suspend fun distinctGrades(): List<String>

    @Query("SELECT DISTINCT learningArea FROM curriculum_units WHERE grade = :grade ORDER BY learningArea")
    suspend fun distinctSubjectsForGrade(grade: String): List<String>

    @Query("SELECT DISTINCT strandTitle FROM curriculum_units WHERE grade = :grade AND learningArea = :area ORDER BY strandTitle")
    suspend fun distinctStrandsForSubject(grade: String, area: String): List<String>

    @Query("SELECT * FROM curriculum_units WHERE grade = :grade AND learningArea = :area AND strandTitle = :strand")
    suspend fun getForGradeSubjectAndStrand(grade: String, area: String, strand: String): List<CurriculumUnitEntity>
}

@Entity(tableName = "learner_progress")
data class LearnerProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val learnerProfileId: String,
    val unitId: String,
    val band: String,
    val attemptedAt: Long,
    val correctCount: Int,
    val totalCount: Int
)

@Dao
interface ProgressDao {
    @Insert
    suspend fun record(entry: LearnerProgressEntity)

    @Query("SELECT * FROM learner_progress WHERE learnerProfileId = :profileId ORDER BY attemptedAt DESC LIMIT 50")
    suspend fun recentFor(profileId: String): List<LearnerProgressEntity>
}

@Entity(tableName = "learner_pathway_selection")
data class LearnerPathwaySelectionEntity(
    @PrimaryKey val learnerProfileId: String,
    val pathway: String,
    val electiveSubjectsCsv: String,
    val lockedAt: Long
)

@Dao
interface PathwaySelectionDao {
    @Query("SELECT * FROM learner_pathway_selection WHERE learnerProfileId = :profileId LIMIT 1")
    suspend fun get(profileId: String): LearnerPathwaySelectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LearnerPathwaySelectionEntity)
}

/** Only ever stores messages with moderationStatus == "approved" — see TusomeApiClient's safety contract. */
@Entity(tableName = "discussion_thread_cache")
data class DiscussionThreadEntity(
    @PrimaryKey val threadId: String, val grade: String, val subject: String, val title: String,
    val authorHandle: String, val messageCount: Int, val createdAt: Long, val cachedAt: Long
)

@Entity(tableName = "discussion_message_cache")
data class DiscussionMessageEntity(
    @PrimaryKey val messageId: String, val threadId: String, val authorHandle: String,
    val text: String, val postedAt: Long, val cachedAt: Long
)

@Dao
interface DiscussionCacheDao {
    @Query("SELECT * FROM discussion_thread_cache WHERE grade = :grade ORDER BY createdAt DESC")
    suspend fun threadsForGrade(grade: String): List<DiscussionThreadEntity>

    @Query("SELECT * FROM discussion_message_cache WHERE threadId = :threadId ORDER BY postedAt ASC")
    suspend fun messagesForThread(threadId: String): List<DiscussionMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThreads(threads: List<DiscussionThreadEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<DiscussionMessageEntity>)
}

@Entity(tableName = "exam_result_cache")
data class ExamResultEntity(
    @PrimaryKey val examId: String, val learnerProfileId: String, val grade: String, val term: String,
    val overallBand: String, val overallScorePercent: Float, val rankThisTerm: Int?,
    val resultJson: String, val cachedAt: Long
)

@Dao
interface ExamResultDao {
    @Query("SELECT * FROM exam_result_cache WHERE learnerProfileId = :profileId ORDER BY cachedAt DESC")
    suspend fun historyFor(profileId: String): List<ExamResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ExamResultEntity)
}

@Entity(tableName = "gamification_cache")
data class GamificationEntity(
    @PrimaryKey val learnerProfileId: String, val totalPoints: Int,
    val currentStreakDays: Int, val longestStreakDays: Int,
    val earnedBadgeIdsCsv: String, val cachedAt: Long
)

@Dao
interface GamificationDao {
    @Query("SELECT * FROM gamification_cache WHERE learnerProfileId = :profileId LIMIT 1")
    suspend fun get(profileId: String): GamificationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GamificationEntity)
}

@Entity(tableName = "lesson_bookmarks")
data class LessonBookmarkEntity(
    @PrimaryKey val unitId: String,
    val title: String,
    val learningArea: String,
    val grade: String,
    val createdAt: Long
)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM lesson_bookmarks ORDER BY createdAt DESC")
    suspend fun getAll(): List<LessonBookmarkEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM lesson_bookmarks WHERE unitId = :unitId)")
    suspend fun isBookmarked(unitId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: LessonBookmarkEntity)

    @Query("DELETE FROM lesson_bookmarks WHERE unitId = :unitId")
    suspend fun remove(unitId: String)
}

@Entity(tableName = "lesson_completions", primaryKeys = ["learnerProfileId", "unitId"])
data class LessonCompletionEntity(
    val learnerProfileId: String,
    val unitId: String,
    val completedAt: Long,
    val synced: Boolean = false
)

@Dao
interface LessonCompletionDao {
    @Query("SELECT * FROM lesson_completions WHERE learnerProfileId = :profileId ORDER BY completedAt DESC")
    suspend fun getForLearner(profileId: String): List<LessonCompletionEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM lesson_completions WHERE learnerProfileId = :profileId AND unitId = :unitId)")
    suspend fun isCompleted(profileId: String, unitId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(completion: LessonCompletionEntity)

    @Query("UPDATE lesson_completions SET synced = 1 WHERE learnerProfileId = :profileId AND unitId = :unitId")
    suspend fun markSynced(profileId: String, unitId: String)
}

@Entity(tableName = "pending_sync_events")
data class PendingSyncEventEntity(
    @PrimaryKey val eventId: String,
    val learnerProfileId: String,
    val eventType: String,
    val payloadJson: String,
    val createdAt: Long,
    val retryCount: Int = 0,
    val status: String = "PENDING"
)

@Dao
interface PendingSyncDao {
    @Query("SELECT * FROM pending_sync_events WHERE learnerProfileId = :profileId AND status != 'SYNCED' ORDER BY createdAt ASC")
    suspend fun pendingForLearner(profileId: String): List<PendingSyncEventEntity>

    @Query("SELECT * FROM pending_sync_events WHERE status != 'SYNCED' ORDER BY createdAt ASC")
    suspend fun allPending(): List<PendingSyncEventEntity>

    @Query("SELECT COUNT(*) FROM pending_sync_events WHERE status != 'SYNCED'")
    suspend fun countPending(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(event: PendingSyncEventEntity)

    @Query("UPDATE pending_sync_events SET status = 'SYNCED' WHERE eventId = :eventId")
    suspend fun markSynced(eventId: String)

    @Query("UPDATE pending_sync_events SET retryCount = retryCount + 1 WHERE eventId = :eventId")
    suspend fun incrementRetry(eventId: String)

    @Query("DELETE FROM pending_sync_events WHERE status = 'SYNCED'")
    suspend fun purgeSynced()
}

@Entity(tableName = "app_preferences")
data class AppPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val darkTheme: Boolean = false,
    val largeText: Boolean = false,
    val reducedMotion: Boolean = false,
    val language: String = "en",
    val dailyGoalMinutes: Int = 20,
    val lastOpenedUnitId: String? = null
)

@Dao
interface AppPreferencesDao {
    @Query("SELECT * FROM app_preferences WHERE id = 1 LIMIT 1")
    fun observe(): Flow<AppPreferencesEntity?>

    @Query("SELECT * FROM app_preferences WHERE id = 1 LIMIT 1")
    suspend fun get(): AppPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(prefs: AppPreferencesEntity)
}


@Entity(tableName = "authored_lessons", indices = [Index(value = ["grade", "learningArea", "reviewState"])])
data class AuthoredLessonEntity(
    @PrimaryKey val lessonId: String,
    val grade: String,
    val learningArea: String,
    val topic: String,
    val language: String,
    val contentHash: String,
    val reviewState: String,
    val contentJson: String,
    val syncedAt: Long
)

@Dao
interface AuthoredLessonDao {
    @Query("SELECT * FROM authored_lessons WHERE grade = :grade AND learningArea = :learningArea AND reviewState = 'APPROVED' ORDER BY topic ASC")
    suspend fun getForGradeAndLearningArea(grade: String, learningArea: String): List<AuthoredLessonEntity>

    @Query("SELECT * FROM authored_lessons WHERE lessonId = :lessonId AND reviewState = 'APPROVED' LIMIT 1")
    suspend fun getApprovedById(lessonId: String): AuthoredLessonEntity?

    @Query("SELECT COUNT(*) FROM authored_lessons WHERE grade = :grade AND reviewState = 'APPROVED'")
    suspend fun countApprovedForGrade(grade: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(lessons: List<AuthoredLessonEntity>)

    @Query("DELETE FROM authored_lessons WHERE lessonId = :lessonId")
    suspend fun deleteById(lessonId: String)

    @Query("DELETE FROM authored_lessons WHERE lessonId NOT IN (:activeLessonIds)")
    suspend fun deleteExcept(activeLessonIds: List<String>)

    @Query("SELECT COUNT(*) FROM authored_lessons WHERE reviewState = 'APPROVED'")
    suspend fun countAll(): Int

    @Transaction
    suspend fun replaceAll(lessons: List<AuthoredLessonEntity>) {
        if (lessons.isEmpty()) {
            clearAll()
        } else {
            upsertAll(lessons)
            deleteExcept(lessons.map { it.lessonId })
        }
    }

    @Query("DELETE FROM authored_lessons")
    suspend fun clearAll()
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE curriculum_units ADD COLUMN pathway TEXT")
        connection.execSQL("ALTER TABLE curriculum_units ADD COLUMN isCompulsoryCore INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("CREATE TABLE IF NOT EXISTS learner_pathway_selection (learnerProfileId TEXT NOT NULL PRIMARY KEY, pathway TEXT NOT NULL, electiveSubjectsCsv TEXT NOT NULL, lockedAt INTEGER NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS discussion_thread_cache (threadId TEXT NOT NULL PRIMARY KEY, grade TEXT NOT NULL, subject TEXT NOT NULL, title TEXT NOT NULL, authorHandle TEXT NOT NULL, messageCount INTEGER NOT NULL, createdAt INTEGER NOT NULL, cachedAt INTEGER NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS discussion_message_cache (messageId TEXT NOT NULL PRIMARY KEY, threadId TEXT NOT NULL, authorHandle TEXT NOT NULL, text TEXT NOT NULL, postedAt INTEGER NOT NULL, cachedAt INTEGER NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS exam_result_cache (examId TEXT NOT NULL PRIMARY KEY, learnerProfileId TEXT NOT NULL, grade TEXT NOT NULL, term TEXT NOT NULL, overallBand TEXT NOT NULL, overallScorePercent REAL NOT NULL, rankThisTerm INTEGER, resultJson TEXT NOT NULL, cachedAt INTEGER NOT NULL)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS gamification_cache (learnerProfileId TEXT NOT NULL PRIMARY KEY, totalPoints INTEGER NOT NULL, currentStreakDays INTEGER NOT NULL, longestStreakDays INTEGER NOT NULL, earnedBadgeIdsCsv TEXT NOT NULL, cachedAt INTEGER NOT NULL)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS lesson_bookmarks (unitId TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, learningArea TEXT NOT NULL, grade TEXT NOT NULL, createdAt INTEGER NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS lesson_completions (learnerProfileId TEXT NOT NULL, unitId TEXT NOT NULL, completedAt INTEGER NOT NULL, synced INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(learnerProfileId, unitId))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS pending_sync_events (eventId TEXT NOT NULL PRIMARY KEY, learnerProfileId TEXT NOT NULL, eventType TEXT NOT NULL, payloadJson TEXT NOT NULL, createdAt INTEGER NOT NULL, retryCount INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'PENDING')")
        connection.execSQL("CREATE TABLE IF NOT EXISTS app_preferences (id INTEGER NOT NULL PRIMARY KEY, darkTheme INTEGER NOT NULL DEFAULT 0, largeText INTEGER NOT NULL DEFAULT 0, reducedMotion INTEGER NOT NULL DEFAULT 0, language TEXT NOT NULL DEFAULT 'en', dailyGoalMinutes INTEGER NOT NULL DEFAULT 20, lastOpenedUnitId TEXT)")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS authored_lessons (lessonId TEXT NOT NULL PRIMARY KEY, grade TEXT NOT NULL, learningArea TEXT NOT NULL, topic TEXT NOT NULL, language TEXT NOT NULL, contentHash TEXT NOT NULL, reviewState TEXT NOT NULL, contentJson TEXT NOT NULL, syncedAt INTEGER NOT NULL)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS index_authored_lessons_grade_learningArea_reviewState ON authored_lessons (grade, learningArea, reviewState)")
    }
}

@Database(
    entities = [
        CurriculumUnitEntity::class, LearnerProgressEntity::class, LearnerPathwaySelectionEntity::class,
        DiscussionThreadEntity::class, DiscussionMessageEntity::class, ExamResultEntity::class,
        GamificationEntity::class, LessonBookmarkEntity::class, LessonCompletionEntity::class,
        PendingSyncEventEntity::class, AppPreferencesEntity::class, AuthoredLessonEntity::class
    ],
    version = 5
)
@ConstructedBy(TusomeDatabaseConstructor::class)
abstract class TusomeDatabase : RoomDatabase() {
    abstract fun curriculumDao(): CurriculumDao
    abstract fun progressDao(): ProgressDao
    abstract fun pathwaySelectionDao(): PathwaySelectionDao
    abstract fun discussionCacheDao(): DiscussionCacheDao
    abstract fun examResultDao(): ExamResultDao
    abstract fun gamificationDao(): GamificationDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun lessonCompletionDao(): LessonCompletionDao
    abstract fun pendingSyncDao(): PendingSyncDao
    abstract fun appPreferencesDao(): AppPreferencesDao
    abstract fun authoredLessonDao(): AuthoredLessonDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object TusomeDatabaseConstructor : RoomDatabaseConstructor<TusomeDatabase> {
    override fun initialize(): TusomeDatabase
}
