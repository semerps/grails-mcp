package grails.plugin.mcp.auth

import javax.servlet.http.HttpServletRequest
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder

class McpAuthService {
    def grailsApplication
    def mcpConfig

    McpAuthResult authenticate(HttpServletRequest request) {
        Authentication existing = SecurityContextHolder.context?.authentication
        if (existing?.authenticated) {
            return new McpAuthResult(authenticated: true, authentication: existing, temporarySecurityContext: false)
        }

        if (!mcpConfig.authRequired) {
            return new McpAuthResult(authenticated: true, authentication: existing, temporarySecurityContext: false)
        }

        if (!mcpConfig.allowBearerToken) {
            return new McpAuthResult(authenticated: false, failureReason: "Authentication required")
        }

        String header = request.getHeader("Authorization")
        if (!header?.startsWith("Bearer ")) {
            return new McpAuthResult(authenticated: false, failureReason: "Bearer token required")
        }

        McpTokenAuthenticator tokenAuthenticator = resolveTokenAuthenticator()
        Authentication tokenAuthentication = tokenAuthenticator.authenticate(header.substring("Bearer ".length()).trim(), request)
        if (!tokenAuthentication?.authenticated) {
            return new McpAuthResult(authenticated: false, failureReason: "Invalid bearer token")
        }

        SecurityContextHolder.context.authentication = tokenAuthentication
        new McpAuthResult(authenticated: true, authentication: tokenAuthentication, temporarySecurityContext: true)
    }

    void clear(McpAuthResult result) {
        if (result?.temporarySecurityContext) {
            SecurityContextHolder.clearContext()
        }
    }

    private McpTokenAuthenticator resolveTokenAuthenticator() {
        def context = grailsApplication?.mainContext
        String beanName = mcpConfig.tokenAuthenticatorBean
        if (!context?.containsBean(beanName)) {
            throw new IllegalStateException("MCP bearer token authentication is enabled but bean ${beanName} is missing")
        }
        context.getBean(beanName) as McpTokenAuthenticator
    }
}
