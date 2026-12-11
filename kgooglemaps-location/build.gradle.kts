import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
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

    iosArm64()
    iosSimulatorArm64()
    iosX64()

    androidLibrary {
        namespace = "io.github.johnsafwat.kgooglemaps.location"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }

        withHostTest {}
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.ktx)
            implementation(libs.androidx.core.ktx)
            implementation(libs.play.services.location)
            implementation(libs.kotlinx.coroutines.play.services)
        }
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

    coordinates(libraryGroup, "kgooglemaps-location", libraryVersion)

    pom {
        name.set("KGoogleMaps Location")
        description.set(
            "Modular Kotlin Multiplatform runtime location permission, rationale, GPS settings " +
                "resolution, and current-location provider for Android and iOS.",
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
