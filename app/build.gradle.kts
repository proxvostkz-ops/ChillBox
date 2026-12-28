plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.chill.box"
    compileSdk = 36

    defaultConfig {
        // Unique applicationId for Google Play (change once before first Play Console upload if desired)
        applicationId = "com.coldstar.chillbox"
        minSdk = 26
        targetSdk = 36
        versionCode = 106
        versionName = "3.0.65"
        val key = providers.gradleProperty("CHILLTOWN_PLAY_PUBLIC_KEY").orNull.orEmpty().trim()
        require(key.matches(Regex("[a-zA-Z0-9+/=]*")))
        buildConfigField("String", "TOWN_PLAY_KEY", "\"$key\"")
    }

    sourceSets {
        getByName("release").java.srcDir("src/play/java")
        getByName("debug").java.srcDir("src/play/java")
    }

    buildTypes {
        create("preview") {
            initWith(getByName("debug"))
            isDebuggable = false
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            matchingFallbacks += "release"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    androidResources {
        noCompress += listOf("ogg", "mp3", "m4a", "wav", "webp")
    }
}

dependencies {
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    "debugImplementation"("com.android.billingclient:billing:8.3.0")
    "releaseImplementation"("com.android.billingclient:billing:8.3.0")
    testImplementation("junit:junit:4.13.2")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    debugImplementation(libs.androidx.ui.tooling)
}
