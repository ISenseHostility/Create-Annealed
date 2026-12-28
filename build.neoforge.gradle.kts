plugins {
    id("net.neoforged.moddev")
}

apply(from = rootProject.file("gradle/common.gradle.kts"))

val minecraft = stonecutter.current.version
val modern = stonecutter.current.parsed >= "26"

neoForge {
    version = property("deps.neoforge") as String

    if (hasProperty("parchment")) parchment {
        val (mc, mappings) = (property("parchment") as String).split(':')
        minecraftVersion = mc
        mappingsVersion = mappings
    }

    mods.register("create_annealed") { sourceSet(sourceSets["main"]) }

    runs {
        configureEach { systemProperty("neoforge.enabledGameTestNamespaces", "create_annealed") }
        register("client") { client(); gameDirectory = file("run") }
        register("server") { server(); gameDirectory = file("run/server"); programArgument("--nogui") }
        register("gameTestServer") { type = "gameTestServer"; gameDirectory = file("run/gametest") }
    }
}

repositories {
    maven("https://maven.createmod.net") // Create, Ponder, Flywheel
    maven("https://maven.ithundxr.dev/snapshots") // Registrate
    maven("https://raw.githubusercontent.com/Fuzss/modresources/main/maven")
    exclusiveContent {
        forRepository { maven("https://cursemaven.com") } // Create: Adapted
        filter { includeGroup("curse.maven") }
    }
}

dependencies {
    if (modern) {
        val adapted = "curse.maven:create-adapted-1651484:${property("deps.create")}"
        implementation(adapted)
        // Ponder, Flywheel and Registrate are inside that jar. The game finds them there, the compiler doesn't.
        val jar = configurations.detachedConfiguration(dependencies.create(adapted)).apply { isTransitive = false }
        compileOnly(files(provider { zipTree(jar.singleFile).matching { include("META-INF/jarjar/*.jar") } }))
    } else {
        implementation("com.simibubi.create:create-$minecraft:${property("deps.create")}") { isTransitive = false }
        implementation("net.createmod.ponder:ponder-neoforge:${property("deps.ponder")}+mc$minecraft")
        compileOnly("dev.engine-room.flywheel:flywheel-neoforge-api-$minecraft:${property("deps.flywheel")}")
        runtimeOnly("dev.engine-room.flywheel:flywheel-neoforge-$minecraft:${property("deps.flywheel")}")
        implementation("com.tterrag.registrate:Registrate:${property("deps.registrate")}")
    }
}

tasks.named("createMinecraftArtifacts") { dependsOn("stonecutterGenerate") }
