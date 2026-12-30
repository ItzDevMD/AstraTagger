// Plugin versions are declared once here: Gradle refuses two different versions of the same plugin
// artifact in one build. Both loom ids ("-remap" for obfuscated versions, plain for 26.x) come from
// the same artifact.
plugins {
    id("net.fabricmc.fabric-loom-remap") version "1.17-SNAPSHOT" apply false
    id("net.fabricmc.fabric-loom") version "1.17-SNAPSHOT" apply false
    id("io.freefair.lombok") version "9.5.0" apply false
}

extra["modVersion"] = providers.gradleProperty("mod_version").get()
