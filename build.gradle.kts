plugins {
	kotlin("jvm") version "2.4.21"
	kotlin("plugin.spring") version "2.4.21"
	id("org.springframework.boot") version "4.2.1"
	id("io.spring.dependency-management") version "1.1.7"
}

val localMigrations = configurations.create("localMigrations")

group = "com.github.tetsuyakob"
version = "0.0.1-SNAPSHOT"
description = "Home-return notification API"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
	maven {
		name = "MouKaeruDbPackages"
		url = uri("https://maven.pkg.github.com/tetsuyakob/mou-kaeru-db")
		credentials {
			username = providers.gradleProperty("gpr.user").orNull
				?: providers.environmentVariable("GITHUB_ACTOR").orNull
			password = providers.gradleProperty("gpr.key").orNull
				?: providers.environmentVariable("GITHUB_TOKEN").orNull
		}
	}
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("org.springframework.boot:spring-boot-starter-jdbc")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.jetbrains.kotlin:kotlin-reflect")
	// Spring Boot 4.2.1 manages Jackson 3.1.9, which has SNYK-JAVA-TOOLSJACKSONCORE-24426172.
	implementation("tools.jackson.core:jackson-core:3.1.10")
	implementation("tools.jackson.core:jackson-databind:3.1.10")
	implementation("tools.jackson.module:jackson-module-kotlin:3.1.10")
	runtimeOnly("org.postgresql:postgresql")
	// CVE-2026-159126 affects Commons Lang versions before 3.22.0; override Spring Boot's managed 3.21.0.
	compileOnly("org.apache.commons:commons-lang3:3.22.0")
	// Zonky's embedded PostgreSQL pulls vulnerable Commons Codec 1.22.1; exclude it and pin the fixed 1.23.0.
	compileOnly("io.zonky.test:embedded-postgres:2.2.3") {
		exclude(group = "commons-codec", module = "commons-codec")
	}
	developmentOnly("org.apache.commons:commons-lang3:3.22.0")
	developmentOnly("io.zonky.test:embedded-postgres:2.2.3") {
		exclude(group = "commons-codec", module = "commons-codec")
	}
	developmentOnly("org.springframework.boot:spring-boot-starter-flyway")
	// Flyway 12.11.0 pulls vulnerable Jackson; use 13.15.0 to resolve SNYK-JAVA-TOOLSJACKSONCORE-24426172.
	developmentOnly("org.flywaydb:flyway-core:13.15.0")
	developmentOnly("org.flywaydb:flyway-database-postgresql:13.15.0")
	developmentOnly("commons-codec:commons-codec:1.23.0")
	add(localMigrations.name, "io.github.tetsuyakob:mou-kaeru-db:dev-20261228-52296133153-1")
	testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
	testImplementation("org.springframework.boot:spring-boot-starter-flyway")
	testImplementation("org.flywaydb:flyway-core:13.15.0")
	testImplementation("org.apache.commons:commons-lang3:3.22.0")
	testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
	testImplementation("io.zonky.test:embedded-postgres:2.2.3") {
		exclude(group = "commons-codec", module = "commons-codec")
	}
	testImplementation("commons-codec:commons-codec:1.23.0")
	testRuntimeOnly("org.flywaydb:flyway-database-postgresql:13.15.0")
	testRuntimeOnly("io.github.tetsuyakob:mou-kaeru-db:dev-20261228-52296133153-1")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
	classpath += localMigrations
}

kotlin {
	compilerOptions {
		freeCompilerArgs.addAll("-Xjsr305=strict", "-Xemit-jvm-type-annotations")
	}
}

tasks.withType<Test> {
	useJUnitPlatform()
	jvmArgs("-Xshare:off")
}
