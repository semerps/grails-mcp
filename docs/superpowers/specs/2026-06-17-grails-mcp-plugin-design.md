# Grails 2.5.6 MCP Plugin Design

## Goal

Build a Grails 2.5.6 plugin that turns a Grails application running on Java 8 and Tomcat 9 into a real MCP server over Streamable HTTP. The plugin must create and manage an `mcp/` workspace, let developers define MCP tools, resources, prompts, and nested MCP namespaces in Groovy, and authenticate external MCP clients through the existing Grails/Spring Security session or bearer tokens.

## Non-Goals

- Do not depend on the current Spring AI MCP Boot Starters because they target modern Spring Boot and newer Java baselines.
- Do not require a sidecar service for the first version.
- Do not add SSE transport in the first version.
- Do not replace the host application's existing authentication or authorization model.

## Constraints

- Grails version: 2.5.6.
- Java version: 1.8.
- Runtime: Tomcat 9.
- Authentication: existing Grails/Spring Security session first, bearer token fallback second.
- Transport: MCP Streamable HTTP.
- Plugin implementation must stay Grails-native and Groovy-friendly.

## Selected Approach

Use a Grails-native MCP server plugin.

The plugin exposes `/mcp` as the external Streamable HTTP endpoint. Requests pass through an authentication layer, then into a JSON-RPC MCP protocol handler. The handler dispatches supported MCP methods to a registry populated from the application's `mcp/` directory.

This approach is preferred because it preserves Java 8 compatibility, integrates directly with existing Grails services and Spring beans, and can use the current `HttpSession` and `SecurityContextHolder` without cross-process session sharing.

## High-Level Flow

```text
External MCP Client
  -> POST /mcp
  -> McpAuthFilter or McpController authentication step
  -> HttpSession or Authorization bearer token validation
  -> SecurityContextHolder populated for the request
  -> McpProtocolHandler parses JSON-RPC MCP request
  -> McpRegistry resolves tool, resource, or prompt
  -> Executor runs Groovy DSL closure with McpExecutionContext
  -> Streamable HTTP JSON-RPC response
```

## MCP Workspace Layout

When the plugin is installed, it creates this root folder if it does not exist:

```text
mcp/
```

Each direct child under `mcp/` is a root MCP namespace. Nested MCPs live under an `mcp/` folder inside their parent.

```text
mcp/
  customer/
    Mcp.groovy
    tools/
      CustomerSearchTool.groovy
    resources/
      CustomerProfileResource.groovy
    prompts/
      CustomerSummaryPrompt.groovy
    mcp/
      orders/
        Mcp.groovy
        tools/
          OrderSearchTool.groovy
        resources/
        prompts/
```

The namespace derived from this structure is:

```text
customer
customer.orders
```

This allows developers to model large MCP surfaces as smaller nested units while retaining parent-child policy inheritance.

## Developer Commands

The plugin should provide Grails scripts for common scaffolding:

```bash
grails create-mcp customer
grails create-mcp customer/orders
grails create-mcp-tool customer CustomerSearchTool
grails create-mcp-resource customer CustomerProfileResource
grails create-mcp-prompt customer CustomerSummaryPrompt
```

`create-mcp customer/orders` creates or updates:

```text
mcp/customer/mcp/orders/
  Mcp.groovy
  tools/
  resources/
  prompts/
```

The commands must not overwrite existing developer files unless an explicit force option is added later.

## MCP Metadata DSL

Each MCP folder may contain `Mcp.groovy`.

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

`Mcp.groovy` is optional. If omitted, the plugin derives the namespace and title from the folder path and inherits policy from the parent MCP.

## Tool DSL

Tool files live under `tools/`.

```groovy
tool {
    name = "customer.search"
    title = "Customer Search"
    description = "Search customers by name, email, or customer number"

    input {
        string "query", required: true, description: "Search text"
        integer "limit", required: false, defaultValue: 10
    }

    auth {
        roles = ["ROLE_USER"]
    }

    execute { ctx, args ->
        def customerService = ctx.bean("customerService")

        return customerService.searchCustomers(
            args.query,
            args.limit ?: 10
        ).collect { customer ->
            [
                id: customer.id,
                name: customer.name,
                email: customer.email
            ]
        }
    }
}
```

Tool input definitions are converted to JSON Schema for MCP `tools/list`. The executor validates required fields and basic scalar types before invoking the closure.

## Resource DSL

Resource files live under `resources/`.

```groovy
resource {
    uri = "customer://profile/{id}"
    title = "Customer Profile"
    description = "Returns customer profile by id"

    auth {
        roles = ["ROLE_USER"]
    }

    read { ctx, params ->
        def customerService = ctx.bean("customerService")
        return customerService.getProfile(params.id)
    }
}
```

The plugin lists resources through `resources/list` and resolves URI parameters for `resources/read`.

## Prompt DSL

Prompt files live under `prompts/`.

```groovy
prompt {
    name = "customer.summary"
    title = "Customer Summary"
    description = "Builds a customer summary prompt"

    arguments {
        string "customerId", required: true
    }

    render { ctx, args ->
        def customerService = ctx.bean("customerService")
        def customer = customerService.get(args.customerId)

        return """
        Summarize this customer:
        Name: ${customer.name}
        Segment: ${customer.segment}
        Risk: ${customer.riskLevel}
        """
    }
}
```

