package grails.plugin.mcp.execution

class McpPromptExecutor extends McpToolExecutor {
    Map get(def prompt, def ctx, Map args) {
        authorizationService.check(ctx.authentication, prompt)
        validate(prompt.arguments, args ?: [:])
        resultAdapter.promptResult(prompt.executor.call(ctx, args ?: [:]))
    }
}
