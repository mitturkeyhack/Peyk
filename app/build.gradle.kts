import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Firebase dosyası varsa bildirim eklentisi devreye girer
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val peykProps = Properties().apply {
    val f = rootProject.file("peyk.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun prop(name: String, default: String = ""): String =
    System.getenv(name) ?: peykProps.getProperty(name) ?: default

android {
    namespace = "com.erkam.peyk"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.erkam.peyk"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("PEYK_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("PEYK_VERSION_NAME") ?: "1.0.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            if (System.getenv("PEYK_TEST_ABI") != null) abiFilters += "x86_64"
        }

        buildConfigField("String", "SUPABASE_URL", "\"${prop("SUPABASE_URL", "https://dhkhlptixkbyennclhji.supabase.co")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${prop("SUPABASE_KEY", "sb_publishable_TSKGByByQcjLoa5F7FseeQ_bMDGErae")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${prop("GOOGLE_WEB_CLIENT_ID", "1030080823258-970is25dnpg2c9ku33qposjbpovbvu0k.apps.googleusercontent.com")}\"")
        buildConfigField("String", "LIVEKIT_URL", "\"${prop("LIVEKIT_URL")}\"")
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("PEYK_KEYSTORE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("PEYK_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PEYK_KEY_ALIAS") ?: "peyk"
                keyPassword = System.getenv("PEYK_KEY_PASSWORD") ?: System.getenv("PEYK_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (System.getenv("PEYK_KEYSTORE") != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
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
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-process:2.10.0")
    implementation("androidx.navigation:navigation-compose:2.9.6")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.work:work-runtime-ktx:2.10.5")

    implementation(platform("io.github.jan-tennert.supabase:bom:3.9.0"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:postgrest-kt")
    implementation("io.github.jan-tennert.supabase:realtime-kt")
    implementation("io.github.jan-tennert.supabase:storage-kt")
    implementation("io.github.jan-tennert.supabase:functions-kt")
    implementation("io.ktor:ktor-client-okhttp:3.6.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")

    implementation("io.coil-kt.coil3:coil-compose:3.6.3")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.6.3")

    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    implementation(platform("com.google.firebase:firebase-bom:34.6.0"))
    implementation("com.google.firebase:firebase-messaging")

    implementation("io.livekit:livekit-android:2.31.0")

    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
