package grails.plugin.mcp.scan

class McpWorkspaceLocator {
    def grailsApplication
    def mcpConfig

    File workspaceRoot() {
        File base = new File(grailsApplication?.mainContext?.servletContext?.getRealPath("/") ?: ".")
        File projectBase = new File(System.getProperty("base.dir", base.absolutePath))
        new File(projectBase, mcpConfig.workspace).canonicalFile
    }
}
