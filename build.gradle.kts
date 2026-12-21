buildscript {
    dependencies {
        classpath("dk.nuuday.smrbo.platform:openapi-client-spring-boot-starter:0.39")
    }
}

plugins {
    id("dk.nuuday.smrbo.spring.boot") version "1.156"
}

openApiClient {
    definitions.set(
        mapOf(
            "https://iris-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "iris",
            "https://shipping-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "shipping",
            "https://store-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "store",
            "https://postnord-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "postnord",
            "https://accounting-service-dev.smrbo.np-nuuazure.dk/v3/api-docs/default" to "accounting"
        )
    )
}

dependencies {
    implementation("org.springframework.kafka:spring-kafka")
    implementation("org.liquibase:liquibase-core")
    implementation("org.jsoup:jsoup:1.17.2")
    implementation("commons-beanutils:commons-beanutils:1.9.4")
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("dk.nuuday.smrbo.platform:authentication-spring-boot-starter:0.68")
    implementation("org.apache.parquet:parquet-hadoop:1.13.1")
    implementation("org.apache.hadoop:hadoop-client:3.3.6")
    implementation("com.azure:azure-storage-file-datalake")

    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.testcontainers:testcontainers:1.21.4")
    testImplementation("org.testcontainers:junit-jupiter:1.21.4")
    testImplementation("org.testcontainers:postgresql:1.21.4")
    testImplementation("org.testcontainers:kafka:1.21.4")
    testImplementation("org.testcontainers:jdbc:1.21.4")
    testImplementation("org.testcontainers:database-commons:1.21.4")
}
