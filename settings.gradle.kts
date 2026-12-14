pluginManagement {
    repositories { gradlePluginPortal(); google(); mavenCentral() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "TorreGA"

// Motor optico em JVM puro (sem Android), reutilizavel no GA Vision.
include(":core", ":calibration", ":optical", ":tracking", ":framing", ":measurement", ":diagnostics")

// Android: adaptadores de visao (MediaPipe), captura (CameraX) e o app da torre.
include(":vision", ":camera", ":torre")
