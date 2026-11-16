dependencies {
    // Everything below is provided at runtime by the CrimxAPI plugin (CrimxPaper module)
    compileOnly(project(":CrimxPaper"))
}

dependencies {
    compileOnly(libs.fawe.core)
    compileOnly(libs.fawe.bukkit) { isTransitive = false }
}

dependencies {
    compileOnly(libs.libsdisguises) { isTransitive = false }
}

dependencies {
    // LibsDisguises exposes PacketEvents types in its API
    compileOnly("com.github.retrooper:packetevents-api:2.14.0")
}
