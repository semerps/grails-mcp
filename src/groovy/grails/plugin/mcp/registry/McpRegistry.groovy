package grails.plugin.mcp.registry

import grails.plugin.mcp.definition.McpDefinition
import grails.plugin.mcp.definition.McpPromptDefinition
import grails.plugin.mcp.definition.McpResourceDefinition
import grails.plugin.mcp.definition.McpToolDefinition
import java.util.regex.Pattern

class McpRegistry {
    private Map<String, McpDefinition> mcps = [:]
    private Map<String, McpToolDefinition> tools = [:]
    private Map<String, McpResourceDefinition> resources = [:]
    private Map<String, McpPromptDefinition> prompts = [:]

    synchronized void replaceAll(
        Collection<McpDefinition> nextMcps,
        Collection<McpToolDefinition> nextTools,
        Collection<McpResourceDefinition> nextResources,
        Collection<McpPromptDefinition> nextPrompts
    ) {
        this.mcps = indexBy(nextMcps, "namespace")
        this.tools = indexBy(nextTools, "name")
        this.resources = indexBy(nextResources, "uri")
        this.prompts = indexBy(nextPrompts, "name")
    }

    McpDefinition getMcp(String namespace) {
        mcps[namespace]
    }

    McpToolDefinition getTool(String name) {
        tools[name]
    }

    McpResourceDefinition getResource(String uri) {
        resources[uri]
    }

    McpResourceDefinition findResource(String uri) {
        McpResourceDefinition exact = getResource(uri)
        if (exact) {
            return exact
        }
        listResources().find { McpResourceDefinition resource ->
            uri ==~ uriTemplateRegex(resource.uri)
        }
    }

    Map resourceParams(McpResourceDefinition resource, String uri) {
        if (!resource?.uri || !uri) {
            return [:]
        }
        Map template = compileUriTemplate(resource.uri)
        def matcher = uri =~ template.regex
        if (!matcher.matches()) {
            return [:]
        }
        Map params = [:]
        template.names.eachWithIndex { String name, int index ->
            params[name] = matcher[0][index + 1]
        }
        params
    }

    McpPromptDefinition getPrompt(String name) {
        prompts[name]
    }

    List<McpToolDefinition> listTools() {
        tools.values().sort { it.name }
    }

    List<McpResourceDefinition> listResources() {
        resources.values().sort { it.uri }
    }

    List<McpPromptDefinition> listPrompts() {
        prompts.values().sort { it.name }
    }

    private static Map indexBy(Collection values, String property) {
        Map result = [:]
        values.each { value ->
            String key = value."$property"
            if (!key) {
                throw new IllegalArgumentException("Missing ${property} for ${value}")
            }
            if (result.containsKey(key)) {
                throw new IllegalArgumentException("Duplicate MCP definition key ${key}")
            }
            result[key] = value
        }
        result
    }

    private static String uriTemplateRegex(String uri) {
        compileUriTemplate(uri).regex
    }

    private static Map compileUriTemplate(String uri) {
        List<String> names = []
        StringBuilder regex = new StringBuilder("^")
        int index = 0
        while (index < uri.length()) {
            int open = uri.indexOf("{", index)
            if (open < 0) {
                regex << Pattern.quote(uri.substring(index))
                break
            }
            int close = uri.indexOf("}", open)
            if (close < 0) {
                regex << Pattern.quote(uri.substring(index))
                break
            }
            regex << Pattern.quote(uri.substring(index, open))
            names << uri.substring(open + 1, close)
            regex << "([^/]+)"
            index = close + 1
        }
        regex << "\$"
        [regex: regex.toString(), names: names]
    }
}
