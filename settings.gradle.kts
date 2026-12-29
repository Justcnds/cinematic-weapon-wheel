pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
        maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.10.1"
}

rootProject.name = "cinematicwheel-stonecutter"

stonecutter {
    create(rootProject) {
        fun match(mc: String, vararg loaders: String) {
            for (loader in loaders) {
                val script = when {
                    loader == "fabric" && mc.startsWith("26.") -> "build.fabric.gradle"
                    loader == "fabric" -> "build.fabric-remap.gradle"
                    loader == "neoforge" && mc == "1.20.2" -> "build.neoforge-legacy.gradle"
                    loader == "neoforge" -> "build.neoforge.gradle"
                    loader == "forge" -> "build.forge.gradle"
                    else -> error("Unknown loader: $loader")
                }
                version("$mc-$loader", mc).buildscript(script)
            }
        }

        // Wave 1: MC 26.1 - 26.4 (JDK 25, non-remapped Fabric + NeoForge)
        match("26.1", "fabric", "neoforge")
        match("26.2", "fabric", "neoforge")
        match("26.3", "fabric", "neoforge")
        match("26.4", "fabric", "neoforge")

        // Wave 2: MC 1.21.8, 1.21.10, 1.21.11 (JDK 21, remapped Fabric + NeoForge)
        match("1.21.8", "fabric", "neoforge")
        match("1.21.10", "fabric", "neoforge")
        match("1.21.11", "fabric", "neoforge")

        // Wave 3: MC 1.21.3, 1.21.4, 1.21.5 (JDK 21, remapped Fabric + NeoForge)
        match("1.21.3", "fabric", "neoforge")
        match("1.21.4", "fabric", "neoforge")
        match("1.21.5", "fabric", "neoforge")

        // Wave 4: MC 1.20.6, 1.21.1 (JDK 21, remapped Fabric + NeoForge)
        match("1.20.6", "fabric", "neoforge")
        match("1.21.1", "fabric", "neoforge")

        // Wave 5: MC 1.20.1, 1.20.2, 1.20.4 (JDK 17, Fabric + NeoForge 1.20.4 + Forge 1.20.1)
        match("1.20.1", "fabric", "forge")
        match("1.20.2", "fabric", "neoforge")
        match("1.20.4", "fabric", "neoforge")

        // Six additional exact Mojang patch nodes share the same versioned sources.
        version("26.1-exact-fabric", "26.1").buildscript("build.fabric-26.1-exact-patch.gradle")
        version("26.1-exact-neoforge", "26.1").buildscript("build.neoforge-26.1-exact-patch.gradle")
        version("26.1.1-exact-fabric", "26.1").buildscript("build.fabric-26.1.1-exact-patch.gradle")
        version("26.1.1-exact-neoforge", "26.1").buildscript("build.neoforge-26.1.1-exact-patch.gradle")
        version("26.4-exact-fabric", "26.4").buildscript("build.fabric-26.4-exact-patch.gradle")
        version("26.4-exact-neoforge", "26.4").buildscript("build.neoforge-26.4-exact-patch.gradle")

        vcsVersion = "26.4-fabric"
    }
}
