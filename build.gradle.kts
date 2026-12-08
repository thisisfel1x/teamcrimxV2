import java.net.URLEncoder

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

// ---------------------------------------------------------------- deploy into a CrimxCloud folder

/*
 * ./gradlew deployCloud [-PcloudDir=/opt/crimxcloud]
 *
 * Builds everything and puts the controller and all own plugins into the folder of a CrimxCloud
 * controller (default: run/cloud in the repository). Older versions of the same plugins are
 * replaced; worlds, configs and everything else in the templates stay untouched. The CrimxAPI
 * config is written once, with the MongoDB login from .env if there is one.
 */
tasks.register("deployCloud") {
    group = "crimxcloud"
    description = "Builds and copies the controller and all plugins into a CrimxCloud folder (-PcloudDir=...)"

    val moduleJars = listOf(
        // module, jar name in build/libs, template, file name prefix of older versions
        listOf("CrimxProxy", "CrimxProxy", "global/velocity"),
        listOf("CrimxPaper", "CrimxAPI", "global/paper"),
        listOf("CrimxUtils", "CrimxUtils", "global/paper"),
        listOf("CrimxLobby", "CrimxLobby", "lobby/default"),
        listOf("MlgWars", "MlgWars", "mlgwars/default"),
        listOf("Bingo", "Bingo", "bingo/default"),
        listOf("BedWars", "BedWars", "bedwars/default"),
        listOf("ForceItemBattle", "ForceItemBattle", "forceitembattle/default"),
        listOf("Keksturm", "Keksturm", "keksturm/default"),
    )
    dependsOn(":CrimxCloud:shadowJar", ":CrimxProxy:shadowJar", ":CrimxPaper:shadowJar")
    moduleJars.map { it[0] }.filter { it != "CrimxProxy" && it != "CrimxPaper" }.forEach { dependsOn(":$it:jar") }

    val root = rootDir
    val version = project.version.toString()
    val target = providers.gradleProperty("cloudDir").map { file(it) }.orElse(file("run/cloud"))
    val envFile = file(".env")
    val apiConfig = file("CrimxPaper/src/main/resources/config.yml")

    doLast {
        val cloud = target.get().absoluteFile
        cloud.mkdirs()
        File(root, "CrimxCloud/build/libs/CrimxCloud-$version.jar").copyTo(File(cloud, "CrimxCloud.jar"), overwrite = true)
        println("CrimxCloud.jar -> $cloud")

        for ((module, name, template) in moduleJars) {
            val jar = File(root, "$module/build/libs/$name-$version.jar")
            val plugins = File(cloud, "templates/$template/plugins")
            plugins.mkdirs()
            plugins.listFiles { file -> file.isFile && file.name.startsWith("$name-") && file.name.endsWith(".jar") }
                ?.forEach { it.delete() }
            jar.copyTo(File(plugins, jar.name), overwrite = true)
            println("${jar.name} -> templates/$template/plugins")
        }

        // database login of the CrimxAPI plugin, only if there is no config yet
        val config = File(cloud, "templates/global/paper/plugins/CrimxAPI/config.yml")
        if (!config.exists()) {
            config.parentFile.mkdirs()
            val env = if (envFile.isFile) envFile.readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
                .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim().removeSurrounding("\"") }
            else emptyMap()
            var text = apiConfig.readText()
            val user = env["MONGO_USER"]
            val password = env["MONGO_PASSWORD"]
            if (!user.isNullOrBlank() && !password.isNullOrBlank()) {
                val port = env["MONGO_PORT"] ?: "27017"
                val encoded = URLEncoder.encode(password, Charsets.UTF_8).replace("+", "%20")
                text = text.replace("uri: \"mongodb://localhost:27017\"",
                    "uri: \"mongodb://$user:$encoded@127.0.0.1:$port/?authSource=admin\"")
                println("CrimxAPI/config.yml written with the MongoDB login from .env")
            } else {
                println("CrimxAPI/config.yml written - no .env found, enter mongodb.uri yourself")
            }
            config.writeText(text)
        }

        println()
        println("Still to do by hand (see SETUP.md):")
        if (!File(cloud, "config.yml").exists()) {
            println("  - start the controller once (cd $cloud && java -jar CrimxCloud.jar), then set servers.accept-eula: true")
        }
        if (!File(cloud, "software/asp.jar").exists()) {
            println("  - software/asp.jar (AdvancedSlimePaper) for MlgWars, Bingo, BedWars, Keksturm")
        }
        val luckPerms = File(cloud, "templates/global/paper/plugins").listFiles()?.any { it.name.startsWith("LuckPerms") } == true
        if (!luckPerms) {
            println("  - LuckPerms into templates/global/paper/plugins and templates/global/velocity/plugins (recommended)")
        }
    }
}
