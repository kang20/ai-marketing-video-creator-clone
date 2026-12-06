---
name: implement
description: "\"구현\", \"개발 시작\", \"implement {domain}\", \"요구대로 만들어줘\", \"구현 착수\", \"기능 추가 구현\" 요청 시 활성화. 확정된 요구 분석서 backend/docs/requirements/{domain}.md 를 근거로 backend/next 에 코드와 테스트를 쓴다 — core-model→db-core→domain→api 순서, 검증 번호(@Verification) 테스트, 요구↔테스트 대조, ./gradlew check 까지. 구현은 implementer, 검수는 reviewer 에이전트가 따로 맡고 RETRY 면 최대 3회 되돌린다. 끝나면 보고하고 멈춘다. 커밋하지 않는다. be/<기능> 브랜치 전용(backend 직접 작업 금지)."
---

# implement — 확정된 요구를 코드로

확정된 요구 분석서 하나를 근거로 `backend/next/` 에 코드와 테스트를 쓴다. 증거는 **요구 분석서의 모든 검증이 테스트를 갖고 `check` 가 초록**인 것이다.

## 정본 — 먼저 읽는다

이 스킬은 규칙을 다시 적지 않는다. 어긋나면 문서가 이긴다.

| 무엇 | 정본 |
|---|---|
| 모듈 구조 · 역할 · 의존 · 경계 검사 · 저장 행 공통 | [modules.md](../../../backend/docs/rule/modules.md) |
| 모듈 안의 코드 패턴 · 에러 · 시각 · 주석 | [code-pattern.md](../../../backend/docs/rule/code-pattern.md) |
| 테스트 작성 패턴 · 검증 번호 | [test-pattern.md](../../../backend/docs/rule/test-pattern.md) |
| 요구 분석서 형식 · `#### 검증` | [requirements-format.md](../../../backend/docs/rule/requirements-format.md) |
| 커버리지 게이트 · REST Docs | [testing.md](../../../backend/docs/rule/testing.md) · [rest-docs.md](../../../backend/docs/rule/rest-docs.md) |
| 선례 | `backend/next/` 의 같은 종류 코드 — 새 부품을 만들기 전에 이웃 도메인을 먼저 본다 |

## 입력

| 입력 | 대상 |
|---|---|
| `/implement {domain}` | `requirements/{domain}.md` 에서 테스트가 없는 검증과 최근 바뀐 요구 |
| `/implement {domain} {요구 제목}` | 그 `###` 요구 하나 |
| `/implement` | 대상을 묻는다. `/pm` 으로 진척을 먼저 볼 수 있다고 알린다 |

## 절차

### 0. 사전 확인 — 하나라도 걸리면 시작하지 않는다

- **`be/<기능>` 브랜치**인지 확인한다. `backend` 면 `/feature <domain>-<요구>` 로 기능 브랜치로 바꾼 뒤 다시 부르라고 안내하고 중단한다(`backend` 직접 커밋은 막혀 있다 → `backend/docs/rule/branch.md`).
- `requirements/{domain}.md` 가 있는지 본다. 없으면 `/usecase {domain}` 을 안내하고 중단한다.
- 요구가 **확정**인지 본다. 상단 `🔶 {n}건` 이 0 이고 본문 `> 🔶` 줄 수와 같아야 한다. 미반영 `리뷰` 절이 없어야 한다. 하나라도 남았으면 중단하고 그 목록을 보고한다.
- 대상 요구가 `temp-*.md` 에 있으면 소속이 미정이다. 어느 모듈에 둘지 사용자에게 묻는다. 에이전트가 승격하지 않는다.
- 위 정본 문서를 읽는다.

### 1. 범위 — 무엇을 만들지 정한다

```bash
PYTHONIOENCODING=utf-8 python backend/next/scripts/verification-coverage.py {domain} --json
ls -t backend/docs/requirements/changes/ | head          # 최근 바뀐 요구
git log --oneline -5 -- backend/docs/requirements/{domain}.md
```

- 구현 대상은 **테스트가 없는 검증**(`uncovered`)과 그 검증이 속한 `###` 요구다. 변경 기록이 가리키는 요구도 포함한다.
- 요구 밖의 기능은 만들지 않는다. 필요해 보이면 멈추고 묻는다. 그것은 구현이 아니라 요구 변경이다.
- 착수 전에 대상 목록을 한 번 보고한다. 형식은 `검증 번호 → 요구 제목 → 손댈 모듈`. 다음 중 하나라도 있으면 **한 번에 모아 묻고 답을 받은 뒤 시작한다.**
  - 경계 검사 B1 허용 목록(`LayerConventionTest`)에 새 참조가 필요하다
  - 새 모듈이나 새 외부 연동(설정 키 · 환경변수 · 시크릿)이 필요하다
  - 테이블 · 컬럼을 바꾼다 — Flyway 마이그레이션을 쓴다. 이름 · 작성 규칙 · 하위 호환은 [migration.md](../../../backend/docs/rule/migration.md). 파괴적 변경은 이번 릴리스에 넣지 않는다
  - 요구 문장이 둘 이상으로 읽힌다

