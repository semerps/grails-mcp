package grails.plugin.mcp.config

class McpConfig {
    final Object rawConfig

    McpConfig(Object rawConfig) {
        this.rawConfig = rawConfig ?: [:]
    }

    boolean getEnabled() {
        value('mcp.enabled', true) as boolean
    }

    String getEndpoint() {
        value('mcp.endpoint', '/mcp') as String
    }

    String getWorkspace() {
        // A -D system property wins so a deployment can point at a workspace
        // outside the WAR without editing the host app's Config.groovy.
        System.getProperty('mcp.workspace') ?: (value('mcp.workspace', 'mcp') as String)
    }

    boolean getAuthRequired() {
        value(['mcp.security.authRequired', 'mcp.auth.required'], true) as boolean
    }

    boolean getAllowBearerToken() {
        value(['mcp.security.allowBearerToken', 'mcp.auth.allowBearerToken'], true) as boolean
    }

    String getTokenAuthenticatorBean() {
        value(['mcp.security.tokenAuthenticatorBean', 'mcp.auth.tokenAuthenticatorBean'], 'mcpTokenAuthenticator') as String
    }

    boolean getAllowTokenSessionCreation() {
        value(['mcp.security.allowTokenSessionCreation', 'mcp.auth.allowTokenSessionCreation'], false) as boolean
    }

    boolean getAllowChildPolicyWeakening() {
        value(['mcp.security.allowChildPolicyWeakening', 'mcp.auth.allowChildPolicyWeakening', 'mcp.scanner.allowChildPolicyWeakening'], false) as boolean
    }

    boolean getFailOnInvalidDefinition() {
        value('mcp.scanner.failOnInvalidDefinition', true) as boolean
    }

    boolean getReloadInDevelopment() {
        value('mcp.scanner.reloadInDevelopment', true) as boolean
    }

    String getServerName() {
        value('mcp.server.name', 'grails-mcp') as String
    }

    String getServerVersion() {
        value('mcp.server.version', '0.1.0') as String
    }

    String getProtocolVersion() {
        value(['mcp.server.protocolVersion', 'mcp.protocolVersion'], '2025-06-18') as String
    }

    List<String> getAllowedOrigins() {
        def origins = value('mcp.security.allowedOrigins', [])
        origins instanceof Collection ? origins.collect { it.toString() } : []
    }

    private Object value(List<String> paths, Object defaultValue) {
        for (String path : paths) {
            def found = valueAt(path)
            if (found != null) {
                return found
            }
        }
        defaultValue
    }

    private Object value(String path, Object defaultValue) {
        def found = valueAt(path)
        found == null ? defaultValue : found
    }

    private Object valueAt(String path) {
        Object current = rawConfig
        for (String part : path.split('\\.')) {
            if (current == null) {
                return null
            }
            if (current instanceof Map) {
                current = current.containsKey(part) ? current[part] : null
            } else if (current.hasProperty(part)) {
                current = current."$part"
            } else {
                return null
            }
        }
        current
    }
}
