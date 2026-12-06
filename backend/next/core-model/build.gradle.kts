// 어느 계층도 참조하지 않는 맨 아래. 스프링·JPA 에 의존하지 않는 순수 타입만 둔다.
// testFixtures — 모듈마다 시계 픽스처를 복제하지 않기 위한 자리다(현행은 TestClockConfig 가 11벌이다).
plugins {
	`java-test-fixtures`
}

dependencies {
}
