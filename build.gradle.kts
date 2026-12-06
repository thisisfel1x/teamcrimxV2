plugins {
    java
    alias(libs.plugins.shadow) apply false
}

allprojects {
    group = "de.fel1x.teamcrimx"
    version = "3.0.0-SNAPSHOT"
}

subprojects {
    apply(plugin = "java-library")

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
        options.compilerArgs.addAll(listOf("-parameters", "-Xlint:deprecation"))
    }

    // plugin.yml / paper-plugin.yml: ${version}
    tasks.withType<ProcessResources>().configureEach {
        val props = mapOf("version" to project.version)
        inputs.properties(props)
        filesMatching(listOf("plugin.yml", "paper-plugin.yml")) { expand(props) }
    }
}
