package grails.plugin.mcp.execution

import grails.plugin.mcp.context.McpExecutionContext
import grails.plugin.mcp.definition.McpFieldDefinition
import grails.plugin.mcp.definition.McpPromptDefinition
import grails.plugin.mcp.definition.McpResourceDefinition
import grails.plugin.mcp.definition.McpToolDefinition

class McpExecutorTests extends GroovyTestCase {
    void testToolExecutorValidatesRequiredInputAndReturnsMcpContent() {
        def tool = new McpToolDefinition(
            name: "customer.search",
            inputFields: [new McpFieldDefinition(name: "query", type: "string", required: true)],
            executor: { ctx, args -> return [query: args.query] },
            authRequired: false
        )
        def executor = new McpToolExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())
        def ctx = new McpExecutionContext(authentication: null)

        def result = executor.call(tool, ctx, [query: "Ada"])

        assert result.content[0].type == "text"
        assert result.structuredContent.query == "Ada"
    }

    void testToolExecutorRejectsMissingRequiredInput() {
        def tool = new McpToolDefinition(
            name: "customer.search",
            inputFields: [new McpFieldDefinition(name: "query", type: "string", required: true)],
            executor: { ctx, args -> return [:] },
            authRequired: false
        )
        def executor = new McpToolExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

        shouldFail(IllegalArgumentException) {
            executor.call(tool, new McpExecutionContext(), [:])
        }
    }

    void testToolExecutorRejectsWrongScalarType() {
        def tool = new McpToolDefinition(
            name: "customer.search",
            inputFields: [new McpFieldDefinition(name: "limit", type: "integer", required: true)],
            executor: { ctx, args -> return [:] },
            authRequired: false
        )
        def executor = new McpToolExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

        shouldFail(IllegalArgumentException) {
            executor.call(tool, new McpExecutionContext(), [limit: "ten"])
        }
    }

    void testResourceExecutorWrapsReadResult() {
        def resource = new McpResourceDefinition(
            uri: "customer://profile/{id}",
            executor: { ctx, params -> return [id: params.id] },
            authRequired: false
        )
        def executor = new McpResourceExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

        def result = executor.read(resource, new McpExecutionContext(), [id: "42"])

        assert result.contents[0].uri == "customer://profile/{id}"
        assert result.contents[0].mimeType == "application/json"
    }

    void testPromptExecutorWrapsPromptText() {
        def prompt = new McpPromptDefinition(
            name: "customer.summary",
            arguments: [new McpFieldDefinition(name: "customerId", type: "string", required: true)],
            executor: { ctx, args -> return "Summarize ${args.customerId}" },
            authRequired: false
        )
        def executor = new McpPromptExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

        def result = executor.get(prompt, new McpExecutionContext(), [customerId: "42"])

        assert result.messages[0].role == "user"
        assert result.messages[0].content.text == "Summarize 42"
    }
}
