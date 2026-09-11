# Grails MCP Plugin

A Grails 2.5.6 plugin that brings **MCP (Model Context Protocol) Server** capabilities and an
agent-based architecture to legacy Grails applications. It enables seamless integration between
AI agents and existing business services through **tools**, **resources**, and extensible
**workflows** — without rewriting your application.

The plugin exposes a single **Streamable HTTP** endpoint (`POST /mcp`, JSON-RPC 2.0,
protocol version `2025-06-18`) that MCP clients can talk to. You declare what the agent can do
by dropping small Groovy DSL files into your app's `mcp/` folder; the plugin scans them, builds a
registry, and serves them over `/mcp`.

- **Group / artifact:** `com.sem:grails-mcp`
- **Version:** `0.2.0`
- **Grails:** `2.5.6 > *` · **Java:** 8 · **Container:** Tomcat
- **Source:** https://github.com/semerps/grails-mcp

---

## Features

- **MCP Streamable HTTP server** at `POST /mcp` (JSON-RPC 2.0, protocol `2025-06-18`).
- **Agent-facing tools, resources and prompts** defined as concise Groovy DSL files under `mcp/`.
- **Namespacing** with inheritance — group operations into `customer`, `customer.orders`, … with
  metadata and role policies that cascade to children.
- **Bridge to your business services** — execution closures receive an `McpExecutionContext` with
  `ctx.bean("yourService")`, the current `request`/`session` and the authenticated user, so an agent
  can drive your existing services and domain logic directly.
- **Layered security** — an endpoint authentication gate (Spring Security session *or* Bearer
  token), role-based filtering of `tools/list`/`resources/list`/`prompts/list` results, and
  per-operation role authorization enforced on `tools/call`/`resources/read`/`prompts/get`
  (`auth { roles = [...] }`).
- **Scaffolding commands** to generate namespaces, tools, resources and prompts.
- **Hot reload in development** — changes under `mcp/**/*.groovy` are re-scanned automatically.

Supported JSON-RPC methods:

```text
initialize        tools/list        tools/call
resources/list    resources/read
prompts/list      prompts/get
```

> SSE (server-sent events) is intentionally **not** supported; `GET`/`DELETE` on `/mcp` return `405`.

---

## Installation

The plugin is published to the **Uzmar Maven repository** at **https://uzmar.tech/mvn/**.

### From the published repository (recommended)

In your host application's `grails-app/conf/BuildConfig.groovy`, add the repository and declare the
plugin in the **`plugins`** block:

```groovy
grails.project.dependency.resolution = {
    repositories {
        inherits true
        grailsCentral()
        mavenCentral()

        // Uzmar Maven repository (hosts the grails-mcp plugin artifact)
        mavenRepo "https://uzmar.tech/mvn/"
    }

    plugins {
        // ...your other plugins...
        compile "com.sem:grails-mcp:0.2.0"
    }
}
```

Then resolve dependencies as usual (`grails compile` / `grails refresh-dependencies`).

