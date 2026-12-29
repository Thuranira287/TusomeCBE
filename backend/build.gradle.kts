import org.gradle.api.tasks.JavaExec

plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
    application
}

application {
    mainClass.set("co.tusome.cbe.backend.ApplicationKt")
}

tasks.withType<JavaExec> {
    environment("DATABASE_URL", "jdbc:postgresql://localhost:5433/tusome")
    environment("DATABASE_USER", "tusome")
    environment("DATABASE_PASSWORD", "tusome-secret")
}

dependencies {
    // Reuses :shared's DTOs (TutorTurnRequest, ChallengeExam, etc.) directly — the
    // backend and every client app compile against the exact same classes, so the
    // contract can't silently drift the way hand-duplicated DTOs on each side could.
    implementation(project(":shared")) {
        // The shared UI uses Coil's Ktor 3 network adapter. The backend runs Ktor
        // 2.3.12, so keep that client-only adapter out of the server runtime.
        exclude(group = "io.coil-kt.coil3", module = "coil-network-ktor3")
    }

    implementation("io.ktor:ktor-server-core:2.3.12")
    implementation("io.ktor:ktor-server-netty:2.3.12")
    implementation("io.ktor:ktor-server-content-negotiation:2.3.12")
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.12")
    implementation("io.ktor:ktor-server-cors:2.3.12")
    implementation("io.ktor:ktor-server-call-logging:2.3.12")
    implementation("io.ktor:ktor-server-status-pages:2.3.12")
    implementation("io.ktor:ktor-server-auth:2.3.12")
    implementation("at.favre.lib:bcrypt:0.10.2")

    implementation("org.jetbrains.exposed:exposed-core:0.50.1")
    implementation("org.jetbrains.exposed:exposed-jdbc:0.50.1")
    implementation("org.postgresql:postgresql:42.7.3")
    implementation("com.zaxxer:HikariCP:5.1.0")
    implementation("org.flywaydb:flyway-core:10.17.0")
    implementation("org.flywaydb:flyway-database-postgresql:10.17.0")
    implementation("ch.qos.logback:logback-classic:1.5.6")

    // Outbound HTTP client — needed to call Safaricom Daraja and Airtel Money APIs
    // for payment processing. CIO engine (not OkHttp/Darwin, which are client-side
    // engines used by :shared for talking TO this backend) is the standard Ktor
    // server-side outbound engine.
    implementation("io.ktor:ktor-client-core:2.3.12")
    implementation("io.ktor:ktor-client-cio:2.3.12")
    implementation("io.ktor:ktor-client-content-negotiation:2.3.12")

    testImplementation("io.ktor:ktor-server-tests:2.3.12")
    testImplementation("org.jetbrains.kotlin:kotlin-test:2.0.20")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5:2.0.20")
}

kotlin {
    jvmToolchain(17)
}

tasks.test {
    useJUnitPlatform()
    environment("DATABASE_URL", System.getenv("DATABASE_URL") ?: "jdbc:postgresql://localhost:5433/tusome")
    environment("DATABASE_USER", System.getenv("DATABASE_USER") ?: "tusome")
    environment("DATABASE_PASSWORD", System.getenv("DATABASE_PASSWORD") ?: "tusome-secret")
}
