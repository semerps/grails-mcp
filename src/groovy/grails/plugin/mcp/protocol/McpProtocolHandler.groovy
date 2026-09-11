package grails.plugin.mcp.protocol

import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import groovy.util.logging.Slf4j

@Slf4j
class McpProtocolHandler {
    def registry
    def mcpConfig
    def toolExecutor
    def resourceExecutor
    def promptExecutor
    def authorizationService

    String handle(String body, def ctx) {
        Object id = null
        try {
            def parsed = new JsonSlurper().parseText(body ?: "")
            if (!(parsed instanceof Map) || parsed.jsonrpc != "2.0" || !parsed.method) {
                throw new McpProtocolException(McpJsonRpcError.INVALID_REQUEST, "Invalid JSON-RPC request")
            }
            id = parsed.id
            def result = dispatch(parsed.method as String, parsed.params instanceof Map ? parsed.params : [:], ctx)
            new JsonBuilder(McpJsonRpcResponse.success(id, result)).toString()
        } catch (McpProtocolException e) {
            new JsonBuilder(McpJsonRpcResponse.error(id, e.code, e.message)).toString()
        } catch (IllegalArgumentException e) {
            new JsonBuilder(McpJsonRpcResponse.error(id, McpJsonRpcError.INVALID_PARAMS, e.message)).toString()
        } catch (SecurityException e) {
            new JsonBuilder(McpJsonRpcResponse.error(id, McpJsonRpcError.FORBIDDEN, e.message)).toString()
        } catch (Throwable e) {
            new JsonBuilder(McpJsonRpcResponse.error(id, McpJsonRpcError.INTERNAL_ERROR, "Internal MCP error")).toString()
        }
    }

    private Object dispatch(String method, Map params, def ctx) {
        switch (method) {
            case "initialize":
                return [
                    protocolVersion: mcpConfig.protocolVersion,
                    capabilities: [
                        tools: [:],
                        resources: [:],
                        prompts: [:]
                    ],
                    serverInfo: [
                        name: mcpConfig.serverName,
                        version: mcpConfig.serverVersion
                    ]
                ]
            case "tools/list":
                def allTools = registry.listTools()
                def authorizedTools = allTools.findAll { authorizationService.isAuthorized(ctx?.authentication, it) }
                if (log.debugEnabled && authorizedTools.size() != allTools.size()) {
                    log.debug("tools/list: filtered out ${allTools.size() - authorizedTools.size()} of ${allTools.size()} tool(s) not authorized for caller")
                }
                return [tools: authorizedTools.collect { tool ->
                        [
                            name: tool.name,
                            title: tool.title,
                            description: tool.description,
                            inputSchema: tool.inputSchema ?: [type: "object", properties: [:], required: [], additionalProperties: false]
                        ]
                    }]
            case "tools/call":
                def tool = registry.getTool(params.name as String)
                if (!tool) {
                    throw new McpProtocolException(McpJsonRpcError.INVALID_PARAMS, "Unknown tool ${params.name}")
                }
                return toolExecutor.call(tool, ctx, params.arguments instanceof Map ? params.arguments : [:])
            case "resources/list":
                def allResources = registry.listResources()
                def authorizedResources = allResources.findAll { authorizationService.isAuthorized(ctx?.authentication, it) }
                if (log.debugEnabled && authorizedResources.size() != allResources.size()) {
                    log.debug("resources/list: filtered out ${allResources.size() - authorizedResources.size()} of ${allResources.size()} resource(s) not authorized for caller")
                }
                return [resources: authorizedResources.collect { resource ->
                        [uri: resource.uri, name: resource.name, title: resource.title, description: resource.description]
                    }]
            case "resources/read":
                String uri = params.uri as String
                def resource = registry.findResource(uri)
                if (!resource) {
                    throw new McpProtocolException(McpJsonRpcError.INVALID_PARAMS, "Unknown resource ${uri}")
                }
                Map readParams = [:]
                readParams.putAll(registry.resourceParams(resource, uri))
                readParams.putAll(params)
                readParams.remove("uri")
                return resourceExecutor.read(resource, ctx, readParams)
            case "prompts/list":
                def allPrompts = registry.listPrompts()
                def authorizedPrompts = allPrompts.findAll { authorizationService.isAuthorized(ctx?.authentication, it) }
                if (log.debugEnabled && authorizedPrompts.size() != allPrompts.size()) {
                    log.debug("prompts/list: filtered out ${allPrompts.size() - authorizedPrompts.size()} of ${allPrompts.size()} prompt(s) not authorized for caller")
                }
                return [prompts: authorizedPrompts.collect { prompt ->
                        [
                            name: prompt.name,
                            title: prompt.title,
                            description: prompt.description,
                            arguments: prompt.arguments.collect { [name: it.name, description: it.description, required: it.required] }
                        ]
                    }]
            case "prompts/get":
                def prompt = registry.getPrompt(params.name as String)
                if (!prompt) {
                    throw new McpProtocolException(McpJsonRpcError.INVALID_PARAMS, "Unknown prompt ${params.name}")
                }
                return promptExecutor.get(prompt, ctx, params.arguments instanceof Map ? params.arguments : [:])
            default:
                throw new McpProtocolException(McpJsonRpcError.METHOD_NOT_FOUND, "Method not found: ${method}")
        }
    }
}
