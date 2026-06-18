package grails.plugin.mcp.execution

class McpToolExecutor {
    def authorizationService
    McpResultAdapter resultAdapter

    Map call(def tool, def ctx, Map args) {
        authorizationService.check(ctx.authentication, tool)
        validate(tool.inputFields, args ?: [:])
        resultAdapter.toolResult(tool.executor.call(ctx, args ?: [:]))
    }

    protected static void validate(Collection fields, Map values) {
        fields.each { field ->
            if (field.required && !values.containsKey(field.name)) {
                throw new IllegalArgumentException("Missing required argument ${field.name}")
            }
            if (values.containsKey(field.name) && values[field.name] != null && !matchesType(field.type, values[field.name])) {
                throw new IllegalArgumentException("Argument ${field.name} must be ${field.type}")
            }
        }
    }

    private static boolean matchesType(String type, Object value) {
        switch (type) {
            case "string":
                return value instanceof CharSequence
            case "integer":
                return value instanceof Integer || value instanceof Long || value instanceof BigInteger
            case "number":
                return value instanceof Number
            case "boolean":
                return value instanceof Boolean
            case "object":
                return value instanceof Map
            case "array":
                return value instanceof Collection || value.getClass().isArray()
            default:
                return true
        }
    }
}
