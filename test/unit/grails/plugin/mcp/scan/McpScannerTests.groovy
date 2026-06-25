package grails.plugin.mcp.scan

import grails.plugin.mcp.config.McpConfig
import grails.plugin.mcp.dsl.McpDslParser
import grails.plugin.mcp.registry.McpRegistry

class McpScannerTests extends GroovyTestCase {
    File root

    void setUp() {
        root = File.createTempDir("mcp-scan", "")
    }

    void tearDown() {
        root?.deleteDir()
    }

    void testScansNestedMcpAndInheritsRoles() {
        write("mcp/customer/Mcp.groovy", '''
mcp {
    name = "customer"
    auth { roles = ["ROLE_USER"] }
}
''')
        write("mcp/customer/tools/CustomerSearchTool.groovy", '''
tool {
    name = "customer.search"
    execute { ctx, args -> return [ok: true] }
}
''')
        write("mcp/customer/mcp/orders/Mcp.groovy", '''
mcp {
    name = "customer.orders"
    auth { roles = ["ROLE_ORDER_VIEW"] }
}
''')
        write("mcp/customer/mcp/orders/tools/OrderSearchTool.groovy", '''
tool {
    name = "customer.orders.search"
    execute { ctx, args -> return [ok: true] }
}
''')

        def registry = new McpRegistry()
        def locator = new McpWorkspaceLocator() {
            File workspaceRoot() {
                new File(root, "mcp")
            }
        }
        def scanner = new McpScanner(
            workspaceLocator: locator,
            dslParser: new McpDslParser(),
            registry: registry,
            mcpConfig: new McpConfig([:])
        )

        scanner.scan()

        assert registry.getTool("customer.search").effectiveRoles == ["ROLE_USER"]
        assert registry.getTool("customer.orders.search").effectiveRoles == ["ROLE_USER", "ROLE_ORDER_VIEW"]
    }

    void testScannerAttachesInputSchemaToTools() {
        write("mcp/customer/Mcp.groovy", '''
mcp {
    name = "customer"
}
''')
        write("mcp/customer/tools/CustomerSearchTool.groovy", '''
tool {
    name = "customer.search"
    input {
        string "query", required: true
    }
    execute { ctx, args -> return [ok: true] }
}
''')

        def registry = new McpRegistry()
        def locator = new McpWorkspaceLocator() {
            File workspaceRoot() {
                new File(root, "mcp")
            }
        }
        def scanner = new McpScanner(
            workspaceLocator: locator,
            dslParser: new McpDslParser(),
            jsonSchemaBuilder: new grails.plugin.mcp.schema.McpJsonSchemaBuilder(),
            registry: registry,
            mcpConfig: new McpConfig([:])
        )

        scanner.scan()

        assert registry.getTool("customer.search").inputSchema.required == ["query"]
    }

    void testScanReturnsSummaryWithCounts() {
        write("mcp/customer/Mcp.groovy", '''
mcp {
    name = "customer"
}
''')
        write("mcp/customer/tools/CustomerSearchTool.groovy", '''
tool {
    name = "customer.search"
    execute { ctx, args -> return [ok: true] }
}
''')

        def registry = new McpRegistry()
        def locator = new McpWorkspaceLocator() {
            File workspaceRoot() {
                new File(root, "mcp")
            }
        }
        def scanner = new McpScanner(
            workspaceLocator: locator,
            dslParser: new McpDslParser(),
            registry: registry,
            mcpConfig: new McpConfig([:])
        )

        def summary = scanner.scan()

        assert summary.found
        assert summary.mcps == 1
        assert summary.tools == 1
        assert summary.resources == 0
        assert summary.prompts == 0
        assert summary.root.endsWith("mcp")
    }

    void testScanReturnsEmptySummaryWhenWorkspaceMissing() {
        def registry = new McpRegistry()
        def locator = new McpWorkspaceLocator() {
            File workspaceRoot() {
                new File(root, "does-not-exist")
            }
        }
        def scanner = new McpScanner(
            workspaceLocator: locator,
            dslParser: new McpDslParser(),
            registry: registry,
            mcpConfig: new McpConfig([:])
        )

        def summary = scanner.scan()

        assert !summary.found
        assert summary.mcps == 0
        assert summary.tools == 0
        assert summary.resources == 0
        assert summary.prompts == 0
    }

    private File write(String path, String text) {
        File file = new File(root, path)
        file.parentFile.mkdirs()
        file.text = text
        file
    }
}
