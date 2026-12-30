plugins {
    id("net.fabricmc.fabric-loom-remap")
    id("io.freefair.lombok")
}

loom {
    mixin {
        defaultRefmapName.set("astratiers.refmap.json")
        useLegacyMixinAp.set(true)
    }
}

val mc = property("minecraft_version") as String
version = "${rootProject.extra["modVersion"]}+mc$mc"
group = property("maven_group") as String
base.archivesName.set("AstraTiers")

dependencies {
    minecraft("com.mojang:minecraft:$mc")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")

    modImplementation(fabricApi.module("fabric-command-api-v2", property("fabric_api_version") as String))
    modImplementation(fabricApi.module("fabric-key-binding-api-v1", property("fabric_api_version") as String))
    modImplementation(fabricApi.module("fabric-lifecycle-events-v1", property("fabric_api_version") as String))
}

sourceSets["main"].java.srcDir(rootProject.file("src/main/java"))
sourceSets["main"].java.exclude(
    "fr/astratiers/tagger/mixin/MixinEntityRenderer.java",
    "fr/astratiers/tagger/mixin/MixinTextDisplayRenderer.java"
)
sourceSets["main"].resources.srcDir(rootProject.file("src/main/resources"))

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(property("java_version").toString().toInt()))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set((project.property("java_version") as String).toInt())
}

tasks.processResources {
    inputs.property("version", project.version)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.jar {
    from(rootProject.file("LICENSE")) { rename { "${it}_AstraTiers" } }
}