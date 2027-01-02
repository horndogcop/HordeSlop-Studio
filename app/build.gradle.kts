plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "net.hordeslop.studio"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    val releaseKeystorePath = System.getenv("ANDROID_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    val releaseKeystoreFile = releaseKeystorePath?.let(::file)?.takeIf { it.exists() }
    val debugKeystorePath = System.getenv("ANDROID_DEBUG_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    val debugKeystoreFile = debugKeystorePath?.let(::file)?.takeIf { it.exists() }
    val overrideVersionCode = findProperty("versionCode")?.toString()?.toIntOrNull()
    val overrideVersionName = findProperty("versionName")?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    val overrideVersionCodename = findProperty("versionCodename")?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    defaultConfig {
        fun gitOutput(vararg args: String): String? = runCatching {
            val exec = providers.exec {
                isIgnoreExitValue = true
                commandLine(*args)
            }
            if (exec.result.get().exitValue == 0) {
                exec.standardOutput.asText.get().trim().takeIf { it.isNotEmpty() }
            } else {
                null
            }
        }.getOrNull()

        val defaultGitVersionCode = gitOutput("git", "rev-list", "--count", "HEAD")
            ?.toIntOrNull()
            ?.plus(10)
            ?: 360

        applicationId = "net.hordeslop.studio"
        minSdk = 24
        targetSdk = 35
        versionCode = overrideVersionCode ?: defaultGitVersionCode
        versionName = overrideVersionName ?: "1.1.0-beta.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "AI_ATTRIBUTION_MODEL", "\"models/gemini-4-hydrogen, Gemini 3.5 flash lite, Gemini flash latest via Google AI Studio; Grok (via grok.com); Claude (via duck.ai)\"")
        buildConfigField("String", "REPO_URL", "\"https://github.com/horndogcop/hordeslop-studio\"")

        fun escapeBuildConfigString(value: String): String =
            value.replace("\\", "\\\\").replace("\"", "\\\"")

        val gitBranch = System.getenv("GITHUB_HEAD_REF")?.trim()?.takeIf { it.isNotEmpty() }
            ?: System.getenv("GITHUB_REF_NAME")?.trim()?.takeIf { it.isNotEmpty() && !it.endsWith("/merge") }
            ?: gitOutput("git", "rev-parse", "--abbrev-ref", "HEAD")?.takeIf { it != "HEAD" }
            ?: "detached"
        val gitCommit = gitOutput("git", "rev-parse", "--short", "HEAD") ?: "unknown"
        val gitTag = gitOutput("git", "describe", "--tags", "--abbrev=0")
            ?: gitOutput("git", "describe", "--tags", "--always")
            ?: "untagged"

        val defaultGitCodename = run {
            val branchDesc = if (gitBranch != "detached" && gitBranch.isNotEmpty()) {
                gitOutput("git", "config", "branch.$gitBranch.description")
            } else null
            if (!branchDesc.isNullOrBlank()) {
                return@run branchDesc.lines().firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            }
            if (gitTag != "untagged" && gitTag.isNotEmpty()) {
                val tagSubject = gitOutput("git", "tag", "-l", "--format=%(contents:subject)", gitTag)
                if (!tagSubject.isNullOrBlank()) {
                    return@run tagSubject.lines().firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                }
            }
            null
        }
        val versionCodename = overrideVersionCodename ?: defaultGitCodename ?: ""

        buildConfigField("String", "GIT_BRANCH", "\"${escapeBuildConfigString(gitBranch)}\"")
        buildConfigField("String", "GIT_COMMIT", "\"${escapeBuildConfigString(gitCommit)}\"")
        buildConfigField("String", "GIT_TAG", "\"${escapeBuildConfigString(gitTag)}\"")
        buildConfigField("String", "VERSION_CODENAME", "\"${escapeBuildConfigString(versionCodename)}\"")

        fun loadDotEnv(dotEnvFile: java.io.File): Map<String, String> {
            if (!dotEnvFile.isFile) return emptyMap()
            return buildMap {
                dotEnvFile.readLines(Charsets.UTF_8).forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    val eqIdx = line.indexOf('=')
                    if (eqIdx <= 0) return@forEach
                    val k = line.substring(0, eqIdx).trim()
                    var v = line.substring(eqIdx + 1).trim()
                    if (v.length >= 2 && ((v.startsWith("\"") && v.endsWith("\"")) || (v.startsWith("'") && v.endsWith("'")))) {
                        v = v.substring(1, v.length - 1)
                    }
                    if (k.isNotEmpty()) put(k, v)
                }
            }
        }

        val dotEnvValues = loadDotEnv(rootProject.file(".env"))
        fun resolveSecretConfig(name: String): String =
            findProperty(name)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() }
                ?: dotEnvValues[name]?.trim()?.takeIf { it.isNotEmpty() }
                ?: ""

        val embeddedSharedApiKey = resolveSecretConfig("HORDE_SHARED_API_KEY")
        val embeddedSharedMaxConcurrent = resolveSecretConfig("HORDE_SHARED_KEY_MAX_CONCURRENT")
            .toIntOrNull()
            ?.coerceIn(1, 30)
            ?: 5
        val embeddedSharedMaxUses = resolveSecretConfig("HORDE_SHARED_KEY_MAX_USES")
            .toIntOrNull()
            ?.coerceAtLeast(0)
            ?: 0

        buildConfigField("String", "EMBEDDED_SHARED_API_KEY", "\"${escapeBuildConfigString(embeddedSharedApiKey)}\"")
        buildConfigField("int", "EMBEDDED_SHARED_KEY_MAX_CONCURRENT", "$embeddedSharedMaxConcurrent")
        buildConfigField("int", "EMBEDDED_SHARED_KEY_MAX_USES", "$embeddedSharedMaxUses")
    }

    signingConfigs {
        if (releaseKeystoreFile != null) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
        if (debugKeystoreFile != null) {
            create("ciDebug") {
                storeFile = debugKeystoreFile
                storePassword = System.getenv("ANDROID_DEBUG_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("ANDROID_DEBUG_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("ANDROID_DEBUG_KEY_PASSWORD") ?: "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (releaseKeystoreFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            if (debugKeystoreFile != null) {
                signingConfig = signingConfigs.getByName("ciDebug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

tasks.withType<Test>().configureEach {
    maxHeapSize = "1536m"
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
    systemProperty("robolectric.dependency.repo.id", "gcs-maven-central")
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
