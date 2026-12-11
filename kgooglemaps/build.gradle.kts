import org.gradle.api.Action
import org.gradle.api.Task
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinCocoapods)
    alias(libs.plugins.mavenPublish)
    alias(libs.plugins.klibsIoNotifier)
}

val libraryGroup: String by project
val libraryVersion: String by project
val githubRepoUrl: String by project
val developerId: String by project
val developerName: String by project
val developerUrl: String by project

kotlin {
    applyDefaultHierarchyTemplate()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    iosArm64()
    iosSimulatorArm64()

    androidLibrary {
        namespace = "io.github.johnsafwat.kgooglemaps"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }

        withHostTest {}
    }

    cocoapods {
        summary = "Modular Compose Multiplatform Google Maps UI and runtime location permissions for Android and iOS"
        homepage = githubRepoUrl
        version = libraryVersion
        ios.deploymentTarget = "15.0"
        noPodspec()

        val cinteropFix = listOf("-compiler-option", "-Wno-incompatible-sysroot")

        pod("GoogleMaps") {
            moduleName = "GoogleMaps"
            version = libs.versions.pods.google.maps.get()
            extraOpts += listOf("-compiler-option", "-fmodules") + cinteropFix
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":kgooglemaps-location"))
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            implementation(libs.compose.material3)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.ktx)
            implementation(libs.androidx.core.ktx)
            implementation(libs.maps.compose)
            implementation(libs.play.services.maps)
        }
    }
}

// Xcode 15+ compatibility fix for synthetic CocoaPods xcconfig files (configuration-cache safe)
class FixDtToolchainAction(
    private val targetFilesDir: Provider<Directory>,
) : Action<Task> {
    override fun execute(task: Task) {
        val syntheticDir = targetFilesDir.get().asFile
        if (syntheticDir.exists()) {
            syntheticDir
                .walkTopDown()
                .filter { it.extension == "xcconfig" }
                .forEach { xcconfig ->
                    val content = xcconfig.readText()
                    if (content.contains("DT_TOOLCHAIN_DIR")) {
                        xcconfig.writeText(content.replace("DT_TOOLCHAIN_DIR", "TOOLCHAIN_DIR"))
                    }
                }
        }
    }
}

val syntheticPodsTargetFilesDir = layout.buildDirectory.dir("cocoapods/synthetic/ios/Pods/Target Support Files")
tasks.configureEach {
    if (name.startsWith("podBuild")) {
        doFirst(FixDtToolchainAction(syntheticPodsTargetFilesDir))
    }
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)

    val hasSigningConfig = providers.gradleProperty("signingInMemoryKey").isPresent ||
        providers.gradleProperty("signing.keyId").isPresent ||
        providers.gradleProperty("signing.gnupg.keyName").isPresent ||
        providers.environmentVariable("ORG_GRADLE_PROJECT_signingInMemoryKey").isPresent
    val isCentralPublish = gradle.startParameter.taskNames.any {
        it.contains("MavenCentral", ignoreCase = true) || it.contains("Release", ignoreCase = true)
    }
    if (hasSigningConfig || isCentralPublish) {
        signAllPublications()
    }

    coordinates(libraryGroup, "kgooglemaps", libraryVersion)

    pom {
        name.set("KGoogleMaps")
        description.set(
            "Modular Compose Multiplatform Google Maps view (Android maps-compose & iOS GMSMapView) " +
                "with runtime location permissions, permission rationale UI, markers, bounds, and picker mode.",
        )
        inceptionYear.set("2026")
        url.set(githubRepoUrl)
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set(developerId)
                name.set(developerName)
                url.set(developerUrl)
            }
        }
        scm {
            url.set(githubRepoUrl)
            connection.set("scm:git:${githubRepoUrl.replace("https://", "git://")}.git")
            developerConnection.set("scm:git:ssh://git@${githubRepoUrl.removePrefix("https://")}.git")
        }
    }
}
