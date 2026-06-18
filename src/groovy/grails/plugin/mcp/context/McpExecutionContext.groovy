package grails.plugin.mcp.context

class McpExecutionContext {
    def request
    def response
    def session
    def authentication
    def securityContext
    def grailsApplication
    String namespace
    def mcp

    Object getUser() {
        authentication?.principal
    }

    Object bean(String beanName) {
        grailsApplication?.mainContext?.getBean(beanName)
    }
}
