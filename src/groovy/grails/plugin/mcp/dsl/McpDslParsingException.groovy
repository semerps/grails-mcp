package grails.plugin.mcp.dsl

class McpDslParsingException extends RuntimeException {
    McpDslParsingException(String message) {
        super(message)
    }

    McpDslParsingException(String message, Throwable cause) {
        super(message, cause)
    }
}
