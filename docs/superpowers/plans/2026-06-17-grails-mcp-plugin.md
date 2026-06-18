# Grails MCP Plugin Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a Grails 2.5.6 plugin that exposes a real MCP Streamable HTTP endpoint, scans a project-level `mcp/` workspace, executes Groovy-defined tools/resources/prompts, and authenticates through Grails/Spring Security session or bearer token.

**Architecture:** The plugin registers Grails beans and a plugin-owned `/mcp` controller. Runtime definitions are parsed from `mcp/`, stored in an in-memory registry, authorized with inherited policies, and dispatched through protocol executors. The first transport version returns single `application/json` JSON-RPC responses over HTTP POST and rejects GET/SSE with a clear 405.

**Tech Stack:** Grails 2.5.6, Groovy, Java 8, Tomcat 9 servlet APIs, Spring Security context integration, JSON-RPC 2.0, MCP 2025-06-18 Streamable HTTP.

---

## Source References

- Grails 2.5.6 plugin documentation: `https://grails.apache.org/docs/2.5.6/guide/plugins.html`
- MCP Streamable HTTP transport: `https://modelcontextprotocol.io/specification/2025-06-18/basic/transports`
- MCP tools/resources/prompts server specs: `https://modelcontextprotocol.io/specification/2025-06-18/server/tools`, `https://modelcontextprotocol.io/specification/2025-06-18/server/resources`, `https://modelcontextprotocol.io/specification/2025-06-18/server/prompts`

## File Structure

Create the plugin project directly in the current workspace.

```text
application.properties
GrailsMcpGrailsPlugin.groovy
grails-app/conf/BuildConfig.groovy
grails-app/conf/Config.groovy
grails-app/conf/McpUrlMappings.groovy
grails-app/controllers/grails/plugin/mcp/McpEndpointController.groovy
scripts/_Install.groovy
scripts/CreateMcp.groovy
scripts/CreateMcpTool.groovy
scripts/CreateMcpResource.groovy
scripts/CreateMcpPrompt.groovy
src/groovy/grails/plugin/mcp/auth/McpAuthResult.groovy
src/groovy/grails/plugin/mcp/auth/McpAuthService.groovy
src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy
src/groovy/grails/plugin/mcp/auth/McpTokenAuthenticator.groovy
src/groovy/grails/plugin/mcp/config/McpConfig.groovy
src/groovy/grails/plugin/mcp/context/McpExecutionContext.groovy
src/groovy/grails/plugin/mcp/definition/McpDefinition.groovy
src/groovy/grails/plugin/mcp/definition/McpFieldDefinition.groovy
src/groovy/grails/plugin/mcp/definition/McpOperationDefinition.groovy
src/groovy/grails/plugin/mcp/definition/McpPromptDefinition.groovy
src/groovy/grails/plugin/mcp/definition/McpResourceDefinition.groovy
src/groovy/grails/plugin/mcp/definition/McpToolDefinition.groovy
src/groovy/grails/plugin/mcp/dsl/McpDslParser.groovy
src/groovy/grails/plugin/mcp/dsl/McpDslParsingException.groovy
src/groovy/grails/plugin/mcp/dsl/builder/McpArgumentsBuilder.groovy
src/groovy/grails/plugin/mcp/dsl/builder/McpAuthBuilder.groovy
src/groovy/grails/plugin/mcp/dsl/builder/McpMetadataBuilder.groovy
src/groovy/grails/plugin/mcp/dsl/builder/McpPromptBuilder.groovy
src/groovy/grails/plugin/mcp/dsl/builder/McpResourceBuilder.groovy
src/groovy/grails/plugin/mcp/dsl/builder/McpToolBuilder.groovy
src/groovy/grails/plugin/mcp/execution/McpPromptExecutor.groovy
src/groovy/grails/plugin/mcp/execution/McpResourceExecutor.groovy
src/groovy/grails/plugin/mcp/execution/McpResultAdapter.groovy
src/groovy/grails/plugin/mcp/execution/McpToolExecutor.groovy
src/groovy/grails/plugin/mcp/protocol/McpJsonRpcError.groovy
src/groovy/grails/plugin/mcp/protocol/McpJsonRpcRequest.groovy
src/groovy/grails/plugin/mcp/protocol/McpJsonRpcResponse.groovy
src/groovy/grails/plugin/mcp/protocol/McpProtocolException.groovy
src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy
src/groovy/grails/plugin/mcp/registry/McpRegistry.groovy
src/groovy/grails/plugin/mcp/schema/McpJsonSchemaBuilder.groovy
src/groovy/grails/plugin/mcp/scan/McpNamespaceResolver.groovy
src/groovy/grails/plugin/mcp/scan/McpScanner.groovy
src/groovy/grails/plugin/mcp/scan/McpWorkspaceLocator.groovy
src/groovy/grails/plugin/mcp/scaffold/McpWorkspaceScaffolder.groovy
test/unit/grails/plugin/mcp/config/McpConfigTests.groovy
test/unit/grails/plugin/mcp/scan/McpNamespaceResolverTests.groovy
test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy
test/unit/grails/plugin/mcp/scaffold/McpWorkspaceScaffolderTests.groovy
test/unit/grails/plugin/mcp/dsl/McpDslParserTests.groovy
test/unit/grails/plugin/mcp/schema/McpJsonSchemaBuilderTests.groovy
test/unit/grails/plugin/mcp/registry/McpRegistryTests.groovy
test/unit/grails/plugin/mcp/auth/McpAuthServiceTests.groovy
test/unit/grails/plugin/mcp/auth/McpAuthorizationServiceTests.groovy
test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy
test/unit/grails/plugin/mcp/execution/McpExecutorTests.groovy
test/unit/grails/plugin/mcp/McpEndpointControllerTests.groovy
```

## Task 1: Plugin Skeleton and Defaults

**Files:**
- Create: `application.properties`
- Create: `GrailsMcpGrailsPlugin.groovy`
- Create: `grails-app/conf/BuildConfig.groovy`
- Create: `grails-app/conf/Config.groovy`
- Create: `grails-app/conf/McpUrlMappings.groovy`
- Create: `grails-app/controllers/grails/plugin/mcp/McpEndpointController.groovy`
- Create: `src/groovy/grails/plugin/mcp/config/McpConfig.groovy`
- Test: `test/unit/grails/plugin/mcp/config/McpConfigTests.groovy`

- [ ] **Step 1: Write the failing config test**

```groovy
package grails.plugin.mcp.config

class McpConfigTests extends GroovyTestCase {
    void testDefaultsAreSecure() {
        def config = new McpConfig([:])

        assert config.enabled
        assert config.endpoint == "/mcp"
        assert config.workspace == "mcp"
        assert config.authRequired
        assert config.allowBearerToken
        assert config.tokenAuthenticatorBean == "mcpTokenAuthenticator"
        assert !config.allowTokenSessionCreation
        assert !config.allowChildPolicyWeakening
        assert config.failOnInvalidDefinition
        assert config.reloadInDevelopment
        assert config.serverName == "grails-mcp"
        assert config.protocolVersion == "2025-06-18"
    }

    void testApplicationConfigOverridesDefaults() {
        def config = new McpConfig([
            mcp: [
                enabled: false,
                endpoint: "/internal/mcp",
                workspace: "custom-mcp",
                auth: [
                    required: false,
                    allowBearerToken: false,
                    tokenAuthenticatorBean: "customTokenAuthenticator",
                    allowTokenSessionCreation: true,
                    allowChildPolicyWeakening: true
                ],
                scanner: [
                    failOnInvalidDefinition: false,
                    reloadInDevelopment: false
                ],
                server: [
                    name: "legacy-grails",
                    version: "1.2.3"
                ]
            ]
        ])

        assert !config.enabled
        assert config.endpoint == "/internal/mcp"
        assert config.workspace == "custom-mcp"
        assert !config.authRequired
        assert !config.allowBearerToken
        assert config.tokenAuthenticatorBean == "customTokenAuthenticator"
        assert config.allowTokenSessionCreation
        assert config.allowChildPolicyWeakening
        assert !config.failOnInvalidDefinition
        assert !config.reloadInDevelopment
        assert config.serverName == "legacy-grails"
        assert config.serverVersion == "1.2.3"
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run:

```bash
grails test-app unit: grails.plugin.mcp.config.McpConfigTests
```

Expected: FAIL because `McpConfig` does not exist.

- [ ] **Step 3: Create plugin metadata and default project files**

Create `application.properties`:

```properties
app.grails.version=2.5.6
app.name=grails-mcp
```

Create `grails-app/conf/BuildConfig.groovy`:

```groovy
grails.project.work.dir = "target"
grails.project.target.level = 1.8
grails.project.source.level = 1.8

grails.project.dependency.resolution = {
    inherits("global") {
    }
    log "warn"
    checksums true
    legacyResolve false

    repositories {
        inherits true
        grailsPlugins()
        grailsHome()
        mavenLocal()
        grailsCentral()
        mavenCentral()
    }

    dependencies {
        provided "org.springframework.security:spring-security-core:3.2.9.RELEASE"
        test "org.springframework.security:spring-security-core:3.2.9.RELEASE"
    }

    plugins {
        build ":tomcat:7.0.55.3"
        test ":spock:0.7"
    }
}
```

Create `grails-app/conf/Config.groovy`:

```groovy
mcp {
    enabled = true
    endpoint = "/mcp"
    workspace = "mcp"

    auth {
        required = true
        allowBearerToken = true
        tokenAuthenticatorBean = "mcpTokenAuthenticator"
        allowTokenSessionCreation = false
        allowChildPolicyWeakening = false
    }

    scanner {
        failOnInvalidDefinition = true
        reloadInDevelopment = true
    }

    server {
        name = "grails-mcp"
        version = "0.1.0"
    }
}
```

Create `GrailsMcpGrailsPlugin.groovy`:

```groovy
import grails.plugin.mcp.auth.McpAuthService
import grails.plugin.mcp.auth.McpAuthorizationService
import grails.plugin.mcp.config.McpConfig
import grails.plugin.mcp.dsl.McpDslParser
import grails.plugin.mcp.execution.McpPromptExecutor
import grails.plugin.mcp.execution.McpResourceExecutor
import grails.plugin.mcp.execution.McpResultAdapter
import grails.plugin.mcp.execution.McpToolExecutor
import grails.plugin.mcp.protocol.McpProtocolHandler
import grails.plugin.mcp.registry.McpRegistry
import grails.plugin.mcp.scan.McpScanner
import grails.plugin.mcp.scan.McpWorkspaceLocator
import grails.plugin.mcp.schema.McpJsonSchemaBuilder

