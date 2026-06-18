package grails.plugin.mcp.definition

class McpDefinition {
    String namespace
    String name
    String title
    String description
    boolean authRequired = true
    List<String> roles = []
    McpDefinition parent
    File sourceFile
}
