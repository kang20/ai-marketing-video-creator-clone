rootProject.name = "ytcreator"

// 기존 backend/settings.gradle.kts 와 독립된 빌드다. 배포는 계속 기존 빌드만 한다.
include(
	"api",
	"domain:domain-admin",
	"domain:domain-auth",
	"domain:domain-core",
	"storage:db-core",
	"storage:redis-core",
	"storage:object-core",
	"core-model",
	"support:logging",
	"support:monitoring",
)
