plugins {
	id("org.asciidoctor.jvm.convert") version "4.0.4"
}

// 실행 가능한 jar 는 여기 하나뿐이다.
tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") { enabled = true }
tasks.named<Jar>("jar") { enabled = false }

val archunitVersion: String by project
val jjwtVersion: String by project

dependencies {
	implementation(project(":core-model"))
	implementation(project(":domain:domain-admin"))
	implementation(project(":domain:domain-auth"))
	implementation(project(":domain:domain-core"))
	implementation(project(":support:logging"))
	implementation(project(":support:monitoring"))

	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-security")

	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-security-test")
	// 컨트롤러 테스트 = REST Docs. 스니펫은 build/generated-snippets 에 남고 HTML 조립은 별도 단계다
	testImplementation("org.springframework.boot:spring-boot-restdocs")
	testImplementation("org.springframework.restdocs:spring-restdocs-mockmvc")
	testImplementation("com.tngtech.archunit:archunit-junit5:$archunitVersion")
	testImplementation(testFixtures(project(":core-model")))
	testImplementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
	testRuntimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
	testRuntimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")
	testRuntimeOnly("com.h2database:h2")
}

val snippetsDir = layout.buildDirectory.dir("generated-snippets")
val asciidoctorExt: Configuration by configurations.creating

dependencies {
	asciidoctorExt("org.springframework.restdocs:spring-restdocs-asciidoctor")
}

asciidoctorj {
	setVersion("3.0.0")
}

tasks.asciidoctor {
	configurations("asciidoctorExt")
	attributes(mapOf("snippets" to snippetsDir.get().asFile))
	inputs.dir(snippetsDir)
	dependsOn(tasks.test)
	setOutputDir(rootProject.file("../../docs/api"))
	baseDirFollowsSourceDir()
	sources(delegateClosureOf<org.gradle.api.tasks.util.PatternSet> {
		include("index.adoc")
	})
}
