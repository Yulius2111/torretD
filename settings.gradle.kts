pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral(); maven("https://dl.frostwire.com/maven") } }
rootProject.name = "TorrentHub"
include(":app")
