package eu.clearcal.app.info

import eu.clearcal.app.R

/** What the shared info page (InfoScreen.kt) shows about this app. */
val ThisApp = InfoApp(
    name = "clearcal",
    icon = R.drawable.ic_launcher_foreground,
    websiteLanguages = setOf(
        "en", "ar", "de", "es", "fr", "hi", "id", "it", "nl", "pl", "pt-br", "ru", "sl", "tr", "uk", "zh-hans", "zh-hant",
    ),
    // From `gradlew :app:dependencies --configuration releaseRuntimeClasspath`.
    libraries = listOf(
        InfoLibrary("Jetpack Compose, Material 3", Apache2),
        InfoLibrary("AndroidX (Activity, AppFunctions, Core, DataStore, Lifecycle)", Apache2),
        InfoLibrary("Kotlin Standard Library", Apache2),
        InfoLibrary("Protocol Buffers (AndroidX DataStore)", Protobuf),
    ),
)