class GrailsMcpGrailsPlugin {
    def version = "0.1.0"
    def grailsVersion = "2.5.6 > *"
    def title = "Grails MCP Plugin"
    def author = "Project Team"
    def authorEmail = ""
    def description = "MCP Streamable HTTP server support for Grails 2.5.6 applications."
    def documentation = ""
    def loadAfter = ["controllers", "services", "springSecurityCore"]

    def watchedResources = [
        "file:./mcp/**/*.groovy"
    ]

    def doWithSpring = {
        mcpConfig(McpConfig, application.config)
        mcpRegistry(McpRegistry)
        mcpWorkspaceLocator(McpWorkspaceLocator) {
            grailsApplication = ref("grailsApplication")
            mcpConfig = ref("mcpConfig")
        }
        mcpDslParser(McpDslParser)
        mcpJsonSchemaBuilder(McpJsonSchemaBuilder)
        mcpAuthorizationService(McpAuthorizationService) {
            mcpConfig = ref("mcpConfig")
        }
        mcpResultAdapter(McpResultAdapter)
        mcpToolExecutor(McpToolExecutor) {
            authorizationService = ref("mcpAuthorizationService")
            resultAdapter = ref("mcpResultAdapter")
        }
        mcpResourceExecutor(McpResourceExecutor) {
            authorizationService = ref("mcpAuthorizationService")
            resultAdapter = ref("mcpResultAdapter")
        }
        mcpPromptExecutor(McpPromptExecutor) {
            authorizationService = ref("mcpAuthorizationService")
            resultAdapter = ref("mcpResultAdapter")
        }
        mcpScanner(McpScanner) {
            workspaceLocator = ref("mcpWorkspaceLocator")
            dslParser = ref("mcpDslParser")
            registry = ref("mcpRegistry")
            mcpConfig = ref("mcpConfig")
        }
        mcpAuthService(McpAuthService) {
            grailsApplication = ref("grailsApplication")
            mcpConfig = ref("mcpConfig")
        }
        mcpProtocolHandler(McpProtocolHandler) {
            registry = ref("mcpRegistry")
            mcpConfig = ref("mcpConfig")
            toolExecutor = ref("mcpToolExecutor")
            resourceExecutor = ref("mcpResourceExecutor")
            promptExecutor = ref("mcpPromptExecutor")
        }
    }

    def doWithApplicationContext = { applicationContext ->
        if (applicationContext.mcpConfig.enabled) {
            applicationContext.mcpScanner.scan()
        }
    }

    def onChange = { event ->
        if (event.ctx?.mcpConfig?.enabled && event.ctx?.mcpConfig?.reloadInDevelopment) {
            event.ctx.mcpScanner.scan()
        }
    }
}
```

Create `grails-app/conf/McpUrlMappings.groovy`:

```groovy
class McpUrlMappings {
    static mappings = {
        "/mcp"(controller: "mcpEndpoint", action: "handle")
    }
}
```

Create `grails-app/controllers/grails/plugin/mcp/McpEndpointController.groovy`:

```groovy
package grails.plugin.mcp

class McpEndpointController {
    static allowedMethods = [handle: ["POST", "GET", "DELETE"]]

    def handle() {
        response.status = 503
        render(contentType: "application/json", text: '{"error":"MCP endpoint is not initialized"}')
    }
}
```

- [ ] **Step 4: Implement `McpConfig`**

Create `src/groovy/grails/plugin/mcp/config/McpConfig.groovy`:

```groovy
package grails.plugin.mcp.config

class McpConfig {
    final Object rawConfig

    McpConfig(Object rawConfig) {
        this.rawConfig = rawConfig ?: [:]
    }

    boolean getEnabled() {
        value("mcp.enabled", true) as boolean
    }

    String getEndpoint() {
        value("mcp.endpoint", "/mcp") as String
    }

    String getWorkspace() {
        value("mcp.workspace", "mcp") as String
    }

    boolean getAuthRequired() {
        value("mcp.auth.required", true) as boolean
    }

    boolean getAllowBearerToken() {
        value("mcp.auth.allowBearerToken", true) as boolean
    }

    String getTokenAuthenticatorBean() {
        value("mcp.auth.tokenAuthenticatorBean", "mcpTokenAuthenticator") as String
    }

    boolean getAllowTokenSessionCreation() {
        value("mcp.auth.allowTokenSessionCreation", false) as boolean
    }

    boolean getAllowChildPolicyWeakening() {
        value("mcp.auth.allowChildPolicyWeakening", false) as boolean
    }

    boolean getFailOnInvalidDefinition() {
        value("mcp.scanner.failOnInvalidDefinition", true) as boolean
    }

    boolean getReloadInDevelopment() {
        value("mcp.scanner.reloadInDevelopment", true) as boolean
    }

    String getServerName() {
        value("mcp.server.name", "grails-mcp") as String
    }

    String getServerVersion() {
        value("mcp.server.version", "0.1.0") as String
    }

    String getProtocolVersion() {
        value("mcp.protocolVersion", "2025-06-18") as String
    }

    List<String> getAllowedOrigins() {
        def origins = value("mcp.security.allowedOrigins", [])
        origins instanceof Collection ? origins.collect { it.toString() } : []
    }

    private Object value(String path, Object defaultValue) {
        Object current = rawConfig
        for (String part : path.split("\\.")) {
            if (current == null) {
                return defaultValue
            }
            if (current instanceof Map) {
                current = current.containsKey(part) ? current[part] : null
            } else if (current.hasProperty(part)) {
                current = current."$part"
            } else {
                current = null
            }
        }
        current == null ? defaultValue : current
    }
}
```

- [ ] **Step 5: Run the config test**

Run:

```bash
grails test-app unit: grails.plugin.mcp.config.McpConfigTests
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add application.properties GrailsMcpGrailsPlugin.groovy grails-app/conf/BuildConfig.groovy grails-app/conf/Config.groovy grails-app/conf/McpUrlMappings.groovy grails-app/controllers/grails/plugin/mcp/McpEndpointController.groovy src/groovy/grails/plugin/mcp/config/McpConfig.groovy test/unit/grails/plugin/mcp/config/McpConfigTests.groovy
git commit -m "Create Grails MCP plugin skeleton"
```

If the workspace is not a git repository, record the command output in the task notes and continue without committing.

## Task 2: Workspace Scaffolding and Grails Scripts

**Files:**
- Create: `src/groovy/grails/plugin/mcp/scaffold/McpWorkspaceScaffolder.groovy`
- Create: `scripts/_Install.groovy`
- Create: `scripts/CreateMcp.groovy`
- Create: `scripts/CreateMcpTool.groovy`
- Create: `scripts/CreateMcpResource.groovy`
- Create: `scripts/CreateMcpPrompt.groovy`
- Test: `test/unit/grails/plugin/mcp/scaffold/McpWorkspaceScaffolderTests.groovy`

- [ ] **Step 1: Write the failing scaffolder test**

```groovy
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
```

- [ ] **Step 2: Run the test to verify it fails**

```bash
grails test-app unit: grails.plugin.mcp.scaffold.McpWorkspaceScaffolderTests
```

Expected: FAIL because `McpWorkspaceScaffolder` does not exist.

- [ ] **Step 3: Implement the scaffolder**

Create `src/groovy/grails/plugin/mcp/scaffold/McpWorkspaceScaffolder.groovy`:

```groovy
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
```

- [ ] **Step 4: Add Grails install and create scripts**

Create `scripts/_Install.groovy`:

```groovy
includeTargets << grailsScript("_GrailsInit")

target(installMcpWorkspace: "Creates the MCP workspace root") {
    ant.mkdir(dir: "${basedir}/mcp")
    event("StatusFinal", ["Created MCP workspace at ${basedir}/mcp"])
}

setDefaultTarget(installMcpWorkspace)
```

Create `scripts/CreateMcp.groovy`:

```groovy
includeTargets << grailsScript("_GrailsInit")

target(createMcp: "Creates an MCP namespace") {
    depends(parseArguments)
    if (!argsMap.params) {
        event("StatusError", ["Usage: grails create-mcp customer/orders"])
        return
    }

    def scaffolder = classLoader.loadClass("grails.plugin.mcp.scaffold.McpWorkspaceScaffolder").newInstance(new File(basedir))
    def dir = scaffolder.createMcp(argsMap.params[0])
    event("StatusFinal", ["Created MCP namespace at ${dir}"])
}

setDefaultTarget(createMcp)
```

Create `scripts/CreateMcpTool.groovy`:

```groovy
includeTargets << grailsScript("_GrailsInit")

target(createMcpTool: "Creates an MCP tool") {
    depends(parseArguments)
    if (argsMap.params.size() < 2) {
        event("StatusError", ["Usage: grails create-mcp-tool customer CustomerSearchTool"])
        return
    }

    def scaffolder = classLoader.loadClass("grails.plugin.mcp.scaffold.McpWorkspaceScaffolder").newInstance(new File(basedir))
    def file = scaffolder.createTool(argsMap.params[0], argsMap.params[1])
    event("StatusFinal", ["Created MCP tool at ${file}"])
}

setDefaultTarget(createMcpTool)
```

Create `scripts/CreateMcpResource.groovy`:

```groovy
includeTargets << grailsScript("_GrailsInit")

