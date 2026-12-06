// 관측 모듈이다 — 지표 recorder · 지표용 사건 리스너 · 게이지 스케줄러와 actuator/프로메테우스 노출 설정을 담는다. 예외로 domain-core 를 본다.
dependencies {
	implementation(project(":core-model"))
	implementation(project(":domain:domain-core"))
	implementation("org.springframework:spring-tx")
	implementation("io.micrometer:micrometer-core")
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	runtimeOnly("io.micrometer:micrometer-registry-prometheus")

	testImplementation("io.micrometer:micrometer-registry-prometheus")
}
