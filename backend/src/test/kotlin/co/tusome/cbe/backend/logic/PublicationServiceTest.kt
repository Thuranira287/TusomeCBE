package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.db.DatabaseFactory
import co.tusome.cbe.backend.db.PublishedAuditTable
import co.tusome.cbe.backend.db.UsersTable
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import java.io.File
import java.util.UUID
import kotlin.test.*

class PublicationServiceTest {

    private val adminUserId = UUID.randomUUID()
    private val learnerUserId = UUID.randomUUID()

    private val adminAccount = UserAccount(
        userId = adminUserId.toString(),
        email = "admin_${adminUserId}@tusome.co.ke",
        passwordHash = "hash",
        role = "ADMIN",
        createdAt = System.currentTimeMillis()
    )

    private val learnerAccount = UserAccount(
        userId = learnerUserId.toString(),
        email = "learner_${learnerUserId}@tusome.co.ke",
        passwordHash = "hash",
        role = "LEARNER",
        createdAt = System.currentTimeMillis()
    )

    private val sampleJson = File("../curriculum-corpus/g4-math-1.6-fractions.json").readText()

    init {
        runCatching {
            DatabaseFactory.init()
            transaction {
                val adminUuid = adminUserId
                val learnerUuid = learnerUserId
                if (UsersTable.selectAll().where { UsersTable.id eq adminUuid }.singleOrNull() == null) {
                    UsersTable.insert {
                        it[UsersTable.id] = adminUuid
                        it[UsersTable.email] = adminAccount.email
                        it[UsersTable.passwordHash] = "hash"
                        it[UsersTable.role] = "ADMIN"
                        it[UsersTable.createdAt] = System.currentTimeMillis()
                    }
                }
                if (UsersTable.selectAll().where { UsersTable.id eq learnerUuid }.singleOrNull() == null) {
                    UsersTable.insert {
                        it[UsersTable.id] = learnerUuid
                        it[UsersTable.email] = learnerAccount.email
                        it[UsersTable.passwordHash] = "hash"
                        it[UsersTable.role] = "LEARNER"
                        it[UsersTable.createdAt] = System.currentTimeMillis()
                    }
                }
            }
        }
    }

    @Test
    fun learnerCannotPublishCurriculum() {
        val pubService = PublicationService()
        val result = pubService.publishUnit("g4-math-1.6-fractions", "b0486b30f77ae7f89e1425cb171188f7c6a55af588ea322be10375321caafe72", "v1", sampleJson, learnerAccount)
        assertTrue(result.isFailure, "Learner role must be rejected from publishing")
    }

    @Test
    fun invalidHashFormatIsRejectedBeforeTransaction() {
        val pubService = PublicationService()
        val result = pubService.publishUnit("g4-math-1.6-fractions", "invalid-short-hash", "v1", sampleJson, adminAccount)
        assertTrue(result.isFailure, "Invalid 64-char hex hash must fail validation")
    }

    @Test
    fun mismatchedHashIsRejected() {
        val pubService = PublicationService()
        val wrongHash = "0000000000000000000000000000000000000000000000000000000000000000"
        val result = pubService.publishUnit("g4-math-1.6-fractions", wrongHash, "v1", sampleJson, adminAccount)
        assertTrue(result.isFailure, "Mismatched hash must fail publication")
    }

    @Test
    fun adminCanPublishRevokeAndAuditPersist() {
        val pubService = PublicationService()
        val hash = "b0486b30f77ae7f89e1425cb171188f7c6a55af588ea322be10375321caafe72"

        val pubResult = pubService.publishUnit("g4-math-1.6-fractions", hash, "v1", sampleJson, adminAccount)
        assertTrue(pubResult.isSuccess, "Admin must be able to publish valid unit")

        assertTrue(pubService.isPublished("g4-math-1.6-fractions", hash), "Unit must be reported as published")

        val auditCount = transaction {
            PublishedAuditTable.selectAll().where { PublishedAuditTable.unitId eq "g4-math-1.6-fractions" }.count()
        }
        assertTrue(auditCount > 0, "Audit event must be persisted transactionally")

        val revokeResult = pubService.revokeUnit("g4-math-1.6-fractions", "Content outdated", adminAccount)
        assertTrue(revokeResult.isSuccess, "Admin must be able to revoke published unit")

        assertFalse(pubService.isPublished("g4-math-1.6-fractions", hash), "Revoked unit must no longer be published")
    }
}
