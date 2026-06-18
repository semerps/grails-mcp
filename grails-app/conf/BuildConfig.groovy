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
        build ':tomcat:7.0.55.3'
        test ':spock:0.7'
    }
}
