import grails.plugin.mcp.config.McpConfig

class GrailsMcpGrailsPlugin {
    def version = '0.2.0'
    def group = 'com.sem'   // Maven groupId for the published artifact
    def grailsVersion = '2.5.6 > *'
    def title = 'Grails MCP Plugin'
    def author = 'Aydın ÖZTÜRK'
    def authorEmail = 'aydin.ozturk@uzmar.net'
    def description = 'MCP Streamable HTTP server support for Grails 2.5.6 applications.'
    def documentation = ''
    def loadAfter = ['controllers', 'services', 'springSecurityCore']

    def watchedResources = [
        'file:./mcp/**/*.groovy'
    ]

    def doWithSpring = {
        mcpConfig(McpConfig, application.config)

        def beanBuilder = delegate
        def plannedBean = { String beanName, String className, Map refs = [:] ->
            Class beanClass = resolveClass(className) ?: Object
            beanBuilder.invokeMethod(beanName, [beanClass, {
                if (beanClass != Object) {
                    refs.each { String propertyName, String refName ->
                        delegate."$propertyName" = ref(refName)
                    }
                }
            }] as Object[])
        }

        plannedBean('mcpRegistry', 'grails.plugin.mcp.registry.McpRegistry')
        plannedBean('mcpWorkspaceLocator', 'grails.plugin.mcp.scan.McpWorkspaceLocator', [
            grailsApplication: 'grailsApplication',
            mcpConfig: 'mcpConfig'
        ])
        plannedBean('mcpDslParser', 'grails.plugin.mcp.dsl.McpDslParser')
        plannedBean('mcpJsonSchemaBuilder', 'grails.plugin.mcp.schema.McpJsonSchemaBuilder')
        plannedBean('mcpAuthorizationService', 'grails.plugin.mcp.auth.McpAuthorizationService', [
            mcpConfig: 'mcpConfig'
        ])
        plannedBean('mcpResultAdapter', 'grails.plugin.mcp.execution.McpResultAdapter')
        plannedBean('mcpToolExecutor', 'grails.plugin.mcp.execution.McpToolExecutor', [
            authorizationService: 'mcpAuthorizationService',
            resultAdapter: 'mcpResultAdapter'
        ])
        plannedBean('mcpResourceExecutor', 'grails.plugin.mcp.execution.McpResourceExecutor', [
            authorizationService: 'mcpAuthorizationService',
            resultAdapter: 'mcpResultAdapter'
        ])
        plannedBean('mcpPromptExecutor', 'grails.plugin.mcp.execution.McpPromptExecutor', [
            authorizationService: 'mcpAuthorizationService',
            resultAdapter: 'mcpResultAdapter'
        ])
        plannedBean('mcpScanner', 'grails.plugin.mcp.scan.McpScanner', [
            workspaceLocator: 'mcpWorkspaceLocator',
            dslParser: 'mcpDslParser',
            jsonSchemaBuilder: 'mcpJsonSchemaBuilder',
            registry: 'mcpRegistry',
            mcpConfig: 'mcpConfig'
        ])
        plannedBean('mcpAuthService', 'grails.plugin.mcp.auth.McpAuthService', [
            grailsApplication: 'grailsApplication',
            mcpConfig: 'mcpConfig'
        ])
        plannedBean('mcpProtocolHandler', 'grails.plugin.mcp.protocol.McpProtocolHandler', [
            registry: 'mcpRegistry',
            mcpConfig: 'mcpConfig',
            toolExecutor: 'mcpToolExecutor',
            resourceExecutor: 'mcpResourceExecutor',
            promptExecutor: 'mcpPromptExecutor',
            authorizationService: 'mcpAuthorizationService'
        ])
    }

    def doWithApplicationContext = { applicationContext ->
        if (applicationContext.mcpConfig.enabled && applicationContext.containsBean('mcpScanner')) {
            def scanner = applicationContext.getBean('mcpScanner')
            if (scanner.respondsTo('scan')) {
                scanner.scan()
            }
        }
    }

    def onChange = { event ->
        if (event.ctx?.mcpConfig?.enabled && event.ctx?.mcpConfig?.reloadInDevelopment && event.ctx?.containsBean('mcpScanner')) {
            def scanner = event.ctx.getBean('mcpScanner')
            if (scanner.respondsTo('scan')) {
                scanner.scan()
            }
        }
    }

    private Class resolveClass(String className) {
        try {
            this.class.classLoader.loadClass(className)
        } catch (ClassNotFoundException ignored) {
            null
        }
    }
}
