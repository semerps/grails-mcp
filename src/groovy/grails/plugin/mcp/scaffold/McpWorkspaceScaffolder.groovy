package grails.plugin.mcp.scaffold

class McpWorkspaceScaffolder {
    final File basedir

    McpWorkspaceScaffolder(File basedir) {
        this.basedir = basedir
    }

    File createMcp(String path) {
        List<String> parts = normalizePath(path)
        File current = new File(basedir, "mcp")

        parts.eachWithIndex { String part, int index ->
            current = index == 0 ? new File(current, part) : new File(new File(current, "mcp"), part)
            ensureDir(current)
            ensureDir(new File(current, "tools"))
            ensureDir(new File(current, "resources"))
            ensureDir(new File(current, "prompts"))
            writeIfMissing(new File(current, "Mcp.groovy"), mcpTemplate(parts[0..index].join("."), part))
        }

        current
    }

    File createTool(String namespacePath, String className) {
        File mcpDir = createMcp(namespacePath)
        writeIfMissing(new File(new File(mcpDir, "tools"), "${className}.groovy"), toolTemplate(namespacePath, className))
    }

    File createResource(String namespacePath, String className) {
        File mcpDir = createMcp(namespacePath)
        writeIfMissing(new File(new File(mcpDir, "resources"), "${className}.groovy"), resourceTemplate(namespacePath, className))
    }

    File createPrompt(String namespacePath, String className) {
        File mcpDir = createMcp(namespacePath)
        writeIfMissing(new File(new File(mcpDir, "prompts"), "${className}.groovy"), promptTemplate(namespacePath, className))
    }

    private static List<String> normalizePath(String path) {
        if (!path) {
            throw new IllegalArgumentException("MCP path is required")
        }
        def parts = path.split(/[\/.]+/).findAll { it }
        if (!parts) {
            throw new IllegalArgumentException("MCP path is required")
        }
        parts.each { String part ->
            if (!(part ==~ /[A-Za-z][A-Za-z0-9_-]*/)) {
                throw new IllegalArgumentException("Invalid MCP path segment: ${part}")
            }
        }
        parts
    }

    private static void ensureDir(File dir) {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("Cannot create directory ${dir.absolutePath}")
        }
    }

    private static File writeIfMissing(File file, String text) {
        if (!file.parentFile.isDirectory() && !file.parentFile.mkdirs()) {
            throw new IOException("Cannot create directory ${file.parentFile.absolutePath}")
        }
        if (!file.exists()) {
            file.text = text
        }
        file
    }

    private static String mcpTemplate(String namespace, String title) {
        """mcp {
    name = "${namespace}"
    title = "${title.capitalize()} MCP"
    description = "${namespace} MCP namespace"

    auth {
        required = true
        roles = ["ROLE_USER"]
    }
}
"""
    }

    private static String toolTemplate(String namespacePath, String className) {
        String namespace = namespacePath.replace("/", ".")
        """tool {
    name = "${namespace}.${simpleOperationName(className, "Tool")}"
    title = "${naturalName(className)}"
    description = "${naturalName(className)}"

    input {
        string "query", required: true, description: "Search text"
    }

    auth {
        roles = ["ROLE_USER"]
    }

    execute { ctx, args ->
        return [message: "Implement ${className}", query: args.query]
    }
}
"""
    }

    private static String resourceTemplate(String namespacePath, String className) {
        String namespace = namespacePath.replace("/", ".")
        """resource {
    uri = "${namespace}://resource/{id}"
    title = "${naturalName(className)}"
    description = "${naturalName(className)}"

    auth {
        roles = ["ROLE_USER"]
    }

    read { ctx, params ->
        return [id: params.id]
    }
}
"""
    }

    private static String promptTemplate(String namespacePath, String className) {
        String namespace = namespacePath.replace("/", ".")
        """prompt {
    name = "${namespace}.${simpleOperationName(className, "Prompt")}"
    title = "${naturalName(className)}"
    description = "${naturalName(className)}"

    arguments {
        string "subject", required: true
    }

    render { ctx, args ->
        return "Write a summary for \${args.subject}."
    }
}
"""
    }

    private static String simpleOperationName(String className, String suffix) {
        String value = className.endsWith(suffix) ? className[0..<(className.size() - suffix.size())] : className
        value.replaceAll(/([a-z])([A-Z])/, '$1.$2').toLowerCase()
    }

    private static String naturalName(String className) {
        className.replaceAll(/([a-z])([A-Z])/, '$1 $2')
    }
}
