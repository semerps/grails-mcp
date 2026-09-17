# Grails MCP Plugin — Kullanım ve Test Rehberi

Bu doküman, eklentinin **ne yaptığını**, **nasıl çalıştığını (mantığını)** ve **nasıl elle test edebileceğini** anlatır. Amaç: kodu okumadan eklentiyi ayağa kaldırıp `/mcp` endpoint'ine istek atarak davranışını doğrulayabilmen.

> Sürüm notu: Bu rehber **mevcut koddaki** davranışı anlatır. `docs/superpowers/plans/2026-06-18-mcp-hardening.md` planındaki sertleştirmeler henüz uygulanmadıysa, birkaç davranış farklı olur — bu noktalar metin içinde "Hardening sonrası" notuyla işaretlendi.

---

## 1. Eklenti nedir?

Grails 2.5.6 (Java 8 / Tomcat) uygulamalarına bir **MCP (Model Context Protocol) Streamable HTTP** uç noktası ekler. İletişim **JSON-RPC 2.0** üzerinden, tek bir HTTP uç noktasıyla yapılır:

```text
POST /mcp
```

Protokol sürümü: `2025-06-18`. SSE (server-sent events) **yoktur**; `GET`/`DELETE` çağrıları bilinçli olarak `405` döner.

Desteklenen JSON-RPC metotları:

```text
initialize        tools/list     tools/call
resources/list    resources/read
prompts/list      prompts/get
```

Sen MCP araçlarını (`tool`), kaynaklarını (`resource`) ve istemlerini (`prompt`) uygulamanın `mcp/` klasörüne küçük Groovy DSL dosyaları olarak yazarsın; eklenti bunları tarar, kayıt defterine (registry) alır ve `/mcp` üzerinden MCP istemcilerine sunar.

---

## 2. Mimari ve istek akışı (mantık)

Bir istek `/mcp`'ye geldiğinde sırasıyla şu adımlardan geçer:

```text
POST /mcp
  │
  ├─ 1. HTTP metodu        GET/DELETE → 405 (SSE/oturum silme kapalı)
  │
  ├─ 2. Origin kontrolü    Origin yoksa, same-origin (Origin = sunucunun Host'u)
  │                        veya allowedOrigins'te ise → geçer; aksi halde → 403
  │
  ├─ 3. Kimlik doğrulama   McpAuthService.authenticate(request)
  │      (endpoint kapısı)  başarısız → 401  + { "error": "<sebep>" }
  │
  ├─ 4. Bağlam (context)   McpExecutionContext oluşturulur
  │                        (request, session, authentication, ...)
  │
  ├─ 5. Protokol işleme    McpProtocolHandler.handle(body, ctx)
  │      JSON-RPC ayrıştır → method'a göre dispatch → executor çağır
  │                        executor içinde 6. yetkilendirme yapılır
  │
  └─ 6. Yanıt              200 + JSON-RPC sonuç/hata
         finally: geçici güvenlik bağlamı temizlenir (bearer ise)
```

**Üç ayrı yetkilendirme noktası olduğunu unutma — bu en sık karıştırılan nokta:**

| Nokta | Nerede | Neyle yönetilir | Sonuç |
|------|--------|-----------------|----------------|
| **Endpoint kimlik doğrulama** | Controller + `McpAuthService` | `mcp.security.authRequired` | Başarısızlıkta HTTP `401` |
| **Liste filtreleme** | `McpProtocolHandler` (`tools/list`, `resources/list`, `prompts/list`) → `McpAuthorizationService.isAuthorized` | İlgili `tool/resource/prompt`'un `auth { required, roles }` bloğu | Yetkisiz öğe listede **sessizce görünmez** — hata dönmez |
| **İşlem-bazlı yetkilendirme (çağrı anında)** | Her executor (`tools/call`, `resources/read`, `prompts/get`) → `McpAuthorizationService.check` | İlgili `tool/resource/prompt`'un `auth { required, roles }` bloğu | Başarısızlıkta JSON-RPC `-32003` (FORBIDDEN) |

