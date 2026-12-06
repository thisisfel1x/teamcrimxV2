// Paper plugin (paper-plugin.yml): its bootstrapper registers the biome size data pack before the
// worlds are loaded. Everything else is provided at runtime by the CrimxAPI plugin (CrimxPaper module).
dependencies {
    compileOnly(project(":CrimxPaper"))
}
