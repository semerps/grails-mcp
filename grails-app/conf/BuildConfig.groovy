grails.project.work.dir = 'target'
grails.project.target.level = 1.8
grails.project.source.level = 1.8

grails.project.dependency.resolution = {
    inherits('global') {
    }
    log 'warn'
    checksums true
    legacyResolve false

    repositories {
        inherits true
        grailsPlugins()
        grailsHome()
        mavenLocal()
        grailsCentral()
        mavenRepo 'https://repo1.maven.org/maven2/'
        mavenCentral()
    }

    dependencies {
        provided('org.springframework.security:spring-security-core:3.2.9.RELEASE') {
            transitive = false
        }
        test('org.springframework.security:spring-security-core:3.2.9.RELEASE') {
            transitive = false
        }
        test 'org.springframework:spring-expression:4.1.9.RELEASE'
        test 'org.springframework:spring-aop:4.1.9.RELEASE'
        test 'org.spockframework:spock-grails-support:0.7-groovy-1.8'
        test 'org.hamcrest:hamcrest-core:1.3'
    }

    plugins {
        build ':release:3.1.2'      // adds maven-install / maven-deploy commands
        build ':tomcat:7.0.55.3'
        test ':spock:0.7'
    }
}

// --- Maven publishing ---------------------------------------------------------
// Deploy with:  grails maven-deploy --repository=uzmar
// Install to local ~/.m2 with:  grails maven-install
// Repository ROOT only. Maven appends the groupId/artifactId/version path itself,
// so with group 'com.sem' the artifact lands at:
//   https://uzmar.tech/mvn/com/sem/grails-mcp/0.1.0/grails-mcp-0.1.0.zip
// Do NOT commit credentials here — set the env vars below (or use ~/.grails/settings.groovy).
grails.project.repos.uzmar.url      = "https://uzmar.tech/mvn/"
grails.project.repos.uzmar.username = System.getenv('UZMAR_REPO_USER')
grails.project.repos.uzmar.password = System.getenv('UZMAR_REPO_PASS')
