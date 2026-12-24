import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.4.21"
    id("fabric-loom") version "1.17.21"
    id("maven-publish")
}

/** Reads a required value from gradle.properties as a non-null String. */
fun prop(name: String): String = project.property(name) as String

version = prop("mod_version")
group = prop("maven_group")

base {
    archivesName.set(prop("archives_base_name"))
}

val targetJavaVersion = 17
java {
    toolchain.languageVersion = JavaLanguageVersion.of(targetJavaVersion)
    // Loom will automatically attach sourcesJar to a RemapSourcesJar task and to the "build" task
    // if it is present.
    // If you remove this line, sources will not be generated.
    withSourcesJar()
}

loom {
    splitEnvironmentSourceSets()

    mods {
        register("every_tunnel") {
            sourceSet("main")
            sourceSet("client")
        }
    }

    runs {
        // Fixed dev username: otherwise every launch gets a random "PlayerNNN" name and
        // UUID, so worlds forget the player's inventory, position and game mode.
        named("client") {
            programArgs("--username", "Dev")
        }

        // Development shortcut: launches the client straight into the singleplayer
        // world saved as "dev_flat" in run/saves/ (a vanilla superflat world, see docs/en/common/building-and-release.md).
        // Gradle task: ./gradlew runClientDevWorld
        register("clientDevWorld") {
            client()
            configName = "Minecraft Client (dev_flat world)"
            source("client")
            ideConfigGenerated(true)
            programArgs("--username", "Dev", "--quickPlaySingleplayer", "dev_flat")
        }

        // Same shortcut for "noname_complex": the map world, which tools/map/common/map_generator.py
        // fills with the generated levels. Gradle task: ./gradlew runClientMapWorld
        register("clientMapWorld") {
            client()
            configName = "Minecraft Client (noname_complex world)"
            source("client")
            ideConfigGenerated(true)
            programArgs("--username", "Dev", "--quickPlaySingleplayer", "noname_complex")
        }
    }
}

// The project is Kotlin-only, so build/classes/java/* is never created, but Loom still
// puts those folders on the run classpath and Fabric Loader warns that they are missing.
// Creating them whenever classes are built keeps the dev log clean, both for the
// Gradle run tasks and for the IntelliJ run configurations (which build through Gradle).
listOf("classes", "clientClasses").forEach { name ->
    tasks.named(name) {
        doLast {
            sourceSets.forEach { it.java.destinationDirectory.get().asFile.mkdirs() }
        }
    }
}

// --quickPlaySingleplayer with a missing world just leaves the client on the title screen,
// with nothing in the log, so check the map world and its datapack before launching.
tasks.named("runClientMapWorld") {
    doFirst {
        val world = file("run/saves/noname_complex")
        if (!world.resolve("level.dat").isFile) {
            throw GradleException("No world at $world: create it first (docs/en/common/building-and-release.md, \"Dev worlds\").")
        }
        if (!world.resolve("datapacks/every_tunnel_level1_mod").isDirectory) {
            throw GradleException("$world has no level datapack: run python3 tools/map/common/map_generator.py")
        }
    }
}

// Loom puts LWJGL 3.3.2 on the run classpath, but Sodium 0.5.x refuses to start with
// anything other than 3.3.1 (the version Minecraft 1.20.1 ships with, so players have
// it anyway). Pin the runtime classpaths back to it.
configurations.matching { it.name.endsWith("RuntimeClasspath", ignoreCase = true) }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.lwjgl") {
            useVersion("3.3.1")
            because("Sodium 0.5.x requires exactly LWJGL 3.3.1")
        }
    }
}

fabricApi {
    configureDataGeneration {
        client = true
    }
}

repositories {
    // Loom adds the repositories for Minecraft, Fabric and Maven Central by itself.

    // LambDynamicLights (the flashlight's light) and its libraries, published by its
    // author. Separate artifacts instead of the Modrinth jar: dev runs do not load the
    // libraries nested inside a mod jar. Its yumi-commons libraries come from Maven Central.
    maven("https://maven.gegy.dev/releases/") {
        name = "Gegy"
        content {
            includeGroup("dev.lambdaurora.lambdynamiclights")
            includeGroup("dev.lambdaurora")
            includeGroup("io.github.queerbric")
        }
    }
    // GeckoLib (animated entity models), published by its authors. Its mclib library comes
    // from the same repository.
    maven("https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/") {
        name = "GeckoLib"
        content {
            includeGroup("software.bernie.geckolib")
            includeGroup("com.eliotlash.mclib")
        }
    }
    // Cardinal Components (the player's progress), published by its authors. Versions for
    // 1.20.1 still use the old group name.
    maven("https://maven.ladysnake.org/releases") {
        name = "Ladysnake"
        content { includeGroup("dev.onyxstudios.cardinal-components-api") }
    }
    // Sound Physics Remastered (reverb and occlusion), only for dev runs.
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") { name = "Modrinth" } }
        filter { includeGroup("maven.modrinth") }
    }
}

