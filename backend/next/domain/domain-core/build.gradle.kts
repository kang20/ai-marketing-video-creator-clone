// auth 밖의 비즈니스 도메인 전부. 도메인끼리는 패키지로 나누고 B1 이 경계를 막는다.
val archunitVersion: String by project

dependencies {
	api(project(":core-model"))
	implementation(project(":domain:domain-auth"))
	implementation(project(":storage:db-core"))
	implementation(project(":storage:redis-core"))
	implementation(project(":storage:object-core"))

	implementation("org.springframework.boot:spring-boot-starter")
	implementation("org.springframework.boot:spring-boot-starter-restclient")

	testImplementation("com.tngtech.archunit:archunit-junit5:$archunitVersion")
	testImplementation(testFixtures(project(":core-model")))
	testRuntimeOnly(project(":support:logging"))
	testRuntimeOnly("com.h2database:h2")
}
