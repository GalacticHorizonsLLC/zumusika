plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.galactichorizons.zumusika.wear"
    compileSdk = 37

    defaultConfig {
        // Must match phone app's applicationId for Wearable Data Layer & unified Play Store listing
        applicationId = "com.galactichorizons.zumusika"
        minSdk = 30
        targetSdk = 37
        val verNum = (project.findProperty("zumusikaVersionNumber") as String?)?.toIntOrNull() ?: 1
        val verName = (project.findProperty("zumusikaVersionName") as String?) ?: "1.0.0"
        // Separate versionCode range so phone (10000+n) and watch (20000+n) publish simultaneously on Play Store
        versionCode = 20000 + verNum
        versionName = verName
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)

    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.wearable)
    implementation(libs.androidx.fragment.ktx)
}
