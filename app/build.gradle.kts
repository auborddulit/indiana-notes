plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Version commune à toutes les apps (guide du kit, § 13) : X.Y décidé ici, N = numéro de fabrication.
val numeroFabrication = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

// La vraie clé de signature (privée) n'existe que si INDIANA_KEYSTORE_FILE la désigne.
val clePrivee: File? = System.getenv("INDIANA_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "io.github.auborddulit.indiananotes"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.auborddulit.indiananotes"
        minSdk = 26
        targetSdk = 35
        versionCode = numeroFabrication
        versionName = "0.1.$numeroFabrication"
        // Sans la clé privée, l'app est une autre app (« ….indiananotes.dev ») : un APK signé avec la
        // clé d'essai, que tout le monde possède, ne peut pas remplacer la vraie Indiana Notes.
        if (clePrivee == null) {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
    }

    signingConfigs {
        // Avec les secrets INDIANA_KEYSTORE_*, la vraie clé (privée). Sinon, la clé d'essai,
        // publique, réservée aux essais (voir applicationIdSuffix plus haut).
        create("indiana") {
            if (clePrivee != null) {
                storeFile = clePrivee
                storePassword = System.getenv("INDIANA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("INDIANA_KEY_ALIAS")
                keyPassword = System.getenv("INDIANA_KEY_PASSWORD")
            } else {
                storeFile = rootProject.file("keystore/dev.keystore")
                storePassword = "indianadev"
                keyAlias = "indiana"
                keyPassword = "indianadev"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("indiana")
        }
        debug {
            signingConfig = signingConfigs.getByName("indiana")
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
        compose = true
        buildConfig = true
    }
    dependenciesInfo {
        // Pas de bloc de dépendances chiffré par Google (exigence F-Droid).
        includeInApk = false
        includeInBundle = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        unitTests {
            // Les essais d'écran (Robolectric) lisent les textes et les dessins de l'app.
            isIncludeAndroidResources = true
            all {
                // Vrai moteur de dessin d'Android, pour que le texte soit mis en page comme sur un téléphone.
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("roborazzi.test.record", "true")
                it.maxHeapSize = "2g"
            }
        }
    }
}

/**
 * Copie `CHANGELOG.md` (racine du dépôt) dans les fichiers embarqués de l'APK : l'écran « Quoi de neuf »
 * lit cette copie, hors connexion. Le journal n'existe ainsi qu'à un seul endroit.
 */
abstract class CopierJournal : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val journal: RegularFileProperty

    @get:OutputDirectory
    abstract val sortie: DirectoryProperty

    @TaskAction
    fun copier() {
        val dossier = sortie.get().asFile
        dossier.listFiles()?.forEach { it.deleteRecursively() }
        journal.get().asFile.copyTo(dossier.resolve("CHANGELOG.md"), overwrite = true)
    }
}

androidComponents {
    onVariants { variant ->
        val copie = tasks.register<CopierJournal>("copierJournal${variant.name.replaceFirstChar { it.uppercase() }}") {
            journal.set(rootProject.layout.projectDirectory.file("CHANGELOG.md"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(copie, CopierJournal::sortie)
    }
}

dependencies {
    // Kit graphisme commun (sous-module kit-graphisme-app/) : thème, couleurs, police Outfit, composants.
    implementation(project(":kit-compose"))
    // La connexion à Nextcloud : adresse, page du serveur, compte chiffré, requêtes.
    implementation(project(":kit-nextcloud"))

    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    // Synchronisation en arrière-plan (Apache 2.0, sans service Google).

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // Lecture et écriture du JSON du serveur (Apache 2.0).
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    testImplementation("junit:junit:4.13.2")
    // Essais d'écran sans téléphone : Robolectric fait tourner Android sur l'ordinateur (MIT),
    // Roborazzi enregistre l'image des écrans dans app/build/outputs/roborazzi (Apache 2.0).
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.1")
}
