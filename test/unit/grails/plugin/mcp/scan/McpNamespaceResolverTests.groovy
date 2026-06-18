package grails.plugin.mcp.scan

class McpNamespaceResolverTests extends GroovyTestCase {
    void testRootNamespacePath() {
        def resolver = new McpNamespaceResolver(new File("/app/mcp"))
        assert resolver.namespaceFor(new File("/app/mcp/customer")) == "customer"
    }

    void testNestedNamespacePath() {
        def resolver = new McpNamespaceResolver(new File("/app/mcp"))
        assert resolver.namespaceFor(new File("/app/mcp/customer/mcp/orders")) == "customer.orders"
        assert resolver.namespaceFor(new File("/app/mcp/customer/mcp/orders/mcp/refunds")) == "customer.orders.refunds"
    }

    void testRejectsInvalidNestedPath() {
        def resolver = new McpNamespaceResolver(new File("/app/mcp"))

        shouldFail(IllegalArgumentException) {
            resolver.namespaceFor(new File("/app/mcp/customer/orders"))
        }
    }
}
