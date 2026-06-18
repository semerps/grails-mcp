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
