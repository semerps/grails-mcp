# MCP Liste Uçlarının Role Göre Filtrelenmesi Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `tools/list`, `resources/list`, `prompts/list` çağrılarını, çağıran kullanıcının `Authentication.authorities`'ine göre filtrelemek — bugün bu uçlar rol kontrolü yapmadan kayıtlı her tool/resource/prompt'u döküyor, yetki kontrolü sadece `tools/call`/`resources/read`/`prompts/get`'te yapılıyor.

**Architecture:** `McpAuthorizationService`'e, exception fırlatmayan bir `isAuthorized(Authentication, operation)` eklenir; hem bu hem mevcut `check()` aynı ortak `deniedReason()` mantığını paylaşır (davranış kopyalanmaz, tek yerde tutulur). `McpProtocolHandler`, `authorizationService`'i inject alır ve `tools/list`/`resources/list`/`prompts/list` case'lerinde `registry.listX().findAll { authorizationService.isAuthorized(ctx.authentication, it) }.collect { ... }` şeklinde filtreler. `tools/call`/`resources/read`/`prompts/get` davranışı ve `check()`'in fırlattığı exception/mesaj formatı değişmez.

**Tech Stack:** Grails 2.5.6 plugin (grails-mcp), Groovy, `GroovyTestCase` (`test/unit`, mevcut test stiliyle aynı).

**Spec:** `docs/superpowers/specs/2026-09-11-mcp-controller-rbac-design.md` (sem_erp reposunda) — bu plan spec'in "grails-mcp" bölümünü uygular.

## Global Constraints

- `check(Authentication, operation)`'ın dışa dönük davranışı (fırlattığı `SecurityException`, mesaj formatı `"Missing role ${missing[0]}"`, `authRequired=false`/boş rol listesi kısayolları) birebir aynı kalmalı.
- Testler mevcut dosyalardaki gibi düz `GroovyTestCase` (Spock değil).
- Grails komutları (`grails test-app`, `grails package-plugin`, `grails maven-install`) sdkman'deki yerel Grails 2.5.6 + doğru `JAVA_HOME` gerektirir (bu repoda `grailsw` yok, global `grails` komutu kullanılır).

---

### Task 1: McpAuthorizationService — isAuthorized() / deniedReason()

**Files:**
- Modify: `src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy`
- Test: `test/unit/grails/plugin/mcp/auth/McpAuthorizationServiceTests.groovy`

**Interfaces:**
- Produces: `McpAuthorizationService.isAuthorized(Authentication authentication, def operation) -> boolean` — `check()` ile aynı kuralları uygular ama exception fırlatmaz, `Task 2`'de `McpProtocolHandler` tarafından kullanılacak.

- [ ] **Step 1: Write the failing tests**

Mevcut dosyanın tamamını şu içerikle değiştir (ilk iki test aynen korunuyor, dört yeni test ekleniyor):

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

    void testIsAuthorizedTrueWhenRoleExists() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def auth = new UsernamePasswordAuthenticationToken("alice", "n/a", [new SimpleGrantedAuthority("ROLE_USER")])
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        assert service.isAuthorized(auth, tool) == true
    }

    void testIsAuthorizedFalseWhenRoleMissing() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def auth = new UsernamePasswordAuthenticationToken("alice", "n/a", [])
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        assert service.isAuthorized(auth, tool) == false
    }

    void testIsAuthorizedFalseWhenNotAuthenticated() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def tool = new McpToolDefinition(name: "customer.search", inheritedRoles: ["ROLE_USER"])

        assert service.isAuthorized(null, tool) == false
    }

    void testIsAuthorizedTrueWhenAuthNotRequired() {
        def service = new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        def tool = new McpToolDefinition(name: "customer.search", authRequired: false, inheritedRoles: ["ROLE_USER"])

        assert service.isAuthorized(null, tool) == true
    }
}
```

- [ ] **Step 2: Run tests to verify the new ones fail**

Run: `grails test-app -unit grails.plugin.mcp.auth.McpAuthorizationServiceTests`
Expected: `testIsAuthorized*` testleri `MissingMethodException: No signature of method ... isAuthorized()` ile FAIL, ilk iki test PASS.

- [ ] **Step 3: Implement isAuthorized() / deniedReason()**

`src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy`'nin tamamını şu içerikle değiştir:

```groovy
package grails.plugin.mcp.auth

import org.springframework.security.core.Authentication

class McpAuthorizationService {
    def mcpConfig

    void check(Authentication authentication, def operation) {
        String reason = deniedReason(authentication, operation)
        if (reason) {
            throw new SecurityException(reason)
        }
    }

