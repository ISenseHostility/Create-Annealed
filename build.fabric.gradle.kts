plugins {
    id("dev.kikugie.loom-back-compat")
}

apply(from = rootProject.file("gradle/common.gradle.kts"))

val minecraft = stonecutter.current.version
val modern = stonecutter.current.parsed >= "26"

loom {
    runs.named("client") { client(); runDirectory.set(layout.projectDirectory.dir("run")) }
    runs.named("server") { server(); runDirectory.set(layout.projectDirectory.dir("run/server")) }
    runs.register("gameTestServer") {
        server()
        runDirectory.set(layout.projectDirectory.dir("run/gametest"))
        jvmArguments.addAll("-Dfabric-api.gametest", "-Dfabric-api.gametest.filter=create_annealed:${if (modern) "*" else ".*"}",
            "-Dfabric-api.gametest.report-file=${layout.buildDirectory.file("gametest.xml").get()}")
    }
}

repositories {
    fun only(url: String, vararg groups: String) = exclusiveContent {
        forRepository { maven(url) }
        filter { groups.forEach(::includeGroupAndSubgroups) }
    }
    only("https://maven.parchmentmc.org", "org.parchmentmc.data")
    only("https://maven.createmod.net", "net.createmod", "dev.engine-room")
    only("https://mvn.devos.one/snapshots", "com.simibubi", "com.tterrag.registrate_fabric", "io.github.tropheusj")
    // The modules for 1.20.1 are releases, those for 1.21.1 are snapshots
    only("https://mvn.devos.one/${if (minecraft == "1.20.1") "releases" else "snapshots"}", "io.github.fabricators_of_create.Porting-Lib")
    only("https://raw.githubusercontent.com/Fuzss/modresources/main/maven", "fuzs.forgeconfigapiport")
    only("https://maven.jamieswhiteshirt.com/libs-release", "com.jamieswhiteshirt")
    only("https://jitpack.io", "com.github.Chocohead", "com.github.llamalad7")
    only("https://api.modrinth.com/maven", "maven.modrinth")
    exclusiveContent {
        forRepository {
            ivy("https://github.com/The-Refabricators/Create/releases/download") {
                patternLayout { artifact("v1.21.1-6.0.0.0/[module]-[revision].[ext]") }
                metadataSources { artifact() }
            }
        }
        filter { includeGroup("create.refabricated") }
    }
}

// Porting Lib's own tests don't belong into our test runs, and one of them can't even start
configurations.configureEach { exclude(group = "io.github.fabricators_of_create.Porting-Lib", module = "gametest") }

dependencies {
    minecraft("com.mojang:minecraft:$minecraft")
    if (!modern) mappings(loom.layered {
        officialMojangMappings { nameSyntheticMembers = false }
        parchment("org.parchmentmc.data:parchment-${property("parchment")}@zip")
    })
    modImplementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")

    when (minecraft) {
        "1.20.1" -> modImplementation("com.simibubi.create:create-fabric:${property("deps.create")}")
        "1.21.1" -> {
            modImplementation("create.refabricated:create-fabric-1.21.1:${property("deps.create")}")
            // Bundled inside the port's jar, but Loom wants them spelled out
            modImplementation("com.tterrag.registrate_fabric:Registrate:1.3.77-MC1.21.1")
            modImplementation("dev.engine-room.flywheel:flywheel-fabric-1.21.1:1.0.1-11")
            modImplementation("net.createmod.ponder:Ponder-Fabric-1.21.1:1.0.56") {
                exclude(group = "io.github.fabricators_of_create.Porting-Lib")
            }
            modImplementation("fuzs.forgeconfigapiport:forgeconfigapiport-fabric:21.1.3")
            implementation("com.electronwill.night-config:toml:3.6.3")
            for (module in listOf("accessors", "asm", "attributes", "base", "blocks", "brewing", "client_events", "common",
                "conditions", "config", "core", "data", "entity", "extensions", "fluids", "gui_utils", "item_abilities",
                "lazy_registration", "level_events", "mixin_extensions", "model_loader", "models", "obj_loader",
                "render_types", "tags"))
                modImplementation("io.github.fabricators_of_create.Porting-Lib:$module:3.1.0-beta.54+1.21.1")
            modImplementation("io.github.fabricators_of_create.Porting-Lib:transfer:3.1.0-beta.65+1.21.1")
        }
        else -> implementation("maven.modrinth:create-fly:${property("deps.create")}")
    }
}
