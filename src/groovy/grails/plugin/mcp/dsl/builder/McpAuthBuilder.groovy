package grails.plugin.mcp.dsl.builder

class McpAuthBuilder {
    boolean required = true
    List<String> roles = []

    void roles(List<String> roles) {
        this.roles = roles ?: []
    }
}
