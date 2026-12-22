package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.db.PublishedAuditTable
import co.tusome.cbe.backend.db.PublishedUnitsTable
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

class PublicationService {

    fun isPublished(unitId: String, contentHash: String): Boolean {
        return transaction {
            PublishedUnitsTable.selectAll().where {
                (PublishedUnitsTable.unitId eq unitId) and
                (PublishedUnitsTable.contentHash eq contentHash) and
                (PublishedUnitsTable.revoked eq false)
            }.singleOrNull() != null
        }
    }

    fun publishUnit(
        unitId: String,
        contentHash: String,
        corpusVersion: String,
        rawJsonText: String,
        adminAccount: UserAccount
    ): Result<Unit> {
        if (adminAccount.role != "ADMIN" || adminAccount.userId.isBlank()) {
            return Result.failure(IllegalArgumentException("Unauthorized: only authorized active administrators can publish curriculum"))
        }
        // Requirement A: Pre-transaction validation checks
        if (unitId.isBlank()) return Result.failure(IllegalArgumentException("unitId cannot be blank"))
        if (contentHash.isBlank() || contentHash.length != 64 || !contentHash.all { it in "0123456789abcdefABCDEF" }) {
            return Result.failure(IllegalArgumentException("contentHash must be exactly 64 hexadecimal characters"))
        }
        if (corpusVersion.isBlank()) return Result.failure(IllegalArgumentException("corpusVersion cannot be blank"))

        val unit = runCatching {
            kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(co.tusome.cbe.domain.model.CurriculumUnit.serializer(), rawJsonText)
        }.getOrNull() ?: return Result.failure(IllegalArgumentException("Invalid curriculum unit JSON structure"))

        if (unitId != unit.unitId || contentHash != unit.contentHash) {
            return Result.failure(IllegalArgumentException("unitId or contentHash mismatch with decoded unit payload"))
        }

        if (!CurriculumVerifier.verifyUnit(rawJsonText, unit)) {
            return Result.failure(IllegalArgumentException("Publication failed: content hash recomputation mismatch or invalid eligibility"))
        }

        val now = System.currentTimeMillis()
        try {
            transaction {
                val existing = PublishedUnitsTable.selectAll().where { PublishedUnitsTable.unitId eq unitId }.singleOrNull()
                if (existing != null) {
                    PublishedUnitsTable.update({ PublishedUnitsTable.unitId eq unitId }) {
                        it[PublishedUnitsTable.contentHash] = contentHash
                        it[PublishedUnitsTable.corpusVersion] = corpusVersion
                        it[publisherUserId] = UUID.fromString(adminAccount.userId)
                        it[publisherEmail] = adminAccount.email
                        it[publishedAt] = now
                        it[revoked] = false
                        it[revokedAt] = null
                        it[revokeReason] = null
                    }
                } else {
                    PublishedUnitsTable.insert {
                        it[PublishedUnitsTable.unitId] = unitId
                        it[PublishedUnitsTable.contentHash] = contentHash
                        it[PublishedUnitsTable.corpusVersion] = corpusVersion
                        it[publisherUserId] = UUID.fromString(adminAccount.userId)
                        it[publisherEmail] = adminAccount.email
                        it[publishedAt] = now
                        it[revoked] = false
                    }
                }
                // Requirement E: Transactional audit record insertion
                PublishedAuditTable.insert {
                    it[auditId] = UUID.randomUUID()
                    it[PublishedAuditTable.unitId] = unitId
                    it[action] = "PUBLISHED"
                    it[actorUserId] = UUID.fromString(adminAccount.userId)
                    it[actorEmail] = adminAccount.email
                    it[timestamp] = now
                    it[details] = "Published version $corpusVersion with hash $contentHash"
                }
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return Result.success(Unit)
    }

    fun revokeUnit(unitId: String, reason: String, adminAccount: UserAccount): Result<Unit> {
        if (adminAccount.role != "ADMIN" || adminAccount.userId.isBlank()) {
            return Result.failure(IllegalArgumentException("Unauthorized: only active administrators can revoke curriculum units"))
        }
        if (unitId.isBlank()) return Result.failure(IllegalArgumentException("unitId cannot be blank"))
        if (reason.isBlank()) return Result.failure(IllegalArgumentException("Revocation reason cannot be blank"))

        val now = System.currentTimeMillis()
        try {
            transaction {
                val updated = PublishedUnitsTable.update({ (PublishedUnitsTable.unitId eq unitId) and (PublishedUnitsTable.revoked eq false) }) {
                    it[revoked] = true
                    it[revokedAt] = now
                    it[revokeReason] = reason
                }
                if (updated == 0) throw IllegalArgumentException("Active publication record not found for unit ID: $unitId")

                PublishedAuditTable.insert {
                    it[auditId] = UUID.randomUUID()
                    it[PublishedAuditTable.unitId] = unitId
                    it[action] = "REVOKED"
                    it[actorUserId] = UUID.fromString(adminAccount.userId)
                    it[actorEmail] = adminAccount.email
                    it[timestamp] = now
                    it[details] = "Revoked due to: $reason"
                }
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return Result.success(Unit)
    }
}
