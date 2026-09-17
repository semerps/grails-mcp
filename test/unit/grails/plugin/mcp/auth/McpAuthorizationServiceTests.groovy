package grails.plugin.mcp.auth

import grails.plugin.mcp.config.McpConfig
import grails.plugin.mcp.definition.McpToolDefinition
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority

class McpAuthorizationServiceTests extends GroovyTestCase {
    void testAllowsWhenRequiredRoleExists() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def auth = new UsernamePasswordAuthenticationToken("alice", "n/a", [new SimpleGrantedAuthority("ROLE_USER")])
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        service.check(auth, tool)

        assert true
    }

    void testRejectsWhenRoleMissing() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def auth = new UsernamePasswordAuthenticationToken("alice", "n/a", [])
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        shouldFail(SecurityException) {
            service.check(auth, tool)
        }
    }

    void testIsAuthorizedTrueWhenRoleExists() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def auth = new UsernamePasswordAuthenticationToken("alice", "n/a", [new SimpleGrantedAuthority("ROLE_USER")])
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        assert service.isAuthorized(auth, tool) == true
    }

    void testIsAuthorizedFalseWhenRoleMissing() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def auth = new UsernamePasswordAuthenticationToken("alice", "n/a", [])
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        assert service.isAuthorized(auth, tool) == false
    }

    void testIsAuthorizedFalseWhenNotAuthenticated() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        assert service.isAuthorized(null, tool) == false
    }

    void testIsAuthorizedTrueWhenAuthNotRequired() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def tool = new McpToolDefinition(name: "customer.search", authRequired: false, inheritedRoles: ["ROLE_USER"])

        assert service.isAuthorized(null, tool) == true
    }
}
