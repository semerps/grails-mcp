package grails.plugin.mcp.scan

import grails.plugin.mcp.definition.McpDefinition
import groovy.util.logging.Slf4j

@Slf4j
class McpScanner {
    McpWorkspaceLocator workspaceLocator
    def dslParser
    def jsonSchemaBuilder
    def registry
    def mcpConfig

    Map scan() {
        File root = workspaceLocator.workspaceRoot()
        if (!root.isDirectory()) {
            registry.replaceAll([], [], [], [])
            log.warn("MCP workspace not found at ${root.path} — no tools/resources/prompts registered")
            return [found: false, root: root.path, mcps: 0, tools: 0, resources: 0, prompts: 0]
        }

        def resolver = new McpNamespaceResolver(root)
        List<File> mcpDirs = findMcpDirs(root)
        Map<String, McpDefinition> mcps = [:]
        List tools = []
        List resources = []
        List prompts = []

        mcpDirs.each { File dir ->
            String namespace = resolver.namespaceFor(dir)
            File metadata = new File(dir, "Mcp.groovy")
            McpDefinition definition = metadata.isFile() ?
                dslParser.parseMcp(metadata, namespace) :
                new McpDefinition(namespace: namespace, name: namespace, title: namespace, authRequired: true, roles: [])
            mcps[namespace] = definition
        }

        mcps.keySet().sort { it.count(".") }.each { String namespace ->
            McpDefinition definition = mcps[namespace]
            String parentNamespace = parentNamespace(namespace)
            if (parentNamespace && mcps[parentNamespace]) {
                definition.parent = mcps[parentNamespace]
                definition.roles = mergeRoles(mcps[parentNamespace].roles, definition.roles)
            }
        }

        mcpDirs.each { File dir ->
            String namespace = resolver.namespaceFor(dir)
            List<String> inheritedRoles = mcps[namespace]?.roles ?: []
            eachGroovy(new File(dir, "tools")) { File file ->
                def tool = dslParser.parseTool(file, namespace)
                tool.inheritedRoles = inheritedRoles
                if (jsonSchemaBuilder) tool.inputSchema = jsonSchemaBuilder.build(tool.inputFields)
                tools << tool
            }
            eachGroovy(new File(dir, "resources")) { File file ->
                def resource = dslParser.parseResource(file, namespace)
                resource.inheritedRoles = inheritedRoles
                resources << resource
            }
            eachGroovy(new File(dir, "prompts")) { File file ->
                def prompt = dslParser.parsePrompt(file, namespace)
                prompt.inheritedRoles = inheritedRoles
                prompts << prompt
            }
        }

        registry.replaceAll(mcps.values(), tools, resources, prompts)

        Map summary = [
            found    : true,
            root     : root.path,
            mcps     : mcps.size(),
            tools    : tools.size(),
            resources: resources.size(),
            prompts  : prompts.size()
        ]
        log.info("MCP workspace scanned at ${root.path}: " +
            "${summary.mcps} namespace(s), ${summary.tools} tool(s), " +
            "${summary.resources} resource(s), ${summary.prompts} prompt(s)")
        summary
    }

    private static List<File> findMcpDirs(File root) {
        List<File> result = []
        if (!root.isDirectory()) {
            return result
        }
        root.eachDir { File dir ->
            collectMcpDir(dir, result)
        }
        result
    }

    private static void collectMcpDir(File dir, List<File> result) {
        result << dir
        File nestedRoot = new File(dir, "mcp")
        if (nestedRoot.isDirectory()) {
            nestedRoot.eachDir { File child ->
                collectMcpDir(child, result)
            }
        }
    }

    private static void eachGroovy(File dir, Closure closure) {
        if (!dir.isDirectory()) {
            return
        }
        dir.listFiles()?.findAll { it.isFile() && it.name.endsWith(".groovy") }?.sort { it.name }?.each(closure)
    }

    private static String parentNamespace(String namespace) {
        int index = namespace.lastIndexOf(".")
        index > 0 ? namespace.substring(0, index) : null
    }

    private static List<String> mergeRoles(Collection parentRoles, Collection childRoles) {
        ((parentRoles ?: []) + (childRoles ?: [])).findAll { it }.unique()
    }
}
