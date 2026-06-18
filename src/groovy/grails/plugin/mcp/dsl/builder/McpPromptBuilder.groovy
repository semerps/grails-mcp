package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpPromptDefinition

class McpPromptBuilder extends McpMetadataBuilder {
    List arguments = []
    Closure executor

    McpPromptBuilder(String namespace) {
        super(namespace)
    }

    void arguments(Closure closure) {
        def builder = new McpArgumentsBuilder()
        runBuilder(builder, closure)
        arguments = builder.fields
    }

    void render(Closure closure) {
        executor = closure
    }

    def build(File sourceFile) {
        new McpPromptDefinition(
            namespace: namespace,
            name: name,
            title: title ?: name,
            description: description,
            authRequired: authRequired,
            roles: roles,
            arguments: arguments,
            executor: executor,
            sourceFile: sourceFile
        )
    }
}
