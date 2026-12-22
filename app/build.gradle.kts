import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/** Reads an untracked properties file; environment variables of the same name take precedence. */
fun secrets(fileName: String): (String) -> String {
    val text = providers.fileContents(rootProject.layout.projectDirectory.file(fileName)).asText.orNull
    val values = Properties().apply { text?.let { load(it.reader()) } }
    return { key -> providers.environmentVariable(key).orNull ?: values.getProperty(key).orEmpty() }
}

val monetization = secrets("monetization.properties")
val signing = secrets("keystore.properties")

// Public sample IDs from the AdMob documentation. They only ever serve test ads.
val testAdMobAppId = "ca-app-pub-3940256099942544~3347511713"
val testRewardedId = "ca-app-pub-3940256099942544/5224354917"
val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"

android {
    namespace = "com.sortpuzzle.studio"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.sortpuzzle.studio.fruity"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "PRODUCT_REMOVE_ADS", "\"${monetization("BILLING_REMOVE_ADS_ID").ifEmpty { "remove_ads" }}\"")
        buildConfigField("String", "PRODUCT_PREMIUM", "\"${monetization("BILLING_PREMIUM_ID").ifEmpty { "premium" }}\"")
        buildConfigField("String", "PLAY_LICENSE_KEY", "\"${monetization("PLAY_LICENSE_KEY")}\"")
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"${monetization("PRIVACY_POLICY_URL")}\"")
    }

    signingConfigs {
        if (signing("KEYSTORE_FILE").isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(signing("KEYSTORE_FILE"))
                storePassword = signing("KEYSTORE_PASSWORD")
                keyAlias = signing("KEY_ALIAS")
                keyPassword = signing("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["adMobAppId"] = testAdMobAppId
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"$testRewardedId\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$testInterstitialId\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            // The SDK refuses to start without a well-formed app ID, so the manifest falls back to
            // the sample one. Empty unit IDs switch ads off entirely (see AdsConfig).
            manifestPlaceholders["adMobAppId"] = monetization("ADMOB_APP_ID").ifEmpty { testAdMobAppId }
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"${monetization("ADMOB_REWARDED_ID")}\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${monetization("ADMOB_INTERSTITIAL_ID")}\"")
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

    androidResources {
        // SoundPool and MediaPlayer open the files directly, which needs them stored uncompressed.
        noCompress += "ogg"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "3g"
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            it.systemProperty("screenshots.dir", layout.buildDirectory.dir("screenshots").get().asFile.path)
        }
    }

    packaging {
        resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        // Versions are pinned deliberately as a tested set; see BUILD_GUIDE.md.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(libs.billing.ktx)

    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
}
