plugins {
    alias(libs.plugins.shadow)
}

// The "CrimxAPI" plugin that runs on every Paper server. It ships the platform independent
// CrimxAPI module together with all shared libraries, so the game plugins stay small.
dependencies {
    api(project(":CrimxAPI"))
    api(libs.triumph.gui)
    api(libs.npc.lib.bukkit)
    api(libs.scoreboard.library.api)
    runtimeOnly(libs.scoreboard.library.implementation)

    compileOnlyApi(libs.paper.api)
    // ranks, prefixes and permissions (provided by the LuckPerms plugin)
    compileOnlyApi(libs.luckperms)

    // slime worlds for game maps (crimxpaper.world) - the API comes with the AdvancedSlimePaper
    // server, the MongoDB loader is bundled. Only games on AdvancedSlimePaper touch these classes.
    compileOnlyApi(libs.asp.api) { isTransitive = false }
    api(libs.asp.mongo.loader) { isTransitive = false }
}

tasks {
    shadowJar {
        archiveBaseName.set("CrimxAPI")
        archiveClassifier.set("")
        mergeServiceFiles()
        // Paper ships Adventure and Gson itself - a second copy inside the plugin would clash with it
        dependencies {
            exclude(dependency("net.kyori:.*"))
            exclude(dependency("com.google.code.gson:.*"))
            exclude(dependency("org.jetbrains:annotations"))
        }
        // npc-lib brings its own PacketEvents - keep it away from a PacketEvents plugin on the server
        relocate("com.github.retrooper.packetevents", "de.fel1x.teamcrimx.libs.packetevents.api")
        relocate("io.github.retrooper.packetevents", "de.fel1x.teamcrimx.libs.packetevents.impl")
    }
    jar { archiveClassifier.set("plain") }
    assemble { dependsOn(shadowJar) }
}