Yani `mcp.security.authRequired = false` yapsan bile, çağırdığın **aracın kendisi** `auth { roles = ["ROLE_USER"] }` istiyorsa ve kimliğin yoksa çağrı `-32003` ile reddedilir. `initialize` hâlâ hiçbir yetkilendirmeye girmez ve zaten herhangi bir katalog döndürmez. `tools/list`, `resources/list`, `prompts/list` ise kayıt defterini okur ama **artık çağıranın rolüne göre filtreler**: yetkisi olmayan bir tool/resource/prompt sonuç listesinde sessizce yer almaz — bu bir hata durumu değildir, sadece o öğe listeden düşer. Buna karşılık `tools/call`/`resources/read`/`prompts/get` hâlâ çağrı anında ayrıca yetkilendirme kontrolü yapar ve reddedilirse `-32003` fırlatır (bu davranış değişmedi).

> **Geçiş notu (0.2.0):** Namespace düzeyinde `auth { required = false }` yazman, o namespace'in altındaki tool/resource/prompt'ların `authRequired`'ını **otomatik olarak `false` yapmaz**. `McpOperationDefinition.authRequired` her operasyon için ayrı ayrı `true` varsayılanıyla başlar ve `roles`'un aksine namespace'ten miras alınmaz (bkz. §5.2 — namespace'ten yalnızca `roles` → `inheritedRoles` olarak devralınır, `authRequired` devralınmaz). Yani önceden namespace'te `required = false` diyerek `tools/list`'in anonim çağıranlara her şeyi göstermesine güvenen bir kurulum, 0.2.0'a geçince **boş ya da eksik bir liste** görecektir — her tool/resource/prompt'un kendi `auth { required = false }`'ını ayrıca belirtmesi gerekir. Bu, `tools/call`'ın zaten önceden beri nasıl davrandığıyla tutarlıdır; sadece artık `*/list` de aynı kurala tabi olduğu için en olası "0.2.0'a geçince dev ortamım bozuldu" sürprizi budur.

### Bileşenler

| Bileşen | Sorumluluk |
|---------|-----------|
| `McpEndpointController` | `/mcp` girişi, metot/origin/auth kontrolleri, yanıt render |
| `McpAuthService` | Endpoint kimlik doğrulama: önce Spring Security oturumu, sonra Bearer token |
| `McpAuthorizationService` | İşlem-bazlı rol kontrolü (`effectiveRoles`) |
| `McpScanner` + `McpNamespaceResolver` | `mcp/` klasörünü tarar, namespace ağacını ve operasyonları çıkarır |
| `McpDslParser` + `*Builder` | `mcp/tool/resource/prompt` DSL bloklarını tanım nesnelerine çevirir |
| `McpRegistry` | Tanımları isim/uri ile indeksler; URI şablon eşleştirmesi yapar |
| `McpProtocolHandler` | JSON-RPC ayrıştırma + metot dağıtımı (dispatch) |
| `Mcp*Executor` | Yetkilendirme + girdi doğrulama + DSL closure'ını çalıştırma |
| `McpResultAdapter` | Sonuçları MCP içerik şekline sarar |

---

## 3. Kurulum

### A) Host uygulamaya ekleyerek (gerçek senaryo)

Host Grails 2.5.6 uygulamanın `grails-app/conf/BuildConfig.groovy` dosyasına eklentinin yolunu ver:

```groovy
grails.plugin.location.'grails-mcp' = '/absolute/path/to/grails-mcp'
```

