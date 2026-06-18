# Grails MCP Hardening Design

## Goal

Close the review findings that can lead to incorrect authentication, misleading configuration, or MCP protocol incompatibility before the plugin is treated as release-ready.

The plugin must continue to support authenticated Grails/Spring Security sessions through `JSESSIONID` and must continue to support bearer token fallback. The hardening work narrows those paths so anonymous Spring Security authentication is not accepted as a real user and child MCP definitions cannot silently weaken parent security policy unless explicitly enabled.

## Non-Goals

- Do not remove `JSESSIONID` session authentication.
- Do not add SSE transport.
- Do not implement a fully dynamic endpoint mapping system in this pass.
- Do not change the public DSL shape unless a security fix requires it.
- Do not introduce a new authentication framework.

## Selected Approach

Apply a narrow hardening pass over the existing Grails-native architecture.

Authentication stays split into two paths: existing Spring Security session first, bearer token second. The session path will reject anonymous authentication tokens while accepting real authenticated principals. Authorization will use effective inherited policy instead of only the operation-local `authRequired` flag. Protocol behavior will be corrected where the current code already has the necessary error constants or request context.

This approach keeps the current plugin design intact, avoids broad refactors, and turns the review findings into testable behavior changes.

## Authentication Behavior

`McpAuthService` must accept a session-backed authentication only when it represents a real authenticated principal. In Spring Security terms, `Authentication.authenticated == true` is not enough because `AnonymousAuthenticationToken` can also be marked authenticated.

Required behavior:

- Existing non-anonymous authenticated session: accepted.
- Existing anonymous authentication: ignored for session acceptance and treated as unauthenticated.
- No valid session and bearer tokens enabled: use the configured `McpTokenAuthenticator`.
- Bearer authenticator returning anonymous or unauthenticated authentication: rejected.
- Bearer authenticator returning real authenticated authentication: accepted and installed temporarily in `SecurityContextHolder`.

The endpoint remains compatible with host applications where users call `/mcp` with the normal Grails `JSESSIONID` cookie.

## Policy Inheritance Behavior

Parent MCP namespaces define the minimum security policy for child tools, resources, and prompts.

With the secure default `mcp.security.allowChildPolicyWeakening = false`:

- A parent namespace with `auth.required = true` keeps child operations authenticated even if a child operation sets `auth.required = false`.
- Parent roles remain inherited and required.
- A child operation can add more roles, but cannot remove inherited roles.

With `allowChildPolicyWeakening = true`:

- A child operation may explicitly set `auth.required = false` to bypass auth for that operation.
- Existing inherited role merge behavior remains unchanged unless the operation is explicitly treated as unauthenticated by this setting.

The implementation should make effective auth requirement explicit on operation definitions so authorization can reason about inherited policy without re-reading scanner state.

## Endpoint Configuration Behavior

`mcp.endpoint` is currently present in config, but Grails 2 plugin URL mappings are static in this implementation and the plugin only registers `/mcp`.

For this hardening pass, unsupported custom endpoint configuration must stop being silent. The plugin will keep `/mcp` as the only built-in endpoint and fail fast with a clear message if `mcp.endpoint` is set to anything else.

Host applications that need a different path can add their own application `UrlMappings` override in a later documented extension. Full dynamic endpoint registration is outside this pass.

## JSON-RPC Parse Error Behavior

Invalid JSON must return JSON-RPC parse error `-32700` instead of generic internal error `-32603`.

Required behavior:

- Malformed JSON body returns `{"jsonrpc":"2.0","id":null,"error":{"code":-32700,"message":"Parse error"}}`.
- An absent, empty, or whitespace-only body is treated as a parse error `-32700`, not an internal error.
- Structurally valid JSON that is not a JSON-RPC 2.0 request still returns invalid request `-32600`.
- Unsupported method still returns method not found `-32601`.
- Execution exceptions still return internal error `-32603` without leaking server internals.

## Resource URI Behavior

`resources/read` responses must report the concrete requested resource URI, not the URI template.

Example:

```text
Request params.uri: customer://profile/42
Resource template:  customer://profile/{id}
Response contents[0].uri: customer://profile/42
```

The registry should still resolve template parameters exactly as it does today. The protocol handler should preserve the requested URI and pass it to the resource executor.

## Testing Requirements

Add focused unit coverage for each finding:

- `McpAuthServiceTests`: anonymous authentication is not accepted as a session user; anonymous bearer result is rejected.
- `McpAuthorizationServiceTests`: inherited auth requirement prevents child policy weakening by default; config can allow explicit weakening.
- `McpScannerTests`: operations receive inherited auth requirement from their namespace.
- `McpConfigTests`: non-default `mcp.endpoint` fails fast with a clear error.
- `McpProtocolHandlerTests`: malformed JSON returns `-32700`; blank body returns `-32700`; resource reads preserve requested URI.
- `McpExecutorTests`: resource executor emits the requested URI.

The full verification command remains:

```bash
grails test-app
```

Expected result: all unit tests pass with 0 failures.
