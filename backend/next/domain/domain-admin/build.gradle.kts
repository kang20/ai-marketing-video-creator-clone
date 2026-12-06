dependencies {
	api(project(":core-model"))
	implementation(project(":storage:db-core"))

	implementation("org.springframework.boot:spring-boot-starter")

	testImplementation(testFixtures(project(":core-model")))
	testImplementation(project(":domain:domain-auth"))
	testRuntimeOnly(project(":support:logging"))
	testRuntimeOnly("com.h2database:h2")
}
