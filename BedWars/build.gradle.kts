// Runs on AdvancedSlimePaper: the maps are slime worlds stored in MongoDB (GridFS)
dependencies {
    // provided at runtime by the CrimxAPI plugin (CrimxPaper module), including the slime world loader
    compileOnly(project(":CrimxPaper"))
}
