pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
        maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.10.2"
    id("dev.kikugie.loom-back-compat") version "0.4.3"
}

rootProject.name = "create-annealed"

stonecutter {
    create(rootProject) {
        // The sources are committed in the form they take for this target
        val main = "1.21.1-neoforge"
        // Setting up Minecraft ten times takes a while. -Ptargets=26.3-fabric,1.20.1-forge only looks at those.
        val wanted = providers.gradleProperty("targets").orNull?.split(",")?.plus(main)

        fun target(minecraft: String, vararg loaders: String) = loaders.map { "$minecraft-$it" to it }
            .filter { (name, _) -> wanted == null || name in wanted }
            .forEach { (name, loader) -> version(name, minecraft).buildscript = "build.$loader.gradle.kts" }

        // Versions and dependencies of each target live in versions/<target>/gradle.properties
        target("1.20.1", "forge", "fabric")
        target("1.21.1", "neoforge", "fabric")
        target("26.1.2", "neoforge", "fabric")
        target("26.2", "neoforge", "fabric")
        target("26.3", "neoforge", "fabric")

        vcsVersion = main
    }
}
