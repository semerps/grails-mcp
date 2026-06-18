package grails.plugin.mcp.schema

import grails.plugin.mcp.definition.McpFieldDefinition

class McpJsonSchemaBuilderTests extends GroovyTestCase {
    void testBuildsObjectSchema() {
        def schema = new McpJsonSchemaBuilder().build([
            new McpFieldDefinition(name: "query", type: "string", required: true, description: "Search text"),
            new McpFieldDefinition(name: "limit", type: "integer", required: false, defaultValue: 10)
        ])

        assert schema.type == "object"
        assert schema.properties.query.type == "string"
        assert schema.properties.query.description == "Search text"
        assert schema.properties.limit.type == "integer"
        assert schema.properties.limit.default == 10
        assert schema.required == ["query"]
        assert schema.additionalProperties == false
    }
}
