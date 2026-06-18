package grails.plugin.mcp.definition

abstract class McpOperationDefinition {
    String namespace
    String name
    String title
    String description
    boolean authRequired = true
    List<String> roles = []
    List<String> inheritedRoles = []
    Closure executor
    File sourceFile

    List<String> getEffectiveRoles() {
        (inheritedRoles + roles).findAll { it }.unique()
    }
}
