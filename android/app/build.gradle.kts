import java.io.File
import java.net.URI
import java.security.MessageDigest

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
        versionCode = 12
        versionName = "2.0.1"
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
    // Reconhecimento de fala no aparelho (sherpa-onnx, só arm64 e x86_64). As versões de 32 bits ficam sem a prática de fala:
    // o app detecta a biblioteca ausente e oferece as palavras. As bibliotecas C e C++ extras não são usadas pelo JNI.
    packaging {
        jniLibs {
            excludes += listOf(
                "**/armeabi-v7a/libonnxruntime.so", "**/armeabi-v7a/libsherpa-onnx-*.so",
                "**/x86/libonnxruntime.so", "**/x86/libsherpa-onnx-*.so",
                "**/libsherpa-onnx-c-api.so", "**/libsherpa-onnx-cxx-api.so",
            )
        }
    }
    // O mesmo corpus sintético verifica o validador na JVM e no Android, sem dados de usuário.
    sourceSets.getByName("androidTest").assets.srcDir("src/test/resources")
}

// Pesos do Whisper tiny.en (OpenAI, MIT, empacotados por sherpa-onnx), em revisão fixa do Hugging Face. O build baixa uma vez,
// confere tamanho e SHA-256 e os coloca nos assets do app; nada de binário versionado. O aluno não baixa nada ao usar a voz.
val voiceRevision = "d026532c022fa99fd789d6b32446a1df7b6bfc43"
val voiceFiles = listOf(
    Triple("tiny.en-encoder.int8.onnx", "0ce578b827c94a961aacb8fa14b02f096504b337e5c94be37c36238cbe3e8bc6", 12_937_772L),
    Triple("tiny.en-decoder.int8.onnx", "06c0e6ff6348d427e51839219d1c886c18cfdf411e629e33f5e1679bff9c1527", 89_853_865L),
    Triple("tiny.en-tokens.txt", "306cd27f03c1a714eca7108e03d66b7dc042abe8c258b44c199a7ed9838dd930", 835_554L),
)
val voiceAssets = layout.buildDirectory.dir("voice-assets")
// O modelo (já conferido pelo SHA-256) entra no app como asset sem compressão: o ONNX não comprime e assim abre direto.
android {
    sourceSets.getByName("main").assets.srcDir(voiceAssets.get().asFile)
    androidResources { noCompress += "onnx" }
}
val fetchEnglishVoice = tasks.register("fetchEnglishVoice") {
    val target = voiceAssets.get().asFile.resolve("english-voice")
    inputs.property("files", voiceFiles.joinToString { it.second })
    outputs.dir(target)
    doLast {
        fun digest(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input -> val buffer = ByteArray(65536); while (true) { val n = input.read(buffer); if (n < 0) break; md.update(buffer, 0, n) } }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
        target.mkdirs()
        for ((name, sha, bytes) in voiceFiles) {
            val file = File(target, name)
            if (file.isFile && file.length() == bytes && digest(file) == sha) continue
            val part = File(target, "$name.part")
            URI("https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny.en/resolve/$voiceRevision/$name").toURL().openStream().use { input ->
                part.outputStream().use { input.copyTo(it) }
            }
            check(part.length() == bytes && digest(part) == sha) { "O arquivo de voz $name não confere com o esperado; build recusado." }
            check(part.renameTo(file.also { it.delete() })) { "Não foi possível gravar $name." }
        }
    }
}
tasks.matching { it.name != "fetchEnglishVoice" && (Regex("merge.*Assets|.*UnitTest|.*[Ll]int.*").matches(it.name)) }.configureEach { dependsOn(fetchEnglishVoice) }

// sherpa-onnx (Apache 2.0) não está no Maven Central: o AAR oficial da versão é baixado do GitHub e conferido pelo SHA-256
// antes de entrar no build (nada de binário versionado). Os pesos do modelo NÃO vêm no app: o aluno autoriza o download.
val sherpaVersion = "2.0.3"
val sherpaSha256 = "4c766e2e74c9d33d595338c21fe3b305c73ba45d47e96a235675c33142a2ec50"
val sherpaAar = layout.buildDirectory.file("sherpa/sherpa-onnx-$sherpaVersion.aar")
val fetchSherpa = tasks.register("fetchSherpaOnnx") {
    val target = sherpaAar.get().asFile
    inputs.property("sha256", sherpaSha256)
    outputs.file(target)
    doLast {
        fun digest(file: File) = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        if (!target.exists() || digest(target) != sherpaSha256) {
            target.parentFile.mkdirs()
            val part = File(target.parentFile, target.name + ".part")
            URI("https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaVersion/sherpa-onnx-$sherpaVersion.aar").toURL().openStream().use { input ->
                part.outputStream().use { input.copyTo(it) }
            }
            check(digest(part) == sherpaSha256) { "SHA-256 do sherpa-onnx $sherpaVersion não confere; build recusado." }
            part.renameTo(target)
        }
    }
}

dependencies {
    implementation(files(sherpaAar).builtBy(fetchSherpa))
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
    // Leitura de material no aparelho: OCR de foto (ML Kit, modelo embutido) e texto de PDF (PdfBox, Apache 2.0).
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
