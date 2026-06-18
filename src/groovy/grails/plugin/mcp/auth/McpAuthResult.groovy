package grails.plugin.mcp.auth

import org.springframework.security.core.Authentication

class McpAuthResult {
    boolean authenticated
    Authentication authentication
    boolean temporarySecurityContext
    String failureReason
}
