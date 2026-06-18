mcp {
    enabled = true
    endpoint = '/mcp'
    workspace = 'mcp'

    security {
        authRequired = true
        allowBearerToken = true
        tokenAuthenticatorBean = 'mcpTokenAuthenticator'
        allowTokenSessionCreation = false
        allowChildPolicyWeakening = false
        allowedOrigins = []
    }

    auth {
        required = true
        allowBearerToken = true
        tokenAuthenticatorBean = 'mcpTokenAuthenticator'
        allowTokenSessionCreation = false
        allowChildPolicyWeakening = false
    }

    scanner {
        failOnInvalidDefinition = true
        reloadInDevelopment = true
    }

    server {
        name = 'grails-mcp'
        version = '0.1.0'
        protocolVersion = '2025-06-18'
    }
}
