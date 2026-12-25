package co.tusome.cbe.backend.db

import co.tusome.cbe.backend.GuardianLink
import co.tusome.cbe.backend.MessageAuthor
import co.tusome.cbe.backend.StoredExam
import co.tusome.cbe.backend.logic.GamificationRecord
import co.tusome.cbe.backend.logic.Session
import co.tusome.cbe.backend.logic.UserAccount
import co.tusome.cbe.backend.payment.PaymentTransaction
import co.tusome.cbe.backend.storage.DuplicateKeyException
import co.tusome.cbe.backend.storage.Store
import co.tusome.cbe.backend.storage.UserStore
import co.tusome.cbe.data.remote.ChallengeExam
import co.tusome.cbe.data.remote.DiscussionMessage
import co.tusome.cbe.data.remote.DiscussionThread
import co.tusome.cbe.data.remote.ExamResult
import co.tusome.cbe.data.remote.LearnerProfileDto
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.exceptions.ExposedSQLException
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.statements.UpdateBuilder
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.util.UUID

private val json = Json { ignoreUnknownKeys = true }
private val stringMapSerializer = MapSerializer(String.serializer(), String.serializer())
private val stringListSerializer = ListSerializer(String.serializer())
private const val UNIQUE_VIOLATION = "23505"

private fun String.uuidOrNull(): UUID? = runCatching { UUID.fromString(this) }.getOrNull()

private fun <T> upsert(duplicateMessage: String, block: () -> T): T =
    try {
        transaction { block() }
    } catch (e: ExposedSQLException) {
        if (e.sqlState == UNIQUE_VIOLATION) throw DuplicateKeyException(duplicateMessage)
        throw e
    }

class PgUserStore : UserStore {
    private fun UpdateBuilder<*>.fill(v: UserAccount) {
        this[UsersTable.email] = v.email.takeIf { it.isNotBlank() }
        this[UsersTable.phoneNumber] = v.phoneNumber
        this[UsersTable.displayName] = v.displayName
        this[UsersTable.passwordHash] = v.passwordHash
        this[UsersTable.role] = v.role
        this[UsersTable.learnerProfileId] = v.learnerProfileId?.let { UUID.fromString(it) }
        this[UsersTable.createdAt] = v.createdAt
        this[UsersTable.subscriptionExpiresAt] = v.subscriptionExpiresAt
    }

    private fun toModel(r: ResultRow) = UserAccount(
        userId = r[UsersTable.id].toString(),
        email = r[UsersTable.email].orEmpty(),
        phoneNumber = r[UsersTable.phoneNumber],
        displayName = r[UsersTable.displayName],
        passwordHash = r[UsersTable.passwordHash],
        role = r[UsersTable.role],
        learnerProfileId = r[UsersTable.learnerProfileId]?.toString(),
        createdAt = r[UsersTable.createdAt],
        subscriptionExpiresAt = r[UsersTable.subscriptionExpiresAt]
    )

