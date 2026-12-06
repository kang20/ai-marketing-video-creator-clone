dependencies {
	implementation("org.springframework.boot:spring-boot-starter-data-redis")

	testImplementation(testFixtures(project(":core-model")))
}
