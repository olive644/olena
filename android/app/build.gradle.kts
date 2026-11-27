plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.paparazzi)
}

android {
    namespace = "olenastudy.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        // Mesmo id do app publicado como PWA, para a versão nativa entrar como atualização.
        applicationId = "olenastudy.app"
        minSdk = 26
        targetSdk = 36
        // O versionCode precisa ser maior que o maior já enviado à Play Store (confira no Play Console).
        versionCode = 10
        versionName = "2.0.0-dev"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Projeto Firebase da conta (chaves públicas por definição, mas fora do repositório). Sem elas a conta
        // fica "não configurada" e o app não faz nenhuma requisição de login. Ver docs/ACCOUNT_SYNC_SETUP.md.
        // Passe por gradle.properties do usuário ou -P: olena.firebase.apiKey, olena.firebase.projectId, olena.firebase.databaseUrl.
        fun accountProperty(name: String): String = providers.gradleProperty(name).getOrElse("").replace("\"", "").replace("\\", "")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${accountProperty("olena.firebase.apiKey")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${accountProperty("olena.firebase.projectId")}\"")
        buildConfigField("String", "FIREBASE_DATABASE_URL", "\"${accountProperty("olena.firebase.databaseUrl")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${accountProperty("olena.google.webClientId")}\"")
    }

    buildTypes {
        debug {
            // Instala ao lado do app publicado (mesmo id base), sem substituí-lo nem exigir a mesma assinatura.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    // O mesmo corpus sintético verifica o validador na JVM e no Android, sem dados de usuário.
    sourceSets.getByName("androidTest").assets.srcDir("src/test/resources")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.serialization.json)
    // Interface oficial de conta Google, com suporte ao Android 8 do aplicativo.
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.google.identity)
    implementation(libs.androidx.glance.appwidget)
    // Mesma arte .riv da web, para reproduzir as mordidas sem redesenhar a animação.
    implementation("app.rive:rive-android:11.17.0")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
