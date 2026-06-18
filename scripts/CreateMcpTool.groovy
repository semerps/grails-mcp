includeTargets << grailsScript("_GrailsInit")

target(createMcpTool: "Creates an MCP tool") {
    depends(parseArguments)
    if (argsMap.params.size() < 2) {
        event("StatusError", ["Usage: grails create-mcp-tool customer CustomerSearchTool"])
        return
    }

    def scaffolder = classLoader.loadClass("grails.plugin.mcp.scaffold.McpWorkspaceScaffolder").newInstance(new File(basedir))
    def file = scaffolder.createTool(argsMap.params[0], argsMap.params[1])
    event("StatusFinal", ["Created MCP tool at ${file}"])
}

setDefaultTarget(createMcpTool)
