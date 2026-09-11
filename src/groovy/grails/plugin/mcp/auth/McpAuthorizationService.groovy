package grails.plugin.mcp.auth

import org.springframework.security.core.Authentication

class McpAuthorizationService {
    def mcpConfig

    void check(Authentication authentication, def operation) {
        String reason = deniedReason(authentication, operation)
        if (reason) {
            throw new SecurityException(reason)
        }
    }

    boolean isAuthorized(Authentication authentication, def operation) {
        !deniedReason(authentication, operation)
    }

    private static String deniedReason(Authentication authentication, def operation) {
        if (!operation?.authRequired) {
            return null
        }
        if (!authentication?.authenticated) {
            return "Authentication required"
        }

        List<String> requiredRoles = operation.effectiveRoles ?: []
        if (!requiredRoles) {
            return null
        }

        Set<String> actualRoles = authentication.authorities.collect { it.authority } as Set
        List<String> missing = requiredRoles.findAll { !actualRoles.contains(it) }
        missing ? "Missing role ${missing[0]}" : null
    }
}
