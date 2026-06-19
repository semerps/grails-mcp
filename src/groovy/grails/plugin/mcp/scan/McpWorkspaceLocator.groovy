package grails.plugin.mcp.scan

class McpWorkspaceLocator {
    def grailsApplication
    def mcpConfig

    File workspaceRoot() {
        String workspace = mcpConfig.workspace
        File explicit = new File(workspace)
        if (explicit.absolute) {
            return explicit.canonicalFile
        }

        // Candidate roots, in priority order:
        //   base.dir   -> set by the Grails build/dev tooling
        //   user.dir   -> the launch directory; the project root under `grails run-app` (incl. forked mode)
        //   getRealPath-> the exploded web root; correct for a deployed WAR
        // Pick the first whose <root>/<workspace> actually exists so forked run-app
        // (where getRealPath points at web-app, not the project root) still resolves.
        List<String> bases = [
            System.getProperty("base.dir"),
            System.getProperty("user.dir"),
            grailsApplication?.mainContext?.servletContext?.getRealPath("/")
        ]
        for (String base : bases) {
            if (base) {
                File candidate = new File(base, workspace).canonicalFile
                if (candidate.isDirectory()) {
                    return candidate
                }
            }
        }
        new File(bases.find { it } ?: ".", workspace).canonicalFile
    }
}
