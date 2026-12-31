// Essais de tout ce qui ne dépend pas d'Android (Markdown, éditeur, synchronisation, recherche…),
// sans SDK Android : `cd outils/tests-jvm && gradle -q test`.
// Ce dossier ne fait pas partie de la fabrication de l'app.
plugins { kotlin("jvm") version "2.1.21" }

val SOURCES = rootDir.resolve("../../app/src").normalize().path

// Les dossiers de l'app qui ne dépendent ni d'Android ni de Compose. Tout nouveau code de ce genre
// va dans l'un d'eux ; un fichier qui dépend d'Android va ailleurs (donnees/, systeme/, ui/).
val PURS = listOf("markdown", "editeur", "notes", "sync")

// Les requêtes viennent du kit : seul fichier de kit-nextcloud dont ce code a besoin.
val KIT = rootDir.resolve("../../kit-graphisme-app/kit-nextcloud/src/main/java").normalize().path

sourceSets {
    main {
        kotlin.srcDir("$SOURCES/main/java")
        kotlin.srcDir(KIT)
        kotlin.include(PURS.map { "**/indiananotes/$it/**" } + "**/kit/nextcloud/Http.kt")
    }
    test {
        kotlin.srcDir("$SOURCES/test/java")
        kotlin.include(PURS.map { "**/indiananotes/$it/**" })
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    testImplementation("junit:junit:4.13.2")
}

tasks.test { testLogging { events("failed"); showStandardStreams = false; exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }
