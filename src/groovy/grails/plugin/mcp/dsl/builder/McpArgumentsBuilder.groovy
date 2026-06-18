package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpFieldDefinition

class McpArgumentsBuilder {
    List<McpFieldDefinition> fields = []

    void string(String name, Map options = [:]) {
        addField("string", name, options)
    }

    void string(Map options, String name) {
        addField("string", name, options)
    }

    void integer(String name, Map options = [:]) {
        addField("integer", name, options)
    }

    void integer(Map options, String name) {
        addField("integer", name, options)
    }

    void number(String name, Map options = [:]) {
        addField("number", name, options)
    }

    void number(Map options, String name) {
        addField("number", name, options)
    }

    void bool(String name, Map options = [:]) {
        addField("boolean", name, options)
    }

    void bool(Map options, String name) {
        addField("boolean", name, options)
    }

    void object(String name, Map options = [:]) {
        addField("object", name, options)
    }

    void object(Map options, String name) {
        addField("object", name, options)
    }

    void array(String name, Map options = [:]) {
        addField("array", name, options)
    }

    void array(Map options, String name) {
        addField("array", name, options)
    }

    private void addField(String type, String name, Map options) {
        fields << new McpFieldDefinition(
            name: name,
            type: type,
            required: options.required == true,
            defaultValue: options.containsKey("defaultValue") ? options.defaultValue : null,
            description: options.description
        )
    }
}