The plugin lists prompts through `prompts/list` and renders them through `prompts/get`.

## Execution Context

All executable DSL closures receive an `McpExecutionContext` as `ctx`.

```text
ctx.user
ctx.session
ctx.request
ctx.response
ctx.bean("beanName")
ctx.namespace
ctx.mcp
ctx.securityContext
```

The context is request-scoped. It must not be cached by tools, resources, prompts, or the registry.

## Authentication

The plugin supports two authentication modes.

### Session Authentication

If the request includes a valid `JSESSIONID`, the plugin uses the existing Spring Security authentication from the current request/session.

```text
JSESSIONID -> existing Spring Security context -> authenticated user
```

This is the primary path for browser-capable MCP clients or clients that can reuse an authenticated session cookie.

### Bearer Token Authentication

If no authenticated session exists, the plugin checks:

```http
Authorization: Bearer <token>
```

Token validation is delegated to a configurable Grails/Spring bean. The default plugin provides an interface but does not assume the host application's token format.

```groovy
interface McpTokenAuthenticator {
    Authentication authenticate(String token, HttpServletRequest request)
}
```

If authentication succeeds, the plugin sets `SecurityContextHolder.context.authentication` for the request. The default behavior is request-scoped authentication only. Creating or binding a persistent session from a token should be a separate configuration option.

## Authorization and Policy Inheritance

Authorization is evaluated at three levels:

```text
MCP namespace policy
  -> tool/resource/prompt policy
  -> host application service-level security
```

Parent MCP policy is inherited by child MCPs. A child MCP may add stricter requirements. By default, a child cannot weaken parent policy unless an explicit plugin setting allows policy weakening.

Example:

```text
customer requires ROLE_USER
customer.orders adds ROLE_ORDER_VIEW
```

Calling `customer.orders.search` requires both role checks to pass.

## Supported MCP Methods in Version 1

The first version targets these MCP methods:

```text
initialize
tools/list
tools/call
resources/list
resources/read
prompts/list
prompts/get
```

The protocol handler must return JSON-RPC-compatible error responses for invalid JSON, unsupported methods, missing parameters, validation failures, authorization failures, and internal execution errors.

## Runtime Components

### McpController

Owns `/mcp`, accepts Streamable HTTP requests, delegates authentication and protocol handling, and writes JSON-RPC responses.

### McpAuthService

Resolves authenticated identity from the existing session or bearer token. It is responsible for setting and clearing request-scoped `SecurityContextHolder` state when token authentication is used.

### McpProtocolHandler

Parses MCP JSON-RPC requests, validates method-level shape, dispatches to registry-backed operations, and formats success or error responses.

### McpRegistry

Stores MCP namespaces, tools, resources, prompts, schemas, auth policies, and executor closures.

### McpScanner

Scans the `mcp/` workspace, parses Groovy DSL files, builds registry entries, and reports startup errors clearly.

### McpExecutionContext

Provides request, session, authenticated user, Spring bean lookup, namespace, and active MCP metadata to executable DSL closures.

### Executors

`McpToolExecutor`, `McpResourceExecutor`, and `McpPromptExecutor` perform parameter validation, authorization checks, execution, and result conversion.

## Configuration

The plugin should expose configuration under `grails-app/conf/Config.groovy`.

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
}
```

Secure defaults are required:

- MCP endpoint is authenticated by default.
- Child policy weakening is disabled by default.
- Token authentication is request-scoped by default.
- Invalid definitions fail startup by default.

## Error Handling

The protocol layer returns JSON-RPC error objects instead of Grails HTML error pages.

Expected categories:

```text
parse error
invalid request
method not found
invalid params
unauthorized
forbidden
definition error
execution error
internal error
```

Execution errors should log server-side details and return a sanitized client response unless debug mode is explicitly enabled.

## Testing Strategy

The implementation should include focused tests for:

- Namespace resolution from nested folder paths.
- DSL parsing for MCP metadata, tools, resources, and prompts.
- JSON Schema generation from input and argument DSL.
- Session authentication path.
- Bearer token authentication path.
- SecurityContext cleanup after token-authenticated requests.
- Parent-child authorization inheritance.
- Supported MCP method responses.
- JSON-RPC error mapping.

An example Grails test application should be added or used to verify plugin installation, command scaffolding, and `/mcp` integration behavior on Tomcat-compatible servlet APIs.

## Implementation Order

1. Plugin skeleton and configuration defaults.
2. `mcp/` workspace creation and Grails create scripts.
3. DSL parser and registry model.
4. MCP scanner and nested namespace resolver.
5. Auth/session/token bridge.
6. Streamable HTTP controller and protocol handler.
7. Tool execution.
8. Resource and prompt execution.
9. Integration tests with a sample MCP workspace.

## Implementation Assumptions

- Plugin classes use `grails.plugin.mcp` as the base package.
- The current workspace is treated as the target plugin project during implementation. If an existing Grails application path is provided before implementation starts, the plan should switch to integrating the plugin there instead.
- Bearer token validation is delegated to the configured `mcpTokenAuthenticator` bean. If bearer token authentication is enabled and the bean is missing, startup fails with a clear configuration error. A host application that only wants session authentication can set `mcp.auth.allowBearerToken = false`.
