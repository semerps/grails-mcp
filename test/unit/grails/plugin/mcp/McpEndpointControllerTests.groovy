package grails.plugin.mcp

import grails.plugin.mcp.config.McpConfig
import grails.test.mixin.TestFor

@TestFor(McpEndpointController)
class McpEndpointControllerTests extends GroovyTestCase {
    void testGetReturnsMethodNotAllowed() {
        request.method = "GET"

        controller.handle()

        assert response.status == 405
        assert response.contentAsString.contains("GET SSE stream is not enabled")
    }

    void testPostRequiresAuthentication() {
        request.method = "POST"
        request.content = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'.bytes
        controller.mcpAuthService = new Expando(
            authenticate: { req -> [authenticated: false, failureReason: "Authentication required"] },
            clear: { result -> }
        )

        controller.handle()

        assert response.status == 401
        assert response.contentAsString.contains("Authentication required")
    }

    void testPostRejectsUntrustedOrigin() {
        request.method = "POST"
        request.addHeader("Origin", "https://evil.example")
        request.content = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'.bytes
        controller.mcpConfig = new McpConfig([mcp: [security: [allowedOrigins: ["https://trusted.example"]]]])

        controller.handle()

        assert response.status == 403
        assert response.contentAsString.contains("Origin is not allowed")
    }

    void testPostAllowsSameOriginEvenWhenAllowListIsEmpty() {
        request.method = "POST"
        request.addHeader("Host", "192.168.105.28:31326")
        request.addHeader("Origin", "http://192.168.105.28:31326")
        request.content = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'.bytes
        controller.mcpConfig = new McpConfig([:])
        controller.mcpAuthService = new Expando(
            authenticate: { req -> [authenticated: true, authentication: null, temporarySecurityContext: false] },
            clear: { result -> }
        )
        controller.mcpProtocolHandler = new Expando(handle: { body, ctx -> '{"jsonrpc":"2.0","id":1,"result":{"ok":true}}' })
        controller.grailsApplication = [mainContext: [:]]

        controller.handle()

        assert response.status == 200
        assert response.contentAsString.contains('"ok":true')
    }

    void testPostDelegatesToProtocolHandler() {
        request.method = "POST"
        request.content = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'.bytes
        controller.mcpConfig = new McpConfig([:])
        controller.mcpAuthService = new Expando(
            authenticate: { req -> [authenticated: true, authentication: null, temporarySecurityContext: false] },
            clear: { result -> }
        )
        controller.mcpProtocolHandler = new Expando(handle: { body, ctx -> '{"jsonrpc":"2.0","id":1,"result":{"ok":true}}' })
        controller.grailsApplication = [mainContext: [:]]

        controller.handle()

        assert response.status == 200
        assert response.contentType?.equalsIgnoreCase("application/json;charset=UTF-8") || response.contentType == "application/json"
        assert response.contentAsString.contains('"ok":true')
    }
}
