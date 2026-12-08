plugins {
    alias(libs.plugins.shadow)
}

// Velocity plugin of the own cloud system: registers the servers of the controller, sends players
// to the lobby, network-wide tab header/footer, MOTD, maintenance and the /cloud commands.
dependencies {
    implementation(project(":CrimxCloudProtocol"))
    compileOnly(libs.velocity.api)
    annotationProcessor(libs.velocity.api)
}

tasks {
    shadowJar {
        archiveBaseName.set("CrimxProxy")
        archiveClassifier.set("")
        // Velocity ships Gson and the annotations
        dependencies {
            exclude(dependency("com.google.code.gson:.*"))
            exclude(dependency("org.jetbrains:annotations"))
        }
    }
    jar { archiveClassifier.set("plain") }
    assemble { dependsOn(shadowJar) }
}
