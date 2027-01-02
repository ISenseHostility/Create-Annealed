// Shared by every target: Java version, mod metadata, adapted resources and the jar name.
val target = project.name // such as 1.21.1-neoforge
val minecraft = target.substringBeforeLast('-')
val loader = target.substringAfterLast('-')
val modern = minecraft.startsWith("26")
val javaVersion = (property("java") as String).toInt()

version = "${property("mod.version")}+$minecraft-$loader"
group = property("mod.group") as String
extensions.configure<BasePluginExtension> { archivesName = "create-annealed" }

extensions.configure<JavaPluginExtension> {
    toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)
}
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
}

// JEI is optional: we only need its API to compile. -Pjei=<version> also adds that version to the game.
repositories {
    exclusiveContent {
        forRepository { maven("https://maven.blamejared.com") }
        filter { includeGroup("mezz.jei"); includeGroup("net.mezzdev.config") }
    }
}
dependencies {
    "compileOnly"("mezz.jei:jei-$minecraft-common-api:${property("deps.jei")}") { isTransitive = false }
    providers.gradleProperty("jei").orNull?.let { version ->
        // Newer versions of JEI also need its config library
        for (mod in listOf("mezz.jei:jei-$minecraft-$loader:$version", "net.mezzdev.config:mezz_config-$minecraft-$loader:[0.6.10,1.0.0)"))
            (if (loader == "neoforge" || modern) "runtimeOnly" else "modRuntimeOnly")(mod) { isTransitive = false }
    }
}

// Code for other loaders and for the other generation of Minecraft's renderer is left out as a whole.
// Smaller differences are handled by Stonecutter conditions inside the files.
extensions.getByType<SourceSetContainer>()["main"].java {
    for (other in listOf("fabric", "forge", "neoforge") - loader)
        exclude("dev/createannealed/platform/$other/**")
    if (!modern) exclude("dev/createannealed/client/modern/**", "dev/createannealed/platform/*/modern/**", "dev/createannealed/gametest/modern/**")
    if (modern) exclude("dev/createannealed/client/legacy/**", "dev/createannealed/platform/*/legacy/**", "dev/createannealed/gametest/legacy/**")
    if (modern && loader == "fabric") exclude("dev/createannealed/platform/TuningConfig.java")
}

// Recipes, tags, loot tables and models are written once, for 1.21.1, and converted for the other targets.
val adaptResources = tasks.register<AdaptResources>("adaptResources") {
    source = rootProject.layout.projectDirectory.dir("src/main/resources")
    this.minecraft = target.substringBeforeLast('-')
    this.loader = target.substringAfterLast('-')
    tests = rootProject.layout.projectDirectory.file("src/main/java/dev/createannealed/gametest/GlassGameTests.java")
    output = layout.buildDirectory.dir("generated/resources")
}

val metadata = when (loader) {
    "fabric" -> "fabric.mod.json"
    "forge" -> "META-INF/mods.toml"
    else -> "META-INF/neoforge.mods.toml"
}
extensions.getByType<SourceSetContainer>()["main"].resources.setSrcDirs(listOf(adaptResources))
val values = mapOf(
    "version" to project.version.toString(),
    "name" to property("mod.name"), "license" to property("mod.license"), "author" to property("mod.author"),
    "description" to property("mod.description"), "url" to property("mod.url"),
    "minecraft" to property("minecraft.range"), "create" to property("deps.create.range"),
    "fabric_loader" to (findProperty("deps.fabric_loader") ?: ""), "java" to javaVersion.toString(),
    "generation" to if (modern) "modern" else "legacy",
    "logo" to if (modern) "iconFile" else "logoFile",
)
tasks.named<ProcessResources>("processResources") {
    inputs.properties(values)
    filesMatching(listOf(metadata, "*.mixins.json")) { expand(values) }
    // Tests are data from 1.21.5 on, so there is no entry point for them
    if (modern) filesMatching("fabric.mod.json") { filter { line -> line.takeUnless { "fabric-gametest" in it } ?: "" } }
}

tasks.withType<Jar>().configureEach {
    from(rootProject.file("LICENSE"))
}
tasks.named<Jar>("jar") {
    // Players don't need the tests
    exclude("dev/createannealed/gametest/**", "data/create_annealed/structure*/**", "data/create_annealed/test_instance/**")
    filesMatching("fabric.mod.json") { filter { line -> line.takeUnless { "fabric-gametest" in it } ?: "" } }
}

/** Gathers the finished jars of all targets in one folder. */
tasks.register<Copy>("collectJar") {
    from(tasks.named(when (loader) { "forge" -> "reobfJar"; "fabric" -> if (minecraft.startsWith("26")) "jar" else "remapJar"; else -> "jar" }))
    into(rootProject.layout.buildDirectory.dir("jars"))
}
