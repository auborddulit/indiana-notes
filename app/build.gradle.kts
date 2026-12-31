plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La fabrication commune du kit : version, signature, journal « Quoi de neuf », contrôle des traductions.
apply(from = rootProject.file("kit-graphisme-app/gradle/commun/app.gradle"))

android {
    namespace = "io.github.auborddulit.indiananotes"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.auborddulit.indiananotes"
        minSdk = 26
        targetSdk = 35
        versionName = "0.1" // X.Y décidé ici ; le numéro de fabrication s'ajoute tout seul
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
