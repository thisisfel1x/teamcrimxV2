import java.net.URI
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
 * replaced; worlds, configs and everything else in the templates stay untouched. LuckPerms (Paper
 * and Velocity) is downloaded into the global templates. The configs of CrimxAPI and LuckPerms are
 * written once, with the MongoDB login from .env if there is one.
 *
 * Static servers (the proxy) only get their templates when their folder is created, so the jars
 * of the global templates are refreshed in their folders as well.
 */
tasks.register("deployCloud") {
    group = "crimxcloud"
    description = "Builds and copies the controller and all plugins into a CrimxCloud folder (-PcloudDir=...)"

    val moduleJars = listOf(
        // module, jar name in build/libs, template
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

    val catalog = project.extensions.getByType<VersionCatalogsExtension>().named("libs")
    val luckPermsVersion = catalog.findVersion("luckperms-plugin").get().requiredVersion
    val luckPermsBuild = catalog.findVersion("luckperms-build").get().requiredVersion
    // platform in the download URL, jar name prefix, template, config folder of the plugin
    val luckPermsJars = listOf(
        listOf("bukkit/loader", "LuckPerms-Bukkit", "global/paper", "LuckPerms"),
        listOf("velocity", "LuckPerms-Velocity", "global/velocity", "luckperms"),
    )

    val root = rootDir
    val version = project.version.toString()
    val target = providers.gradleProperty("cloudDir").map { file(it) }.orElse(file("run/cloud"))
    val envFile = file(".env")
    val apiConfig = file("CrimxPaper/src/main/resources/config.yml")
    val downloads = layout.buildDirectory.dir("downloads")

    doLast {
        val cloud = target.get().absoluteFile
        cloud.mkdirs()
        File(root, "CrimxCloud/build/libs/CrimxCloud-$version.jar").copyTo(File(cloud, "CrimxCloud.jar"), overwrite = true)
        println("CrimxCloud.jar -> $cloud")

        // replaces older versions of the same plugin (same name before the version)
        fun putJar(jar: File, prefix: String, plugins: File) {
            plugins.mkdirs()
            plugins.listFiles { file -> file.isFile && file.name.startsWith("$prefix-") && file.name.endsWith(".jar") && file.name != jar.name }
                ?.forEach { it.delete() }
            jar.copyTo(File(plugins, jar.name), overwrite = true)
        }

        // jar, name prefix, template
        val deployed = mutableListOf<Triple<File, String, String>>()
        for ((module, name, template) in moduleJars) {
            val jar = File(root, "$module/build/libs/$name-$version.jar")
            putJar(jar, name, File(cloud, "templates/$template/plugins"))
            deployed += Triple(jar, name, template)
            println("${jar.name} -> templates/$template/plugins")
        }

        // MongoDB login from .env
        val env = if (envFile.isFile) envFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
            .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim().removeSurrounding("\"") }
        else emptyMap()
        val mongoUser = env["MONGO_USER"]
        val mongoPassword = env["MONGO_PASSWORD"]
        val mongoUri = if (!mongoUser.isNullOrBlank() && !mongoPassword.isNullOrBlank()) {
            val encoded = URLEncoder.encode(mongoPassword, Charsets.UTF_8).replace("+", "%20")
            "mongodb://$mongoUser:$encoded@127.0.0.1:${env["MONGO_PORT"] ?: "27017"}/?authSource=admin"
        } else null

        // database login of the CrimxAPI plugin, only if there is no config yet
        val config = File(cloud, "templates/global/paper/plugins/CrimxAPI/config.yml")
        if (!config.exists()) {
            config.parentFile.mkdirs()
            var text = apiConfig.readText()
            if (mongoUri != null) {
                text = text.replace("uri: \"mongodb://localhost:27017\"", "uri: \"$mongoUri\"")
                println("CrimxAPI/config.yml written with the MongoDB login from .env")
            } else {
                println("CrimxAPI/config.yml written - no .env found, enter mongodb.uri yourself")
            }
            config.writeText(text)
        }

        // LuckPerms: every Paper server and the proxy store the ranks in the same MongoDB database
        for ((platform, prefix, template, configFolder) in luckPermsJars) {
            val jar = downloads.get().file("$prefix-$luckPermsVersion.jar").asFile
            if (!jar.isFile) {
                jar.parentFile.mkdirs()
                val url = "https://download.luckperms.net/$luckPermsBuild/$platform/$prefix-$luckPermsVersion.jar"
                println("Downloading $url")
                val part = File(jar.parentFile, jar.name + ".part")
                URI.create(url).toURL().openStream().use { input -> part.outputStream().use { input.copyTo(it) } }
                part.renameTo(jar)
            }
            putJar(jar, prefix, File(cloud, "templates/$template/plugins"))
            deployed += Triple(jar, prefix, template)
            println("${jar.name} -> templates/$template/plugins")

            val lpConfig = File(cloud, "templates/$template/plugins/$configFolder/config.yml")
            if (!lpConfig.exists()) {
                lpConfig.parentFile.mkdirs()
                lpConfig.writeText("""
                    |# Written by ./gradlew deployCloud. Missing keys keep the LuckPerms defaults.
                    |# All Paper servers and the proxy share the ranks in the database below.
                    |server: global
                    |storage-method: mongodb
                    |data:
                    |  database: luckperms
                    |  mongodb-connection-uri: "${mongoUri ?: "mongodb://localhost:27017"}"
                    |# rank changes reach the other servers through the proxy
                    |messaging-service: pluginmsg
                    |""".trimMargin())
                println("$configFolder/config.yml written" + if (mongoUri == null) " - no .env found, enter data.mongodb-connection-uri yourself" else "")
            }
        }

        // static servers keep their folder: refresh the jars of the global templates there
        val markers = mapOf("global/velocity" to "CrimxProxy", "global/paper" to "CrimxAPI")
        File(cloud, "static").listFiles { file -> file.isDirectory }?.forEach { server ->
            val plugins = File(server, "plugins")
            val names = plugins.list()?.toList() ?: return@forEach
            for ((template, marker) in markers) {
                if (names.none { it.startsWith("$marker-") && it.endsWith(".jar") }) {
                    continue
                }
                for ((jar, prefix, jarTemplate) in deployed) {
                    if (jarTemplate == template) {
                        putJar(jar, prefix, plugins)
                    }
                }
                // configs (e.g. the LuckPerms login) only if the server has none yet
                File(cloud, "templates/$template/plugins").listFiles { file -> file.isDirectory }?.forEach { folder ->
                    val copy = File(plugins, folder.name)
                    if (!copy.exists()) {
                        folder.copyRecursively(copy)
                    }
                }
                println("templates/$template/plugins -> static/${server.name}/plugins")
            }
        }

        if (!File(cloud, "config.yml").exists()) {
            println()
            println("Still to do (see docs/SETUP.md): start the controller once (cd $cloud && java -jar CrimxCloud.jar),")
            println("then set servers.accept-eula: true")
        }
    }
}
