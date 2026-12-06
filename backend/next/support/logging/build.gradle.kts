// 환경별 logback 설정 + 그 패턴이 읽는 MDC 를 채우는 부품. 둘이 갈라지면 %X{requestId} 가 조용히 빈다.
dependencies {
	api("org.slf4j:slf4j-api")
	// OncePerRequestFilter(spring-web) 는 EnvironmentAware(spring-context) 를 물고 온다
	api("org.springframework:spring-web")
	api("org.springframework:spring-context")

	compileOnly("jakarta.servlet:jakarta.servlet-api")
	testImplementation("jakarta.servlet:jakarta.servlet-api")
}
