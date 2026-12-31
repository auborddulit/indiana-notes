pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "indiana-notes"
include(":app")

// Kit graphisme commun, en sous-module Git (kit-graphisme-app/) : thème, couleurs, police et composants.
include(":kit-base")
project(":kit-base").projectDir = file("kit-graphisme-app/kit-base")
include(":kit-compose")
project(":kit-compose").projectDir = file("kit-graphisme-app/kit-compose")
// La connexion au serveur Nextcloud, commune aux apps.
include(":kit-nextcloud")
project(":kit-nextcloud").projectDir = file("kit-graphisme-app/kit-nextcloud")
