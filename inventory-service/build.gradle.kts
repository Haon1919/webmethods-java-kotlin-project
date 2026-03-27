import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("org.springframework.boot") version "3.2.3"
    id("io.spring.dependency-management") version "1.1.4"
    kotlin("jvm") version "1.9.22"
    kotlin("plugin.spring") version "1.9.22"  // Opens classes for Spring proxying
}

group = "com.example"
version = "1.0.0"

java {
    sourceCompatibility = JavaVersion.VERSION_17
}

repositories {
    mavenCentral()
}

dependencies {
    // Spring Boot starters
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // Kotlin-specific
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // Coroutines (Kotlin's async/concurrency model)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor:1.7.3")

    // Spring WebFlux for coroutine support
    implementation("org.springframework.boot:spring-boot-starter-webflux")

    // Testing — Spring Boot test slice (JUnit 5, Mockito, AssertJ, MockMvc)
    testImplementation("org.springframework.boot:spring-boot-starter-test")

    // MockK — idiomatic Kotlin mocking library (avoids Mockito's Java reflection limitations)
    testImplementation("io.mockk:mockk:1.13.9")

    // mockito-kotlin — Kotlin-friendly wrapper for Mockito (used in @WebMvcTest slices
    // where Spring's test infrastructure relies on Mockito's @MockBean)
    testImplementation("org.mockito.kotlin:mockito-kotlin:5.2.1")

    // Coroutines test utilities (runTest, TestCoroutineDispatcher, etc.)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
}

tasks.withType<KotlinCompile> {
    kotlinOptions {
        freeCompilerArgs += "-Xjsr305=strict"
        jvmTarget = "17"
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}
