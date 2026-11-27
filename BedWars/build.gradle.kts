plugins {
    alias(libs.plugins.shadow)
}

// Runs on AdvancedSlimePaper: the maps are slime worlds stored in MongoDB (GridFS)
dependencies {
    // provided at runtime by the CrimxAPI plugin (CrimxPaper module)
    compileOnly(project(":CrimxPaper"))
    // provided by the AdvancedSlimePaper server
    compileOnly(libs.asp.api) { isTransitive = false }
    // bundled; the MongoDB driver itself comes from the CrimxAPI plugin
    implementation(libs.asp.mongo.loader) {
        isTransitive = false
    }
}

tasks {
    shadowJar {
        archiveClassifier.set("")
        dependencies {
            include(dependency("com.infernalsuite.asp:mongo-loader"))
        }
    }
    jar { archiveClassifier.set("plain") }
    assemble { dependsOn(shadowJar) }
}