target(createMcpResource: "Creates an MCP resource") {
    depends(parseArguments)
    if (argsMap.params.size() < 2) {
        event("StatusError", ["Usage: grails create-mcp-resource customer CustomerProfileResource"])
        return
    }

    def scaffolder = classLoader.loadClass("grails.plugin.mcp.scaffold.McpWorkspaceScaffolder").newInstance(new File(basedir))
    def file = scaffolder.createResource(argsMap.params[0], argsMap.params[1])
    event("StatusFinal", ["Created MCP resource at ${file}"])
}

setDefaultTarget(createMcpResource)
```

Create `scripts/CreateMcpPrompt.groovy`:

```groovy
includeTargets << grailsScript("_GrailsInit")

target(createMcpPrompt: "Creates an MCP prompt") {
    depends(parseArguments)
    if (argsMap.params.size() < 2) {
        event("StatusError", ["Usage: grails create-mcp-prompt customer CustomerSummaryPrompt"])
        return
    }

    def scaffolder = classLoader.loadClass("grails.plugin.mcp.scaffold.McpWorkspaceScaffolder").newInstance(new File(basedir))
    def file = scaffolder.createPrompt(argsMap.params[0], argsMap.params[1])
    event("StatusFinal", ["Created MCP prompt at ${file}"])
}

setDefaultTarget(createMcpPrompt)
```

- [ ] **Step 5: Run the scaffolder test**

```bash
grails test-app unit: grails.plugin.mcp.scaffold.McpWorkspaceScaffolderTests
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/groovy/grails/plugin/mcp/scaffold/McpWorkspaceScaffolder.groovy scripts/_Install.groovy scripts/CreateMcp.groovy scripts/CreateMcpTool.groovy scripts/CreateMcpResource.groovy scripts/CreateMcpPrompt.groovy test/unit/grails/plugin/mcp/scaffold/McpWorkspaceScaffolderTests.groovy
git commit -m "Add MCP workspace scaffolding scripts"
```

## Task 3: Definition Model, Namespace Resolution, and Registry

**Files:**
- Create: `src/groovy/grails/plugin/mcp/definition/McpDefinition.groovy`
- Create: `src/groovy/grails/plugin/mcp/definition/McpFieldDefinition.groovy`
- Create: `src/groovy/grails/plugin/mcp/definition/McpOperationDefinition.groovy`
- Create: `src/groovy/grails/plugin/mcp/definition/McpPromptDefinition.groovy`
- Create: `src/groovy/grails/plugin/mcp/definition/McpResourceDefinition.groovy`
- Create: `src/groovy/grails/plugin/mcp/definition/McpToolDefinition.groovy`
- Create: `src/groovy/grails/plugin/mcp/scan/McpNamespaceResolver.groovy`
- Create: `src/groovy/grails/plugin/mcp/registry/McpRegistry.groovy`
- Test: `test/unit/grails/plugin/mcp/scan/McpNamespaceResolverTests.groovy`
- Test: `test/unit/grails/plugin/mcp/registry/McpRegistryTests.groovy`

- [ ] **Step 1: Write failing namespace and registry tests**

Create `test/unit/grails/plugin/mcp/scan/McpNamespaceResolverTests.groovy`:

```groovy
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
```

Create `test/unit/grails/plugin/mcp/registry/McpRegistryTests.groovy`:

```groovy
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
```

- [ ] **Step 2: Run the tests to verify they fail**

```bash
grails test-app unit: grails.plugin.mcp.scan.McpNamespaceResolverTests grails.plugin.mcp.registry.McpRegistryTests
```

Expected: FAIL because definition, resolver, and registry classes do not exist.

- [ ] **Step 3: Implement definition classes**

Create `src/groovy/grails/plugin/mcp/definition/McpDefinition.groovy`:

```groovy
package grails.plugin.mcp.definition

class McpDefinition {
    String namespace
    String name
    String title
    String description
    boolean authRequired = true
    List<String> roles = []
    McpDefinition parent
    File sourceFile
}
```

Create `src/groovy/grails/plugin/mcp/definition/McpFieldDefinition.groovy`:

```groovy
package grails.plugin.mcp.definition

class McpFieldDefinition {
    String name
    String type
    boolean required
    Object defaultValue
    String description
}
```

Create `src/groovy/grails/plugin/mcp/definition/McpOperationDefinition.groovy`:

```groovy
package grails.plugin.mcp.definition

abstract class McpOperationDefinition {
    String namespace
    String name
    String title
    String description
    boolean authRequired = true
    List<String> roles = []
    List<String> inheritedRoles = []
    Closure executor
    File sourceFile

    List<String> getEffectiveRoles() {
        (inheritedRoles + roles).findAll { it }.unique()
    }
}
```

Create `src/groovy/grails/plugin/mcp/definition/McpToolDefinition.groovy`:

```groovy
package grails.plugin.mcp.definition

class McpToolDefinition extends McpOperationDefinition {
    List<McpFieldDefinition> inputFields = []
    Map inputSchema = [:]
}
```

Create `src/groovy/grails/plugin/mcp/definition/McpResourceDefinition.groovy`:

```groovy
package grails.plugin.mcp.definition

class McpResourceDefinition extends McpOperationDefinition {
    String uri
}
```

Create `src/groovy/grails/plugin/mcp/definition/McpPromptDefinition.groovy`:

```groovy
package grails.plugin.mcp.definition

class McpPromptDefinition extends McpOperationDefinition {
    List<McpFieldDefinition> arguments = []
}
```

- [ ] **Step 4: Implement namespace resolver and registry**

Create `src/groovy/grails/plugin/mcp/scan/McpNamespaceResolver.groovy`:

```groovy
package grails.plugin.mcp.scan

class McpNamespaceResolver {
    final File workspaceRoot

    McpNamespaceResolver(File workspaceRoot) {
        this.workspaceRoot = workspaceRoot.canonicalFile
    }

    String namespaceFor(File mcpDir) {
        File canonical = mcpDir.canonicalFile
        String rootPath = workspaceRoot.path
        String path = canonical.path

        if (!path.startsWith(rootPath)) {
            throw new IllegalArgumentException("${canonical} is not inside ${workspaceRoot}")
        }

        String relative = path.substring(rootPath.length()).replace(File.separatorChar, '/' as char)
        if (relative.startsWith("/")) {
            relative = relative.substring(1)
        }
        if (!relative) {
            throw new IllegalArgumentException("Workspace root is not an MCP namespace")
        }

        List<String> pieces = relative.split("/").findAll { it }
        List<String> namespace = []
        pieces.eachWithIndex { String piece, int index ->
            if (index == 0) {
                namespace << piece
            } else if (index % 2 == 1) {
                if (piece != "mcp") {
                    throw new IllegalArgumentException("Nested MCP path must use an mcp/ directory: ${relative}")
                }
            } else {
                namespace << piece
            }
        }

        namespace.join(".")
    }
}
```

Create `src/groovy/grails/plugin/mcp/registry/McpRegistry.groovy`:

```groovy
package grails.plugin.mcp.registry

import grails.plugin.mcp.definition.McpDefinition
import grails.plugin.mcp.definition.McpPromptDefinition
import grails.plugin.mcp.definition.McpResourceDefinition
import grails.plugin.mcp.definition.McpToolDefinition
import java.util.regex.Pattern

class McpRegistry {
    private Map<String, McpDefinition> mcps = [:]
    private Map<String, McpToolDefinition> tools = [:]
    private Map<String, McpResourceDefinition> resources = [:]
    private Map<String, McpPromptDefinition> prompts = [:]

    synchronized void replaceAll(
        Collection<McpDefinition> nextMcps,
        Collection<McpToolDefinition> nextTools,
        Collection<McpResourceDefinition> nextResources,
        Collection<McpPromptDefinition> nextPrompts
    ) {
        this.mcps = indexBy(nextMcps, "namespace")
        this.tools = indexBy(nextTools, "name")
        this.resources = indexBy(nextResources, "uri")
        this.prompts = indexBy(nextPrompts, "name")
    }

    McpDefinition getMcp(String namespace) {
        mcps[namespace]
    }

    McpToolDefinition getTool(String name) {
        tools[name]
    }

    McpResourceDefinition getResource(String uri) {
        resources[uri]
    }

    McpResourceDefinition findResource(String uri) {
        McpResourceDefinition exact = getResource(uri)
        if (exact) {
            return exact
        }
        listResources().find { McpResourceDefinition resource ->
            uri ==~ uriTemplateRegex(resource.uri)
        }
    }

    Map resourceParams(McpResourceDefinition resource, String uri) {
        if (!resource?.uri || !uri) {
            return [:]
        }
        Map template = compileUriTemplate(resource.uri)
        def matcher = uri =~ template.regex
        if (!matcher.matches()) {
            return [:]
        }
        Map params = [:]
        template.names.eachWithIndex { String name, int index ->
            params[name] = matcher[0][index + 1]
        }
        params
    }

    McpPromptDefinition getPrompt(String name) {
        prompts[name]
    }

    List<McpToolDefinition> listTools() {
        tools.values().sort { it.name }
    }

    List<McpResourceDefinition> listResources() {
        resources.values().sort { it.uri }
    }

    List<McpPromptDefinition> listPrompts() {
        prompts.values().sort { it.name }
    }

    private static Map indexBy(Collection values, String property) {
        Map result = [:]
        values.each { value ->
            String key = value."$property"
            if (!key) {
                throw new IllegalArgumentException("Missing ${property} for ${value}")
            }
            if (result.containsKey(key)) {
                throw new IllegalArgumentException("Duplicate MCP definition key ${key}")
            }
            result[key] = value
        }
        result
    }

    private static String uriTemplateRegex(String uri) {
        compileUriTemplate(uri).regex
    }

