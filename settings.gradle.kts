pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "vector2d"

include(":core")    // ядро движка: чистый Kotlin
include(":compose") // отрисовка и ввод для Android, iOS, десктопа и веба
include(":app")     // примеры игр и запуск на каждой платформе
