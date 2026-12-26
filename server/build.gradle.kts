import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    id("org.springframework.boot") version "4.2.1"
    id("com.netflix.dgs.codegen") version "8.9.0"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
    implementation(platform("com.netflix.graphql.dgs:graphql-dgs-platform-dependencies:12.2.0"))

    implementation("com.netflix.graphql.dgs:dgs-starter")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("tools.jackson.dataformat:jackson-dataformat-yaml")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Java types for everything in the schema, so the code doesn't compile if it no longer fits the contract.
tasks.generateJava {
    schemaPaths = mutableListOf("$projectDir/src/main/resources/schema", "$projectDir/src/main/resources/schema-next")
    packageName = "askfirst"
    javaGenerateAllConstructor = true
}

tasks.withType<Test> {
    // Also with --quiet, a test that fails says which one it is and why.
    testLogging.quiet {
        events("failed")
        exceptionFormat = TestExceptionFormat.FULL
    }
    // Keeps the log of the server and a remark of Java's out of the results.
    systemProperty("logging.level.root", "WARN")
    jvmArgs("-Xshare:off")
    // Docker shows only the last lines of a step that failed, so the reasons are kept in a file as well,
    // and the Dockerfile prints that one last.
    val reasons = layout.buildDirectory.file("why-the-tests-failed.txt").get().asFile
    doFirst { reasons.delete() }
    addTestListener(object : TestListener {
        override fun afterTest(test: TestDescriptor, result: TestResult) {
            result.exception?.let { reasons.appendText("${test.className?.substringAfterLast('.')}: ${it.message?.trim()}\n") }
        }

        // One line at the end that says how many tests ran.
        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent == null) {
                println("$name: ${result.testCount} tests, ${result.failedTestCount} failed, ${result.skippedTestCount} skipped")
            }
        }
    })
}

// The tests come in two halves. "test" needs nothing but Java and runs in every build, so an unfair
// screen can't be packaged. "databaseTest" needs PostgreSQL.
tasks.test {
    useJUnitPlatform { excludeTags("database") }
    // Shows how many screens went through the fairness check.
    testLogging.quiet { events("failed", "standard_out") }
}

tasks.register<Test>("databaseTest") {
    description = "Tests that need the database."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("database") }
}

tasks.named("jar") {
    enabled = false
}

// Fetches every library and nothing else, so that Docker can keep them in a layer of their own.
tasks.register("libraries") {
    val all = listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath", "dgsCodegen")
        .mapNotNull { configurations.findByName(it) }
    doLast { all.forEach { it.files } }
}
