package grails.plugin.mcp.schema

import grails.plugin.mcp.definition.McpFieldDefinition

class McpJsonSchemaBuilder {
    Map build(Collection<McpFieldDefinition> fields) {
        Map properties = [:]
        List required = []

        fields.each { McpFieldDefinition field ->
            Map property = [type: field.type]
            if (field.description) {
                property.description = field.description
            }
            if (field.defaultValue != null) {
                property.default = field.defaultValue
            }
            properties[field.name] = property
            if (field.required) {
                required << field.name
            }
        }

        [
            type: "object",
            properties: properties,
            required: required,
            additionalProperties: false
        ]
    }
}
