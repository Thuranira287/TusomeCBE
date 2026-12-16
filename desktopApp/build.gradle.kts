plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
}

compose.desktop {
    application {
        mainClass = "co.tusome.cbe.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg,
                          org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
                          org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb)
            packageName = "TusomeCBE"
            packageVersion = "1.0.0"
            macOS { iconFile.set(project.file("src/jvmMain/resources/app_icon.icns")) }
            windows { iconFile.set(project.file("src/jvmMain/resources/app_icon.ico")) }
            linux { iconFile.set(project.file("src/jvmMain/resources/app_icon.png")) }
        }
    }
}
