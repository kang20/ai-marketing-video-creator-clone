dependencies {
	api("org.springframework.data:spring-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	implementation("org.flywaydb:flyway-mysql")

	implementation(project(":core-model"))

	runtimeOnly("com.mysql:mysql-connector-j")

	testImplementation("org.springframework.boot:spring-boot-data-jpa-test")
	testImplementation(testFixtures(project(":core-model")))
	testImplementation("org.testcontainers:testcontainers-mysql")
	testRuntimeOnly("com.h2database:h2")
}