    boolean isAuthorized(Authentication authentication, def operation) {
        !deniedReason(authentication, operation)
    }

    private static String deniedReason(Authentication authentication, def operation) {
        if (!operation?.authRequired) {
            return null
        }
        if (!authentication?.authenticated) {
            return "Authentication required"
        }

        List<String> requiredRoles = operation.effectiveRoles ?: []
        if (!requiredRoles) {
            return null
        }

        Set<String> actualRoles = authentication.authorities.collect { it.authority } as Set
        List<String> missing = requiredRoles.findAll { !actualRoles.contains(it) }
        missing ? "Missing role ${missing[0]}" : null
    }
}
```

- [ ] **Step 4: Run tests to verify all pass**

Run: `grails test-app -unit grails.plugin.mcp.auth.McpAuthorizationServiceTests`
Expected: 6/6 PASS.

- [ ] **Step 5: Commit**

```bash
git add src/groovy/grails/plugin/mcp/auth/McpAuthorizationService.groovy test/unit/grails/plugin/mcp/auth/McpAuthorizationServiceTests.groovy
git commit -m "feat(auth): add non-throwing isAuthorized() alongside check()"
```

---

### Task 2: McpProtocolHandler — filter tools/list, resources/list, prompts/list

**Files:**
- Modify: `src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy`
- Modify: `GrailsMcpGrailsPlugin.groovy` (bean wiring)
- Test: `test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy`

**Interfaces:**
- Consumes: `McpAuthorizationService.isAuthorized(Authentication, def) -> boolean` (Task 1).
- Produces: `McpProtocolHandler` artık `authorizationService` alanına sahip; `tools/list`/`resources/list`/`prompts/list` sonucu çağıran `ctx.authentication`'a göre filtrelenmiş döner.

- [ ] **Step 1: Write the failing tests**

`test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy`'nin tamamını şu içerikle değiştir — mevcut `testToolsListResponse` artık gerçek bir `ctx.authentication` ile çağrılıyor (aksi halde yeni filtre onu da eleyip testi bozar), `handler()` yardımcı metodu `authorizationService` alıyor, ve iki yeni filtre testi ekleniyor:

```groovy
package grails.plugin.mcp.protocol

import grails.plugin.mcp.auth.McpAuthorizationService
import grails.plugin.mcp.config.McpConfig
import grails.plugin.mcp.definition.McpResourceDefinition
import grails.plugin.mcp.definition.McpToolDefinition
import grails.plugin.mcp.registry.McpRegistry
import groovy.json.JsonSlurper
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority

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
        def ctx = [authentication: new UsernamePasswordAuthenticationToken("alice", "n/a", [])]

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}', ctx))

        assert response.result.tools[0].name == "customer.search"
        assert response.result.tools[0].description == "Search"
    }

    void testToolsListFiltersOutToolsMissingRole() {
        def registry = new McpRegistry()
        registry.replaceAll([], [
            new McpToolDefinition(name: "customer.search", description: "Search", inputSchema: [type: "object"], inheritedRoles: ["ROLE_ADMIN"]),
            new McpToolDefinition(name: "sem.ping", description: "Ping", inputSchema: [type: "object"])
        ], [], [])
        def handler = handler(registry)
        def ctx = [authentication: new UsernamePasswordAuthenticationToken("alice", "n/a", [new SimpleGrantedAuthority("ROLE_USER")])]

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":5,"method":"tools/list","params":{}}', ctx))

        assert response.result.tools*.name == ["sem.ping"]
    }

    void testResourcesListFiltersOutResourcesMissingRole() {
        def registry = new McpRegistry()
        registry.replaceAll([], [], [
            new McpResourceDefinition(uri: "customer://profile/{id}", name: "profile", description: "Customer profile", inheritedRoles: ["ROLE_ADMIN"]),
            new McpResourceDefinition(uri: "sem://ping", name: "ping", description: "Ping resource", authRequired: false)
        ], [])
        def handler = handler(registry)
        def ctx = [authentication: new UsernamePasswordAuthenticationToken("alice", "n/a", [new SimpleGrantedAuthority("ROLE_USER")])]

        def response = parse(handler.handle('{"jsonrpc":"2.0","id":6,"method":"resources/list","params":{}}', ctx))

        assert response.result.resources*.uri == ["sem://ping"]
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
            promptExecutor: new Expando(get: { prompt, ctx, args -> [messages: []] }),
            authorizationService: new McpAuthorizationService(mcpConfig: new McpConfig([:]))
        )
    }

    private Map parse(String json) {
        new JsonSlurper().parseText(json)
    }
}
```

- [ ] **Step 2: Run tests to verify the new/changed ones fail**

Run: `grails test-app -unit grails.plugin.mcp.protocol.McpProtocolHandlerTests`
Expected: `testToolsListResponse` `MissingPropertyException: No such property: authorizationService` ile FAIL (constructor `authorizationService` alanını henüz tanımıyor); `testToolsListFiltersOutToolsMissingRole` ve `testResourcesListFiltersOutResourcesMissingRole` aynı sebeple FAIL.

- [ ] **Step 3: Implement filtering in McpProtocolHandler + wire the bean**

`src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy` içinde `dispatch()` metodunu güncelle (sadece değişen kısımlar):

```groovy
class McpProtocolHandler {
    def registry
    def mcpConfig
    def toolExecutor
    def resourceExecutor
    def promptExecutor
    def authorizationService

