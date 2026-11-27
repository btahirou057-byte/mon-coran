plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Le plugin Google Services n'est appliqué que si google-services.json est présent.
// Dans GitHub Actions, ce fichier est créé à partir du secret GOOGLE_SERVICES_JSON.
val hasGoogleServices = file("google-services.json").exists()
if (hasGoogleServices) {
    apply(plugin = "com.google.gms.google-services")
}

// Valeurs lues depuis les variables d'environnement (secrets GitHub), jamais écrites dans le code.
fun env(name: String): String = System.getenv(name) ?: ""
fun quoted(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.zolchat.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.zolchat.app"
        minSdk = 24
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")

        buildConfigField("boolean", "FIREBASE_CONFIGURED", hasGoogleServices.toString())
        buildConfigField("String", "TURN_URLS", quoted(env("TURN_URLS")))
        buildConfigField("String", "TURN_USERNAME", quoted(env("TURN_USERNAME")))
        buildConfigField("String", "TURN_PASSWORD", quoted(env("TURN_PASSWORD")))

        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        // Clé de signature stable fournie par le secret ZOLCHAT_KEYSTORE_BASE64 (voir README).
        // Une clé stable est nécessaire pour la connexion par SMS (empreinte SHA-1 dans Firebase)
        // et pour pouvoir installer les nouvelles versions par-dessus l'ancienne.
        val keystorePath = System.getenv("ZOLCHAT_KEYSTORE_PATH")
        if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
            create("zolchat") {
                storeFile = file(keystorePath)
                storePassword = env("ZOLCHAT_KEYSTORE_PASSWORD")
                keyAlias = env("ZOLCHAT_KEY_ALIAS")
                keyPassword = env("ZOLCHAT_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("zolchat")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("zolchat")?.let { signingConfig = it }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // AndroidX
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-messaging")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // Images et vidéos
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")
    implementation("androidx.media3:media3-exoplayer:1.5.0")
    implementation("androidx.media3:media3-ui:1.5.0")

    // Numéros de téléphone (format international)
    implementation("com.googlecode.libphonenumber:libphonenumber:8.13.52")

    // WebRTC (appels audio / vidéo)
    implementation("io.getstream:stream-webrtc-android:1.3.10")
}
