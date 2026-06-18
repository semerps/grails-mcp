package grails.plugin.mcp.auth

import grails.plugin.mcp.config.McpConfig
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder

class McpAuthServiceTests extends GroovyTestCase {
    void tearDown() {
        SecurityContextHolder.clearContext()
    }

    void testUsesExistingSecurityContext() {
        def existing = new UsernamePasswordAuthenticationToken("alice", "n/a", [])
        SecurityContextHolder.context.authentication = existing

        def service = new McpAuthService(mcpConfig: new McpConfig([:]))
        def result = service.authenticate([getHeader: { String name -> null }] as javax.servlet.http.HttpServletRequest)

        assert result.authenticated
        assert result.authentication.is(existing)
        assert !result.temporarySecurityContext
    }

    void testBearerTokenAuthenticatorSetsTemporaryContext() {
        def auth = new UsernamePasswordAuthenticationToken("token-user", "n/a", [])
        def tokenAuthenticator = [authenticate: { String token, request -> token == "abc" ? auth : null }] as McpTokenAuthenticator
        def appCtx = [containsBean: { String name -> true }, getBean: { String name -> tokenAuthenticator }]
        def grailsApplication = [mainContext: appCtx]
        def service = new McpAuthService(grailsApplication: grailsApplication, mcpConfig: new McpConfig([:]))

        def result = service.authenticate([getHeader: { String name -> name == "Authorization" ? "Bearer abc" : null }] as javax.servlet.http.HttpServletRequest)

        assert result.authenticated
        assert result.temporarySecurityContext
        assert SecurityContextHolder.context.authentication.principal == "token-user"

        service.clear(result)

        assert SecurityContextHolder.context.authentication == null
    }
}