    private static Map compileUriTemplate(String uri) {
        List<String> names = []
        StringBuilder regex = new StringBuilder("^")
        int index = 0
        while (index < uri.length()) {
            int open = uri.indexOf("{", index)
            if (open < 0) {
                regex << Pattern.quote(uri.substring(index))
                break
            }
            int close = uri.indexOf("}", open)
            if (close < 0) {
                regex << Pattern.quote(uri.substring(index))
                break
            }
            regex << Pattern.quote(uri.substring(index, open))
            names << uri.substring(open + 1, close)
            regex << "([^/]+)"
            index = close + 1
        }
        regex << "\$"
        [regex: regex.toString(), names: names]
    }
}
```

- [ ] **Step 5: Run namespace and registry tests**

```bash
grails test-app unit: grails.plugin.mcp.scan.McpNamespaceResolverTests grails.plugin.mcp.registry.McpRegistryTests
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/groovy/grails/plugin/mcp/definition src/groovy/grails/plugin/mcp/scan/McpNamespaceResolver.groovy src/groovy/grails/plugin/mcp/registry/McpRegistry.groovy test/unit/grails/plugin/mcp/scan/McpNamespaceResolverTests.groovy test/unit/grails/plugin/mcp/registry/McpRegistryTests.groovy
git commit -m "Add MCP definition registry model"
```

## Task 4: DSL Parser and JSON Schema

**Files:**
- Create: `src/groovy/grails/plugin/mcp/dsl/McpDslParser.groovy`
- Create: `src/groovy/grails/plugin/mcp/dsl/McpDslParsingException.groovy`
- Create: `src/groovy/grails/plugin/mcp/dsl/builder/McpArgumentsBuilder.groovy`
- Create: `src/groovy/grails/plugin/mcp/dsl/builder/McpAuthBuilder.groovy`
- Create: `src/groovy/grails/plugin/mcp/dsl/builder/McpMetadataBuilder.groovy`
- Create: `src/groovy/grails/plugin/mcp/dsl/builder/McpPromptBuilder.groovy`
- Create: `src/groovy/grails/plugin/mcp/dsl/builder/McpResourceBuilder.groovy`
- Create: `src/groovy/grails/plugin/mcp/dsl/builder/McpToolBuilder.groovy`
- Create: `src/groovy/grails/plugin/mcp/schema/McpJsonSchemaBuilder.groovy`
- Test: `test/unit/grails/plugin/mcp/dsl/McpDslParserTests.groovy`
- Test: `test/unit/grails/plugin/mcp/schema/McpJsonSchemaBuilderTests.groovy`

- [ ] **Step 1: Write failing DSL and schema tests**

Create `test/unit/grails/plugin/mcp/dsl/McpDslParserTests.groovy`:

```groovy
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
```

Create `test/unit/grails/plugin/mcp/schema/McpJsonSchemaBuilderTests.groovy`:

```groovy
package grails.plugin.mcp.schema

import grails.plugin.mcp.definition.McpFieldDefinition

