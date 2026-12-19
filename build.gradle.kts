plugins {
    java
    application
}

group = "com.codenix.reto"
version = "1.0.0"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

dependencies {
    // UD3: Controlador JDBC oficial para MySQL 8.x / 9.x
    implementation("com.mysql:mysql-connector-j:9.1.0")

    // UD4: ORM Hibernate 6 + Jakarta Persistence API (JPA 3.1)
    implementation("org.hibernate.orm:hibernate-core:6.6.4.Final")
    implementation("jakarta.persistence:jakarta.persistence-api:3.1.0")

    // Pruebas automatizadas JUnit 5 (+ H2 en modo compatibilidad MySQL solo para tests aislados CI)
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("com.h2database:h2:2.3.232")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
    testLogging {
        events("passed", "skipped", "failed")
        displayGranularity = 2
    }
}

application {
    mainClass.set("com.codenix.reto.orm.ui.MainOrm")
}

tasks.register<JavaExec>("runJdbc") {
    group = "application"
    description = "Ejecuta el Laboratorio 1 (UD3 - Conexión y consultas JDBC sobre MySQL)"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.codenix.reto.jdbc.MainJdbc")
    standardInput = System.`in`
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
}

tasks.register<JavaExec>("runOrm") {
    group = "application"
    description = "Ejecuta el Laboratorio 2 (UD4 - Persistencia CRUD y transacciones ORM con Hibernate/JPA)"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.codenix.reto.orm.ui.MainOrm")
    standardInput = System.`in`
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
}
