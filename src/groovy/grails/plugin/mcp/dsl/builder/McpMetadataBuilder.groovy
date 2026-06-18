package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpDefinition

class McpMetadataBuilder {
    String namespace
    String name
    String title
    String description
    boolean authRequired = true
    List<String> roles = []

    McpMetadataBuilder(String namespace) {
        this.namespace = namespace
        this.name = namespace
        this.title = namespace
    }

    void auth(Closure closure) {
        def builder = new McpAuthBuilder()
        runBuilder(builder, closure)
        authRequired = builder.required
        roles = builder.roles
    }

    def build(File sourceFile) {
        new McpDefinition(
            namespace: namespace,
            name: name ?: namespace,
            title: title ?: namespace,
            description: description,
            authRequired: authRequired,
            roles: roles,
            sourceFile: sourceFile
        )
    }

    protected static void runBuilder(Object builder, Closure closure) {
        closure.resolveStrategy = Closure.DELEGATE_FIRST
        closure.delegate = builder
        closure.call()
    }
}
