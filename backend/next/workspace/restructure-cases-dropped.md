# 1.5 단계(모듈 재배치) 케이스 대조

> 2026-10-05 · 이동 전 268 → 이동 후 267 (삭제 3 · 추가 2)

## 의도적으로 빠뜨린 케이스 — 3건

modules.md "경계 검사" 표에서 삭제하기로 한 규칙이다. 모듈 의존으로 컴파일러가 막는다 — 컴파일 경로로 확인했다.

| 케이스 | 사유 |
|---|---|
| B2 도메인 모델은 JPA 를 모른다 — 알면 저장 방식이 도메인 규칙을 끌고 다닌다 | domain → db-core 가 `implementation` 이다. domain-auth 의 컴파일 경로에 `jakarta.persistence` · Hibernate 가 없다 |
| B3 api 는 storage 를 직접 참조하지 않는다 — domain 을 거친다 | api 가 db-core 를 의존하지 않는다. 이동 중 `SecurityGateTest` 의 `UserRepository` 참조가 실제로 컴파일 오류가 났다 |
| B5 core-model 은 스프링·JPA 를 모른다 — 알면 storage 가 그것을 참조할 수 없다 | core-model 의 컴파일 경로에 lombok 외 의존이 없다 |

## 문구는 그대로 두고 뜻이 바뀐 케이스 — 4건

| 케이스 | 지금 뜻 |
|---|---|
| B4 support 는 위쪽을 참조하지 않는다 — 공용 부품이 한 도메인에 묶이면 공용이 아니다 | `api.support` 는 `api.{도메인}` 을 참조하지 않는다 (`api.config` 는 허용). 모듈 support/* 는 의존이 없어 컴파일러가 막는다 |
| B6 HTTP 엔드포인트는 api 아래에만 둔다 — 다른 계층에 생기면 경계 규칙이 그 자리를 안 본다 | 컨트롤러는 `api.{도메인}.controller` 에만 둔다 |
| B1 도메인은 허용 목록에 있는 도메인만 참조한다 | domain-core 모듈의 테스트로 옮겼다 |
| 진입점이 AutoConfiguration.imports 에 등재돼 있다 — 빠지면 스캔 범위 밖에서 조용히 안 붙는다 | 진입점 하나가 아니라 db-core 의 자동 설정 둘(`CoreDataSourceAutoConfiguration` · `CoreJpaAutoConfiguration`)이 전부 등재돼 있다 — 자동 설정 강제 (가) 결정 |

## 새로 추가한 케이스

- db-core 의 설정 클래스는 전부 @AutoConfiguration 이고 imports 에 등재돼 있다 — 빠지면 컴포넌트 스캔에 기대 조용히 붙는다
- db-core 의 설정 클래스에는 @AutoConfiguration 이 붙어 있다 — 붙지 않으면 등재해도 스캔 제외가 걸리지 않는다