Gerçek kimlik doğrulama için host uygulamada [§6](#6-kimlik-doğrulama-ve-yetkilendirme)'daki gibi `springSecurityCore` ve/veya bir `mcpTokenAuthenticator` bean'i bulunmalıdır.

### B) Eklenti projesini doğrudan çalıştırarak (en hızlı smoke test)

Bu projenin kökünde `mcp/customer` örnek tanımları zaten var. Geliştirme sırasında eklenti projesi tek başına uygulama gibi koşar:

```bash
grails run-app
```

Uygulama tipik olarak şu adreste açılır (context path = uygulama adı):

```text
http://localhost:8080/grails-mcp/mcp
```

> Bu projede `springSecurityCore` kurulu **değildir** (sadece `provided` bağımlılık). Dolayısıyla oturum kimliği oluşmaz; varsayılan `authRequired = true` ile her istek `401` alır. Hızlı testte [§7](#7-en-hızlı-yol-authsuz-smoke-test)'deki gibi `authRequired = false` yap.

---

## 4. Yapılandırma (`Config.groovy`)

Tüm ayarlar `mcp { ... }` bloğunda tanımlanır. Hem `mcp.security.*` hem `mcp.auth.*` yolları okunur (güvenlik yolu önceliklidir).

| Anahtar | Varsayılan | Açıklama |
|---------|-----------|----------|
| `mcp.enabled` | `true` | Eklenti etkin mi; kapalıysa tarama yapılmaz |
| `mcp.endpoint` | `/mcp` | **Sabittir.** Hardening sonrası başka bir değer açılışta hata fırlatır |
| `mcp.workspace` | `mcp` | Tanımların tarandığı kök klasör. Göreli verilirse şu kökler sırayla denenir ve `<kök>/<workspace>` **mevcut olan** ilki seçilir: `base.dir` → `user.dir` (run-app'te proje kökü) → servlet `getRealPath("/")` (deploy edilmiş WAR). Böylece `grails run-app`'te (forked dahil) proje kökündeki `mcp/` ekstra ayar olmadan bulunur. Mutlak yol verilirse (`/opt/mcp` gibi) doğrudan o kullanılır. |
| `mcp.security.authRequired` | `true` | Endpoint kimlik doğrulama gerekli mi |
| `mcp.security.allowBearerToken` | `true` | Oturum yoksa `Authorization: Bearer` kabul edilsin mi |
| `mcp.security.tokenAuthenticatorBean` | `mcpTokenAuthenticator` | Bearer doğrulayan bean adı (host sağlar) |
| `mcp.security.allowTokenSessionCreation` | `false` | Token ile HTTP oturumu oluşturulsun mu |
| `mcp.security.allowChildPolicyWeakening` | `false` | Çocuk namespace, ebeveynin auth politikasını gevşetebilir mi |
| `mcp.security.allowedOrigins` | `[]` | **Ek** (cross-origin) izinli `Origin` listesi. Same-origin (Origin = sunucunun `Host`'u) **her zaman** serbesttir ve Origin'siz istekler de serbesttir; bu liste yalnızca **farklı** bir origin'e izin vermek için gerekir. UI ile sunucu aynı origin'deyse boş bırakabilirsin. |
| `mcp.scanner.failOnInvalidDefinition` | `true` | Hatalı DSL dosyasında tarama patlasın mı |
| `mcp.scanner.reloadInDevelopment` | `true` | Dev'de `mcp/**/*.groovy` değişince yeniden tara |
| `mcp.server.name` / `.version` / `.protocolVersion` | `grails-mcp` / `0.1.0` / `2025-06-18` | `initialize` yanıtındaki sunucu bilgisi |

---

## 5. MCP tanımları: klasör yapısı, namespace mantığı ve DSL

### 5.1 Klasör → namespace eşlemesi

Kök klasör `<app>/mcp`. Üst seviye klasör adı bir namespace parçasıdır. **İç içe namespace'ler bir `mcp/` ara klasörü altında yaşar:**

```text
mcp/
└── customer/                      → namespace "customer"
    ├── Mcp.groovy                 (namespace metadata; opsiyonel)
    ├── tools/CustomerSearchTool.groovy
    ├── resources/CustomerProfileResource.groovy
    ├── prompts/CustomerSummaryPrompt.groovy
    └── mcp/                       (alt namespace'ler için ara klasör)
        └── orders/                → namespace "customer.orders"
            ├── Mcp.groovy
            └── tools/OrderSearchTool.groovy
```

Kural: yoldaki **çift indeksli** parçalar (0, 2, 4...) namespace segmentidir; **tek indeksli** parçalar (1, 3...) tam olarak `mcp` olmalıdır. `customer/mcp/orders` → `customer.orders`.

Her namespace klasöründe `tools/`, `resources/`, `prompts/` alt klasörlerindeki `*.groovy` dosyaları taranır.

### 5.2 Namespace metadata — `Mcp.groovy`

```groovy
mcp {
    name = "customer"
    title = "Customer MCP"
    description = "Customer tools, resources, and prompts"

    auth {
        required = true              // bu namespace altındakiler için temel politika
        roles = ["ROLE_USER"]        // çocuklara ve operasyonlara miras kalır
    }
}
```

`Mcp.groovy` yoksa namespace `authRequired = true`, `roles = []` varsayılanıyla oluşturulur.

**Rol mirası:** Çocuk namespace, ebeveyn rollerini devralır ve kendi rolleriyle birleştirir. Operasyonlar da bulundukları namespace'in rollerini `inheritedRoles` olarak alır. Etkin roller: `effectiveRoles = (inheritedRoles + roles).unique()`.

### 5.3 Tool — `tools/*.groovy`

```groovy
tool {
    name = "customer.search"
    title = "Customer Search"
    description = "Search customers"

    input {
        string  "query", required: true, description: "Search text"
        integer "limit", required: false, defaultValue: 10
    }

    auth { roles = ["ROLE_USER"] }   // required belirtilmezse true kabul edilir

    execute { ctx, args ->
        return [query: args.query, limit: args.limit ?: 10, user: ctx.user?.toString()]
    }
}
```

`input` blok tipleri: `string`, `integer`, `number`, `bool`, `object`, `array`. Her biri `required:`, `defaultValue:`, `description:` seçeneklerini alır ve `tools/list` için JSON Schema'ya çevrilir.

**Girdi doğrulama** (`tools/call` sırasında): eksik zorunlu alan veya yanlış skaler tip → `-32602` (INVALID_PARAMS). Tip eşlemesi: `integer` → Integer/Long/BigInteger, `number` → Number, `boolean` → Boolean, `object` → Map, `array` → Collection/dizi, `string` → CharSequence.

### 5.4 Resource — `resources/*.groovy`

```groovy
resource {
    uri = "customer://profile/{id}"   // {param} şablon değişkenleri
    title = "Customer Profile"
    description = "Returns a customer profile"

    auth { roles = ["ROLE_USER"] }

    read { ctx, params ->
        return [id: params.id, type: "customer-profile"]
    }
}
```

`resources/read` çağrısında istenen URI, şablona göre eşleştirilir ve `{id}` gibi değişkenler `params`'a doldurulur (`customer://profile/42` → `params.id == "42"`).

> Hardening sonrası: Yanıttaki `contents[0].uri`, **istenen somut URI** (`customer://profile/42`) olacaktır. Mevcut kodda şablon URI'si (`customer://profile/{id}`) dönmektedir.

### 5.5 Prompt — `prompts/*.groovy`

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

### 5.6 `ctx` (yürütme bağlamı) içinde neler var?

`execute`/`read`/`render` closure'larının ilk parametresi `McpExecutionContext`'tir:

| Erişim | Anlamı |
|--------|--------|
| `ctx.user` | Kimliğin principal'i (`authentication.principal`) |
| `ctx.authentication` | Spring Security `Authentication` nesnesi |
| `ctx.request` / `ctx.response` / `ctx.session` | Servlet nesneleri |
| `ctx.bean("springBeanAdı")` | Uygulama context'inden bir bean al (servis çağırmak için) |
| `ctx.grailsApplication` | GrailsApplication |

### 5.7 İskelet (scaffold) komutları

```bash
grails create-mcp customer                 # namespace + tools/resources/prompts klasörleri
grails create-mcp customer/orders          # iç içe namespace
grails create-mcp-tool     customer CustomerSearchTool
grails create-mcp-resource customer CustomerProfileResource
grails create-mcp-prompt   customer CustomerSummaryPrompt
```

Üretilen şablonlar varsayılan olarak `ROLE_USER` ister; auth'suz test için aşağıdaki §7'ye bak.

---

## 6. Kimlik doğrulama ve yetkilendirme

### Endpoint kimlik doğrulama (`McpAuthService`)

Sıra şöyle:

1. **Mevcut Spring Security oturumu** (`SecurityContextHolder`): kimlik doğrulanmışsa kabul edilir. *(Hardening sonrası: anonim token — `AnonymousAuthenticationToken` — gerçek kullanıcı sayılmaz, reddedilir.)*
2. Oturum yok ve `authRequired = false` → anonim olarak geçilir.
3. `authRequired = true` ve `allowBearerToken = true` → `Authorization: Bearer <token>` aranır; yoksa `401 "Bearer token required"`.
4. Token, `mcpTokenAuthenticator` bean'ine doğrulatılır. Geçerli/doğrulanmış `Authentication` dönerse kabul edilir ve **istek süresince** `SecurityContextHolder`'a kurulur (sonra temizlenir). *(Hardening sonrası: anonim/doğrulanmamış sonuç → `401 "Invalid bearer token"`.)*

`mcpTokenAuthenticator` bean'i host uygulama tarafından sağlanır ve şu arayüzü uygular:

```groovy
package grails.plugin.mcp.auth

interface McpTokenAuthenticator {
    org.springframework.security.core.Authentication authenticate(String token, javax.servlet.http.HttpServletRequest request)
}
```

Örnek (host `resources.groovy`):

```groovy
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority

beans = {
    mcpTokenAuthenticator(my.app.DemoTokenAuthenticator)   // authenticate(...) içinde
    // örn: token == "secret" ise
    //   new UsernamePasswordAuthenticationToken("api-user", token, [new SimpleGrantedAuthority("ROLE_USER")])
    // değilse null döndür.
}
```

### İşlem-bazlı yetkilendirme (`McpAuthorizationService`)

Her `tools/call` / `resources/read` / `prompts/get` çağrısında:

- Operasyonun `authRequired` değeri `false` ise → izin.
- Aksi halde kimlik doğrulanmış olmalı; yoksa `SecurityException` → `-32003`.
- `effectiveRoles` (miras + kendi roller) varsa, kimliğin yetkilerinde **hepsi** bulunmalı; eksikse `-32003 "Missing role ..."`.

> Çocuk politika gevşetme: Varsayılan (`allowChildPolicyWeakening = false`) güvenli moddur. Hardening sonrası, ebeveyn `auth.required = true` ise çocuk `false` yapsa dahi etkili gereksinim korunur; gevşetmeye yalnızca bu bayrak `true` iken izin verilir.

---

## 7. En hızlı yol: auth'suz smoke test

Endpoint'i ve protokolü hızlıca doğrulamak için kimlik doğrulamayı tamamen devre dışı bırak ve auth istemeyen bir araç ekle.

**1) `grails-app/conf/Config.groovy` içinde** (geçici, sadece test):

```groovy
mcp {
    security {
        authRequired = false      // endpoint kapısını aç
    }
}
```

**2) Auth istemeyen bir demo aracı ekle:**

`mcp/demo/Mcp.groovy`
```groovy
mcp {
    name = "demo"
    auth { required = false }
}
```

`mcp/demo/tools/PingTool.groovy`
```groovy
tool {
    name = "demo.ping"
    description = "No-auth echo tool"
    input { string "msg", required: true }
    auth { required = false }
    execute { ctx, args -> [echo: args.msg] }
}
```

> Not: Bu örnekte hem namespace'in `Mcp.groovy`'si hem de `PingTool.groovy`'nin kendisi ayrı ayrı `auth { required = false }` belirtiyor — bu tesadüf değil, zorunlu. `*/list` metotları genel olarak auth'suz değildir; `demo.ping`'in hem `tools/list`'te görünmesi hem de auth'suz çağrılabilmesi, **aracın kendi** `authRequired`'ının `false` olmasından kaynaklanır (bkz. §6'daki 0.2.0 geçiş notu). `PingTool.groovy`'deki `auth { required = false }` satırını kaldırırsan `demo.ping`, varsayılan `authRequired = true`'ya döner: `tools/list` çıktısından kaybolur ve çağrılırsa `-32003` alırsın — namespace'teki `required = false` bunu tek başına engellemez.

**3) Çalıştır ve test et** (URL'deki context path'i kendi ortamına göre ayarla):

```bash
BASE=http://localhost:8080/grails-mcp/mcp

# initialize
curl -sS -X POST $BASE -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'

# araç listesi
curl -sS -X POST $BASE -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'

# auth'suz aracı çağır
curl -sS -X POST $BASE -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"demo.ping","arguments":{"msg":"selam"}}}'
```

Beklenen `tools/call` sonucu (şekil):

```json
{"jsonrpc":"2.0","id":3,"result":{
  "content":[{"type":"text","text":"{\"echo\":\"selam\"}"}],
  "structuredContent":{"echo":"selam"},
  "isError":false}}
```

---

## 8. Tam metot referansı ve örnek istekler

Aşağıdaki örnekler paketteki `customer` tanımlarını kullanır. **`tools/call`, `resources/read`, `prompts/get`** çağrıları `ROLE_USER` gerektirir; bu yüzden kimlik doğrulanmış bir oturum/bearer ile (bkz. §6) ya da operasyonların `auth` bloğunu `required = false` yaparak test et. `initialize` her zaman yetkisiz çalışır ve zaten hiçbir katalog döndürmez. `tools/list`/`resources/list`/`prompts/list` kimliksiz de çağrılabilir, ama sonuçlarını çağıranın rolüne göre filtreler — `customer` tanımları `ROLE_USER` istediğinden, kimliksiz bir çağrıda bu öğeler listede **görünmeyebilir** (hata almazsın, sadece liste boş/eksik döner).

```bash
BASE=http://localhost:8080/grails-mcp/mcp
H='-H Content-Type:application/json'
# Bearer ile:  AUTH='-H Authorization:Bearer secret'   ve curl'e $AUTH ekle
```

**initialize** — sunucu yeteneklerini ve sürümünü döndürür.
```bash
curl -sS -X POST $BASE $H -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'
```

**tools/list** — araçlar + `inputSchema`.
```bash
curl -sS -X POST $BASE $H -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'
```

**tools/call** — `params.name` + `params.arguments`.
```bash
curl -sS -X POST $BASE $H \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"customer.search","arguments":{"query":"ada","limit":5}}}'
```

**resources/list**
```bash
curl -sS -X POST $BASE $H -d '{"jsonrpc":"2.0","id":4,"method":"resources/list","params":{}}'
```

**resources/read** — `params.uri` somut URI olmalı; şablon değişkenleri otomatik çıkarılır.
```bash
curl -sS -X POST $BASE $H \
  -d '{"jsonrpc":"2.0","id":5,"method":"resources/read","params":{"uri":"customer://profile/42"}}'
```

**prompts/list**
```bash
curl -sS -X POST $BASE $H -d '{"jsonrpc":"2.0","id":6,"method":"prompts/list","params":{}}'
```

**prompts/get** — `params.name` + `params.arguments`.
```bash
curl -sS -X POST $BASE $H \
  -d '{"jsonrpc":"2.0","id":7,"method":"prompts/get","params":{"name":"customer.summary","arguments":{"customerId":"42"}}}'
```

### Hata senaryoları (doğrulanmaya değer)

| Senaryo | İstek | Beklenen kod |
|---------|-------|--------------|
| Bilinmeyen metot | `"method":"foo"` | `-32601` (METHOD_NOT_FOUND) |
| Bilinmeyen araç/kaynak/istem | geçerli metot, yanlış `name`/`uri` | `-32602` (INVALID_PARAMS) |
| Eksik/yanlış tipli girdi | `customer.search` `query` olmadan | `-32602` |
| Kimliksiz, yetki gerektiren çağrı | `customer.search` (ROLE_USER yok) | `-32003` (FORBIDDEN) |
| Bozuk JSON gövde | `'{"jsonrpc":"2.0",'` | mevcut: `-32603` · **Hardening sonrası: `-32700`** |
| Boş/yalnızca boşluk gövde | `'   '` | mevcut: `-32603`/`-32602` · **Hardening sonrası: `-32700`** |
| GET / DELETE | `-X GET $BASE` | HTTP `405` |
| Yabancı Origin | `-H 'Origin: https://evil.example'` (sunucunun Host'undan farklı ve listede yok) | HTTP `403` |

Bozuk JSON örneği:
```bash
curl -sS -X POST $BASE $H -d '{"jsonrpc":"2.0",'
```

### JSON-RPC hata kodları

| Sabit | Kod |
|-------|-----|
| PARSE_ERROR | `-32700` |
| INVALID_REQUEST | `-32600` |
| METHOD_NOT_FOUND | `-32601` |
| INVALID_PARAMS | `-32602` |
| INTERNAL_ERROR | `-32603` |
| UNAUTHORIZED | `-32001` |
| FORBIDDEN | `-32003` |

---

## 9. Birim testlerini çalıştırma

```bash
grails test-app                                            # tüm birim testleri
grails test-app unit: grails.plugin.mcp.protocol.McpProtocolHandlerTests   # tek sınıf
```

Beklenen: tüm testler `0 failed`. (Test raporu `target/test-reports/` altında.)

---

## 10. Sınırlamalar

- **SSE yok.** `GET /mcp` ve `DELETE /mcp` bilinçli olarak `405` döner; sadece `POST` desteklenir.
- **Endpoint sabit (`/mcp`).** Yerleşik Grails 2 URL mapping statiktir. Farklı bir yol gerekiyorsa host uygulama kendi `UrlMappings` girişini eklemelidir. (Hardening sonrası, `mcp.endpoint`'i `/mcp` dışında bir değere ayarlamak açılışta açık bir hatayla durur.)
- **Bearer doğrulayıcı bean'i host'tan gelir.** `allowBearerToken = true` ve oturum yokken `mcpTokenAuthenticator` bean'i tanımlı değilse Bearer'lı istek `IllegalStateException`'a yol açar.
- **Oturum kimliği için Spring Security gerekir.** Bu eklenti `springSecurityCore`'u `loadAfter` ile bekler ancak kendi başına kurmaz.
```
