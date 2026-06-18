package grails.plugin.mcp.dsl

import grails.plugin.mcp.dsl.builder.McpMetadataBuilder
import grails.plugin.mcp.dsl.builder.McpPromptBuilder
import grails.plugin.mcp.dsl.builder.McpResourceBuilder
import grails.plugin.mcp.dsl.builder.McpToolBuilder

class McpDslParser {
    def parseMcp(File file, String namespace) {
        parse(file, "mcp", new McpMetadataBuilder(namespace))
    }

    def parseTool(File file, String namespace) {
        parse(file, "tool", new McpToolBuilder(namespace))
    }

    def parseResource(File file, String namespace) {
        parse(file, "resource", new McpResourceBuilder(namespace))
    }

    def parsePrompt(File file, String namespace) {
        parse(file, "prompt", new McpPromptBuilder(namespace))
    }

    private Object parse(File file, String rootMethod, Object builder) {
        try {
            boolean invoked = false
            Binding binding = new Binding()
            binding.setVariable(rootMethod, { Closure closure ->
                invoked = true
                closure.resolveStrategy = Closure.DELEGATE_FIRST
                closure.delegate = builder
                closure.call()
            })

            new GroovyShell(this.class.classLoader, binding).evaluate(file)

            if (!invoked) {
                throw new McpDslParsingException("Missing ${rootMethod} block in ${file.absolutePath}")
            }

            def definition = builder.build(file)
            validate(definition, rootMethod, file)
            definition
        } catch (McpDslParsingException e) {
            throw e
        } catch (Throwable t) {
            throw new McpDslParsingException("Cannot parse ${file.absolutePath}: ${t.message}", t)
        }
    }

    private static void validate(def definition, String rootMethod, File file) {
        if (rootMethod == "tool" && (!definition.name || !definition.executor)) {
            throw new McpDslParsingException("Tool ${file.absolutePath} requires name and execute block")
        }
        if (rootMethod == "resource" && (!definition.uri || !definition.executor)) {
            throw new McpDslParsingException("Resource ${file.absolutePath} requires uri and read block")
        }
        if (rootMethod == "prompt" && (!definition.name || !definition.executor)) {
            throw new McpDslParsingException("Prompt ${file.absolutePath} requires name and render block")
        }
    }
}
