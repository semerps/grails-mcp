package grails.plugin.mcp.scan

class McpNamespaceResolver {
    final File workspaceRoot

    McpNamespaceResolver(File workspaceRoot) {
        this.workspaceRoot = workspaceRoot.canonicalFile
    }

    String namespaceFor(File mcpDir) {
        File canonical = mcpDir.canonicalFile
        String rootPath = workspaceRoot.path
        String path = canonical.path

        if (!path.startsWith(rootPath)) {
            throw new IllegalArgumentException("${canonical} is not inside ${workspaceRoot}")
        }

        String relative = path.substring(rootPath.length()).replace(File.separatorChar, '/' as char)
        if (relative.startsWith("/")) {
            relative = relative.substring(1)
        }
        if (!relative) {
            throw new IllegalArgumentException("Workspace root is not an MCP namespace")
        }

        List<String> pieces = relative.split("/").findAll { it }
        List<String> namespace = []
        pieces.eachWithIndex { String piece, int index ->
            if (index == 0) {
                namespace << piece
            } else if (index % 2 == 1) {
                if (piece != "mcp") {
                    throw new IllegalArgumentException("Nested MCP path must use an mcp/ directory: ${relative}")
                }
            } else {
                namespace << piece
            }
        }

        namespace.join(".")
    }
}
