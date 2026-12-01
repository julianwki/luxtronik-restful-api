pluginManagement {
    val kotlinVersion = providers.gradleProperty("kotlin_version").get()
    val ktorVersion = providers.gradleProperty("ktor_version").get()
    plugins {
        kotlin("jvm") version kotlinVersion
        id("org.jetbrains.kotlin.plugin.serialization") version kotlinVersion
        id("io.ktor.plugin") version ktorVersion
    }
}

rootProject.name = "luxtronik-restful-api"
