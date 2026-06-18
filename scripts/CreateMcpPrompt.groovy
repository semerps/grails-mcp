includeTargets << grailsScript("_GrailsInit")

target(createMcpPrompt: "Creates an MCP prompt") {
    depends(parseArguments)
    if (argsMap.params.size() < 2) {
        event("StatusError", ["Usage: grails create-mcp-prompt customer CustomerSummaryPrompt"])
        return
    }

    def scaffolder = classLoader.loadClass("grails.plugin.mcp.scaffold.McpWorkspaceScaffolder").newInstance(new File(basedir))
    def file = scaffolder.createPrompt(argsMap.params[0], argsMap.params[1])
    event("StatusFinal", ["Created MCP prompt at ${file}"])
}

setDefaultTarget(createMcpPrompt)
