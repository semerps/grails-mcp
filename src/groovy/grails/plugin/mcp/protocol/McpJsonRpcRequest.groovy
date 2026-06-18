package grails.plugin.mcp.protocol

class McpJsonRpcRequest {
    Object id
    String jsonrpc
    String method
    Map params = [:]
}
