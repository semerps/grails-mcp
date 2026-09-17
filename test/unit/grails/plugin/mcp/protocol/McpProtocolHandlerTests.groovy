package grails.plugin.mcp.protocol

import grails.plugin.mcp.auth.McpAuthorizationService
import grails.plugin.mcp.config.McpConfig
import grails.plugin.mcp.definition.McpResourceDefinition
import grails.plugin.mcp.definition.McpToolDefinition
import grails.plugin.mcp.registry.McpRegistry
import groovy.json.JsonSlurper
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority

class McpProtocolHandlerTests extends GroovyTestCase {
    void testInitializeResponse() {
        def handler = handler(new McpRegistry())

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}', null))

        assert response.id == 1
        assert response.result.protocolVersion == "2025-06-18"
        assert response.result.serverInfo.name == "grails-mcp"
        assert response.result.capabilities.tools instanceof Map
    }

    void testToolsListResponse() {
        def registry = new McpRegistry()
        registry.replaceAll([], [new McpToolDefinition(name: "customer.search", description: "Search", inputSchema: [type: "object"])], [], [])
        def handler = handler(registry)
        def ctx = [authentication: new UsernamePasswordAuthenticationToken("alice", "n/a", [])]

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}', ctx))

        assert response.result.tools[0].name == "customer.search"
        assert response.result.tools[0].description == "Search"
    }

    void testToolsListFiltersOutToolsMissingRole() {
        def registry = new McpRegistry()
        registry.replaceAll([], [
            new McpToolDefinition(name: "customer.search", description: "Search", inputSchema: [type: "object"], inheritedRoles: ["ROLE_ADMIN"]),
            new McpToolDefinition(name: "sem.ping", description: "Ping", inputSchema: [type: "object"])
        ], [], [])
        def handler = handler(registry)
        def ctx = [authentication: new UsernamePasswordAuthenticationToken("alice", "n/a", [new SimpleGrantedAuthority("ROLE_USER")])]

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":5,"method":"tools/list","params":{}}', ctx))

        assert response.result.tools*.name == ["sem.ping"]
    }

    void testResourcesListFiltersOutResourcesMissingRole() {
        def registry = new McpRegistry()
        registry.replaceAll([], [], [
            new McpResourceDefinition(uri: "customer://profile/{id}", name: "profile", description: "Customer profile", inheritedRoles: ["ROLE_ADMIN"]),
            new McpResourceDefinition(uri: "sem://ping", name: "ping", description: "Ping resource", authRequired: false)
        ], [])
        def handler = handler(registry)
        def ctx = [authentication: new UsernamePasswordAuthenticationToken("alice", "n/a", [new SimpleGrantedAuthority("ROLE_USER")])]

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":6,"method":"resources/list","params":{}}', ctx))

        assert response.result.resources*.uri == ["sem://ping"]
    }

    void testUnsupportedMethodReturnsJsonRpcError() {
        def response = parse(handler(new McpRegistry()).handle('{"jsonrpc":"2.0","id":3,"method":"missing","params":{}}', null))

        assert response.error.code == -32601
    }

    void testResourcesReadExtractsTemplateParams() {
        def registry = new McpRegistry()
        registry.replaceAll([], [], [new McpResourceDefinition(uri: "customer://profile/{id}", authRequired: false)], [])
        def handler = handler(registry)

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":4,"method":"resources/read","params":{"uri":"customer://profile/42"}}', null))

        assert response.result.contents[0].text == "42"
    }

    private McpProtocolHandler handler(McpRegistry registry) {
        new McpProtocolHandler(
            registry: registry,
            mcpConfig: new McpConfig([:]),
            toolExecutor: new Expando(call: { tool, ctx, args -> [content: [[type: "text", text: "ok"]], isError: false] }),
            resourceExecutor: new Expando(read: { resource, ctx, params -> [contents: [[uri: resource.uri, text: params.id]]] }),
            promptExecutor: new Expando(get: { prompt, ctx, args -> [messages: []] }),
            authorizationService: new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        )
    }

    private Map parse(String json) {
        new JsonSlurper().parseText(json)
    }
}
