includeTargets << grailsScript("_GrailsInit")

target(createMcpResource: "Creates an MCP resource") {
    depends(parseArguments)
    if (argsMap.params.size() < 2) {
        event("StatusError", ["Usage: grails create-mcp-resource customer CustomerProfileResource"])
        return
    }

    def scaffolder = classLoader.loadClass("grails.plugin.mcp.scaffold.McpWorkspaceScaffolder").newInstance(new File(basedir))
    def file = scaffolder.createResource(argsMap.params[0], argsMap.params[1])
    event("StatusFinal", ["Created MCP resource at ${file}"])
}

setDefaultTarget(createMcpResource)
