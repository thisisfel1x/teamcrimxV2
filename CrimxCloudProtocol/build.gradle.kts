// Messages between the CrimxCloud controller, the proxy plugin and the Paper servers, plus the
// WebSocket client both of them use. Gson comes from Paper / Velocity (CrimxCloud bundles it).
dependencies {
    compileOnlyApi(libs.gson)
    compileOnlyApi(libs.jetbrains.annotations)
}