    // handle(...) değişmiyor

    private Object dispatch(String method, Map params, def ctx) {
        switch (method) {
            // "initialize" değişmiyor
            case "tools/list":
                return [tools: registry.listTools()
                    .findAll { authorizationService.isAuthorized(ctx?.authentication, it) }
                    .collect { tool ->
                        [
                            name: tool.name,
                            title: tool.title,
                            description: tool.description,
                            inputSchema: tool.inputSchema ?: [type: "object", properties: [:], required: [], additionalProperties: false]
                        ]
                    }]
            // "tools/call" değişmiyor
            case "resources/list":
                return [resources: registry.listResources()
                    .findAll { authorizationService.isAuthorized(ctx?.authentication, it) }
                    .collect { resource ->
                        [uri: resource.uri, name: resource.name, title: resource.title, description: resource.description]
                    }]
            // "resources/read" değişmiyor
            case "prompts/list":
                return [prompts: registry.listPrompts()
                    .findAll { authorizationService.isAuthorized(ctx?.authentication, it) }
                    .collect { prompt ->
                        [
                            name: prompt.name,
                            title: prompt.title,
                            description: prompt.description,
                            arguments: prompt.arguments.collect { [name: it.name, description: it.description, required: it.required] }
                        ]
                    }]
            // "prompts/get" ve default değişmiyor
        }
    }
}
```

`GrailsMcpGrailsPlugin.groovy` içinde `mcpProtocolHandler` bean tanımına `authorizationService` referansı ekle (satır 67-73):

```groovy
        plannedBean('mcpProtocolHandler', 'grails.plugin.mcp.protocol.McpProtocolHandler', [
            registry: 'mcpRegistry',
            mcpConfig: 'mcpConfig',
            toolExecutor: 'mcpToolExecutor',
            resourceExecutor: 'mcpResourceExecutor',
            promptExecutor: 'mcpPromptExecutor',
            authorizationService: 'mcpAuthorizationService'
        ])
```

- [ ] **Step 4: Run tests to verify all pass**

Run: `grails test-app -unit grails.plugin.mcp.protocol.McpProtocolHandlerTests`
Expected: 6/6 PASS.

- [ ] **Step 5: Commit**

```bash
git add src/groovy/grails/plugin/mcp/protocol/McpProtocolHandler.groovy GrailsMcpGrailsPlugin.groovy test/unit/grails/plugin/mcp/protocol/McpProtocolHandlerTests.groovy
git commit -m "feat(protocol): filter tools/resources/prompts list by caller's roles"
```

---

### Task 3: Versiyon 0.2.0 + yerel kuruluma hazır hale getirme

**Files:**
- Modify: `GrailsMcpGrailsPlugin.groovy:4`

- [ ] **Step 1: Bump version**

```groovy
def version = '0.2.0'
```

(`0.1.2` → `0.2.0`: davranış değişikliği — liste uçları artık filtreleniyor, geriye dönük uyumsuz sayılabilir.)

- [ ] **Step 2: Tüm test paketini çalıştır**

Run: `grails test-app -unit`
Expected: tüm testler PASS (Task 1 ve Task 2'dekiler dahil, mevcut diğer test dosyaları etkilenmemiş olmalı).

- [ ] **Step 3: Paketle ve yerel ~/.m2'ye kur**

Run: `grails package-plugin`
Expected: `grails-mcp-0.2.0.zip` üretilir.

Run: `grails maven-install`
Expected: `com.sem:grails-mcp:0.2.0` yerel `~/.m2`'ye kurulur (sem_erp planı bu adımdan sonra çalıştırılabilir).

- [ ] **Step 4: Commit**

```bash
git add GrailsMcpGrailsPlugin.groovy
git commit -m "chore: bump version to 0.2.0 (tools/resources/prompts list now role-filtered)"
```
