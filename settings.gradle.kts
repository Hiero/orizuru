pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Only for Porter's SDK.
        maven("https://jitpack.io") { content { includeGroup("com.github.d4rken-org.porter-api") } }
    }
}
rootProject.name = "Orizuru"
include(":app")
