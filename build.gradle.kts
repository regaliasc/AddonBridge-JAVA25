plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "fr.linesia"
version = "1.1.0"
description = "Runs Minecraft Bedrock addons on PowerNukkitX: blocks, items, entities, loot, spawn rules, AI and @minecraft/server scripts"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.powernukkitx.org/releases")
    maven("https://repo.opencollab.dev/maven-releases/")
    maven("https://repo.opencollab.dev/maven-snapshots/")
    maven("https://jitpack.io")
}

dependencies {
    val localPnx = System.getenv("LINESIA_PNX_JAR")
    if (localPnx != null && file(localPnx).exists()) {
        val f = file(localPnx)
        if (f.isDirectory) {
            compileOnly(fileTree(f) { include("*.jar") })
        } else {
            compileOnly(files(localPnx))
            val siblingLibs = f.parentFile
            if (siblingLibs != null && siblingLibs.isDirectory) {
                compileOnly(fileTree(siblingLibs) { include("*.jar"); exclude(f.name) })
            }
        }
    } else {
                compileOnly("org.powernukkitx:server:3.0.0-SNAPSHOT")
    }
    compileOnly("org.ow2.asm:asm:9.8")
    compileOnly("org.powernukkitx.protocol:bedrock-connection:3.0.0.Beta8-SNAPSHOT")
    implementation("org.graalvm.polyglot:polyglot:25.6.5.1")
    implementation("org.graalvm.js:js-language:25.6.5.1")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    enabled = false
}

tasks.shadowJar {
    archiveClassifier.set("")
    mergeServiceFiles()
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
