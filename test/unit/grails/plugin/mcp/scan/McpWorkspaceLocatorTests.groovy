package grails.plugin.mcp.scan

import grails.plugin.mcp.config.McpConfig

class McpWorkspaceLocatorTests extends GroovyTestCase {
    String savedBaseDir

    void setUp() {
        savedBaseDir = System.getProperty("base.dir")
        System.clearProperty("base.dir")
    }

    void tearDown() {
        if (savedBaseDir != null) {
            System.setProperty("base.dir", savedBaseDir)
        } else {
            System.clearProperty("base.dir")
        }
    }

    void testAbsoluteWorkspaceIsUsedDirectly() {
        File tmp = File.createTempDir("mcp-abs", "")
        try {
            def locator = new McpWorkspaceLocator(mcpConfig: new McpConfig([mcp: [workspace: tmp.canonicalPath]]))
            assert locator.workspaceRoot() == tmp.canonicalFile
        } finally {
            tmp.deleteDir()
        }
    }

    void testUsesProjectRootWhenServletRealPathHasNoWorkspace() {
        // Forked run-app durumunu taklit eder: getRealPath -> web-app (mcp yok),
        // ama proje kökü (user.dir) altında mcp/ var. Locator proje kökünü seçmeli.
        File webApp = File.createTempDir("mcp-webapp", "")
        try {
            def servletContext = [getRealPath: { String p -> webApp.canonicalPath }] as javax.servlet.ServletContext
            def grailsApplication = [mainContext: [servletContext: servletContext]]
            def locator = new McpWorkspaceLocator(grailsApplication: grailsApplication, mcpConfig: new McpConfig([:]))

            File expected = new File(System.getProperty("user.dir"), "mcp").canonicalFile
            assert expected.isDirectory()   // önkoşul: proje kökünde mcp/ mevcut
            assert locator.workspaceRoot() == expected
        } finally {
            webApp.deleteDir()
        }
    }
}
