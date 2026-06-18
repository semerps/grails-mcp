includeTargets << grailsScript("_GrailsInit")

target(createMcp: "Creates an MCP namespace") {
    depends(parseArguments)
    if (!argsMap.params) {
        event("StatusError", ["Usage: grails create-mcp customer/orders"])
        return
    }

    def scaffolder = classLoader.loadClass("grails.plugin.mcp.scaffold.McpWorkspaceScaffolder").newInstance(new File(basedir))
    def dir = scaffolder.createMcp(argsMap.params[0])
    event("StatusFinal", ["Created MCP namespace at ${dir}"])
}

setDefaultTarget(createMcp)
