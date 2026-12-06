---
name: refactor-v1
description: "동결된 이행 기록(2026-11-12) — 실행하지 않는다. \"리팩터링\" · \"이행\" 요청에도 활성화하지 않는다. 옛 Modulith 구조(backend/src)의 도메인을 backend/next 로 옮긴 절차를 /why 가 근거로 읽는 용도다. 신규 구현은 /implement."
---

# refactor-v1 — 도메인 하나를 새 구조로 옮긴다

> 🧊 **동결 (2026-11-12)** — 이행이 전 도메인에서 끝났다. 이 절차를 다시 돌리지 않는다. 신규 구현은 `/implement` 다.
> 정본이던 `backend/docs/rule/refactoring.md` 는 지웠다 — `git log --all -- backend/docs/rule/refactoring.md` 로 찾아 `git show {커밋}:{경로}` 로 읽는다.
> 지속 규칙(주석 · 시각 · 에러 코드 · 롬복 · 응답 봉투)은 code-pattern.md · test-pattern.md 로 옮겼다.

현행 `backend/src` 의 도메인 하나를 `backend/next/` 로 옮긴다. **기능을 바꾸지 않는다.** 증거는 테스트 케이스가 전부 살아 있는 것이다.

## 정본 — 먼저 읽는다

이 스킬은 규칙을 다시 적지 않는다. 어긋나면 문서가 이긴다.

| 무엇 | 정본 |
|---|---|
| 결정 · 단계와 진행 상태 · 이행 절차 · 케이스 보존 · 완료 판정 | [refactoring.md](../../../backend/docs/rule/refactoring.md) |
| 모듈 구조 · 역할 · 의존 · 경계 검사 | [modules.md](../../../backend/docs/rule/modules.md) |
| 모듈 안의 코드 패턴 — 요청 → 입력 모델 → 서비스 → 엔티티 → 도메인 모델 → 응답 | [code-pattern.md](../../../backend/docs/rule/code-pattern.md) |
| 테스트 작성 패턴 | [test-pattern.md](../../../backend/docs/rule/test-pattern.md) |
| 요구 분석서 `#### 검증` · 검증 번호 | [requirements-format.md](../../../backend/docs/rule/requirements-format.md) "검증" 절 · 예시 `requirements/subscription.md` |
| 테스트 · 커버리지 · REST Docs | [testing.md](../../../backend/docs/rule/testing.md) · [rest-docs.md](../../../backend/docs/rule/rest-docs.md) |
| 선례 | `backend/next/` 의 auth 코드 · `backend/next/workspace/auth-cases*` |

## 입력

| 입력 | 대상 |
|---|---|
| `/refactor-v1` | 단계 표에서 다음 "시작 전" 단계 — 고르기 전에 사용자에게 확인한다 |
| `/refactor-v1 {domain}` | 그 도메인 (`payment` · `subtitle` · `login` (현행 bootstrap) · `credit` · `alarm` · `subscription`) |
| `/refactor-v1 재배치` | 1.5 단계 — 모듈 재배치 |

## 절차

### 0. 사전 확인

- **backend 브랜치**인지 확인한다. 아니면 중단한다.
- 위 정본 문서를 읽는다. 특히 refactoring.md 의 단계 표를 본다.
- **앞 단계가 끝났는지** 본다. 앞 단계가 "커밋" 상태가 아니면 중단하고 사용자에게 알린다 — 미커밋 위에 쌓으면 리뷰 단위가 섞인다.
- 대상 단계의 🔶 를 확인한다(예: subtitle 은 `AggregateRootEntity` 대체). 정해지지 않았으면 **작업 전에 한 번에 묻는다.** 임의로 정하지 않는다.
- 현행 코드를 읽는다: `backend/src/main/java/kang20/ytcreator/{domain}/` 와 테스트, `backend/docs/archive/` 의 옛 정의서. 넓으면 Explore 에이전트로 나눠 읽는다.

### 1. 요구 분석서

