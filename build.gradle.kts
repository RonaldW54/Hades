plugins {
    // Die stabilen Versionen für Kotlin 2.0
    kotlin("jvm") version "2.1.10"
    kotlin("plugin.serialization") version "2.1.10"
}

group = "com.dynamicgateway"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

// Zentrale Versionsverwaltung
val ktor_version = "3.0.0"
val exposed_version = "0.56.0"

dependencies {
    dependencies {
        // 1. Netty auf die sichere Version zwingen (Fix für MadeYouReset DDoS)
        val nettyVersion = "4.1.124.Final"
        implementation("io.netty:netty-codec-http2:$nettyVersion")
        implementation("io.netty:netty-handler:$nettyVersion")
        implementation("io.netty:netty-codec-http:$nettyVersion")

        // 2. Logback auf die sicherste Version heben (Fix für RCE/Arbitrary Class Instantiation)
        // Wir nutzen die 1.5.x Schiene, da sie für Java 11+ optimiert ist
        implementation("ch.qos.logback:logback-classic:1.5.16")
        implementation("ch.qos.logback:logback-core:1.5.16")

        // 3. Janino-Abhängigkeit (falls vorhanden) sicherstellen oder ausschließen
        // Da wir Janino für dynamische Log-Auswertungen meist nicht brauchen:
        constraints {
            implementation("org.codehaus.janino:janino:3.1.12") {
                because("CVE-2024-12798 transitive vulnerability in Janino")
            }
        }
        // --- KTOR SERVER CORE ---
        implementation("io.ktor:ktor-server-core:$ktor_version")
        implementation("io.ktor:ktor-server-netty:$ktor_version")
        implementation("io.ktor:ktor-server-sessions:$ktor_version")
        implementation("io.ktor:ktor-server-auth:$ktor_version")
        implementation("io.ktor:ktor-server-auth-jwt:$ktor_version")
        implementation("io.ktor:ktor-server-status-pages-jvm:${ktor_version}")
        // --- UI & HTML ---
        implementation("io.ktor:ktor-server-html-builder:$ktor_version")
        implementation("org.jetbrains.kotlinx:kotlinx-html-jvm:0.11.0")
        implementation("io.ktor:ktor-client-core-jvm:${ktor_version}")
        implementation("io.ktor:ktor-client-cio-jvm:${ktor_version}")

        // --- SERIALIZATION (JSON) ---
        implementation("io.ktor:ktor-serialization-kotlinx-json:$ktor_version")
        implementation("io.ktor:ktor-server-content-negotiation:$ktor_version")

        // --- DATABASE (Exposed & MariaDB) ---
        implementation("org.jetbrains.exposed:exposed-core:$exposed_version")
        implementation("org.jetbrains.exposed:exposed-jdbc:$exposed_version")
        implementation("org.jetbrains.exposed:exposed-java-time:$exposed_version")
        implementation("org.mariadb.jdbc:mariadb-java-client:3.3.2")
        implementation("com.zaxxer:HikariCP:5.1.0")

        // --- UTILITIES ---
        implementation("at.favre.lib:bcrypt:0.10.2")
        implementation("ch.qos.logback:logback-classic:1.4.14")
        implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.0")

        // --- JSON-Unterstützung für die API ---
        implementation("io.ktor:ktor-server-content-negotiation-jvm:${ktor_version}")
        implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:${ktor_version}")
    }

// Damit der Compiler weiß, welches Java er nutzen soll
    kotlin {
        jvmToolchain(17) // Oder 21, je nachdem was du installiert hast
    }
}