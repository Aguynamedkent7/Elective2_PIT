import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Google's published AdMob sample IDs: they only ever serve test ads (docs/RELEASE.md).
val admobTestAppId = "ca-app-pub-3940256099942544~3347511713"
val admobTestBannerId = "ca-app-pub-3940256099942544/9214589741"

android {
    namespace = "app.numlab"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.numlab"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("numlab.versionCode").get().toInt()
        versionName = providers.gradleProperty("numlab.versionName").get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["admobAppId"] = admobTestAppId
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$admobTestBannerId\"")
    }

    // Upload key lives outside the repo; keystore.properties is git-ignored (docs/RELEASE.md).
    val ks = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f -> Properties().apply { f.inputStream().use(::load) } }
    signingConfigs {
        if (ks != null) {
            create("upload") {
                storeFile = file(ks.getProperty("storeFile"))
                storePassword = ks.getProperty("storePassword")
                keyAlias = ks.getProperty("keyAlias")
                keyPassword = ks.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("upload")
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Real IDs apply to release builds only; debug builds always stay on test ads.
            manifestPlaceholders["admobAppId"] = providers.gradleProperty("numlab.admob.appId").getOrElse(admobTestAppId)
            buildConfigField("String", "ADMOB_BANNER_ID",
                "\"${providers.gradleProperty("numlab.admob.bannerId").getOrElse(admobTestBannerId)}\"")
        }
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin { jvmToolchain(21) }

// #24: a Play build must not ship test ads or an unsigned bundle. Packaging a release fails when the AdMob IDs
// or keystore.properties are missing. `-Pnumlab.releaseCheck=false` skips this for local test builds
// (docs/RELEASE.md). Compile, lint and unit-test tasks for the release variant are unaffected.
val releaseConfigProblems: List<String> = buildList {
    // Format: app ID ca-app-pub-<16 digits>~<10 digits>, banner ID ca-app-pub-<16 digits>/<10 digits>.
    val appId = providers.gradleProperty("numlab.admob.appId").orNull
    val bannerId = providers.gradleProperty("numlab.admob.bannerId").orNull
    fun check(key: String, id: String?, sep: Char, testId: String) {
        when {
            id == null -> add("$key is not set (release would serve test ads)")
            id == testId || id.startsWith("ca-app-pub-3940256099942544") -> add("$key is Google's test ID")
            !Regex("""ca-app-pub-\d{16}$sep\d{10}""").matches(id) ->
                add("$key should look like ca-app-pub-0000000000000000${sep}0000000000")
        }
    }
    check("numlab.admob.appId", appId, '~', admobTestAppId)
    check("numlab.admob.bannerId", bannerId, '/', admobTestBannerId)
    if (isEmpty() && appId?.substringBefore('~') != bannerId?.substringBefore('/')) {
        add("numlab.admob.appId and numlab.admob.bannerId belong to different AdMob accounts")
    }
    if (!rootProject.file("keystore.properties").exists()) add("keystore.properties is missing (release would be unsigned)")
}
val releaseCheck = providers.gradleProperty("numlab.releaseCheck").map { it != "false" }.getOrElse(true)
val checkReleaseConfig = tasks.register("checkReleaseConfig") {
    description = "Fails a release build that would ship test ads or be unsigned (#24)."
    val problems = if (releaseCheck) releaseConfigProblems else emptyList()
    doLast {
        if (problems.isNotEmpty()) {
            throw GradleException(
                "Release build is not configured:\n" + problems.joinToString("\n") { "  - $it" } +
                    "\nSee docs/RELEASE.md, or pass -Pnumlab.releaseCheck=false for a local test build.",
            )
        }
    }
}
tasks.configureEach {
    if (name == "packageRelease" || name == "packageReleaseBundle") dependsOn(checkReleaseConfig)
}

dependencies {
    implementation(project(":ui"))
    implementation(project(":data"))
    implementation(project(":domain"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    implementation(libs.room.runtime)
    implementation(libs.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)
    ksp(libs.hilt.compiler)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.compose.ui.test.manifest)
}