- `/usecase {domain}` 규칙대로 `backend/docs/requirements/{domain}.md` 를 쓴다. 근거는 옛 정의서와 현행 코드다.
- 옛 정의서와 코드가 어긋나면 어느 쪽으로도 확정하지 않고 `> 🔶` 로 남긴다.
- 요구(`###`)마다 `#### 검증` 을 쓴다 — `- ({domain}-{NNN}) [성공|실패] 관찰할 결과`. 번호는 도메인마다 001 부터 기능·비기능을 한 줄로 세고, 한 번 매긴 번호는 바꾸지도 다시 쓰지도 않는다. 시험할 수 없는 규칙은 검증을 쓰지 않는다.
- 새 개념의 영문명은 사용자가 요구를 해석하며 정한다. 제안만 하고 `glossary.md` 에는 확정된 것만 쓴다. 고쳤으면 `glossary-wordbook.py` 로 단어장을 다시 만든다.
- **여기서 멈추고 사용자 확정을 받는다.** 확정 전에는 코드를 쓰지 않는다.
- 사용자는 문서 안에 `리뷰` 절로 리뷰한다. 반영은 requirements.md "사용자 리뷰 반영" 대로 하고, 리뷰 절이 남지 않을 때까지 반복한다.

### 2. 케이스 체크리스트

- refactoring.md "케이스 보존" 의 명령으로 `backend/next/workspace/{domain}-cases.txt` 를 만든다.
- 줄 수를 단계 표의 현행 케이스 수와 맞춰 본다. 다르면 이유를 보고에 적는다.

### 3. 이행

- 쓰는 순서: **core-model → db-core → domain → api**.
- modules.md 의 모듈에 쓴다 — api 는 `api`, auth 는 `domain/domain-auth`, 그 밖의 도메인은 `domain/domain-core`. 패키지는 code-pattern.md "패키지" 절이다.
- code-pattern.md 대로 쓴다 — 엔티티와 도메인 모델 두 벌, 서비스는 `UserContext`, 응답은 `XxxResponse.of`.
- refactoring.md "옮기면서 없애는 것" · "바꾸는 것" 을 적용한다.
- 요구 분석서의 `## 비기능 요구` 를 지킨다.
- 모든 `XxxEntity` 는 `BaseEntity` 를 상속하고 `@SQLRestriction(BaseEntity.ACTIVE_ONLY)` 를 붙인다.
- 엔티티에 enum 타입 필드를 두지 않는다 — 컬럼은 `String` 필드(`@Column(length = …)`), 생성자 · 변경 메서드는 enum 을 받아 `name()` 으로 넣고 getter 는 `EnumColumns.valueOf` 로 enum 을 돌려준다. `@Enumerated` · `@Convert` 금지(DB `ENUM` · CHECK 가 생긴다) → modules.md "저장 행 공통".
- B1 허용 목록(`LayerConventionTest`)은 modules.md 표와 같아야 한다. 새로 참조가 필요하면 멈추고 묻는다.
- 롬복을 쓴다 — code-pattern.md "롬복" 표대로. 손으로 쓴 생성자 주입 · getter · 로거를 남기지 않는다.
- **주석을 쓰지 않는다** — 프로덕션·테스트 모두. 설계 근거는 docs 에 둔다. 현행 코드의 주석을 옮겨 오지 않는다.

### 4. 테스트

- 체크리스트의 케이스를 덮는 테스트를 test-pattern.md 대로 쓴다. 현행 테스트를 그대로 옮기지 않는다.
- **`@DisplayName` 문구는 한 글자도 바꾸지 않는다** — 기계 대조 키다. 여러 축을 검증하던 현행 테스트는 원 문구를 대표 축에 남기고 나머지를 새 케이스로 나눈다.
- 검증을 확인하는 테스트 메서드에는 종류(서비스·엔티티·모델·리포지토리·컨트롤러·동시성 …)를 가리지 않고 `@DisplayName` 바로 위에 `@Verification("{domain}-NNN")` (여럿이면 배열)을 단다. 요구 분석서의 모든 검증이 테스트를 하나 이상 가져야 한다.
- 서비스 테스트는 서비스 하나에 클래스 하나(`{Service}Test`)다. 동시성 · 트랜잭션 경계 · 흐름 · 스케줄러 같은 보조 클래스는 따로 둔다. 공통 준비는 `ContextTest` 를 상속한 `{Domain}ServiceTestSupport` 에 둘 수 있다 — 선례 `domain/domain-core/src/test/java/kang20/ytcreator/domain/subscription/service/`.
- 주석과 `.as("…")` 를 쓰지 않는다.
- 스프링을 띄우는 테스트는 `ContextTest` 를 상속하거나 `@Tag("context")` 를 단다.
- 컨트롤러 테스트는 REST Docs 를 남긴다.

### 5. 대조

