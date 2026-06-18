package grails.plugin.mcp.protocol

class McpJsonRpcResponse {
    static Map success(Object id, Object result) {
        [jsonrpc: "2.0", id: id, result: result]
    }

    static Map error(Object id, int code, String message) {
        [jsonrpc: "2.0", id: id, error: [code: code, message: message]]
    }
}
