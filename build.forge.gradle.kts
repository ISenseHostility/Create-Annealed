plugins {
    id("net.neoforged.moddev.legacyforge")
}

apply(from = rootProject.file("gradle/common.gradle.kts"))

val minecraft = stonecutter.current.version

legacyForge {
    version = property("deps.forge") as String

    parchment {
        val (mc, mappings) = (property("parchment") as String).split(':')
        minecraftVersion = mc
        mappingsVersion = mappings
    }

    mods.register("create_annealed") { sourceSet(sourceSets["main"]) }

    runs {
        configureEach { systemProperty("forge.enabledGameTestNamespaces", "create_annealed") }
        register("client") { client(); gameDirectory = file("run") }
        register("server") { server(); gameDirectory = file("run/server"); programArgument("--nogui") }
        register("gameTestServer") { type = "gameTestServer"; gameDirectory = file("run/gametest") }
    }
}

repositories {
    maven("https://maven.createmod.net") // Create, Ponder, Flywheel
    exclusiveContent {
        forRepository { maven("https://maven.ithundxr.dev/mirror") }
        filter { includeGroup("com.tterrag.registrate") }
    }
}

dependencies {
    modImplementation("com.simibubi.create:create-$minecraft:${property("deps.create")}:slim") { isTransitive = false }
    modImplementation("net.createmod.ponder:Ponder-Forge-$minecraft:${property("deps.ponder")}")
    modCompileOnly("dev.engine-room.flywheel:flywheel-forge-api-$minecraft:${property("deps.flywheel")}")
    modRuntimeOnly("dev.engine-room.flywheel:flywheel-forge-$minecraft:${property("deps.flywheel")}")
    modImplementation("com.tterrag.registrate:Registrate:${property("deps.registrate")}")
    implementation("io.github.llamalad7:mixinextras-forge:${property("deps.mixinextras")}")
}

// Forge runs the tests in a normal world with a random seed, where gravel and water can fall into them
tasks.matching { it.name == "runGameTestServer" }.configureEach {
    val settings = file("run/gametest/server.properties")
    doFirst {
        settings.parentFile.mkdirs()
        settings.writeText("level-type=minecraft\\:flat\ngenerate-structures=false\n")
    }
}

tasks.named("createMinecraftArtifacts") { dependsOn("stonecutterGenerate") }