- `{domain}-cases-next.txt` 를 뽑고 `comm -23` 으로 대조한다.
- 남은 케이스마다 판단한다 — 검사 대상이 없어졌으면 `{domain}-cases-dropped.md` 에 사유와 함께 적는다. 그 밖의 이유로 빠졌으면 테스트를 쓴다.
- **구현이 어려워서 빼야 할 것 같으면 멈추고 묻는다.** 그것은 빠뜨림이 아니라 기능 변경이다.
- 요구 ↔ 테스트 대조도 함께 돈다: `python backend/next/scripts/verification-coverage.py {domain} --strict`. 테스트 없는 검증 · 어긋난 번호 · 형식 오류가 0 이어야 한다. 검증 절 없는 요구는 시험할 수 없는 규칙인지 확인한다.

### 6. 검증

```bash
cd backend/next && ./gradlew check
python backend/next/scripts/verification-coverage.py {domain} --strict
```

- 초록이 아니면 고치고 다시 돈다. 실패를 숨기려고 테스트를 지우거나 단언을 약하게 하지 않는다.
- 커버리지 게이트 실패는 테스트를 더해 푼다. 제외 목록을 늘리려면 사용자에게 묻는다.
- `git status` 로 `backend/src` · 배포 트리거 경로를 건드리지 않았는지 확인한다.

### 7. 보고 — 여기서 멈춘다

- 바꾼 파일 범위, 케이스 수(현행 → 새 구조), 빠뜨린 케이스와 사유, 남은 🔶 를 보고한다.
- 대조 스크립트의 수를 보고한다 — 검증 수 · 테스트 없는 검증 · 어긋난 번호 · 형식 오류 · 검증 절 없는 요구.
- refactoring.md 단계 표의 상태를 "구현 완료 · 리뷰 대기 · 미커밋" 으로 고친다.
- 개념도(`requirements/개념도.html`)는 개발자가 갱신한다고 알린다. 스킬은 고치지 않는다.
- **커밋하지 않는다.** 사용자 리뷰를 통과하면 사용자 요청으로 `/git-commit` 한다. 커밋 뒤 단계 표를 "커밋" 으로 고친다.

## 1.5 단계 — 모듈 재배치

도메인 이행이 아니라 구조 이동이다. 케이스가 하나도 빠지지 않아야 한다.

- `settings.gradle.kts` 와 모듈 디렉토리를 modules.md 구조로 바꾼다 — `api` · `domain/domain-auth` · `domain/domain-core` · `storage/db-core` · `core-model` · `support/*`.
- 의존을 modules.md 대로 건다. domain → db-core 는 `implementation`, api 는 db-core 를 의존하지 않는다.
- 설정 클래스와 `{모듈}.yml` 을 각 모듈로 옮긴다.
- 패키지를 code-pattern.md "패키지" 절로 옮긴다 — `api.{domain}.{controller,dto}` · `api.config` · `domain.{domain}.{model,service}`.
- `LayerConventionTest` 를 modules.md "경계 검사" 표대로 조정한다.
- 이동 전후의 `@DisplayName` 목록이 같아야 한다 — 경계 검사 표에서 삭제하기로 한 규칙의 케이스만 예외이고, 사유를 `restructure-cases-dropped.md` 에 적는다.
- 자동 설정 강제는 (가)로 정했다(2026-10-05) — modules.md "자동 설정".

## 안전장치

- **현행 불가침** — `backend/src` · `backend/build.gradle.kts` · `backend/settings.gradle.kts` · `backend/gradle/**` · `backend/deploy/**` 를 고치지 않는다
- **한 번에 한 단계** — 두 도메인을 한 번에 옮기지 않는다
- **기능 변경 금지** — 버그를 발견해도 고치지 않고 보고한다. 고칠지는 사용자가 정하고, 고친다면 `backend/next` 에 한다(2026-11-12 — "현행에 먼저" 폐기)
- **임의 확정 금지** — 🔶 는 사용자에게 묻는다
- **커밋 금지** — 리뷰 통과 후 사용자 요청으로만
- **읽기 전용** — `archive/` · `decisions/` · `개념도.html`

## 다른 스킬과의 관계

- 요구 분석서는 `/usecase` 규칙을 따른다.
- 옛 developer · tester · code-reviewer 에이전트는 2026-11-12 에 지웠다.
- 결정이 필요한 설계 논의가 길어지면 `/adr-create` 를 제안한다.
