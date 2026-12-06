plugins {
	java
	// 버전은 기존 backend/build.gradle.kts 와 같은 라인에 묶는다 — 두 빌드가 갈라지면 이행 중 재현이 안 된다
	id("org.springframework.boot") version "4.0.6" apply false
	id("io.spring.dependency-management") version "1.1.7" apply false
}

val javaVersion: String by project

allprojects {
	group = "${property("projectGroup")}"
	version = "${property("applicationVersion")}"

	repositories {
		mavenCentral()
	}
}

subprojects {
	// java-library — 모듈이 무엇을 밖으로 내보내는지(api) 와 내부 사정(implementation) 을 가른다
	apply(plugin = "java-library")
	apply(plugin = "jacoco")
	apply(plugin = "org.springframework.boot")
	apply(plugin = "io.spring.dependency-management")

	extra["flyway.version"] = "11.20.3"

	extensions.configure<JavaPluginExtension> {
		toolchain {
			languageVersion = JavaLanguageVersion.of(javaVersion.toInt())
		}
	}

	dependencies {
		"compileOnly"("org.projectlombok:lombok")
		"annotationProcessor"("org.projectlombok:lombok")
		"testCompileOnly"("org.projectlombok:lombok")
		"testAnnotationProcessor"("org.projectlombok:lombok")
		"testImplementation"("org.springframework.boot:spring-boot-starter-test")
		"testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
	}

	// 실행 가능한 jar 는 api 하나뿐이다. 나머지는 평범한 라이브러리 jar 로 남긴다.
	tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") { enabled = false }
	tasks.named<Jar>("jar") { enabled = true }

	tasks.named<Test>("test") {
		useJUnitPlatform { excludeTags("develop") }
		testLogging { showStandardStreams = true }
		finalizedBy(tasks.named("jacocoTestReport"))
	}

	// 590개가 한 덩어리로 도는 것이 지금 문제다 — 스프링을 띄우는 것과 아닌 것을 태그로 가른다.
	// ⚠️ 새로 등록한 Test 태스크는 소스셋을 물려받지 않는다. 지정하지 않으면 0개를 돌고 조용히 통과한다.
	val testSourceSet = extensions.getByType<SourceSetContainer>().getByName("test")

	fun registerTaggedTest(name: String, configure: org.gradle.api.tasks.testing.junitplatform.JUnitPlatformOptions.() -> Unit) {
		tasks.register<Test>(name) {
			group = "verification"
			testClassesDirs = testSourceSet.output.classesDirs
			classpath = testSourceSet.runtimeClasspath
			useJUnitPlatform(configure)
		}
	}

	// 모든 Test 태스크가 test 프로필로 돈다 — application-test.yml 이 main 설정 위에 덮인다
	tasks.withType<Test>().configureEach {
		systemProperty("spring.profiles.active", "test")
	}
	registerTaggedTest("unitTest") { excludeTags("develop", "context") }
	registerTaggedTest("contextTest") { includeTags("context") }
	// 로컬에서 손으로만 돌리는 것 — CI 와 check 에서 제외된다
	registerTaggedTest("developTest") { includeTags("develop") }

	if (file("src/test/java").isDirectory) {
		configureCoverage()
	}
}

// 커버리지 게이트 — 목표 100%, 실패선 LINE 95% / BRANCH 90% (기존 빌드와 같은 수치)
fun Project.configureCoverage() {
	// 제외는 "테스트로 의미를 검증할 게 없는 것"만. 요청·응답 record 는 api/ 아래만 제외한다
	// — 통째로 *Response 를 빼면 support/response 의 ApiResponse 까지 사라진다.
	val exclusions = listOf(
		"**/*Application.class",
		"**/*Config.class",
		"**/*Configurer.class",
		// 선언만 있는 배선 진입점. 붙었는지는 StorageWiringTest 가 컨텍스트로 확인한다
		"**/*AutoConfiguration.class",
		"**/api/**/*Request.class",
		"**/api/**/*Response.class",
	)

	tasks.named<JacocoReport>("jacocoTestReport") {
		dependsOn(tasks.named("test"))
		reports {
			xml.required = true
			html.required = true
		}
		classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude(exclusions) } }))
	}

	tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
		dependsOn(tasks.named("test"))
		violationRules {
			rule {
				limit {
					counter = "LINE"
					value = "COVEREDRATIO"
					minimum = "0.95".toBigDecimal()
				}
				limit {
					counter = "BRANCH"
					value = "COVEREDRATIO"
					minimum = "0.90".toBigDecimal()
				}
			}
		}
		classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude(exclusions) } }))
	}

	tasks.named("check") { dependsOn(tasks.named("jacocoTestCoverageVerification")) }
}
