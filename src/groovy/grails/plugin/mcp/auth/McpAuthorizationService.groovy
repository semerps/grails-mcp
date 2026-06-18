package grails.plugin.mcp.auth

import org.springframework.security.core.Authentication

class McpAuthorizationService {
    def mcpConfig

    void check(Authentication authentication, def operation) {
        if (!operation?.authRequired) {
            return
        }
        if (!authentication?.authenticated) {
            throw new SecurityException("Authentication required")
        }

        List<String> requiredRoles = operation.effectiveRoles ?: []
        if (!requiredRoles) {
            return
        }

        Set<String> actualRoles = authentication.authorities.collect { it.authority } as Set
        List<String> missing = requiredRoles.findAll { !actualRoles.contains(it) }
        if (missing) {
            throw new SecurityException("Missing role ${missing[0]}")
        }
    }
}
