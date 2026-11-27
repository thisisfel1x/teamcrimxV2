rootProject.name = "teamcrimxV2"

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/") { name = "papermc" }
        maven("https://mvn.lib.co.nz/public/") {
            name = "libsdisguises"
            content { includeGroup("me.libraryaddict.disguises") }
        }
        // AdvancedSlimePaper (dev/26.3) - slime worlds for game maps
        maven("https://repo.infernalsuite.com/repository/maven-snapshots/") {
            name = "infernalsuite"
            content { includeGroup("com.infernalsuite.asp") }
        }
        maven("https://repo.codemc.io/repository/maven-releases/") {
            name = "codemc"
            content { includeGroup("com.github.retrooper") }
        }
    }
}

// Platform independent data layer (MongoDB, coins, friends, parties, cosmetics data)
include("CrimxAPI")
// Paper implementation shared by all servers (commands, cosmetics, utilities)
include("CrimxPaper")
include("CrimxLobby")
include("MlgWars")
include("Bingo")
include("BedWars")

// Standalone plugin with its own Gradle build (git submodule, branch version/1.1).
// As composite build it is built together with the network: ./gradlew build
includeBuild("ForceItemBattle")

// CaptureTheFlag and FloorIsLava2 still contain the old Maven based 1.19 sources.
// They are intentionally not part of the build until they are migrated.
