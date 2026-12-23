package co.tusome.cbe.backend.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database

object DatabaseFactory {
    @Volatile
    private var connectionPool: HikariDataSource? = null

    fun init(): HikariDataSource {
        val url = System.getenv("DATABASE_URL") ?: error("DATABASE_URL is not set")
        val config = HikariConfig().apply {
            jdbcUrl = url
            username = System.getenv("DATABASE_USER")
            password = System.getenv("DATABASE_PASSWORD")
            maximumPoolSize = System.getenv("DATABASE_POOL_SIZE")?.toIntOrNull() ?: 10
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_READ_COMMITTED"
            validate()
        }
        val dataSource = HikariDataSource(config)
        Flyway.configure().dataSource(dataSource).load().migrate()
        Database.connect(dataSource)
        connectionPool = dataSource
        return dataSource
    }

    fun isReady(): Boolean = runCatching {
        val pool = connectionPool ?: return false
        pool.connection.use { connection -> connection.isValid(2) }
    }.getOrDefault(false)

    fun poolSnapshot(): Map<String, Int> {
        val bean = connectionPool?.hikariPoolMXBean
            ?: return mapOf("active" to 0, "idle" to 0, "total" to 0, "waiting" to 0)
        return mapOf(
            "active" to bean.activeConnections,
            "idle" to bean.idleConnections,
            "total" to bean.totalConnections,
            "waiting" to bean.threadsAwaitingConnection
        )
    }
}
