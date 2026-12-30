plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Número da versão vem do GitHub Actions (1000 + nº da compilação).
val numero = (System.getenv("VERSAO_CODIGO") ?: "1").toInt()
// Assinatura das versões publicadas: app/chave.jks, que o GitHub Actions cria a partir dos segredos do repositório.
// Sem ela (no computador ou no PR de um fork), o APK sai com a chave de teste do Android e não atualiza o publicado.
val chave = file("chave.jks")
val temChave = chave.exists()

android {
    namespace = "com.experimentoslcs.financas.basededados"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.experimentoslcs.financas.basededados"
        minSdk = 30
        targetSdk = 34
        versionCode = numero
        versionName = System.getenv("VERSAO_NOME") ?: "1.0.0"
    }

    signingConfigs {
        if (temChave) create("publicacao") {
            storeFile = chave
            storePassword = System.getenv("KS_SENHA")
            keyAlias = "financas"
            keyPassword = System.getenv("KS_SENHA")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (temChave) "publicacao" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.id", "espelho")
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            it.systemProperty("roborazzi.test.record", "true")
            it.maxHeapSize = "2g"
            it.maxParallelForks = 2
        }
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.documentfile:documentfile:1.0.1")

    // Contas e telas conferidas nos testes, com uma imagem de cada tela em app/build/telas.
    testImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.40.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.40.1")
}
