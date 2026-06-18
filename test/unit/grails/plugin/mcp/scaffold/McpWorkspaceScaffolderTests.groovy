package grails.plugin.mcp.scaffold

class McpWorkspaceScaffolderTests extends GroovyTestCase {
    File root

    void setUp() {
        root = File.createTempDir("mcp-scaffold", "")
    }

    void tearDown() {
        root?.deleteDir()
    }

    void testCreateRootMcp() {
        def scaffolder = new McpWorkspaceScaffolder(root)

        scaffolder.createMcp("customer")

        assert new File(root, "mcp/customer/Mcp.groovy").isFile()
        assert new File(root, "mcp/customer/tools").isDirectory()
        assert new File(root, "mcp/customer/resources").isDirectory()
        assert new File(root, "mcp/customer/prompts").isDirectory()
    }

    void testCreateNestedMcp() {
        def scaffolder = new McpWorkspaceScaffolder(root)

        scaffolder.createMcp("customer/orders")

        assert new File(root, "mcp/customer/Mcp.groovy").isFile()
        assert new File(root, "mcp/customer/mcp/orders/Mcp.groovy").isFile()
        assert new File(root, "mcp/customer/mcp/orders/tools").isDirectory()
    }

    void testCreateToolDoesNotOverwrite() {
        def scaffolder = new McpWorkspaceScaffolder(root)
        scaffolder.createMcp("customer")
        def toolFile = new File(root, "mcp/customer/tools/CustomerSearchTool.groovy")
        toolFile.text = "existing"

        scaffolder.createTool("customer", "CustomerSearchTool")

        assert toolFile.text == "existing"
    }
}
