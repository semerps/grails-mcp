package grails.plugin.mcp.registry

import grails.plugin.mcp.definition.McpDefinition
import grails.plugin.mcp.definition.McpResourceDefinition
import grails.plugin.mcp.definition.McpToolDefinition

class McpRegistryTests extends GroovyTestCase {
    void testRegistryReplacesSnapshotAtomically() {
        def registry = new McpRegistry()
        registry.replaceAll(
            [new McpDefinition(namespace: "customer", name: "customer")],
            [new McpToolDefinition(namespace: "customer", name: "customer.search")],
            [],
            []
        )

        assert registry.getMcp("customer").name == "customer"
        assert registry.getTool("customer.search").namespace == "customer"

        registry.replaceAll([], [], [], [])

        assert registry.getMcp("customer") == null
        assert registry.getTool("customer.search") == null
    }

    void testRejectsDuplicateTools() {
        def registry = new McpRegistry()

        shouldFail(IllegalArgumentException) {
            registry.replaceAll(
                [],
                [
                    new McpToolDefinition(namespace: "customer", name: "customer.search"),
                    new McpToolDefinition(namespace: "customer", name: "customer.search")
                ],
                [],
                []
            )
        }
    }

    void testFindsResourceByUriTemplateAndExtractsParams() {
        def registry = new McpRegistry()
        def resource = new McpResourceDefinition(namespace: "customer", uri: "customer://profile/{id}")
        registry.replaceAll([], [], [resource], [])

        assert registry.findResource("customer://profile/42").is(resource)
        assert registry.resourceParams(resource, "customer://profile/42") == [id: "42"]
    }
}