class McpJsonSchemaBuilderTests extends GroovyTestCase {
    void testBuildsObjectSchema() {
        def schema = new McpJsonSchemaBuilder().build([
            new McpFieldDefinition(name: "query", type: "string", required: true, description: "Search text"),
            new McpFieldDefinition(name: "limit", type: "integer", required: false, defaultValue: 10)
        ])

        assert schema.type == "object"
        assert schema.properties.query.type == "string"
        assert schema.properties.query.description == "Search text"
        assert schema.properties.limit.type == "integer"
        assert schema.properties.limit.default == 10
        assert schema.required == ["query"]
        assert schema.additionalProperties == false
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

```bash
grails test-app unit: grails.plugin.mcp.dsl.McpDslParserTests grails.plugin.mcp.schema.McpJsonSchemaBuilderTests
```

Expected: FAIL because parser and schema builder classes do not exist.

- [ ] **Step 3: Implement parsing exception and builders**

Create `src/groovy/grails/plugin/mcp/dsl/McpDslParsingException.groovy`:

```groovy
package grails.plugin.mcp.dsl

class McpDslParsingException extends RuntimeException {
    McpDslParsingException(String message) {
        super(message)
    }

    McpDslParsingException(String message, Throwable cause) {
        super(message, cause)
    }
}
```

Create `src/groovy/grails/plugin/mcp/dsl/builder/McpAuthBuilder.groovy`:

```groovy
package grails.plugin.mcp.dsl.builder

class McpAuthBuilder {
    boolean required = true
    List<String> roles = []

    void roles(List<String> roles) {
        this.roles = roles ?: []
    }
}
```

Create `src/groovy/grails/plugin/mcp/dsl/builder/McpArgumentsBuilder.groovy`:

```groovy
package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpFieldDefinition

class McpArgumentsBuilder {
    List<McpFieldDefinition> fields = []

    void string(String name, Map options = [:]) {
        addField("string", name, options)
    }

    void integer(String name, Map options = [:]) {
        addField("integer", name, options)
    }

    void number(String name, Map options = [:]) {
        addField("number", name, options)
    }

    void bool(String name, Map options = [:]) {
        addField("boolean", name, options)
    }

    void object(String name, Map options = [:]) {
        addField("object", name, options)
    }

    void array(String name, Map options = [:]) {
        addField("array", name, options)
    }

    private void addField(String type, String name, Map options) {
        fields << new McpFieldDefinition(
            name: name,
            type: type,
            required: options.required == true,
            defaultValue: options.containsKey("defaultValue") ? options.defaultValue : null,
            description: options.description
        )
    }
}
```

Create `src/groovy/grails/plugin/mcp/dsl/builder/McpMetadataBuilder.groovy`:

```groovy
package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpDefinition

class McpMetadataBuilder {
    String namespace
    String name
    String title
    String description
    boolean authRequired = true
    List<String> roles = []

    McpMetadataBuilder(String namespace) {
        this.namespace = namespace
        this.name = namespace
        this.title = namespace
    }

    void auth(Closure closure) {
        def builder = new McpAuthBuilder()
        runBuilder(builder, closure)
        authRequired = builder.required
        roles = builder.roles
    }

    McpDefinition build(File sourceFile) {
        new McpDefinition(
            namespace: namespace,
            name: name ?: namespace,
            title: title ?: namespace,
            description: description,
            authRequired: authRequired,
            roles: roles,
            sourceFile: sourceFile
        )
    }

    protected static void runBuilder(Object builder, Closure closure) {
        closure.resolveStrategy = Closure.DELEGATE_FIRST
        closure.delegate = builder
        closure.call()
    }
}
```

Create `src/groovy/grails/plugin/mcp/dsl/builder/McpToolBuilder.groovy`:

```groovy
package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpToolDefinition

class McpToolBuilder extends McpMetadataBuilder {
    List inputFields = []
    Closure executor

    McpToolBuilder(String namespace) {
        super(namespace)
    }

    void input(Closure closure) {
        def builder = new McpArgumentsBuilder()
        runBuilder(builder, closure)
        inputFields = builder.fields
    }

    void execute(Closure closure) {
        executor = closure
    }

    McpToolDefinition build(File sourceFile) {
        new McpToolDefinition(
            namespace: namespace,
            name: name,
            title: title ?: name,
            description: description,
            authRequired: authRequired,
            roles: roles,
            inputFields: inputFields,
            executor: executor,
            sourceFile: sourceFile
        )
    }
}
```

Create `src/groovy/grails/plugin/mcp/dsl/builder/McpResourceBuilder.groovy`:

```groovy
package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpResourceDefinition

class McpResourceBuilder extends McpMetadataBuilder {
    String uri
    Closure executor

    McpResourceBuilder(String namespace) {
        super(namespace)
    }

    void read(Closure closure) {
        executor = closure
    }

    McpResourceDefinition build(File sourceFile) {
        new McpResourceDefinition(
            namespace: namespace,
            name: name,
            title: title ?: uri,
            description: description,
            authRequired: authRequired,
            roles: roles,
            uri: uri,
            executor: executor,
            sourceFile: sourceFile
        )
    }
}
```

Create `src/groovy/grails/plugin/mcp/dsl/builder/McpPromptBuilder.groovy`:

```groovy
package grails.plugin.mcp.dsl.builder

import grails.plugin.mcp.definition.McpPromptDefinition

class McpPromptBuilder extends McpMetadataBuilder {
    List arguments = []
    Closure executor

    McpPromptBuilder(String namespace) {
        super(namespace)
    }

    void arguments(Closure closure) {
        def builder = new McpArgumentsBuilder()
        runBuilder(builder, closure)
        arguments = builder.fields
    }

    void render(Closure closure) {
        executor = closure
    }

    McpPromptDefinition build(File sourceFile) {
        new McpPromptDefinition(
            namespace: namespace,
            name: name,
            title: title ?: name,
            description: description,
            authRequired: authRequired,
            roles: roles,
            arguments: arguments,
            executor: executor,
            sourceFile: sourceFile
        )
    }
}
```

- [ ] **Step 4: Implement DSL parser and schema builder**

Create `src/groovy/grails/plugin/mcp/dsl/McpDslParser.groovy`:

```groovy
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
```

Create `src/groovy/grails/plugin/mcp/schema/McpJsonSchemaBuilder.groovy`:

```groovy
package grails.plugin.mcp.schema

import grails.plugin.mcp.definition.McpFieldDefinition

class McpJsonSchemaBuilder {
    Map build(Collection<McpFieldDefinition> fields) {
        Map properties = [:]
        List required = []

        fields.each { McpFieldDefinition field ->
            Map property = [type: field.type]
            if (field.description) {
                property.description = field.description
            }
            if (field.defaultValue != null) {
                property.default = field.defaultValue
            }
            properties[field.name] = property
            if (field.required) {
                required << field.name
            }
        }

        [
            type: "object",
            properties: properties,
            required: required,
            additionalProperties: false
        ]
    }
}
```

- [ ] **Step 5: Run DSL and schema tests**

```bash
grails test-app unit: grails.plugin.mcp.dsl.McpDslParserTests grails.plugin.mcp.schema.McpJsonSchemaBuilderTests
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/groovy/grails/plugin/mcp/dsl src/groovy/grails/plugin/mcp/schema/McpJsonSchemaBuilder.groovy test/unit/grails/plugin/mcp/dsl/McpDslParserTests.groovy test/unit/grails/plugin/mcp/schema/McpJsonSchemaBuilderTests.groovy
git commit -m "Add MCP DSL parser and JSON schema generation"
```

## Task 5: Scanner and Policy Inheritance

**Files:**
- Create: `src/groovy/grails/plugin/mcp/scan/McpWorkspaceLocator.groovy`
- Create: `src/groovy/grails/plugin/mcp/scan/McpScanner.groovy`
- Modify: `src/groovy/grails/plugin/mcp/definition/McpOperationDefinition.groovy`
- Test: `test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy`

- [ ] **Step 1: Write the failing scanner test**

Create `test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy`:

```groovy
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

    private File write(String path, String text) {
        File file = new File(root, path)
        file.parentFile.mkdirs()
        file.text = text
        file
    }
}
```

- [ ] **Step 2: Run the scanner test to verify it fails**

```bash
grails test-app unit: grails.plugin.mcp.scan.McpScannerTests
```

Expected: FAIL because `McpScanner` and `McpWorkspaceLocator` do not exist.

- [ ] **Step 3: Implement workspace locator**

Create `src/groovy/grails/plugin/mcp/scan/McpWorkspaceLocator.groovy`:

```groovy
package grails.plugin.mcp.scan

class McpWorkspaceLocator {
    def grailsApplication
    def mcpConfig

    File workspaceRoot() {
        File base = new File(grailsApplication?.mainContext?.servletContext?.getRealPath("/") ?: ".")
        File projectBase = new File(System.getProperty("base.dir", base.absolutePath))
        new File(projectBase, mcpConfig.workspace).canonicalFile
    }
}
```

- [ ] **Step 4: Implement scanner**

Create `src/groovy/grails/plugin/mcp/scan/McpScanner.groovy`:

```groovy
package grails.plugin.mcp.scan

import grails.plugin.mcp.definition.McpDefinition

class McpScanner {
    McpWorkspaceLocator workspaceLocator
    def dslParser
    def registry
    def mcpConfig

    void scan() {
        File root = workspaceLocator.workspaceRoot()
        if (!root.isDirectory()) {
            registry.replaceAll([], [], [], [])
            return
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
```

- [ ] **Step 5: Run the scanner test**

```bash
grails test-app unit: grails.plugin.mcp.scan.McpScannerTests
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/groovy/grails/plugin/mcp/scan/McpWorkspaceLocator.groovy src/groovy/grails/plugin/mcp/scan/McpScanner.groovy test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy
git commit -m "Scan MCP workspace definitions"
```

## Task 6: Authentication and Authorization

**Files:**
- Create: `src/groovy/grails/plugin/mcp/auth/McpAuthResult.groovy`
- Create: `src/groovy/grails/plugin/mcp/auth/McpAuthService.groovy`
- Create: `src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy`
- Create: `src/groovy/grails/plugin/mcp/auth/McpTokenAuthenticator.groovy`
- Test: `test/unit/grails/plugin/mcp/auth/McpAuthServiceTests.groovy`
- Test: `test/unit/grails/plugin/mcp/auth/McpAuthorizationServiceTests.groovy`

- [ ] **Step 1: Write failing auth tests**

Create `test/unit/grails/plugin/mcp/auth/McpAuthServiceTests.groovy`:

```groovy
package grails.plugin.mcp.auth

import grails.plugin.mcp.config.McpConfig
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder

class McpAuthServiceTests extends GroovyTestCase {
    void tearDown() {
        SecurityContextHolder.clearContext()
    }

    void testUsesExistingSecurityContext() {
        def existing = new UsernamePasswordAuthenticationToken("alice", "n/a", [])
        SecurityContextHolder.context.authentication = existing

        def service = new McpAuthService(mcpConfig: new McpConfig([:]))
        def result = service.authenticate([getHeader: { String name -> null }] as javax.servlet.http.HttpServletRequest)

        assert result.authenticated
        assert result.authentication.is(existing)
        assert !result.temporarySecurityContext
    }

    void testBearerTokenAuthenticatorSetsTemporaryContext() {
        def auth = new UsernamePasswordAuthenticationToken("token-user", "n/a", [])
        def tokenAuthenticator = [authenticate: { String token, request -> token == "abc" ? auth : null }] as McpTokenAuthenticator
        def appCtx = [containsBean: { String name -> true }, getBean: { String name -> tokenAuthenticator }]
        def grailsApplication = [mainContext: appCtx]
        def service = new McpAuthService(grailsApplication: grailsApplication, mcpConfig: new McpConfig([:]))

        def result = service.authenticate([getHeader: { String name -> name == "Authorization" ? "Bearer abc" : null }] as javax.servlet.http.HttpServletRequest)

        assert result.authenticated
        assert result.temporarySecurityContext
        assert SecurityContextHolder.context.authentication.principal == "token-user"

        service.clear(result)

        assert SecurityContextHolder.context.authentication == null
    }
}
```

Create `test/unit/grails/plugin/mcp/auth/McpAuthorizationServiceTests.groovy`:

```groovy
package grails.plugin.mcp.auth

import grails.plugin.mcp.config.McpConfig
import grails.plugin.mcp.definition.McpToolDefinition
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority

class McpAuthorizationServiceTests extends GroovyTestCase {
    void testAllowsWhenRequiredRoleExists() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def auth = new UsernamePasswordAuthenticationToken("alice", "n/a", [new SimpleGrantedAuthority("ROLE_USER")])
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        service.check(auth, tool)

        assert true
    }

    void testRejectsWhenRoleMissing() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def auth = new UsernamePasswordAuthenticationToken("alice", "n/a", [])
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        shouldFail(SecurityException) {
            service.check(auth, tool)
        }
    }
}
```

- [ ] **Step 2: Run the auth tests to verify they fail**

```bash
grails test-app unit: grails.plugin.mcp.auth.McpAuthServiceTests grails.plugin.mcp.auth.McpAuthorizationServiceTests
```

Expected: FAIL because auth classes do not exist.

- [ ] **Step 3: Implement auth classes**

Create `src/groovy/grails/plugin/mcp/auth/McpTokenAuthenticator.groovy`:

```groovy
package grails.plugin.mcp.auth

import javax.servlet.http.HttpServletRequest
import org.springframework.security.core.Authentication

interface McpTokenAuthenticator {
    Authentication authenticate(String token, HttpServletRequest request)
}
```

Create `src/groovy/grails/plugin/mcp/auth/McpAuthResult.groovy`:

```groovy
package grails.plugin.mcp.auth

import org.springframework.security.core.Authentication

class McpAuthResult {
    boolean authenticated
    Authentication authentication
    boolean temporarySecurityContext
    String failureReason
}
```

Create `src/groovy/grails/plugin/mcp/auth/McpAuthService.groovy`:

```groovy
package grails.plugin.mcp.auth

import javax.servlet.http.HttpServletRequest
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder

class McpAuthService {
    def grailsApplication
    def mcpConfig

    McpAuthResult authenticate(HttpServletRequest request) {
        Authentication existing = SecurityContextHolder.context?.authentication
        if (existing?.authenticated) {
            return new McpAuthResult(authenticated: true, authentication: existing, temporarySecurityContext: false)
        }

        if (!mcpConfig.authRequired) {
            return new McpAuthResult(authenticated: true, authentication: existing, temporarySecurityContext: false)
        }

        if (!mcpConfig.allowBearerToken) {
            return new McpAuthResult(authenticated: false, failureReason: "Authentication required")
        }

        String header = request.getHeader("Authorization")
        if (!header?.startsWith("Bearer ")) {
            return new McpAuthResult(authenticated: false, failureReason: "Bearer token required")
        }

        McpTokenAuthenticator tokenAuthenticator = resolveTokenAuthenticator()
        Authentication tokenAuthentication = tokenAuthenticator.authenticate(header.substring("Bearer ".length()).trim(), request)
        if (!tokenAuthentication?.authenticated) {
            return new McpAuthResult(authenticated: false, failureReason: "Invalid bearer token")
        }

        SecurityContextHolder.context.authentication = tokenAuthentication
        new McpAuthResult(authenticated: true, authentication: tokenAuthentication, temporarySecurityContext: true)
    }

    void clear(McpAuthResult result) {
        if (result?.temporarySecurityContext) {
            SecurityContextHolder.clearContext()
        }
    }

    private McpTokenAuthenticator resolveTokenAuthenticator() {
        def context = grailsApplication?.mainContext
        String beanName = mcpConfig.tokenAuthenticatorBean
        if (!context?.containsBean(beanName)) {
            throw new IllegalStateException("MCP bearer token authentication is enabled but bean ${beanName} is missing")
        }
        context.getBean(beanName) as McpTokenAuthenticator
    }
}
```

Create `src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy`:

```groovy
package grails.plugin.mcp.auth

import org.springframework.security.core.Authentication

class McpAuthorizationService {
    def mcpConfig

    void check(Authentication authentication, def operation) {
        if (!operation?.authRequired) {
            return
        }
        if (!authentication?.authenticated) {
            throw new SecurityException("Authentication required")
        }

        List<String> requiredRoles = operation.effectiveRoles ?: []
        if (!requiredRoles) {
            return
        }

        Set<String> actualRoles = authentication.authorities.collect { it.authority } as Set
        List<String> missing = requiredRoles.findAll { !actualRoles.contains(it) }
        if (missing) {
            throw new SecurityException("Missing role ${missing[0]}")
        }
    }
}
```

- [ ] **Step 4: Run the auth tests**

```bash
grails test-app unit: grails.plugin.mcp.auth.McpAuthServiceTests grails.plugin.mcp.auth.McpAuthorizationServiceTests
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/groovy/grails/plugin/mcp/auth test/unit/grails/plugin/mcp/auth
git commit -m "Add MCP session and bearer authentication"
```

## Task 7: Execution Context and Executors

**Files:**
- Create: `src/groovy/grails/plugin/mcp/context/McpExecutionContext.groovy`
- Create: `src/groovy/grails/plugin/mcp/execution/McpResultAdapter.groovy`
- Create: `src/groovy/grails/plugin/mcp/execution/McpToolExecutor.groovy`
- Create: `src/groovy/grails/plugin/mcp/execution/McpResourceExecutor.groovy`
- Create: `src/groovy/grails/plugin/mcp/execution/McpPromptExecutor.groovy`
- Test: `test/unit/grails/plugin/mcp/execution/McpExecutorTests.groovy`

- [ ] **Step 1: Write failing executor tests**

```groovy
package grails.plugin.mcp.execution

import grails.plugin.mcp.context.McpExecutionContext
import grails.plugin.mcp.definition.McpFieldDefinition
import grails.plugin.mcp.definition.McpPromptDefinition
import grails.plugin.mcp.definition.McpResourceDefinition
import grails.plugin.mcp.definition.McpToolDefinition

class McpExecutorTests extends GroovyTestCase {
    void testToolExecutorValidatesRequiredInputAndReturnsMcpContent() {
        def tool = new McpToolDefinition(
            name: "customer.search",
            inputFields: [new McpFieldDefinition(name: "query", type: "string", required: true)],
            executor: { ctx, args -> return [query: args.query] },
            authRequired: false
        )
        def executor = new McpToolExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())
        def ctx = new McpExecutionContext(authentication: null)

        def result = executor.call(tool, ctx, [query: "Ada"])

        assert result.content[0].type == "text"
        assert result.structuredContent.query == "Ada"
    }

    void testToolExecutorRejectsMissingRequiredInput() {
        def tool = new McpToolDefinition(
            name: "customer.search",
            inputFields: [new McpFieldDefinition(name: "query", type: "string", required: true)],
            executor: { ctx, args -> return [:] },
            authRequired: false
        )
        def executor = new McpToolExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

        shouldFail(IllegalArgumentException) {
            executor.call(tool, new McpExecutionContext(), [:])
        }
    }

    void testToolExecutorRejectsWrongScalarType() {
        def tool = new McpToolDefinition(
            name: "customer.search",
            inputFields: [new McpFieldDefinition(name: "limit", type: "integer", required: true)],
            executor: { ctx, args -> return [:] },
            authRequired: false
        )
        def executor = new McpToolExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

        shouldFail(IllegalArgumentException) {
            executor.call(tool, new McpExecutionContext(), [limit: "ten"])
        }
    }

    void testResourceExecutorWrapsReadResult() {
        def resource = new McpResourceDefinition(
            uri: "customer://profile/{id}",
            executor: { ctx, params -> return [id: params.id] },
            authRequired: false
        )
        def executor = new McpResourceExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

        def result = executor.read(resource, new McpExecutionContext(), [id: "42"])

        assert result.contents[0].uri == "customer://profile/{id}"
        assert result.contents[0].mimeType == "application/json"
    }

    void testPromptExecutorWrapsPromptText() {
        def prompt = new McpPromptDefinition(
            name: "customer.summary",
            arguments: [new McpFieldDefinition(name: "customerId", type: "string", required: true)],
            executor: { ctx, args -> return "Summarize ${args.customerId}" },
            authRequired: false
        )
        def executor = new McpPromptExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

        def result = executor.get(prompt, new McpExecutionContext(), [customerId: "42"])

        assert result.messages[0].role == "user"
        assert result.messages[0].content.text == "Summarize 42"
    }
}
```

- [ ] **Step 2: Run the executor tests to verify they fail**

```bash
grails test-app unit: grails.plugin.mcp.execution.McpExecutorTests
```

Expected: FAIL because execution classes do not exist.

- [ ] **Step 3: Implement execution context and result adapter**

Create `src/groovy/grails/plugin/mcp/context/McpExecutionContext.groovy`:

```groovy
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
```

Create `src/groovy/grails/plugin/mcp/execution/McpResultAdapter.groovy`:

```groovy
package grails.plugin.mcp.execution

import groovy.json.JsonBuilder

class McpResultAdapter {
    Map toolResult(Object value) {
        [
            content: [[type: "text", text: asText(value)]],
            structuredContent: value,
            isError: false
        ]
    }

    Map resourceResult(String uri, Object value) {
        [
            contents: [[
                uri: uri,
                mimeType: value instanceof CharSequence ? "text/plain" : "application/json",
                text: asText(value)
            ]]
        ]
    }

    Map promptResult(Object value) {
        [
            messages: [[
                role: "user",
                content: [type: "text", text: asText(value)]
            ]]
        ]
    }

    String asText(Object value) {
        if (value == null) {
            return ""
        }
        if (value instanceof CharSequence) {
            return value.toString()
        }
        new JsonBuilder(value).toString()
    }
}
```

- [ ] **Step 4: Implement executors**

Create `src/groovy/grails/plugin/mcp/execution/McpToolExecutor.groovy`:

```groovy
package grails.plugin.mcp.execution

class McpToolExecutor {
    def authorizationService
    McpResultAdapter resultAdapter

    Map call(def tool, def ctx, Map args) {
        authorizationService.check(ctx.authentication, tool)
        validate(tool.inputFields, args ?: [:])
        resultAdapter.toolResult(tool.executor.call(ctx, args ?: [:]))
    }

    protected static void validate(Collection fields, Map values) {
        fields.each { field ->
            if (field.required && !values.containsKey(field.name)) {
                throw new IllegalArgumentException("Missing required argument ${field.name}")
            }
            if (values.containsKey(field.name) && values[field.name] != null && !matchesType(field.type, values[field.name])) {
                throw new IllegalArgumentException("Argument ${field.name} must be ${field.type}")
            }
        }
    }

    private static boolean matchesType(String type, Object value) {
        switch (type) {
            case "string":
                return value instanceof CharSequence
            case "integer":
                return value instanceof Integer || value instanceof Long || value instanceof BigInteger
            case "number":
                return value instanceof Number
            case "boolean":
                return value instanceof Boolean
            case "object":
                return value instanceof Map
            case "array":
                return value instanceof Collection || value.getClass().isArray()
            default:
                return true
        }
    }
}
```

Create `src/groovy/grails/plugin/mcp/execution/McpResourceExecutor.groovy`:

```groovy
package grails.plugin.mcp.execution

class McpResourceExecutor {
    def authorizationService
    McpResultAdapter resultAdapter

    Map read(def resource, def ctx, Map params) {
        authorizationService.check(ctx.authentication, resource)
        resultAdapter.resourceResult(resource.uri, resource.executor.call(ctx, params ?: [:]))
    }
}
```

Create `src/groovy/grails/plugin/mcp/execution/McpPromptExecutor.groovy`:

```groovy
package grails.plugin.mcp.execution

class McpPromptExecutor extends McpToolExecutor {
    Map get(def prompt, def ctx, Map args) {
        authorizationService.check(ctx.authentication, prompt)
        validate(prompt.arguments, args ?: [:])
        resultAdapter.promptResult(prompt.executor.call(ctx, args ?: [:]))
    }
}
```

- [ ] **Step 5: Run executor tests**

```bash
grails test-app unit: grails.plugin.mcp.execution.McpExecutorTests
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/groovy/grails/plugin/mcp/context src/groovy/grails/plugin/mcp/execution test/unit/grails/plugin/mcp/execution/McpExecutorTests.groovy
git commit -m "Add MCP execution context and executors"
```

## Task 8: JSON-RPC Protocol Handler

**Files:**
- Create: `src/groovy/grails/plugin/mcp/protocol/McpJsonRpcError.groovy`
- Create: `src/groovy/grails/plugin/mcp/protocol/McpJsonRpcRequest.groovy`
- Create: `src/groovy/grails/plugin/mcp/protocol/McpJsonRpcResponse.groovy`
- Create: `src/groovy/grails/plugin/mcp/protocol/McpProtocolException.groovy`
- Create: `src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy`
- Test: `test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy`

- [ ] **Step 1: Write failing protocol tests**

```groovy
package grails.plugin.mcp.protocol

import grails.plugin.mcp.config.McpConfig
import grails.plugin.mcp.definition.McpResourceDefinition
import grails.plugin.mcp.definition.McpToolDefinition
import grails.plugin.mcp.registry.McpRegistry
import groovy.json.JsonSlurper

class McpProtocolHandlerTests extends GroovyTestCase {
    void testInitializeResponse() {
        def handler = handler(new McpRegistry())

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}', null))

        assert response.id == 1
        assert response.result.protocolVersion == "2025-06-18"
        assert response.result.serverInfo.name == "grails-mcp"
        assert response.result.capabilities.tools instanceof Map
    }

    void testToolsListResponse() {
        def registry = new McpRegistry()
        registry.replaceAll([], [new McpToolDefinition(name: "customer.search", description: "Search", inputSchema: [type: "object"])], [], [])
        def handler = handler(registry)

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}', null))

        assert response.result.tools[0].name == "customer.search"
        assert response.result.tools[0].description == "Search"
    }

    void testUnsupportedMethodReturnsJsonRpcError() {
        def response = parse(handler(new McpRegistry()).handle('{"jsonrpc":"2.0","id":3,"method":"missing","params":{}}', null))

        assert response.error.code == -32601
    }

    void testResourcesReadExtractsTemplateParams() {
        def registry = new McpRegistry()
        registry.replaceAll([], [], [new McpResourceDefinition(uri: "customer://profile/{id}", authRequired: false)], [])
        def handler = handler(registry)

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":4,"method":"resources/read","params":{"uri":"customer://profile/42"}}', null))

        assert response.result.contents[0].text == "42"
    }

    private McpProtocolHandler handler(McpRegistry registry) {
        new McpProtocolHandler(
            registry: registry,
            mcpConfig: new McpConfig([:]),
            toolExecutor: new Expando(call: { tool, ctx, args -> [content: [[type: "text", text: "ok"]], isError: false] }),
            resourceExecutor: new Expando(read: { resource, ctx, params -> [contents: [[uri: resource.uri, text: params.id]]] }),
            promptExecutor: new Expando(get: { prompt, ctx, args -> [messages: []] })
        )
    }

    private Map parse(String json) {
        new JsonSlurper().parseText(json)
    }
}
```

- [ ] **Step 2: Run the protocol tests to verify they fail**

```bash
grails test-app unit: grails.plugin.mcp.protocol.McpProtocolHandlerTests
```

Expected: FAIL because protocol classes do not exist.

- [ ] **Step 3: Implement JSON-RPC support classes**

Create `src/groovy/grails/plugin/mcp/protocol/McpProtocolException.groovy`:

```groovy
package grails.plugin.mcp.protocol

class McpProtocolException extends RuntimeException {
    final int code

    McpProtocolException(int code, String message) {
        super(message)
        this.code = code
    }
}
```

Create `src/groovy/grails/plugin/mcp/protocol/McpJsonRpcError.groovy`:

```groovy
package grails.plugin.mcp.protocol

class McpJsonRpcError {
    static final int PARSE_ERROR = -32700
    static final int INVALID_REQUEST = -32600
    static final int METHOD_NOT_FOUND = -32601
    static final int INVALID_PARAMS = -32602
    static final int INTERNAL_ERROR = -32603
    static final int UNAUTHORIZED = -32001
    static final int FORBIDDEN = -32003
}
```

Create `src/groovy/grails/plugin/mcp/protocol/McpJsonRpcRequest.groovy`:

```groovy
package grails.plugin.mcp.protocol

class McpJsonRpcRequest {
    Object id
    String jsonrpc
    String method
    Map params = [:]
}
```

Create `src/groovy/grails/plugin/mcp/protocol/McpJsonRpcResponse.groovy`:

```groovy
package grails.plugin.mcp.protocol

class McpJsonRpcResponse {
    static Map success(Object id, Object result) {
        [jsonrpc: "2.0", id: id, result: result]
    }

    static Map error(Object id, int code, String message) {
        [jsonrpc: "2.0", id: id, error: [code: code, message: message]]
    }
}
```

- [ ] **Step 4: Implement `McpProtocolHandler`**

Create `src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy`:

```groovy
package grails.plugin.mcp.protocol

import groovy.json.JsonBuilder
import groovy.json.JsonSlurper

class McpProtocolHandler {
    def registry
    def mcpConfig
    def toolExecutor
    def resourceExecutor
    def promptExecutor

    String handle(String body, def ctx) {
        Object id = null
        try {
            def parsed = new JsonSlurper().parseText(body ?: "")
            if (!(parsed instanceof Map) || parsed.jsonrpc != "2.0" || !parsed.method) {
                throw new McpProtocolException(McpJsonRpcError.INVALID_REQUEST, "Invalid JSON-RPC request")
            }
            id = parsed.id
            def result = dispatch(parsed.method as String, parsed.params instanceof Map ? parsed.params : [:], ctx)
            new JsonBuilder(McpJsonRpcResponse.success(id, result)).toString()
        } catch (McpProtocolException e) {
            new JsonBuilder(McpJsonRpcResponse.error(id, e.code, e.message)).toString()
        } catch (IllegalArgumentException e) {
            new JsonBuilder(McpJsonRpcResponse.error(id, McpJsonRpcError.INVALID_PARAMS, e.message)).toString()
        } catch (SecurityException e) {
            new JsonBuilder(McpJsonRpcResponse.error(id, McpJsonRpcError.FORBIDDEN, e.message)).toString()
        } catch (Throwable e) {
            new JsonBuilder(McpJsonRpcResponse.error(id, McpJsonRpcError.INTERNAL_ERROR, "Internal MCP error")).toString()
        }
    }

    private Object dispatch(String method, Map params, def ctx) {
        switch (method) {
            case "initialize":
                return [
                    protocolVersion: mcpConfig.protocolVersion,
                    capabilities: [
                        tools: [:],
                        resources: [:],
                        prompts: [:]
                    ],
                    serverInfo: [
                        name: mcpConfig.serverName,
                        version: mcpConfig.serverVersion
                    ]
                ]
            case "tools/list":
                return [tools: registry.listTools().collect { tool ->
                    [
                        name: tool.name,
                        title: tool.title,
                        description: tool.description,
                        inputSchema: tool.inputSchema ?: [type: "object", properties: [:], required: [], additionalProperties: false]
                    ]
                }]
            case "tools/call":
                def tool = registry.getTool(params.name as String)
                if (!tool) {
                    throw new McpProtocolException(McpJsonRpcError.INVALID_PARAMS, "Unknown tool ${params.name}")
                }
                return toolExecutor.call(tool, ctx, params.arguments instanceof Map ? params.arguments : [:])
            case "resources/list":
                return [resources: registry.listResources().collect { resource ->
                    [uri: resource.uri, name: resource.name, title: resource.title, description: resource.description]
                }]
            case "resources/read":
                String uri = params.uri as String
                def resource = registry.findResource(uri)
                if (!resource) {
                    throw new McpProtocolException(McpJsonRpcError.INVALID_PARAMS, "Unknown resource ${uri}")
                }
                Map readParams = [:]
                readParams.putAll(registry.resourceParams(resource, uri))
                readParams.putAll(params)
                readParams.remove("uri")
                return resourceExecutor.read(resource, ctx, readParams)
            case "prompts/list":
                return [prompts: registry.listPrompts().collect { prompt ->
                    [
                        name: prompt.name,
                        title: prompt.title,
                        description: prompt.description,
                        arguments: prompt.arguments.collect { [name: it.name, description: it.description, required: it.required] }
                    ]
                }]
            case "prompts/get":
                def prompt = registry.getPrompt(params.name as String)
                if (!prompt) {
                    throw new McpProtocolException(McpJsonRpcError.INVALID_PARAMS, "Unknown prompt ${params.name}")
                }
                return promptExecutor.get(prompt, ctx, params.arguments instanceof Map ? params.arguments : [:])
            default:
                throw new McpProtocolException(McpJsonRpcError.METHOD_NOT_FOUND, "Method not found: ${method}")
        }
    }
}
```

- [ ] **Step 5: Run protocol tests**

```bash
grails test-app unit: grails.plugin.mcp.protocol.McpProtocolHandlerTests
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/groovy/grails/plugin/mcp/protocol test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy
git commit -m "Add MCP JSON-RPC protocol handling"
```

## Task 9: Controller Integration and Streamable HTTP Behavior

**Files:**
- Modify: `grails-app/controllers/grails/plugin/mcp/McpEndpointController.groovy`
- Test: `test/unit/grails/plugin/mcp/McpEndpointControllerTests.groovy`

- [ ] **Step 1: Write failing controller tests**

```groovy
package grails.plugin.mcp

import grails.plugin.mcp.config.McpConfig
import grails.test.mixin.TestFor

@TestFor(McpEndpointController)
class McpEndpointControllerTests extends GroovyTestCase {
    void testGetReturnsMethodNotAllowed() {
        request.method = "GET"

        controller.handle()

        assert response.status == 405
        assert response.contentAsString.contains("GET SSE stream is not enabled")
    }

    void testPostRequiresAuthentication() {
        request.method = "POST"
        request.content = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'.bytes
        controller.mcpAuthService = new Expando(
            authenticate: { req -> [authenticated: false, failureReason: "Authentication required"] },
            clear: { result -> }
        )

        controller.handle()

        assert response.status == 401
        assert response.contentAsString.contains("Authentication required")
    }

    void testPostRejectsUntrustedOrigin() {
        request.method = "POST"
        request.addHeader("Origin", "https://evil.example")
        request.content = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'.bytes
        controller.mcpConfig = new McpConfig([mcp: [security: [allowedOrigins: ["https://trusted.example"]]]])

        controller.handle()

        assert response.status == 403
        assert response.contentAsString.contains("Origin is not allowed")
    }

    void testPostDelegatesToProtocolHandler() {
        request.method = "POST"
        request.content = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'.bytes
        controller.mcpConfig = new McpConfig([:])
        controller.mcpAuthService = new Expando(
            authenticate: { req -> [authenticated: true, authentication: null, temporarySecurityContext: false] },
            clear: { result -> }
        )
        controller.mcpProtocolHandler = new Expando(handle: { body, ctx -> '{"jsonrpc":"2.0","id":1,"result":{"ok":true}}' })
        controller.grailsApplication = [mainContext: [:]]

        controller.handle()

        assert response.status == 200
        assert response.contentType == "application/json;charset=UTF-8" || response.contentType == "application/json"
        assert response.contentAsString.contains('"ok":true')
    }
}
```

- [ ] **Step 2: Run the controller test to verify it fails**

```bash
grails test-app unit: grails.plugin.mcp.McpEndpointControllerTests
```

Expected: FAIL because the controller still returns the temporary 503 response.

- [ ] **Step 3: Implement controller integration**

Replace `grails-app/controllers/grails/plugin/mcp/McpEndpointController.groovy` with:

```groovy
package grails.plugin.mcp

import grails.plugin.mcp.context.McpExecutionContext
import groovy.json.JsonBuilder
import org.springframework.security.core.context.SecurityContextHolder

class McpEndpointController {
    static allowedMethods = [handle: ["POST", "GET", "DELETE"]]

    def grailsApplication
    def mcpAuthService
    def mcpProtocolHandler
    def mcpConfig

    def handle() {
        if (request.method == "GET") {
            response.status = 405
            render(contentType: "application/json", text: new JsonBuilder([error: "GET SSE stream is not enabled"]).toString())
            return
        }

        if (request.method == "DELETE") {
            response.status = 405
            render(contentType: "application/json", text: new JsonBuilder([error: "MCP session delete is not enabled"]).toString())
            return
        }

        if (!originAllowed()) {
            response.status = 403
            render(contentType: "application/json", text: new JsonBuilder([error: "Origin is not allowed"]).toString())
            return
        }

        def authResult = null
        try {
            authResult = mcpAuthService.authenticate(request)
            if (!authResult.authenticated) {
                response.status = 401
                render(contentType: "application/json", text: new JsonBuilder([error: authResult.failureReason ?: "Authentication required"]).toString())
                return
            }

            String body = request.inputStream.text
            def ctx = new McpExecutionContext(
                request: request,
                response: response,
                session: request.getSession(false),
                authentication: authResult.authentication,
                securityContext: SecurityContextHolder.context,
                grailsApplication: grailsApplication
            )

            String json = mcpProtocolHandler.handle(body, ctx)
            response.status = 200
            render(contentType: "application/json", text: json)
        } finally {
            mcpAuthService?.clear(authResult)
        }
    }

    private boolean originAllowed() {
        String origin = request.getHeader("Origin")
        if (!origin) {
            return true
        }
        List<String> allowedOrigins = mcpConfig?.allowedOrigins ?: []
        allowedOrigins.contains(origin)
    }
}
```

- [ ] **Step 4: Run controller tests**

```bash
grails test-app unit: grails.plugin.mcp.McpEndpointControllerTests
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add grails-app/controllers/grails/plugin/mcp/McpEndpointController.groovy test/unit/grails/plugin/mcp/McpEndpointControllerTests.groovy
git commit -m "Wire MCP endpoint to auth and protocol handler"
```

## Task 10: Schema Attachment and Scanner Validation

**Files:**
- Modify: `src/groovy/grails/plugin/mcp/scan/McpScanner.groovy`
- Test: `test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy`

- [ ] **Step 1: Extend scanner test for input schema**

Append this method to `McpScannerTests`:

```groovy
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
```

- [ ] **Step 2: Run scanner tests to verify the new test fails**

```bash
grails test-app unit: grails.plugin.mcp.scan.McpScannerTests
```

Expected: FAIL because `McpScanner` does not attach `inputSchema`.

- [ ] **Step 3: Modify scanner to build schemas**

Add property to `McpScanner`:

```groovy
def jsonSchemaBuilder
```

Inside the tool parsing block, before `tools << tool`, add:

```groovy
tool.inputSchema = jsonSchemaBuilder.build(tool.inputFields)
```

Modify `GrailsMcpGrailsPlugin.groovy` bean wiring for `mcpScanner`:

```groovy
mcpScanner(McpScanner) {
    workspaceLocator = ref("mcpWorkspaceLocator")
    dslParser = ref("mcpDslParser")
    jsonSchemaBuilder = ref("mcpJsonSchemaBuilder")
    registry = ref("mcpRegistry")
    mcpConfig = ref("mcpConfig")
}
```

- [ ] **Step 4: Run scanner tests**

```bash
grails test-app unit: grails.plugin.mcp.scan.McpScannerTests
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add GrailsMcpGrailsPlugin.groovy src/groovy/grails/plugin/mcp/scan/McpScanner.groovy test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy
git commit -m "Attach JSON schemas during MCP scanning"
```

## Task 11: End-to-End Sample Workspace

**Files:**
- Create: `mcp/customer/Mcp.groovy`
- Create: `mcp/customer/tools/CustomerSearchTool.groovy`
- Create: `mcp/customer/resources/CustomerProfileResource.groovy`
- Create: `mcp/customer/prompts/CustomerSummaryPrompt.groovy`
- Create: `mcp/customer/mcp/orders/Mcp.groovy`
- Create: `mcp/customer/mcp/orders/tools/OrderSearchTool.groovy`
- Create: `README.md`

- [ ] **Step 1: Add sample MCP workspace files**

Create `mcp/customer/Mcp.groovy`:

```groovy
mcp {
    name = "customer"
    title = "Customer MCP"
    description = "Customer tools, resources, and prompts"

    auth {
        required = true
        roles = ["ROLE_USER"]
    }
}
```

Create `mcp/customer/tools/CustomerSearchTool.groovy`:

```groovy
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
        return [
            query: args.query,
            limit: args.limit ?: 10,
            user: ctx.user?.toString()
        ]
    }
}
```

Create `mcp/customer/resources/CustomerProfileResource.groovy`:

```groovy
resource {
    uri = "customer://profile/{id}"
    title = "Customer Profile"
    description = "Returns a customer profile"

    auth {
        roles = ["ROLE_USER"]
    }

    read { ctx, params ->
        return [
            id: params.id,
            type: "customer-profile"
        ]
    }
}
```

Create `mcp/customer/prompts/CustomerSummaryPrompt.groovy`:

```groovy
prompt {
    name = "customer.summary"
    title = "Customer Summary"
    description = "Builds a customer summary prompt"

    arguments {
        string "customerId", required: true
    }

    render { ctx, args ->
        return "Summarize customer ${args.customerId} for ${ctx.user ?: 'anonymous'}."
    }
}
```

Create `mcp/customer/mcp/orders/Mcp.groovy`:

```groovy
mcp {
    name = "customer.orders"
    title = "Customer Orders MCP"
    description = "Customer order operations"

    auth {
        required = true
        roles = ["ROLE_ORDER_VIEW"]
    }
}
```

Create `mcp/customer/mcp/orders/tools/OrderSearchTool.groovy`:

```groovy
tool {
    name = "customer.orders.search"
    title = "Order Search"
    description = "Search orders for a customer"

    input {
        string "customerId", required: true
    }

    execute { ctx, args ->
        return [
            customerId: args.customerId,
            orders: []
        ]
    }
}
```

- [ ] **Step 2: Add README**

Create `README.md`:

```markdown
# Grails MCP Plugin

Grails MCP Plugin adds a Streamable HTTP MCP endpoint to Grails 2.5.6 applications running on Java 8 and Tomcat 9.

## Install in a Grails App

During local development, add the plugin location to the host application's `grails-app/conf/BuildConfig.groovy`:

```groovy
grails.plugin.location.'grails-mcp' = '/absolute/path/to/grails-mcp'
```

## Create MCP Definitions

```bash
grails create-mcp customer
grails create-mcp customer/orders
grails create-mcp-tool customer CustomerSearchTool
grails create-mcp-resource customer CustomerProfileResource
grails create-mcp-prompt customer CustomerSummaryPrompt
```

## Endpoint

```text
POST /mcp
```

Supported first-version methods:

```text
initialize
tools/list
tools/call
resources/list
resources/read
prompts/list
prompts/get
```

Authentication uses an existing Spring Security session first. If no session authentication exists, the plugin accepts `Authorization: Bearer <token>` and delegates validation to the configured `mcpTokenAuthenticator` bean.
```

- [ ] **Step 3: Run full unit tests**

```bash
grails test-app unit:
```

Expected: PASS.

- [ ] **Step 4: Commit**

```bash
git add mcp README.md
git commit -m "Add sample MCP workspace and documentation"
```

## Task 12: Manual Streamable HTTP Verification

**Files:**
- No source file changes expected.

- [ ] **Step 1: Start the Grails app**

```bash
grails run-app
```

Expected: Tomcat starts and the app listens on `http://localhost:8080/grails-mcp`.

- [ ] **Step 2: Verify unauthenticated request is rejected**

```bash
curl -i \
  -H 'Accept: application/json, text/event-stream' \
  -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}' \
  http://localhost:8080/grails-mcp/mcp
```

Expected: HTTP `401` with JSON body containing `Authentication required` or `Bearer token required`.

- [ ] **Step 3: Verify initialized request with a test bearer token**

Before this step, register a test `mcpTokenAuthenticator` bean in a host app or test harness. Use an authenticated principal with `ROLE_USER` and `ROLE_ORDER_VIEW`.

```bash
curl -i \
  -H 'Accept: application/json, text/event-stream' \
  -H 'Content-Type: application/json' \
  -H 'Authorization: Bearer test-token' \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}' \
  http://localhost:8080/grails-mcp/mcp
```

Expected: HTTP `200`, `Content-Type: application/json`, and a JSON-RPC result containing `protocolVersion`, `capabilities`, and `serverInfo`.

- [ ] **Step 4: Verify tools list**

```bash
curl -s \
  -H 'Accept: application/json, text/event-stream' \
  -H 'Content-Type: application/json' \
  -H 'Authorization: Bearer test-token' \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}' \
  http://localhost:8080/grails-mcp/mcp
```

Expected: JSON includes `customer.search` and `customer.orders.search`.

- [ ] **Step 5: Verify tool call**

```bash
curl -s \
  -H 'Accept: application/json, text/event-stream' \
  -H 'Content-Type: application/json' \
  -H 'Authorization: Bearer test-token' \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"customer.search","arguments":{"query":"Ada","limit":5}}}' \
  http://localhost:8080/grails-mcp/mcp
```

Expected: JSON-RPC result contains `content`, `structuredContent.query` equals `Ada`, and `isError` is `false`.

- [ ] **Step 6: Stop the Grails app**

Stop the `grails run-app` process with `Ctrl-C`.

## Verification Checklist

- [ ] `grails test-app unit:` passes.
- [ ] `grails run-app` starts the plugin project.
- [ ] `POST /mcp` rejects unauthenticated requests.
- [ ] `POST /mcp initialize` works with session or bearer authentication.
- [ ] `tools/list` returns sample root and nested MCP tools.
- [ ] `tools/call` executes a Groovy DSL closure.
- [ ] `resources/list` and `prompts/list` return sample definitions.
- [ ] Token-authenticated requests clear temporary `SecurityContextHolder` state after completion.
- [ ] GET `/mcp` returns 405 because SSE streaming is outside first-version scope.
