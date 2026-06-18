package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpToolDefinition

class McpToolBuilder extends McpMetadataBuilder {
    List inputFields = []
    Closure executor

    McpToolBuilder(String namespace) {
        super(namespace)
    }

    void input(Closure closure) {
        def builder = new McpArgumentsBuilder()
        runBuilder(builder, closure)
        inputFields = builder.fields
    }

    void execute(Closure closure) {
        executor = closure
    }

    def build(File sourceFile) {
        new McpToolDefinition(
            namespace: namespace,
            name: name,
            title: title ?: name,
            description: description,
            authRequired: authRequired,
            roles: roles,
            inputFields: inputFields,
            executor: executor,
            sourceFile: sourceFile
        )
    }
}
