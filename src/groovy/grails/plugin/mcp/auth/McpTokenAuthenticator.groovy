package grails.plugin.mcp.auth

import javax.servlet.http.HttpServletRequest
import org.springframework.security.core.Authentication

interface McpTokenAuthenticator {
    Authentication authenticate(String token, HttpServletRequest request)
}
