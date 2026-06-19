package grails.plugin.mcp

import grails.plugin.mcp.context.McpExecutionContext
import groovy.json.JsonBuilder
import org.springframework.security.core.context.SecurityContextHolder

class McpEndpointController {
    static allowedMethods = [handle: ["POST", "GET", "DELETE"]]

    def grailsApplication
    def mcpAuthService
    def mcpProtocolHandler
    def mcpConfig

    def handle() {
        if (request.method == "GET") {
            response.status = 405
            render(contentType: "application/json", text: new JsonBuilder([error: "GET SSE stream is not enabled"]).toString())
            return
        }

        if (request.method == "DELETE") {
            response.status = 405
            render(contentType: "application/json", text: new JsonBuilder([error: "MCP session delete is not enabled"]).toString())
            return
        }

        if (!originAllowed()) {
            response.status = 403
            render(contentType: "application/json", text: new JsonBuilder([error: "Origin is not allowed"]).toString())
            return
        }

        def authResult = null
        try {
            authResult = mcpAuthService.authenticate(request)
            if (!authResult.authenticated) {
                response.status = 401
                render(contentType: "application/json", text: new JsonBuilder([error: authResult.failureReason ?: "Authentication required"]).toString())
                return
            }

            String body = request.inputStream.text
            def ctx = new McpExecutionContext(
                request: request,
                response: response,
                session: request.getSession(false),
                authentication: authResult.authentication,
                securityContext: SecurityContextHolder.context,
                grailsApplication: grailsApplication
            )

            String json = mcpProtocolHandler.handle(body, ctx)
            response.status = 200
            render(contentType: "application/json", text: json)
        } finally {
            mcpAuthService?.clear(authResult)
        }
    }

    private boolean originAllowed() {
        String origin = request.getHeader("Origin")
        if (!origin) {
            return true
        }
        List<String> allowedOrigins = mcpConfig?.allowedOrigins ?: []
        if (allowedOrigins.contains(origin)) {
            return true
        }
        isSameOrigin(origin)
    }

    private boolean isSameOrigin(String origin) {
        String host = request.getHeader("Host")
        host && origin.replaceFirst(/^https?:\/\//, "") == host
    }
}
