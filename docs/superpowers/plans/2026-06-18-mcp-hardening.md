# Grails MCP Hardening Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the authentication, inherited policy, endpoint configuration, JSON-RPC parse error, and resource URI findings from the MCP plugin review.

**Architecture:** Keep the current Grails-native plugin structure. Add explicit inherited auth state to operation definitions, tighten Spring Security authentication checks, preserve requested resource URIs through protocol dispatch, and make unsupported endpoint configuration fail fast instead of silently doing nothing.

**Tech Stack:** Grails 2.5.6, Groovy, Java 8 source level, Spring Security 3.2.x, JSON-RPC 2.0, MCP 2025-06-18 Streamable HTTP.

---

## Source References

- Spec: `docs/superpowers/specs/2026-06-18-mcp-hardening-design.md`
- Auth service: `src/groovy/grails/plugin/mcp/auth/McpAuthService.groovy`
- Authorization service: `src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy`
- Scanner: `src/groovy/grails/plugin/mcp/scan/McpScanner.groovy`
- Protocol handler: `src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy`
- Resource executor: `src/groovy/grails/plugin/mcp/execution/McpResourceExecutor.groovy`
- Config: `src/groovy/grails/plugin/mcp/config/McpConfig.groovy`

## File Structure

Modify the existing files only. No new production package is needed.

```text
src/groovy/grails/plugin/mcp/auth/McpAuthService.groovy
src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy
src/groovy/grails/plugin/mcp/config/McpConfig.groovy
src/groovy/grails/plugin/mcp/definition/McpDefinition.groovy
src/groovy/grails/plugin/mcp/definition/McpOperationDefinition.groovy
src/groovy/grails/plugin/mcp/execution/McpResourceExecutor.groovy
src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy
src/groovy/grails/plugin/mcp/scan/McpScanner.groovy
test/unit/grails/plugin/mcp/auth/McpAuthServiceTests.groovy
test/unit/grails/plugin/mcp/auth/McpAuthorizationServiceTests.groovy
test/unit/grails/plugin/mcp/config/McpConfigTests.groovy
test/unit/grails/plugin/mcp/execution/McpExecutorTests.groovy
test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy
test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy
README.md
```

## Task 1: Reject Anonymous Spring Security Authentication

**Files:**
- Modify: `src/groovy/grails/plugin/mcp/auth/McpAuthService.groovy`
- Test: `test/unit/grails/plugin/mcp/auth/McpAuthServiceTests.groovy`

- [ ] **Step 1: Add failing tests for anonymous session and anonymous bearer result**

Append these tests to `McpAuthServiceTests` and add the imports shown.

```groovy
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
```

```groovy
void testRejectsAnonymousSecurityContextAndFallsBackToBearerRequirement() {
    def anonymous = new AnonymousAuthenticationToken(
        "mcp",
        "anonymousUser",
        [new SimpleGrantedAuthority("ROLE_ANONYMOUS")]
    )
    SecurityContextHolder.context.authentication = anonymous

    def service = new McpAuthService(mcpConfig: new McpConfig([:]))
    def result = service.authenticate([getHeader: { String name -> null }] as javax.servlet.http.HttpServletRequest)

    assert !result.authenticated
    assert result.failureReason == "Bearer token required"
}

void testRejectsAnonymousBearerAuthentication() {
    def anonymous = new AnonymousAuthenticationToken(
        "mcp",
        "anonymousUser",
        [new SimpleGrantedAuthority("ROLE_ANONYMOUS")]
    )
    def tokenAuthenticator = [authenticate: { String token, request -> anonymous }] as McpTokenAuthenticator
    def appCtx = [containsBean: { String name -> true }, getBean: { String name -> tokenAuthenticator }]
    def grailsApplication = [mainContext: appCtx]
    def service = new McpAuthService(grailsApplication: grailsApplication, mcpConfig: new McpConfig([:]))

    def result = service.authenticate([getHeader: { String name -> name == "Authorization" ? "Bearer abc" : null }] as javax.servlet.http.HttpServletRequest)

    assert !result.authenticated
    assert result.failureReason == "Invalid bearer token"
}
```

- [ ] **Step 2: Run the focused auth tests and verify they fail**

Run:

```bash
grails test-app unit: grails.plugin.mcp.auth.McpAuthServiceTests
```

Expected: FAIL because anonymous authentication is still accepted.

- [ ] **Step 3: Implement real-authentication detection**

Modify `McpAuthService.groovy`.

