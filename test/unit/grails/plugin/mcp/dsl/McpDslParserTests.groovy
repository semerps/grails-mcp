package grails.plugin.mcp.dsl

class McpDslParserTests extends GroovyTestCase {
    File root

    void setUp() {
        root = File.createTempDir("mcp-dsl", "")
    }

    void tearDown() {
        root?.deleteDir()
    }

    void testParseToolDsl() {
        File file = new File(root, "CustomerSearchTool.groovy")
        file.text = '''
tool {
    name = "customer.search"
    title = "Customer Search"
    description = "Search customers"

    input {
        string "query", required: true, description: "Search text"
        integer "limit", required: false, defaultValue: 10
    }

    auth {
        roles = ["ROLE_USER"]
    }

    execute { ctx, args ->
        return [query: args.query, limit: args.limit]
    }
}
'''

        def tool = new McpDslParser().parseTool(file, "customer")

        assert tool.name == "customer.search"
        assert tool.namespace == "customer"
        assert tool.inputFields.size() == 2
        assert tool.inputFields[0].name == "query"
        assert tool.inputFields[0].required
        assert tool.roles == ["ROLE_USER"]
        assert tool.executor != null
    }

    void testParseResourceDsl() {
        File file = new File(root, "CustomerResource.groovy")
        file.text = '''
resource {
    uri = "customer://profile/{id}"
    title = "Customer Profile"
    read { ctx, params -> return [id: params.id] }
}
'''

        def resource = new McpDslParser().parseResource(file, "customer")

        assert resource.uri == "customer://profile/{id}"
        assert resource.namespace == "customer"
        assert resource.executor != null
    }

    void testParsePromptDsl() {
        File file = new File(root, "CustomerPrompt.groovy")
        file.text = '''
prompt {
    name = "customer.summary"
    title = "Customer Summary"
    arguments {
        string "customerId", required: true
    }
    render { ctx, args -> return "Summarize ${args.customerId}" }
}
'''

        def prompt = new McpDslParser().parsePrompt(file, "customer")

        assert prompt.name == "customer.summary"
        assert prompt.arguments[0].name == "customerId"
        assert prompt.executor != null
    }
}
