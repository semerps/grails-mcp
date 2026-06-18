package grails.plugin.mcp.protocol

class McpProtocolException extends RuntimeException {
    final int code

    McpProtocolException(int code, String message) {
        super(message)
        this.code = code
    }
}
