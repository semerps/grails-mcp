includeTargets << grailsScript("_GrailsInit")

target(installMcpWorkspace: "Creates the MCP workspace root") {
    ant.mkdir(dir: "${basedir}/mcp")
    event("StatusFinal", ["Created MCP workspace at ${basedir}/mcp"])
}

setDefaultTarget(installMcpWorkspace)
