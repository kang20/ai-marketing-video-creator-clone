// 가입 · 로그인 · 토큰 발급·재발급·검증. 엔티티는 implementation 이라 위로 새지 않는다.
val jjwtVersion: String by project

dependencies {
	api(project(":core-model"))
	implementation(project(":storage:db-core"))

	implementation("org.springframework.boot:spring-boot-starter")
	implementation("org.springframework.boot:spring-boot-starter-restclient")
	implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
	runtimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
	runtimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")

	testImplementation(testFixtures(project(":core-model")))
	testRuntimeOnly(project(":support:logging"))
	testRuntimeOnly("com.h2database:h2")
}
