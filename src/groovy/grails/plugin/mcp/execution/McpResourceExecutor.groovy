package grails.plugin.mcp.execution

class McpResourceExecutor {
    def authorizationService
    McpResultAdapter resultAdapter

    Map read(def resource, def ctx, Map params) {
        authorizationService.check(ctx.authentication, resource)
        resultAdapter.resourceResult(resource.uri, resource.executor.call(ctx, params ?: [:]))
    }
}
