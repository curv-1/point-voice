plugins {
    java
    id("gg.essential.loom") version "0.10.0.+"
    id("dev.architectury.architectury-pack200") version "0.1.3"
    id("com.github.johnrengelman.shadow") version "7.1.2"
}

version = "0.2.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
}

loom {
    forge {
        pack200Provider.set(dev.architectury.pack200.java.Pack200Adapter())
    }
}

// The code every mod version shares.
sourceSets.main {
    java.srcDir("../core/src")
}

repositories {
    mavenCentral()
}

val shade: Configuration by configurations.creating

dependencies {
    minecraft("com.mojang:minecraft:1.8.9")
    mappings("de.oceanlabs.mcp:mcp_stable:22-1.8.9")
    forge("net.minecraftforge:forge:1.8.9-11.15.1.2318-1.8.9")
    implementation("io.github.jaredmdobson:concentus:1.0.2")
    shade("io.github.jaredmdobson:concentus:1.0.2")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.shadowJar {
    archiveClassifier.set("dev")
    configurations = listOf(shade)
    relocate("io.github.jaredmdobson.concentus", "dev.kone.voice.concentus")
}

tasks.remapJar {
    input.set(tasks.shadowJar.flatMap { it.archiveFile })
    dependsOn(tasks.shadowJar)
    archiveBaseName.set("pointvoice-forge-1.8.9")
}

// The 1.8.9 game only starts on Java 8.
tasks.withType<JavaExec>().configureEach {
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(8)) })
}

// Forge finds assets beside the classes, also when run from the project.
sourceSets.main {
    output.setResourcesDir(java.destinationDirectory.get().asFile)
}
