plugins {
    application
    alias(libs.plugins.shadow)
}

// The controller of the own cloud system: tasks, templates, server processes, hub, console and
// web panel. A standalone application (java -jar CrimxCloud.jar), not a plugin.
dependencies {
    implementation(project(":CrimxCloudProtocol"))
    implementation(libs.gson)
    implementation(libs.snakeyaml.engine)
    implementation(libs.javalin)
    implementation(libs.jline)
    // Argon2id for the passwords of the web panel
    implementation(libs.bouncycastle)
    implementation(libs.slf4j.api)
    implementation(libs.logback.classic)
    compileOnly(libs.jetbrains.annotations)
}

application {
    mainClass.set("de.fel1x.teamcrimx.cloud.CrimxCloud")
}

tasks {
    // the example tasks and groups are written on the first start
    processResources {
        from("examples") {
            into("defaults")
            exclude("README.md")
        }
    }
    shadowJar {
        archiveBaseName.set("CrimxCloud")
        archiveClassifier.set("")
        mergeServiceFiles()
        // signatures of Bouncy Castle do not fit the merged jar any more
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/*.EC")
        // JLine talks to the terminal over the FFM API
        manifest { attributes("Enable-Native-Access" to "ALL-UNNAMED") }
    }
    jar { archiveClassifier.set("plain") }
    assemble { dependsOn(shadowJar) }
}
