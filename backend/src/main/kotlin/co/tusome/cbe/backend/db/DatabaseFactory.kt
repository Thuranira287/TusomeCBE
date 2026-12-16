package co.tusome.cbe.backend.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database

object DatabaseFactory {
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
        return dataSource
    }
}
