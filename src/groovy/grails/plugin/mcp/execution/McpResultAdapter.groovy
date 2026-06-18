package grails.plugin.mcp.execution

import groovy.json.JsonBuilder

class McpResultAdapter {
    Map toolResult(Object value) {
        [
            content: [[type: "text", text: asText(value)]],
            structuredContent: value,
            isError: false
        ]
    }

    Map resourceResult(String uri, Object value) {
        [
            contents: [[
                uri: uri,
                mimeType: value instanceof CharSequence ? "text/plain" : "application/json",
                text: asText(value)
            ]]
        ]
    }

    Map promptResult(Object value) {
        [
            messages: [[
                role: "user",
                content: [type: "text", text: asText(value)]
            ]]
        ]
    }

    String asText(Object value) {
        if (value == null) {
            return ""
        }
        if (value instanceof CharSequence) {
            return value.toString()
        }
        new JsonBuilder(value).toString()
    }
}
