rootProject.name = "teamcrimxV2"

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/") { name = "papermc" }
        // CloudNet v3 (legacy artifacts, moved from the old Nexus layout)
        maven("https://repo.cloudnetservice.eu/releases/") {
            name = "cloudnet"
            content { includeGroup("de.dytanic.cloudnet") }
        }
        maven("https://mvn.lib.co.nz/public/") {
            name = "libsdisguises"
            content { includeGroup("me.libraryaddict.disguises") }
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

// Bingo, CaptureTheFlag and FloorIsLava2 still contain the old Maven based 1.19 sources.
// They are intentionally not part of the build until they are migrated.
