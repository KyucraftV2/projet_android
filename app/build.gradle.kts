import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Les identifiants du serveur de battle sont des secrets : ils viennent de
// local.properties, que git ignore, et jamais du depot. Absents, la
// compilation reussit quand meme et l'ecran de battle l'explique.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun buildConfigString(value: String?): String =
    "\"" + (value ?: "").replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "fr.enssat.kanaquiz.kreiner_ablamart_vrouet"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "fr.enssat.kanaquiz.kreiner_ablamart_vrouet"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String", "BATTLE_SERVER_URL",
            buildConfigString("https://websockets-481512577946.europe-west9.run.app"),
        )
        buildConfigField(
            "String", "BATTLE_CLIENT_ID",
            buildConfigString(localProperties.getProperty("battle.clientId")),
        )
        buildConfigField(
            "String", "BATTLE_CLIENT_SECRET",
            buildConfigString(localProperties.getProperty("battle.clientSecret")),
        )
    }

    // Signature de l'APK release, fournie par la CI (voir docs/release.md) via
    // des variables d'environnement. Sans elles, le build release reste non
    // signe, comme avant : rien ne change pour un build local.
    val releaseKeystore = System.getenv("KANAQUIZ_KEYSTORE_FILE")
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("KANAQUIZ_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KANAQUIZ_KEY_ALIAS")
                keyPassword = System.getenv("KANAQUIZ_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
            if (releaseKeystore != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            // android.util.Log n'existe pas dans la JVM : sans cela, journaliser
            // une erreur dans un test unitaire leve "Method e not mocked".
            isReturnDefaultValues = true
        }
    }

    // Rend les JSON de res/raw accessibles au classpath des tests unitaires,
    // pour ne pas avoir a dupliquer kanji_jouyou.json (1 Mo) dans src/test/resources.
    sourceSets {
        getByName("test") {
            resources.srcDir("src/main/res/raw")
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.socketio.client)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}