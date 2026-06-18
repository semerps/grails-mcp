package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpResourceDefinition

class McpResourceBuilder extends McpMetadataBuilder {
    String uri
    Closure executor

    McpResourceBuilder(String namespace) {
        super(namespace)
    }

    void read(Closure closure) {
        executor = closure
    }

    def build(File sourceFile) {
        new McpResourceDefinition(
            namespace: namespace,
            name: name,
            title: title ?: uri,
            description: description,
            authRequired: authRequired,
            roles: roles,
            uri: uri,
            executor: executor,
            sourceFile: sourceFile
        )
    }
}