```groovy
package grails.plugin.mcp.auth

import javax.servlet.http.HttpServletRequest
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder

class McpAuthService {
    def grailsApplication
    def mcpConfig

    McpAuthResult authenticate(HttpServletRequest request) {
        Authentication existing = SecurityContextHolder.context?.authentication
        if (isRealAuthentication(existing)) {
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
        if (!isRealAuthentication(tokenAuthentication)) {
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

    private static boolean isRealAuthentication(Authentication authentication) {
        authentication?.authenticated && !(authentication instanceof AnonymousAuthenticationToken)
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

- [ ] **Step 4: Run the focused auth tests and verify they pass**

Run:

```bash
grails test-app unit: grails.plugin.mcp.auth.McpAuthServiceTests
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/groovy/grails/plugin/mcp/auth/McpAuthService.groovy test/unit/grails/plugin/mcp/auth/McpAuthServiceTests.groovy
git commit -m "Harden MCP authentication against anonymous users"
```

## Task 2: Enforce Inherited Auth Policy by Default

**Files:**
- Modify: `src/groovy/grails/plugin/mcp/definition/McpDefinition.groovy`
- Modify: `src/groovy/grails/plugin/mcp/definition/McpOperationDefinition.groovy`
- Modify: `src/groovy/grails/plugin/mcp/scan/McpScanner.groovy`
- Modify: `src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy`
- Test: `test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy`
- Test: `test/unit/grails/plugin/mcp/auth/McpAuthorizationServiceTests.groovy`

- [ ] **Step 1: Add failing scanner test for inherited auth requirement**

Append this test to `McpScannerTests`.

```groovy
void testScannerAttachesInheritedAuthRequirementToOperations() {
    write("mcp/customer/Mcp.groovy", '''
mcp {
    name = "customer"
    auth {
        required = true
        roles = ["ROLE_USER"]
    }
}
''')
    write("mcp/customer/mcp/public/Mcp.groovy", '''
mcp {
    name = "customer.public"
    auth {
        required = false
    }
}
''')
    write("mcp/customer/mcp/public/tools/PublicTool.groovy", '''
tool {
    name = "customer.public"
    auth {
        required = false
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

    def tool = registry.getTool("customer.public")
    assert !tool.authRequired
    assert tool.inheritedAuthRequired
    assert tool.effectiveAuthRequired
    assert tool.effectiveRoles == ["ROLE_USER"]
}
```

- [ ] **Step 2: Add failing authorization tests for policy weakening**

Append these tests to `McpAuthorizationServiceTests`.

```groovy
void testRejectsUnauthenticatedOperationWhenParentRequiresAuthByDefault() {
    def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
    def tool = new McpToolDefinition(
        name: "customer.public",
        authRequired: false,
        inheritedAuthRequired: true,
        inheritedRoles: ["ROLE_USER"]
    )

    shouldFail(SecurityException) {
        service.check(null, tool)
    }
}

void testAllowsExplicitWeakeningWhenConfigEnablesIt() {
    def service = new McpAuthorizationService(
        mcpConfig: new McpConfig([mcp: [security: [allowChildPolicyWeakening: true]]])
    )
    def tool = new McpToolDefinition(
        name: "customer.public",
        authRequired: false,
        inheritedAuthRequired: true,
        inheritedRoles: ["ROLE_USER"]
    )

    service.check(null, tool)

    assert true
}
```

- [ ] **Step 3: Run focused tests and verify they fail**

Run:

```bash
grails test-app unit: grails.plugin.mcp.scan.McpScannerTests unit: grails.plugin.mcp.auth.McpAuthorizationServiceTests
```

Expected: FAIL because operations do not expose inherited auth requirement yet.

- [ ] **Step 4: Add effective auth requirement to namespace and operation definitions**

Modify `McpDefinition.groovy`.

```groovy
package grails.plugin.mcp.definition

class McpDefinition {
    String namespace
    String name
    String title
    String description
    boolean authRequired = true
    boolean inheritedAuthRequired = false
    List<String> roles = []
    McpDefinition parent
    File sourceFile

    boolean getEffectiveAuthRequired() {
        inheritedAuthRequired || authRequired
    }
}
```

Modify `McpOperationDefinition.groovy`.

```groovy
package grails.plugin.mcp.definition

abstract class McpOperationDefinition {
    String namespace
    String name
    String title
    String description
    boolean authRequired = true
    boolean inheritedAuthRequired = false
    List<String> roles = []
    List<String> inheritedRoles = []
    Closure executor
    File sourceFile

    List<String> getEffectiveRoles() {
        (inheritedRoles + roles).findAll { it }.unique()
    }

    boolean getEffectiveAuthRequired() {
        inheritedAuthRequired || authRequired
    }
}
```

- [ ] **Step 5: Attach inherited auth requirement during scan**

Modify the parent inheritance block in `McpScanner.groovy`.

```groovy
mcps.keySet().sort { it.count(".") }.each { String namespace ->
    McpDefinition definition = mcps[namespace]
    String parentNamespace = parentNamespace(namespace)
    if (parentNamespace && mcps[parentNamespace]) {
        definition.parent = mcps[parentNamespace]
        definition.inheritedAuthRequired = mcps[parentNamespace].effectiveAuthRequired
        definition.roles = mergeRoles(mcps[parentNamespace].roles, definition.roles)
    }
}
```

Then modify the operation setup blocks in `McpScanner.groovy`.

```groovy
List<String> inheritedRoles = mcps[namespace]?.roles ?: []
boolean inheritedAuthRequired = mcps[namespace]?.effectiveAuthRequired == true
eachGroovy(new File(dir, "tools")) { File file ->
    def tool = dslParser.parseTool(file, namespace)
    tool.inheritedRoles = inheritedRoles
    tool.inheritedAuthRequired = inheritedAuthRequired
    if (jsonSchemaBuilder) tool.inputSchema = jsonSchemaBuilder.build(tool.inputFields)
    tools << tool
}
eachGroovy(new File(dir, "resources")) { File file ->
    def resource = dslParser.parseResource(file, namespace)
    resource.inheritedRoles = inheritedRoles
    resource.inheritedAuthRequired = inheritedAuthRequired
    resources << resource
}
eachGroovy(new File(dir, "prompts")) { File file ->
    def prompt = dslParser.parsePrompt(file, namespace)
    prompt.inheritedRoles = inheritedRoles
    prompt.inheritedAuthRequired = inheritedAuthRequired
    prompts << prompt
}
```

- [ ] **Step 6: Enforce effective auth in authorization**

Modify `McpAuthorizationService.groovy`.

```groovy
package grails.plugin.mcp.auth

import org.springframework.security.core.Authentication

class McpAuthorizationService {
    def mcpConfig

    void check(Authentication authentication, def operation) {
        boolean authRequired = mcpConfig?.allowChildPolicyWeakening ? operation?.authRequired : operation?.effectiveAuthRequired
        if (!authRequired) {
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

- [ ] **Step 7: Run focused tests and verify they pass**

Run:

```bash
grails test-app unit: grails.plugin.mcp.scan.McpScannerTests unit: grails.plugin.mcp.auth.McpAuthorizationServiceTests
```

Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add src/groovy/grails/plugin/mcp/definition/McpDefinition.groovy src/groovy/grails/plugin/mcp/definition/McpOperationDefinition.groovy src/groovy/grails/plugin/mcp/scan/McpScanner.groovy src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy test/unit/grails/plugin/mcp/scan/McpScannerTests.groovy test/unit/grails/plugin/mcp/auth/McpAuthorizationServiceTests.groovy
git commit -m "Enforce inherited MCP auth policy"
```

## Task 3: Make Unsupported Custom Endpoint Configuration Explicit

**Files:**
- Modify: `src/groovy/grails/plugin/mcp/config/McpConfig.groovy`
- Modify: `test/unit/grails/plugin/mcp/config/McpConfigTests.groovy`
- Modify: `README.md`

- [ ] **Step 1: Change config test to expect fail-fast behavior**

After this change `new McpConfig(...)` validates the endpoint in its constructor, so any config map that still contains a non-`/mcp` `endpoint` will throw during construction — before any assertion runs. `testNestedMcpConfigOverridesDefaults` therefore needs two edits, not one:

1. **Delete** the config-map line `endpoint: '/custom-mcp',` (currently inside the `mcp:` map of `new McpConfig([...])`). Leaving it in makes construction throw and the whole test errors before reaching its assertions. Leave every other key in the map untouched.
2. **Replace** the assertion line `assert config.endpoint == '/custom-mcp'` with `assert config.endpoint == '/mcp'`. Leave every other assertion untouched.

These are the only two lines that change in `testNestedMcpConfigOverridesDefaults`:

```diff
-        endpoint: '/custom-mcp',
```
```diff
-        assert config.endpoint == '/custom-mcp'
+        assert config.endpoint == '/mcp'
```

Then add this dedicated fail-fast test to `McpConfigTests`.

```groovy
void testCustomEndpointFailsFastBecausePluginMappingIsStatic() {
    def error = shouldFail(IllegalArgumentException) {
        new McpConfig([mcp: [endpoint: "/custom-mcp"]])
    }

    assert error.message.contains("Custom MCP endpoint is not supported")
}
```

- [ ] **Step 2: Run focused config tests and verify they fail**

Run:

```bash
grails test-app unit: grails.plugin.mcp.config.McpConfigTests
```

Expected: `testCustomEndpointFailsFastBecausePluginMappingIsStatic` FAILS because the constructor does not validate the endpoint yet, so no `IllegalArgumentException` is thrown. `testNestedMcpConfigOverridesDefaults` already passes after the Step 1 edits.

- [ ] **Step 3: Implement endpoint validation**

Add a constructor that validates once at construction, and keep `getEndpoint()` a pure accessor so reading the value never has side effects. The fail-fast lives in `validateEndpoint()`, not in the getter.

```groovy
McpConfig(Object rawConfig) {
    this.rawConfig = rawConfig ?: [:]
    validateEndpoint()
}

String getEndpoint() {
    value('mcp.endpoint', '/mcp') as String
}

private void validateEndpoint() {
    String endpoint = getEndpoint()
    if (endpoint != '/mcp') {
        throw new IllegalArgumentException("Custom MCP endpoint is not supported by the built-in Grails 2 URL mapping; use /mcp or define an application UrlMappings override")
    }
}
```

Note: the plugin wires this via `mcpConfig(McpConfig, application.config)` in `doWithSpring`, so a host application that sets `mcp.endpoint` to anything other than `/mcp` fails fast at plugin startup with this message — which is the intended behavior.

- [ ] **Step 4: Update README endpoint text**

Replace the endpoint section in `README.md` with:

````markdown
## Endpoint

```text
POST /mcp
```

The built-in Grails 2 URL mapping exposes `/mcp`. `mcp.endpoint` must remain `/mcp` for the built-in mapping; applications that need a different path should provide their own application `UrlMappings` entry.
````

- [ ] **Step 5: Run focused config tests and verify they pass**

Run:

```bash
grails test-app unit: grails.plugin.mcp.config.McpConfigTests
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/groovy/grails/plugin/mcp/config/McpConfig.groovy test/unit/grails/plugin/mcp/config/McpConfigTests.groovy README.md
git commit -m "Clarify fixed MCP endpoint configuration"
```

## Task 4: Return JSON-RPC Parse Errors for Malformed JSON

**Files:**
- Modify: `src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy`
- Test: `test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy`

- [ ] **Step 1: Add failing malformed JSON and empty-body tests**

Append these tests to `McpProtocolHandlerTests`. An absent or whitespace-only payload is not valid JSON, so it must also surface as a parse error rather than an internal error.

```groovy
void testMalformedJsonReturnsParseError() {
    def response = parse(handler(new McpRegistry()).handle('{"jsonrpc":"2.0",', null))

    assert response.id == null
    assert response.error.code == -32700
}

void testBlankBodyReturnsParseError() {
    def response = parse(handler(new McpRegistry()).handle('   ', null))

    assert response.id == null
    assert response.error.code == -32700
}
```

- [ ] **Step 2: Run focused protocol tests and verify they fail**

Run:

```bash
grails test-app unit: grails.plugin.mcp.protocol.McpProtocolHandlerTests
```

Expected: both new tests FAIL because malformed and blank bodies currently fall through to the generic `Throwable` handler and return `-32603` (or `-32602`) instead of `-32700`.

- [ ] **Step 3: Catch `JsonException` separately and treat a blank body as a parse error**

Modify `McpProtocolHandler.groovy`.

```groovy
import groovy.json.JsonException
```

Replace the `handle` method in `McpProtocolHandler.groovy` with:

```groovy
String handle(String body, def ctx) {
    Object id = null
    try {
        if (!body?.trim()) {
            throw new JsonException("Empty request body")
        }
        def parsed = new JsonSlurper().parseText(body)
        if (!(parsed instanceof Map) || parsed.jsonrpc != "2.0" || !parsed.method) {
            throw new McpProtocolException(McpJsonRpcError.INVALID_REQUEST, "Invalid JSON-RPC request")
        }
        id = parsed.id
        def result = dispatch(parsed.method as String, parsed.params instanceof Map ? parsed.params : [:], ctx)
        new JsonBuilder(McpJsonRpcResponse.success(id, result)).toString()
    } catch (JsonException e) {
        new JsonBuilder(McpJsonRpcResponse.error(null, McpJsonRpcError.PARSE_ERROR, "Parse error")).toString()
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
```

- [ ] **Step 4: Run focused protocol tests and verify they pass**

Run:

```bash
grails test-app unit: grails.plugin.mcp.protocol.McpProtocolHandlerTests
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy
git commit -m "Return JSON-RPC parse errors for malformed MCP requests"
```

## Task 5: Preserve Requested Resource URI in Read Responses

**Files:**
- Modify: `src/groovy/grails/plugin/mcp/execution/McpResourceExecutor.groovy`
- Modify: `src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy`
- Test: `test/unit/grails/plugin/mcp/execution/McpExecutorTests.groovy`
- Test: `test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy`

- [ ] **Step 1: Update failing executor test expectation**

Change `testResourceExecutorWrapsReadResult` in `McpExecutorTests`.

```groovy
void testResourceExecutorWrapsReadResultWithRequestedUri() {
    def resource = new McpResourceDefinition(
        uri: "customer://profile/{id}",
        executor: { ctx, params -> return [id: params.id] },
        authRequired: false
    )
    def executor = new McpResourceExecutor(authorizationService: new Expando(check: { auth, op -> }), resultAdapter: new McpResultAdapter())

    def result = executor.read(resource, new McpExecutionContext(), [id: "42"], "customer://profile/42")

    assert result.contents[0].uri == "customer://profile/42"
    assert result.contents[0].mimeType == "application/json"
}
```

- [ ] **Step 2: Update failing protocol handler resource test expectation**

Update `testResourcesReadExtractsTemplateParams` and the test helper in `McpProtocolHandlerTests`.

```groovy
void testResourcesReadExtractsTemplateParamsAndPreservesRequestedUri() {
    def registry = new McpRegistry()
    registry.replaceAll([], [], [new McpResourceDefinition(uri: "customer://profile/{id}", authRequired: false)], [])
    def handler = handler(registry)

    def response = parse(handler.handle('{"jsonrpc":"2.0","id":4,"method":"resources/read","params":{"uri":"customer://profile/42"}}', null))

    assert response.result.contents[0].uri == "customer://profile/42"
    assert response.result.contents[0].text == "42"
}
```

In the `handler` helper, change the resource executor expando to accept `requestedUri`.

```groovy
resourceExecutor: new Expando(read: { resource, ctx, params, requestedUri -> [contents: [[uri: requestedUri, text: params.id]]] }),
```

- [ ] **Step 3: Run focused executor and protocol tests and verify they fail**

Run:

```bash
grails test-app unit: grails.plugin.mcp.execution.McpExecutorTests unit: grails.plugin.mcp.protocol.McpProtocolHandlerTests
```

Expected: FAIL because the executor signature and protocol call still use the template URI.

- [ ] **Step 4: Add requested URI to the resource executor**

Modify `McpResourceExecutor.groovy`.

```groovy
package grails.plugin.mcp.execution

class McpResourceExecutor {
    def authorizationService
    McpResultAdapter resultAdapter

    Map read(def resource, def ctx, Map params, String requestedUri = null) {
        authorizationService.check(ctx.authentication, resource)
        resultAdapter.resourceResult(requestedUri ?: resource.uri, resource.executor.call(ctx, params ?: [:]))
    }
}
```

- [ ] **Step 5: Pass requested URI from protocol handler**

Modify only the `resources/read` case in `McpProtocolHandler.groovy`.

```groovy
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
    return resourceExecutor.read(resource, ctx, readParams, uri)
```

- [ ] **Step 6: Run focused executor and protocol tests and verify they pass**

Run:

```bash
grails test-app unit: grails.plugin.mcp.execution.McpExecutorTests unit: grails.plugin.mcp.protocol.McpProtocolHandlerTests
```

Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add src/groovy/grails/plugin/mcp/execution/McpResourceExecutor.groovy src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy test/unit/grails/plugin/mcp/execution/McpExecutorTests.groovy test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy
git commit -m "Preserve requested MCP resource URI"
```

## Task 6: Full Regression and Documentation Check

**Files:**
- Modify: `README.md`
- Verify: all changed production and test files

- [ ] **Step 1: Run the full unit suite**

Run:

```bash
grails test-app
```

Expected: PASS with `0 failed`.

- [ ] **Step 2: Check for unsupported endpoint docs and auth wording**

Run:

```bash
rg -n "mcp.endpoint|JSESSIONID|anonymous|allowChildPolicyWeakening|Parse error|resource URI" README.md docs/superpowers/specs/2026-06-18-mcp-hardening-design.md
```

Expected: output includes fixed endpoint guidance, session auth remains supported, anonymous auth is rejected, and child policy weakening is explicit.

- [ ] **Step 3: Inspect git status**

Run:

```bash
git status --short
```

Expected: only intentional files are modified.

- [ ] **Step 4: Confirm documentation was already committed**

Run:

```bash
git status --short README.md
```

Expected: no output because README changes were committed in Task 3.