### 2. 구현 — `implementer`

메인 세션은 코드를 쓰지 않는다. [implementer](../../agents/implementer.md) 는 세션의 모델 · effort 를 그대로 쓴다(`model: inherit`).

```
Agent(subagent_type="implementer", prompt="""
도메인: {domain}
대상 검증: {번호 목록}
대상 요구: {### 제목}
사용자 결정: {1단계에서 받은 답 | 없음}""")
```

- 결과가 **막힘**이면 질문을 사용자에게 모아 묻고, 답을 붙여 같은 에이전트에 이어 보낸다(SendMessage).

### 3. 검수 — `reviewer`

[reviewer](../../agents/reviewer.md) 는 **항상 구현자보다 높은 성능**으로 돈다. 기본값은 Fable 5.2 · `high` 다(에이전트 파일). 세션에 따라 호출 인자로 올린다.

| 메인 세션(= implementer) | reviewer 호출 인자 |
|---|---|
| Haiku · Sonnet · Opus (effort 무관) | 없음 — 기본 Fable 5.2 · `high` |
| Fable · effort 를 모름 또는 `high` 이하 | `effort: "xhigh"` |
| Fable · `xhigh` 이상 | `effort: "max"` |

- 사용자가 세션 effort 를 말했으면 그 값으로 고른다. 모르면 위 표의 "모름" 줄이다.
- 구현자의 결론을 프롬프트에 넣지 않는다 — 검수자는 직접 돌리고 직접 읽는다.

```
Agent(subagent_type="reviewer", prompt="""
회차: {k}/3
도메인: {domain}
대상 검증: {번호 목록}
대상 요구: {### 제목}
사용자 결정: {있으면}
이전 🔴: {재검수면 직전 검수의 🔴 목록 | 없음}""")
```

### 4. 되돌림 — 판정은 최대 3회

- `RETRY` 면 🔴 지적만 implementer 에 이어 보내고(SendMessage), 고친 뒤 reviewer 를 **새로** 불러 다음 회차를 판정한다.
- **3회째 판정이 `RETRY` 면 더 되돌리지 않는다.** 멈추고 남은 🔴 를 그대로 보고한다.
- 지적이 사용자 결정을 요구하면(요구 해석 · B1 · 커버리지 제외) 회차와 무관하게 되돌리지 않고 사용자에게 묻는다.

### 5. 보고 — 여기서 멈춘다

- 바꾼 파일 범위를 모듈별로 적는다.
- 마지막 검수의 판정과 되돌림 횟수를 적는다.
- 대조 스크립트의 수를 적는다. 검증 수, 테스트 없는 검증, 어긋난 번호, 형식 오류, 검증 절 없는 요구다.
- `check` 결과와 커버리지 게이트 통과 여부를 적는다. 🟡 권고는 그대로 옮긴다.
- 발견한 범위 밖 문제, DDL 필요 여부, 바뀐 API 계약을 적는다.
- 개념도(`requirements/개념도.html`)는 개발자가 갱신한다고 알린다.
- **커밋하지 않는다.** 리뷰를 통과하면 사용자 요청으로 `/git-commit`, 그 뒤 `/docs-sync` 다.

## 완료 조건

reviewer 가 직접 확인하고 PASS 를 낸 상태가 완료다.

- `verification-coverage.py {domain} --strict` — 대상 검증의 테스트 없음 · 어긋난 번호 · 형식 오류가 0
- `verification-coverage.py global --strict` — 전역 요구도 같은 기준으로 0
- `cd backend/next && ./gradlew check` 통과 — 경계 검사 · 커버리지 게이트 포함
- 요구 분석서 · `backend/src` · `archive/` · `decisions/` · `개념도.html` 이 바뀌지 않았다
- 검수 판정이 `PASS`

## 안전장치

- **요구가 사양이다** — 요구 분석서에 없는 동작을 만들지 않고, 요구 분석서를 고치지 않는다. 요구를 바꿔야 하면 `/usecase` 몫이다
- **임의 확정 금지** — 🔶 · B1 허용 목록 · 커버리지 제외 · 모듈 소속은 사용자에게 묻는다
- **`backend/src` 불가침** — 배포되지 않는 옛 구조다. 읽지도 고치지도 않는다
- **커밋 · push 금지** — push 는 배포 트리거다. 두 서브 에이전트는 git 이력 · 브랜치를 바꾸는 명령이 훅(`.claude/hooks/block_git_write.py`)으로 막혀 있다. 커밋은 리뷰 뒤 사용자 요청으로 메인 세션의 `/git-commit` 만 한다

## 다른 스킬과의 관계

```
/usecase {domain}     요구 확정 (🔶 0)
/implement {domain}   ← 이 스킬
/security-review      auth · payment · subscription
/git-commit           리뷰 통과 후
/docs-sync            check · 검증 대조 · REST Docs → main
/pm                   어디까지 왔나
```

- 설계 판단이 갈리면 `/adr-create` 를 제안한다.
- 구현 규칙은 implementer, 검수 기준은 reviewer 에이전트 파일에 있다. 두 에이전트는 서로를 부르지 않는다 — 이 스킬이 잇는다.