    override fun get(id: String): UserAccount? {
        val key = id.uuidOrNull() ?: return null
        return transaction { UsersTable.selectAll().where { UsersTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<UserAccount> = transaction { UsersTable.selectAll().map(::toModel) }

    override fun findByLearnerProfileId(learnerProfileId: String): UserAccount? {
        val key = learnerProfileId.uuidOrNull() ?: return null
        return transaction { UsersTable.selectAll().where { UsersTable.learnerProfileId eq key }.firstOrNull()?.let(::toModel) }
    }

    override fun findByEmail(email: String): UserAccount? =
        transaction { UsersTable.selectAll().where { UsersTable.email.lowerCase() eq email.lowercase() }.singleOrNull()?.let(::toModel) }

    override fun findByPhoneNumber(phoneNumber: String): UserAccount? =
        transaction { UsersTable.selectAll().where { UsersTable.phoneNumber eq phoneNumber }.singleOrNull()?.let(::toModel) }

    override fun put(id: String, value: UserAccount) {
        val key = UUID.fromString(id)
        upsert("An account with this email already exists") {
            val updated = UsersTable.update({ UsersTable.id eq key }) { it.fill(value) }
            if (updated == 0) UsersTable.insert { it[UsersTable.id] = key; it.fill(value) }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { UsersTable.deleteWhere { UsersTable.id eq key } }
    }
}

class PgSessionStore : Store<Session> {
    private fun toModel(r: ResultRow) = Session(
        token = r[SessionsTable.token],
        userId = r[SessionsTable.userId].toString(),
        createdAtMillis = r[SessionsTable.createdAtMillis]
    )

    override fun get(id: String): Session? =
        transaction { SessionsTable.selectAll().where { SessionsTable.token eq id }.singleOrNull()?.let(::toModel) }

    override fun all(): List<Session> = transaction { SessionsTable.selectAll().map(::toModel) }

    override fun put(id: String, value: Session) {
        transaction {
            val updated = SessionsTable.update({ SessionsTable.token eq id }) {
                it[userId] = UUID.fromString(value.userId)
                it[createdAtMillis] = value.createdAtMillis
            }
            if (updated == 0) SessionsTable.insert {
                it[token] = id
                it[userId] = UUID.fromString(value.userId)
                it[createdAtMillis] = value.createdAtMillis
            }
        }
    }

    override fun delete(id: String) {
        transaction { SessionsTable.deleteWhere { SessionsTable.token eq id } }
    }
}

class PgLearnerProfileStore : Store<LearnerProfileDto> {
    private fun UpdateBuilder<*>.fill(v: LearnerProfileDto) {
        this[LearnerProfilesTable.displayHandle] = v.displayHandle
        this[LearnerProfilesTable.grade] = v.grade
        this[LearnerProfilesTable.language] = v.language
        this[LearnerProfilesTable.pathway] = v.pathway
    }

    private fun toModel(r: ResultRow) = LearnerProfileDto(
        learnerProfileId = r[LearnerProfilesTable.id].toString(),
        displayHandle = r[LearnerProfilesTable.displayHandle],
        grade = r[LearnerProfilesTable.grade],
        language = r[LearnerProfilesTable.language],
        pathway = r[LearnerProfilesTable.pathway]
    )

    override fun get(id: String): LearnerProfileDto? {
        val key = id.uuidOrNull() ?: return null
        return transaction { LearnerProfilesTable.selectAll().where { LearnerProfilesTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<LearnerProfileDto> = transaction { LearnerProfilesTable.selectAll().map(::toModel) }

    override fun put(id: String, value: LearnerProfileDto) {
        val key = UUID.fromString(id)
        transaction {
            val updated = LearnerProfilesTable.update({ LearnerProfilesTable.id eq key }) { it.fill(value) }
            if (updated == 0) LearnerProfilesTable.insert { it[LearnerProfilesTable.id] = key; it.fill(value) }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { LearnerProfilesTable.deleteWhere { LearnerProfilesTable.id eq key } }
    }
}

class PgGuardianLinkStore : Store<GuardianLink> {
    private fun parse(id: String): Pair<UUID, UUID>? {
        val parts = id.split(":")
        if (parts.size != 2) return null
        val guardian = parts[0].uuidOrNull() ?: return null
        val learner = parts[1].uuidOrNull() ?: return null
        return guardian to learner
    }

    private fun toModel(r: ResultRow) = GuardianLink(
        guardianProfileId = r[GuardianLinksTable.guardianUserId].toString(),
        learnerProfileId = r[GuardianLinksTable.learnerProfileId].toString(),
        status = r[GuardianLinksTable.status],
        updatedAt = r[GuardianLinksTable.updatedAt]
    )

    override fun get(id: String): GuardianLink? {
        val (guardian, learner) = parse(id) ?: return null
        return transaction {
            GuardianLinksTable.selectAll().where {
                (GuardianLinksTable.guardianUserId eq guardian) and (GuardianLinksTable.learnerProfileId eq learner)
            }.singleOrNull()?.let(::toModel)
        }
    }

    override fun all(): List<GuardianLink> = transaction { GuardianLinksTable.selectAll().map(::toModel) }

    override fun put(id: String, value: GuardianLink) {
        val guardian = UUID.fromString(value.guardianProfileId)
        val learner = UUID.fromString(value.learnerProfileId)
        transaction {
            val updated = GuardianLinksTable.update({
                (GuardianLinksTable.guardianUserId eq guardian) and (GuardianLinksTable.learnerProfileId eq learner)
            }) {
                it[status] = value.status
                it[updatedAt] = value.updatedAt
            }
            if (updated == 0) GuardianLinksTable.insert {
                it[guardianUserId] = guardian
                it[learnerProfileId] = learner
                it[status] = value.status
                it[updatedAt] = value.updatedAt
            }
        }
    }

    override fun delete(id: String) {
        val (guardian, learner) = parse(id) ?: return
        transaction {
            GuardianLinksTable.deleteWhere {
                (GuardianLinksTable.guardianUserId eq guardian) and (GuardianLinksTable.learnerProfileId eq learner)
            }
        }
    }
}

class PgThreadStore : Store<DiscussionThread> {
    private fun UpdateBuilder<*>.fill(v: DiscussionThread) {
        this[DiscussionThreadsTable.grade] = v.grade
        this[DiscussionThreadsTable.subject] = v.subject
        this[DiscussionThreadsTable.title] = v.title
        this[DiscussionThreadsTable.authorHandle] = v.authorHandle
        this[DiscussionThreadsTable.messageCount] = v.messageCount
        this[DiscussionThreadsTable.createdAt] = v.createdAt
    }

    private fun toModel(r: ResultRow) = DiscussionThread(
        threadId = r[DiscussionThreadsTable.id].toString(),
        grade = r[DiscussionThreadsTable.grade],
        subject = r[DiscussionThreadsTable.subject],
        title = r[DiscussionThreadsTable.title],
        authorHandle = r[DiscussionThreadsTable.authorHandle],
        messageCount = r[DiscussionThreadsTable.messageCount],
        createdAt = r[DiscussionThreadsTable.createdAt]
    )

    override fun get(id: String): DiscussionThread? {
        val key = id.uuidOrNull() ?: return null
        return transaction { DiscussionThreadsTable.selectAll().where { DiscussionThreadsTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<DiscussionThread> = transaction { DiscussionThreadsTable.selectAll().map(::toModel) }

    override fun put(id: String, value: DiscussionThread) {
        val key = UUID.fromString(id)
        transaction {
            val updated = DiscussionThreadsTable.update({ DiscussionThreadsTable.id eq key }) { it.fill(value) }
            if (updated == 0) DiscussionThreadsTable.insert { it[DiscussionThreadsTable.id] = key; it.fill(value) }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { DiscussionThreadsTable.deleteWhere { DiscussionThreadsTable.id eq key } }
    }
}

class PgMessageStore : Store<DiscussionMessage> {
    private fun UpdateBuilder<*>.fill(v: DiscussionMessage) {
        this[DiscussionMessagesTable.threadId] = UUID.fromString(v.threadId)
        this[DiscussionMessagesTable.authorHandle] = v.authorHandle
        this[DiscussionMessagesTable.bodyText] = v.text
        this[DiscussionMessagesTable.postedAt] = v.postedAt
        this[DiscussionMessagesTable.moderationStatus] = v.moderationStatus
    }

    private fun toModel(r: ResultRow) = DiscussionMessage(
        messageId = r[DiscussionMessagesTable.id].toString(),
        threadId = r[DiscussionMessagesTable.threadId].toString(),
        authorHandle = r[DiscussionMessagesTable.authorHandle],
        text = r[DiscussionMessagesTable.bodyText],
        postedAt = r[DiscussionMessagesTable.postedAt],
        moderationStatus = r[DiscussionMessagesTable.moderationStatus]
    )

    override fun get(id: String): DiscussionMessage? {
        val key = id.uuidOrNull() ?: return null
        return transaction { DiscussionMessagesTable.selectAll().where { DiscussionMessagesTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<DiscussionMessage> = transaction { DiscussionMessagesTable.selectAll().map(::toModel) }

    override fun put(id: String, value: DiscussionMessage) {
        val key = UUID.fromString(id)
        transaction {
            val updated = DiscussionMessagesTable.update({ DiscussionMessagesTable.id eq key }) { it.fill(value) }
            if (updated == 0) DiscussionMessagesTable.insert { it[DiscussionMessagesTable.id] = key; it.fill(value) }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { DiscussionMessagesTable.deleteWhere { DiscussionMessagesTable.id eq key } }
    }
}

class PgMessageAuthorStore : Store<MessageAuthor> {
    override fun get(id: String): MessageAuthor? {
        val key = id.uuidOrNull() ?: return null
        return transaction {
            DiscussionMessagesTable.selectAll().where { DiscussionMessagesTable.id eq key }.singleOrNull()
                ?.get(DiscussionMessagesTable.authorLearnerProfileId)
                ?.let { MessageAuthor(id, it.toString()) }
        }
    }

    override fun all(): List<MessageAuthor> = transaction {
        DiscussionMessagesTable.selectAll().mapNotNull { r ->
            r[DiscussionMessagesTable.authorLearnerProfileId]?.let { MessageAuthor(r[DiscussionMessagesTable.id].toString(), it.toString()) }
        }
    }

    override fun put(id: String, value: MessageAuthor) {
        val key = UUID.fromString(id)
        transaction {
            DiscussionMessagesTable.update({ DiscussionMessagesTable.id eq key }) {
                it[authorLearnerProfileId] = UUID.fromString(value.learnerProfileId)
            }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction {
            DiscussionMessagesTable.update({ DiscussionMessagesTable.id eq key }) { it[authorLearnerProfileId] = null }
        }
    }
}

class PgExamStore : Store<StoredExam> {
    private fun UpdateBuilder<*>.fill(v: StoredExam) {
        this[ExamsTable.learnerProfileId] = UUID.fromString(v.learnerProfileId)
        this[ExamsTable.grade] = v.exam.grade
        this[ExamsTable.term] = v.term
        this[ExamsTable.examJson] = json.encodeToString(ChallengeExam.serializer(), v.exam)
        this[ExamsTable.answersJson] = json.encodeToString(stringMapSerializer, v.answers)
    }

    private fun toModel(r: ResultRow) = StoredExam(
        exam = json.decodeFromString(ChallengeExam.serializer(), r[ExamsTable.examJson]),
        learnerProfileId = r[ExamsTable.learnerProfileId].toString(),
        term = r[ExamsTable.term],
        answers = json.decodeFromString(stringMapSerializer, r[ExamsTable.answersJson])
    )

    override fun get(id: String): StoredExam? {
        val key = id.uuidOrNull() ?: return null
        return transaction { ExamsTable.selectAll().where { ExamsTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<StoredExam> = transaction { ExamsTable.selectAll().map(::toModel) }

    override fun put(id: String, value: StoredExam) {
        val key = UUID.fromString(id)
        transaction {
            val updated = ExamsTable.update({ ExamsTable.id eq key }) { it.fill(value) }
            if (updated == 0) ExamsTable.insert {
                it[ExamsTable.id] = key
                it[createdAt] = System.currentTimeMillis()
                it.fill(value)
            }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { ExamsTable.deleteWhere { ExamsTable.id eq key } }
    }
}

class PgExamResultStore : Store<ExamResult> {
    private fun UpdateBuilder<*>.fill(v: ExamResult) {
        this[ExamResultsTable.overallBand] = v.overallBand
        this[ExamResultsTable.overallScorePercent] = v.overallScorePercent
        this[ExamResultsTable.resultJson] = json.encodeToString(ExamResult.serializer(), v)
    }

    private fun toModel(r: ResultRow) = json.decodeFromString(ExamResult.serializer(), r[ExamResultsTable.resultJson])

    override fun get(id: String): ExamResult? {
        val key = id.uuidOrNull() ?: return null
        return transaction { ExamResultsTable.selectAll().where { ExamResultsTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<ExamResult> = transaction { ExamResultsTable.selectAll().map(::toModel) }

    override fun put(id: String, value: ExamResult) {
        val key = UUID.fromString(id)
        transaction {
            val updated = ExamResultsTable.update({ ExamResultsTable.id eq key }) { it.fill(value) }
            if (updated == 0) ExamResultsTable.insert { it[ExamResultsTable.id] = key; it.fill(value) }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { ExamResultsTable.deleteWhere { ExamResultsTable.id eq key } }
    }
}

class PgPaymentStore : Store<PaymentTransaction> {
    private fun UpdateBuilder<*>.fill(v: PaymentTransaction) {
        this[PaymentTransactionsTable.accountUserId] = UUID.fromString(v.accountUserId)
        this[PaymentTransactionsTable.provider] = v.provider
        this[PaymentTransactionsTable.phoneNumber] = v.phoneNumber
        this[PaymentTransactionsTable.amountKes] = v.amountKes
        this[PaymentTransactionsTable.status] = v.status
        this[PaymentTransactionsTable.providerReference] = v.providerReference
        this[PaymentTransactionsTable.providerReceiptNumber] = v.providerReceiptNumber
        this[PaymentTransactionsTable.createdAt] = v.createdAt
        this[PaymentTransactionsTable.resolvedAt] = v.resolvedAt
    }

    private fun toModel(r: ResultRow) = PaymentTransaction(
        transactionId = r[PaymentTransactionsTable.id].toString(),
        accountUserId = r[PaymentTransactionsTable.accountUserId].toString(),
        provider = r[PaymentTransactionsTable.provider],
        phoneNumber = r[PaymentTransactionsTable.phoneNumber],
        amountKes = r[PaymentTransactionsTable.amountKes],
        status = r[PaymentTransactionsTable.status],
        providerReference = r[PaymentTransactionsTable.providerReference],
        providerReceiptNumber = r[PaymentTransactionsTable.providerReceiptNumber],
        createdAt = r[PaymentTransactionsTable.createdAt],
        resolvedAt = r[PaymentTransactionsTable.resolvedAt]
    )

    override fun get(id: String): PaymentTransaction? {
        val key = id.uuidOrNull() ?: return null
        return transaction { PaymentTransactionsTable.selectAll().where { PaymentTransactionsTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<PaymentTransaction> = transaction { PaymentTransactionsTable.selectAll().map(::toModel) }

    fun findPendingByProviderReference(reference: String): PaymentTransaction? = transaction {
        PaymentTransactionsTable.selectAll().where {
            (PaymentTransactionsTable.providerReference eq reference) and (PaymentTransactionsTable.status eq "PENDING")
        }.firstOrNull()?.let(::toModel)
    }

    fun completeAndExtendSubscription(transactionId: String, receiptNumber: String?, extensionMillis: Long): Boolean {
        val key = transactionId.uuidOrNull() ?: return false
        return transaction {
            val pending = PaymentTransactionsTable.selectAll().where {
                (PaymentTransactionsTable.id eq key) and (PaymentTransactionsTable.status eq "PENDING")
            }.forUpdate().singleOrNull() ?: return@transaction false
            val accountId = pending[PaymentTransactionsTable.accountUserId]
            val now = System.currentTimeMillis()
            val current = UsersTable.selectAll().where { UsersTable.id eq accountId }.forUpdate().singleOrNull()
                ?.get(UsersTable.subscriptionExpiresAt)
            UsersTable.update({ UsersTable.id eq accountId }) {
                it[subscriptionExpiresAt] = maxOf(current ?: now, now) + extensionMillis
            }
            PaymentTransactionsTable.update({ PaymentTransactionsTable.id eq key }) {
                it[status] = "COMPLETED"
                it[providerReceiptNumber] = receiptNumber
                it[resolvedAt] = now
            }
            true
        }
    }

    fun findByAccount(accountUserId: String): List<PaymentTransaction> {
        val key = accountUserId.uuidOrNull() ?: return emptyList()
        return transaction {
            PaymentTransactionsTable.selectAll().where { PaymentTransactionsTable.accountUserId eq key }.map(::toModel)
        }
    }

    override fun put(id: String, value: PaymentTransaction) {
        val key = UUID.fromString(id)
        upsert("Duplicate provider reference") {
            val updated = PaymentTransactionsTable.update({ PaymentTransactionsTable.id eq key }) { it.fill(value) }
            if (updated == 0) PaymentTransactionsTable.insert { it[PaymentTransactionsTable.id] = key; it.fill(value) }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { PaymentTransactionsTable.deleteWhere { PaymentTransactionsTable.id eq key } }
    }
}

class PgGamificationStore : Store<GamificationRecord> {
    private fun UpdateBuilder<*>.fill(v: GamificationRecord) {
        this[GamificationTable.totalPoints] = v.totalPoints
        this[GamificationTable.currentStreakDays] = v.currentStreakDays
        this[GamificationTable.longestStreakDays] = v.longestStreakDays
        this[GamificationTable.lastActivityDate] = v.lastActivityDate.ifBlank { null }
        this[GamificationTable.earnedBadgeIds] = json.encodeToString(stringListSerializer, v.earnedBadgeIds)
    }

    private fun toModel(r: ResultRow) = GamificationRecord(
        learnerProfileId = r[GamificationTable.id].toString(),
        totalPoints = r[GamificationTable.totalPoints],
        currentStreakDays = r[GamificationTable.currentStreakDays],
        longestStreakDays = r[GamificationTable.longestStreakDays],
        lastActivityDate = r[GamificationTable.lastActivityDate] ?: "",
        earnedBadgeIds = json.decodeFromString(stringListSerializer, r[GamificationTable.earnedBadgeIds])
    )

    override fun get(id: String): GamificationRecord? {
        val key = id.uuidOrNull() ?: return null
        return transaction { GamificationTable.selectAll().where { GamificationTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<GamificationRecord> = transaction { GamificationTable.selectAll().map(::toModel) }

    override fun put(id: String, value: GamificationRecord) {
        val key = UUID.fromString(id)
        transaction {
            val updated = GamificationTable.update({ GamificationTable.id eq key }) { it.fill(value) }
            if (updated == 0) GamificationTable.insert { it[GamificationTable.id] = key; it.fill(value) }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { GamificationTable.deleteWhere { GamificationTable.id eq key } }
    }
}

data class PasswordResetRecord(val token: String, val userId: String, val expiresAt: Long, val used: Boolean)

class PgPasswordResetStore : Store<PasswordResetRecord> {
    private fun toModel(r: ResultRow) = PasswordResetRecord(
        token = r[PasswordResetTokensTable.token],
        userId = r[PasswordResetTokensTable.userId].toString(),
        expiresAt = r[PasswordResetTokensTable.expiresAt],
        used = r[PasswordResetTokensTable.used]
    )

    override fun get(id: String): PasswordResetRecord? = transaction {
        PasswordResetTokensTable.selectAll().where { PasswordResetTokensTable.token eq id }.singleOrNull()?.let(::toModel)
    }

    override fun all(): List<PasswordResetRecord> = transaction { PasswordResetTokensTable.selectAll().map(::toModel) }

    override fun put(id: String, value: PasswordResetRecord) {
        transaction {
            val updated = PasswordResetTokensTable.update({ PasswordResetTokensTable.token eq id }) {
                it[userId] = UUID.fromString(value.userId)
                it[expiresAt] = value.expiresAt
                it[used] = value.used
            }
            if (updated == 0) PasswordResetTokensTable.insert {
                it[token] = id
                it[userId] = UUID.fromString(value.userId)
                it[expiresAt] = value.expiresAt
                it[used] = value.used
            }
        }
    }

    override fun delete(id: String) {
        transaction { PasswordResetTokensTable.deleteWhere { PasswordResetTokensTable.token eq id } }
    }
}

class PgSyncedEventsStore {
    fun recordIfNew(eventId: String, learnerProfileId: String, eventType: String, unitId: String?): Boolean {
        val learnerUuid = learnerProfileId.uuidOrNull() ?: return false
        return transaction {
            val exists = SyncedEventsTable.selectAll().where { SyncedEventsTable.eventId eq eventId }.singleOrNull() != null
            if (exists) return@transaction false
            SyncedEventsTable.insert {
                it[SyncedEventsTable.eventId] = eventId
                it[SyncedEventsTable.learnerProfileId] = learnerUuid
                it[SyncedEventsTable.eventType] = eventType
                it[SyncedEventsTable.unitId] = unitId
                it[SyncedEventsTable.syncedAt] = System.currentTimeMillis()
            }
            true
        }
    }

    fun completedUnitIds(learnerProfileId: String): List<String> {
        val learnerUuid = learnerProfileId.uuidOrNull() ?: return emptyList()
        return transaction {
            SyncedEventsTable.selectAll().where {
                (SyncedEventsTable.learnerProfileId eq learnerUuid) and (SyncedEventsTable.eventType eq "LESSON_COMPLETED")
            }.mapNotNull { it[SyncedEventsTable.unitId] }.distinct()
        }
    }
}

data class StoredAssignment(
    val assignmentId: String,
    val teacherUserId: String,
    val grade: String,
    val subject: String,
    val title: String,
    val unitId: String,
    val dueDateText: String,
    val createdAt: Long
)

class PgTeacherAssignmentStore : Store<StoredAssignment> {
    private fun toModel(r: ResultRow) = StoredAssignment(
        assignmentId = r[TeacherAssignmentsTable.id].toString(),
        teacherUserId = r[TeacherAssignmentsTable.teacherUserId].toString(),
        grade = r[TeacherAssignmentsTable.grade],
        subject = r[TeacherAssignmentsTable.subject],
        title = r[TeacherAssignmentsTable.title],
        unitId = r[TeacherAssignmentsTable.unitId],
        dueDateText = r[TeacherAssignmentsTable.dueDateText],
        createdAt = r[TeacherAssignmentsTable.createdAt]
    )

    override fun get(id: String): StoredAssignment? {
        val key = id.uuidOrNull() ?: return null
        return transaction { TeacherAssignmentsTable.selectAll().where { TeacherAssignmentsTable.id eq key }.singleOrNull()?.let(::toModel) }
    }

    override fun all(): List<StoredAssignment> = transaction { TeacherAssignmentsTable.selectAll().map(::toModel) }

    override fun put(id: String, value: StoredAssignment) {
        val key = UUID.fromString(id)
        transaction {
            val updated = TeacherAssignmentsTable.update({ TeacherAssignmentsTable.id eq key }) {
                it[grade] = value.grade
                it[subject] = value.subject
                it[title] = value.title
                it[unitId] = value.unitId
                it[dueDateText] = value.dueDateText
            }
            if (updated == 0) TeacherAssignmentsTable.insert {
                it[TeacherAssignmentsTable.id] = key
                it[teacherUserId] = UUID.fromString(value.teacherUserId)
                it[grade] = value.grade
                it[subject] = value.subject
                it[title] = value.title
                it[unitId] = value.unitId
                it[dueDateText] = value.dueDateText
                it[createdAt] = value.createdAt
            }
        }
    }

    override fun delete(id: String) {
        val key = id.uuidOrNull() ?: return
        transaction { TeacherAssignmentsTable.deleteWhere { TeacherAssignmentsTable.id eq key } }
    }
}

data class AuditLogRecord(val logId: String, val actorUserId: String?, val actorRole: String, val action: String, val targetId: String, val createdAt: Long)

class PgAuditLogStore {
    fun append(actorUserId: String?, actorRole: String, action: String, targetId: String) {
        transaction {
            AuditLogsTable.insert {
                it[id] = UUID.randomUUID()
                it[AuditLogsTable.actorUserId] = actorUserId?.uuidOrNull()
                it[AuditLogsTable.actorRole] = actorRole
                it[AuditLogsTable.action] = action
                it[AuditLogsTable.targetId] = targetId
                it[createdAt] = System.currentTimeMillis()
            }
        }
    }

    fun recent(limit: Int = 100): List<AuditLogRecord> = transaction {
        AuditLogsTable.selectAll().limit(limit).map { r ->
            AuditLogRecord(
                logId = r[AuditLogsTable.id].toString(),
                actorUserId = r[AuditLogsTable.actorUserId]?.toString(),
                actorRole = r[AuditLogsTable.actorRole],
                action = r[AuditLogsTable.action],
                targetId = r[AuditLogsTable.targetId],
                createdAt = r[AuditLogsTable.createdAt]
            )
        }.sortedByDescending { it.createdAt }
    }
}

class PgTutorFeedbackStore {
    fun record(unitId: String, rating: String, reportUnsafe: Boolean, commentText: String) {
        transaction {
            TutorFeedbackTable.insert {
                it[id] = UUID.randomUUID()
                it[TutorFeedbackTable.unitId] = unitId
                it[TutorFeedbackTable.rating] = rating
                it[TutorFeedbackTable.reportUnsafe] = reportUnsafe
                it[TutorFeedbackTable.commentText] = commentText.take(500)
                it[createdAt] = System.currentTimeMillis()
            }
        }
    }
}
