package grails.plugin.mcp.config

class McpConfigTests extends GroovyTestCase {

    void testEmptyConfigUsesSecureDefaults() {
        def config = new McpConfig([:])

        assert config.enabled
        assert config.endpoint == '/mcp'
        assert config.workspace == 'mcp'
        assert config.authRequired
        assert config.allowBearerToken
        assert config.tokenAuthenticatorBean == 'mcpTokenAuthenticator'
        assert !config.allowTokenSessionCreation
        assert !config.allowChildPolicyWeakening
        assert config.failOnInvalidDefinition
        assert config.reloadInDevelopment
        assert config.serverName == 'grails-mcp'
        assert config.protocolVersion == '2025-06-18'
    }

    void testNestedMcpConfigOverridesDefaults() {
        def config = new McpConfig([
            mcp: [
                enabled: false,
                endpoint: '/custom-mcp',
                workspace: 'custom-workspace',
                security: [
                    authRequired: false,
                    allowBearerToken: false,
                    tokenAuthenticatorBean: 'customTokenAuthenticator',
                    allowTokenSessionCreation: true
                ],
                scanner: [
                    allowChildPolicyWeakening: true,
                    failOnInvalidDefinition: false,
                    reloadInDevelopment: false
                ],
                server: [
                    name: 'custom-server',
                    protocolVersion: '2026-01-01'
                ]
            ]
        ])

        assert !config.enabled
        assert config.endpoint == '/custom-mcp'
        assert config.workspace == 'custom-workspace'
        assert !config.authRequired
        assert !config.allowBearerToken
        assert config.tokenAuthenticatorBean == 'customTokenAuthenticator'
        assert config.allowTokenSessionCreation
        assert config.allowChildPolicyWeakening
        assert !config.failOnInvalidDefinition
        assert !config.reloadInDevelopment
        assert config.serverName == 'custom-server'
        assert config.protocolVersion == '2026-01-01'
    }

    void testSystemPropertyOverridesWorkspace() {
        String previous = System.getProperty('mcp.workspace')
        System.setProperty('mcp.workspace', '/srv/sem/mcp')
        try {
            // -D system property wins over an explicit config value
            def configured = new McpConfig([mcp: [workspace: 'config-workspace']])
            assert configured.workspace == '/srv/sem/mcp'

            // ...and applies when config says nothing
            def empty = new McpConfig([:])
            assert empty.workspace == '/srv/sem/mcp'
        } finally {
            if (previous == null) {
                System.clearProperty('mcp.workspace')
            } else {
                System.setProperty('mcp.workspace', previous)
            }
        }
    }
}