dependencies {
    // To change the versions see the gradle.properties file
    minecraft("com.mojang:minecraft:${prop("minecraft_version")}")
    mappings("net.fabricmc:yarn:${prop("yarn_mappings")}:v2")
    modImplementation("net.fabricmc:fabric-loader:${prop("loader_version")}")
    modImplementation("net.fabricmc:fabric-language-kotlin:${prop("kotlin_loader_version")}")

    modImplementation("net.fabricmc.fabric-api:fabric-api:${prop("fabric_version")}")

    // GeckoLib: models and animations of the Pale man. Required, so it is bundled inside
    // the mod's jar (jar-in-jar, MIT licence): players do not install it separately.
    modImplementation("software.bernie.geckolib:geckolib-fabric-1.20.1:${prop("geckolib_version")}")
    include("software.bernie.geckolib:geckolib-fabric-1.20.1:${prop("geckolib_version")}")

    // LambDynamicLights (client): compiled against its API only. Dev runs get the full mod
    // with its libraries (modLocalRuntime is not exposed to anything depending on this mod).
    // Required, but not bundled: its licence (the Lambda License) does not allow sharing its
    // jar without the author's written approval, so players install it themselves.
    modCompileOnly("dev.lambdaurora.lambdynamiclights:lambdynamiclights-api:${prop("lambdynamiclights_version")}")
    modLocalRuntime("dev.lambdaurora.lambdynamiclights:lambdynamiclights-runtime:${prop("lambdynamiclights_version")}")

    // Cardinal Components: the player's progress (platform.CardinalProgress). Only the two
    // modules it uses. Required, but not bundled (the project's choice; its licence, MIT,
    // would allow it): players install it themselves.
    modImplementation("dev.onyxstudios.cardinal-components-api:cardinal-components-base:${prop("cardinal_components_version")}")
    modImplementation("dev.onyxstudios.cardinal-components-api:cardinal-components-entity:${prop("cardinal_components_version")}")

    // The rest of what a player needs comes in the one jar (jar-in-jar; Apache 2.0): Fabric
    // API and Fabric Language Kotlin. Fabric Loader uses a newer copy if the player also
    // installed one.
    include("net.fabricmc.fabric-api:fabric-api:${prop("fabric_version")}")
    include("net.fabricmc:fabric-language-kotlin:${prop("kotlin_loader_version")}")

    // Sound Physics Remastered: no code depends on it (it changes how every sound is
    // heard: reverb, absorption through blocks); "recommends" in fabric.mod.json, and
    // dev runs include it so sounds are always judged with it.
    modLocalRuntime("maven.modrinth:sound-physics-remastered:${prop("sound_physics_remastered_version")}")

    // Sodium + Iris + Indium: shader packs, which the LabPBR maps (normal, specular,
    // emissive) next to the textures are made for. No code depends on them; "recommends"
    // in fabric.mod.json. Iris nests its shader-transforming libraries inside its jar,
    // which dev runs do not load, so they are listed here as well (versions as in the
    // Iris jar's META-INF/jars,
    // and without their own dependencies, which Iris does not ship either).
    modLocalRuntime("maven.modrinth:sodium:${prop("sodium_version")}")
    modLocalRuntime("maven.modrinth:iris:${prop("iris_version")}")
    modLocalRuntime("maven.modrinth:indium:${prop("indium_version")}")
    localRuntime("org.antlr:antlr4-runtime:4.13.1") { isTransitive = false }
    localRuntime("io.github.douira:glsl-transformer:2.0.1") { isTransitive = false }
    localRuntime("org.anarres:jcpp:1.4.14") { isTransitive = false }

    // Unit tests for the pure Kotlin parts (config and level parsing).
    testImplementation(kotlin("test"))
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

// The map world, packed into the jar: on first launch the client copies it into saves/
// (client.MapWorldInstaller). Taken from run/saves/noname_complex without what belongs to
// whoever played it (players, stats, the mod's game state, saved mobs) and the lock; the level is
// rebuilt every time the world opens anyway. Skipped when that world does not exist.
val mapWorld = file("run/saves/noname_complex")
val mapWorldResources = layout.buildDirectory.dir("generated/mapWorld")
val packMapWorld = tasks.register<Zip>("packMapWorld") {
    description = "Packs run/saves/noname_complex into the mod's resources."
    onlyIf { mapWorld.resolve("level.dat").isFile }
    from(mapWorld) {
        exclude("session.lock", "level.dat_old", "playerdata/**", "stats/**", "advancements/**", "every_tunnel_continue")
        exclude("data/every_tunnel_*", "data/chunks.dat")
        // No saved mobs or items: the mod spawns its creatures itself and remembers it in
        // data/every_tunnel_*, left out above, so a packed one would come as a second one.
        exclude("entities/**", "DIM-1/entities/**", "DIM1/entities/**")
        // Only the pack folders: a stray archive beside them is not a datapack.
        exclude("datapacks/*.tar.xz", "datapacks/*.tar.gz")
    }
    destinationDirectory.set(mapWorldResources.map { it.dir("every_tunnel/world") })
    archiveFileName.set("noname_complex.zip")
}
sourceSets.main { resources.srcDir(mapWorldResources) }

// A test jar (`-PtestBuild`, what CI builds): a marker in its resources turns the debug commands on
// (platform.DevWorlds.commands). A release jar is built without it and has none.
val testBuild = providers.gradleProperty("testBuild").isPresent
val testBuildResources = layout.buildDirectory.dir("generated/testBuild")
val markTestBuild = tasks.register("markTestBuild") {
    description = "Puts the test jar's marker into the mod's resources, or takes it out."
    inputs.property("testBuild", testBuild)
    val marker = testBuildResources.map { it.file("every_tunnel/test_build.txt") }
    outputs.dir(testBuildResources)
    doLast {
        val file = marker.get().asFile
        if (testBuild) {
            file.parentFile.mkdirs()
            file.writeText("A test build: the debug commands are on.\n")
        } else {
            file.delete()
        }
    }
}
sourceSets.main { resources.srcDir(markTestBuild) }

// The player guide: docs/<lang>/guide/*.md, shown by the main menu's GUIDE screen
// (client.screen.GuideScreen), copied to assets/every_tunnel/guide/<lang>/. The docs are the
// one source, so GitHub and the game always show the same pages.
val copyGuide = tasks.register<Sync>("copyGuide") {
    description = "Copies the player guide pages from docs/ into the mod's resources."
    from("docs") {
        include("*/guide/*.md")
        eachFile { path = "assets/every_tunnel/guide/${relativePath.segments[0]}/$name" }
    }
    includeEmptyDirs = false
    into(layout.buildDirectory.dir("generated/guide"))
}
sourceSets.main { resources.srcDir(copyGuide) }
tasks.named<Jar>("sourcesJar") { exclude("every_tunnel/world/**") }

tasks.processResources {
    dependsOn(packMapWorld, markTestBuild)
    inputs.property("version", project.version)
    inputs.property("minecraft_version", prop("minecraft_version"))
    inputs.property("loader_version", prop("loader_version"))
    inputs.property("kotlin_loader_version", prop("kotlin_loader_version"))
    filteringCharset = "UTF-8"

    filesMatching("fabric.mod.json") {
        expand(
            "version" to project.version,
            "minecraft_version" to prop("minecraft_version"),
            "loader_version" to prop("loader_version"),
            "kotlin_loader_version" to prop("kotlin_loader_version")
        )
    }
}

tasks.withType<JavaCompile>().configureEach {
    // ensure that the encoding is set to UTF-8, no matter what the system default is
    // this fixes some edge cases with special characters not displaying correctly
    // see http://yodaconditions.net/blog/fix-for-java-file-encoding-problems-with-gradle.html
    // If Javadoc is generated, this must be specified in that task too.
    options.encoding = "UTF-8"
    options.release.set(targetJavaVersion)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(JvmTarget.fromTarget(targetJavaVersion.toString()))
}

tasks.jar {
    from("LICENSE.txt") {
        rename { "${it}_${project.base.archivesName.get()}" }
    }
    // The credits: third-party music and its licence (CC BY needs the credit to travel with
    // the mod), and the bundled libraries.
    from("CREDITS.md") {
        rename { "${it}_${project.base.archivesName.get()}" }
    }
}

// The jar to hand out: everything inside but LambDynamicLights and Cardinal Components (map world, GeckoLib, Fabric
// API, Kotlin). ./gradlew everytunnerBuild -> build/libs/everytunnel-<mod_version>.jar: the version
// in the name, so a player can tell which one they downloaded.
tasks.register<Copy>("everytunnerBuild") {
    description = "Builds the mod and copies it to build/libs/everytunnel-<version>.jar."
    dependsOn(tasks.named("build"))
    from(tasks.named("remapJar"))
    into(layout.buildDirectory.dir("libs"))
    val jarName = "everytunnel-${project.version}.jar"
    // The name as an input: a new name copies again even when the jar is unchanged.
    inputs.property("jarName", jarName)
    rename { jarName }
}

// configure the maven publication
publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = prop("archives_base_name")
            from(components["java"])
        }
    }

    // See https://docs.gradle.org/current/userguide/publishing_maven.html for information on how to set up publishing.
    repositories {
        // Add repositories to publish to here.
        // Notice: This block does NOT have the same function as the block in the top level.
        // The repositories here will be used for publishing your artifact, not for
        // retrieving dependencies.
    }
}
