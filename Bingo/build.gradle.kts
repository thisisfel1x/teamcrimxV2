// Runs on AdvancedSlimePaper: the waiting lobby of every match is a slime world stored in MongoDB (GridFS)
dependencies {
    // Everything below is provided at runtime by the CrimxAPI plugin (CrimxPaper module),
    // including the slime world loader
    compileOnly(project(":CrimxPaper"))
}