For real authentication, the host app should provide Spring Security (`springSecurityCore`)
and/or an `mcpTokenAuthenticator` bean — see [Authentication & authorization](#authentication--authorization).

### Local development (plugin from source)

To work against a checkout of this plugin without publishing, point your host app at its directory:

```groovy
// grails-app/conf/BuildConfig.groovy
grails.plugin.location.'grails-mcp' = '/absolute/path/to/grails-mcp'
```

---

## Quick start

### 1. Scaffold MCP definitions

```bash
grails create-mcp customer                          # namespace + tools/resources/prompts folders
grails create-mcp customer/orders                   # nested namespace -> "customer.orders"
grails create-mcp-tool     customer CustomerSearchTool
grails create-mcp-resource customer CustomerProfileResource
grails create-mcp-prompt   customer CustomerSummaryPrompt
```

Generated templates require `ROLE_USER` by default.

### 2. Run and call the endpoint

The endpoint path includes your application's context path, e.g.:

```bash
BASE=http://localhost:8080/your-app/mcp

# initialize — returns server capabilities and version
curl -sS -X POST $BASE -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'

# list tools (with input schemas)
curl -sS -X POST $BASE -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'

# call a tool
curl -sS -X POST $BASE -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"customer.search","arguments":{"query":"ada","limit":5}}}'
```

> `tools/call`, `resources/read` and `prompts/get` are subject to per-operation authorization.
> `initialize` and the `*/list` methods are not.

---

## Defining tools, resources and prompts

Definitions live under your application's `mcp/` folder. Top-level folders are namespace segments;
**nested namespaces live under an intermediate `mcp/` folder**:

```text
mcp/
└── customer/                         -> namespace "customer"
    ├── Mcp.groovy                    (optional namespace metadata + auth policy)
    ├── tools/CustomerSearchTool.groovy
    ├── resources/CustomerProfileResource.groovy
    ├── prompts/CustomerSummaryPrompt.groovy
    └── mcp/
        └── orders/                   -> namespace "customer.orders"
            ├── Mcp.groovy
            └── tools/OrderSearchTool.groovy
```

**Namespace metadata** — `Mcp.groovy`:

```groovy
mcp {
    name = "customer"
    title = "Customer MCP"
    description = "Customer tools, resources, and prompts"

    auth {
        required = true          // base policy for everything under this namespace
        roles = ["ROLE_USER"]    // inherited by children and operations
    }
}
```

**Tool** — `tools/*.groovy`:

```groovy
tool {
    name = "customer.search"
    title = "Customer Search"
    description = "Search customers"

    input {
        string  "query", required: true, description: "Search text"
        integer "limit", required: false, defaultValue: 10
    }

    auth { roles = ["ROLE_USER"] }

    execute { ctx, args ->
        // call into your existing Grails services / domain
        def customerService = ctx.bean("customerService")
        return customerService.search(args.query, args.limit ?: 10)
    }
}
```

Input field types: `string`, `integer`, `number`, `bool`, `object`, `array` — each accepts
`required:`, `defaultValue:` and `description:`, and is rendered into JSON Schema for `tools/list`.
Missing required fields or wrong scalar types fail with `-32602` (INVALID_PARAMS).

**Resource** — `resources/*.groovy` (URI templates with `{param}` variables):

```groovy
resource {
    uri = "customer://profile/{id}"
    title = "Customer Profile"
    description = "Returns a customer profile"

    auth { roles = ["ROLE_USER"] }

    read { ctx, params ->
        return [id: params.id, type: "customer-profile"]
    }
}
```

**Prompt** — `prompts/*.groovy`:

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

### The execution context (`ctx`)

The first parameter of every `execute`/`read`/`render` closure is an `McpExecutionContext`:

| Accessor | Meaning |
|----------|---------|
| `ctx.user` | The authenticated principal (`authentication.principal`) |
| `ctx.authentication` | The Spring Security `Authentication` object |
| `ctx.request` / `ctx.response` / `ctx.session` | Servlet objects |
| `ctx.bean("springBeanName")` | Fetch any bean from the app context (call your services) |
| `ctx.grailsApplication` | The `GrailsApplication` |

---

## Configuration

All settings live under an `mcp { ... }` block in `grails-app/conf/Config.groovy`.

| Key | Default | Description |
|-----|---------|-------------|
| `mcp.enabled` | `true` | Whether the plugin is active (no scanning when disabled) |
| `mcp.endpoint` | `/mcp` | Endpoint path (fixed) |
| `mcp.workspace` | `mcp` | Root folder scanned for definitions. A `-Dmcp.workspace=...` JVM system property overrides this — use an absolute path (e.g. `/srv/app/mcp`) to point outside the WAR so it survives Tomcat redeploys |
| `mcp.security.authRequired` | `true` | Whether endpoint authentication is required |
| `mcp.security.allowBearerToken` | `true` | Accept `Authorization: Bearer` when no session exists |
| `mcp.security.tokenAuthenticatorBean` | `mcpTokenAuthenticator` | Host-provided bean that validates Bearer tokens |
| `mcp.security.allowTokenSessionCreation` | `false` | Create an HTTP session for token auth |
| `mcp.security.allowChildPolicyWeakening` | `false` | Allow a child namespace to relax its parent's auth policy |
| `mcp.security.allowedOrigins` | `[]` | **Additional** cross-origin `Origin`s allowed. Same-origin and Origin-less requests are always allowed; this list is only for permitting a *different* origin |
| `mcp.scanner.failOnInvalidDefinition` | `true` | Fail the scan on an invalid DSL file |
| `mcp.scanner.reloadInDevelopment` | `true` | Re-scan when `mcp/**/*.groovy` changes in dev |
| `mcp.server.name` / `.version` / `.protocolVersion` | `grails-mcp` / `0.1.0` / `2025-06-18` | Server info reported by `initialize` |

---

## Authentication & authorization

There are **three independent enforcement points**:

| Point | Where | Controlled by | On failure / effect |
|------|-------|---------------|------------|
| **Endpoint authentication** | Controller + `McpAuthService` | `mcp.security.authRequired` | HTTP `401` |
| **List filtering** | `McpProtocolHandler` (`tools/list`, `resources/list`, `prompts/list`) → `McpAuthorizationService.isAuthorized` | the operation's `auth { required, roles }` | An item the caller isn't authorized for is silently **omitted from the list** — no error is raised |
| **Per-operation authorization (on invocation)** | each executor (`tools/call`, `resources/read`, `prompts/get`) → `McpAuthorizationService.check` | the operation's `auth { required, roles }` | JSON-RPC `-32003` (FORBIDDEN) |

`initialize` sits outside all three — it requires no authentication and never returns a catalogue
of tools/resources/prompts, so there is nothing for it to filter or authorize.

Endpoint authentication order: an existing **Spring Security session** is tried first; if there is
none and `allowBearerToken = true`, an `Authorization: Bearer <token>` header is validated by the
host-provided `mcpTokenAuthenticator` bean (installed into the security context for the duration of
the request, then cleared).

The host application supplies the authenticator by implementing this interface and registering it as
a bean named `mcpTokenAuthenticator`:

```groovy
package grails.plugin.mcp.auth

interface McpTokenAuthenticator {
    org.springframework.security.core.Authentication authenticate(
        String token, javax.servlet.http.HttpServletRequest request)
}
```

```groovy
// host grails-app/conf/spring/resources.groovy
beans = {
    mcpTokenAuthenticator(my.app.DemoTokenAuthenticator)
}
```

Per-operation authorization: an operation with `authRequired = true` requires an authenticated user
whose authorities contain **all** of the operation's `effectiveRoles` (inherited roles + its own).
List filtering and invocation-time authorization evaluate the exact same rule — list filtering just
checks it non-throwing (`isAuthorized`) to decide what to include in `*/list` results, while
invocation enforces it (`check`) and throws `-32003` on denial.

> **Migration note (0.2.0):** a namespace-level `auth { required = false }` does **not**
> automatically make that namespace's tools/resources/prompts `authRequired = false` —
> `authRequired` defaults to `true` per operation and, unlike `roles`, is not inherited from the
> namespace. If a deployment relied on a namespace-level `required = false` to make `tools/list`
> show everything to anonymous callers, it will now see an empty or partial list after upgrading to
> 0.2.0 unless each individual tool/resource/prompt also sets `auth { required = false }` itself.
> This matches how `tools/call` already behaved — it's the most likely "upgrading to 0.2.0 broke my
> dev setup" surprise, so watch for it.

---

## Building & publishing

```bash
grails package-plugin        # build the plugin zip
grails maven-install         # install to local ~/.m2

# deploy to the Uzmar repository (credentials via env vars, never committed):
export UZMAR_REPO_USER=...   UZMAR_REPO_PASS=...
grails maven-deploy --repository=uzmar
```

With group `com.sem`, the artifact lands at:

```text
https://uzmar.tech/mvn/com/sem/grails-mcp/0.2.0/grails-mcp-0.2.0.zip
```

The repository root URL and credentials are configured in `BuildConfig.groovy` (the
`grails.project.repos.uzmar.*` properties); credentials are read from the `UZMAR_REPO_USER` /
`UZMAR_REPO_PASS` environment variables.

---

## Limitations

- **No SSE.** Only `POST /mcp` is supported; `GET`/`DELETE` return `405`.
- **Fixed endpoint (`/mcp`).** Grails 2 URL mappings are static; a different path requires the host
  app to add its own `UrlMappings` entry.
- **Bearer authenticator comes from the host.** With `allowBearerToken = true` and no session, a
  Bearer request fails if no `mcpTokenAuthenticator` bean is defined.
- **Session identity requires Spring Security.** The plugin `loadAfter`s `springSecurityCore` but
  does not install it.

---

## Documentation

A detailed usage and manual-testing guide (Turkish) is available at
[`docs/kullanim-ve-test.md`](docs/kullanim-ve-test.md) — it covers the request flow, every JSON-RPC
method with example requests, error scenarios and a no-auth smoke test.

---

## License & author

Author: **Aydın Öztürk** · aydin.ozturk@uzmar.net
