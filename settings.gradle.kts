pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        gradlePluginPortal()
    }
}

rootProject.name = "AstraTiers"

// One subproject per supported Minecraft version. The folder name is the Minecraft version.
// Shared code lives in src/main; version-specific code and settings live in versions/<mc>.
val supportedVersions = listOf("1.20.6", "1.21.11", "26.1", "26.2", "26.3")

for (mc in supportedVersions) {
    val name = "mc" + mc.replace('.', '_')
    include(name)
    project(":$name").projectDir = file("versions/$mc")
}
