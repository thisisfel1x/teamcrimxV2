// Platform independent part of the network: data classes, MongoDB access and the
// coin / friend / party / cosmetic services. Must never depend on Paper.
dependencies {
    api(libs.mongodb.driver.sync)
    // messages and client of the own cloud system (CrimxCloud)
    api(project(":CrimxCloudProtocol"))

    // Provided by the server (Paper and Velocity bundle Adventure)
    compileOnlyApi(libs.adventure.api)
    compileOnlyApi(libs.adventure.gson)
    compileOnlyApi(libs.jetbrains.annotations)
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(libs.adventure.api)
}

tasks.test {
    useJUnitPlatform()
}
