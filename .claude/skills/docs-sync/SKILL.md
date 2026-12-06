---
name: docs-sync
description: "구현 피처의 마감 스킬 — 테스트 실행·커버리지 리포트 작성 + REST Docs(API 명세) 빌드 + 문서를 main 에 커밋·push 를 한 번에. \"docs sync\", \"문서 동기화\", \"테스트 리포트\", \"커버리지\", \"API 문서 배포\", \"명세 반영\", \"마감\" 요청 시 활성화. be/<기능> 브랜치에서 호출(/deploy 전)."
---
# docs-sync — 피처 마감(테스트 리포트 + 문서 빌드 + main 동기화)

> 한 도메인/피처 구현을 끝낸 뒤 호출하는 **마감 스킬**. 세 가지를 한 번에 한다:
> ① 이번 피처의 **테스트 실행 + 커버리지 리포트 작성**,
> ② **REST Docs(API 명세) HTML 빌드**,
> ③ 문서(`docs/**`)를 **main 에 커밋 + origin push**.
> 코드는 절대 main 에 push 하지 않는다 — 코드는 기능 브랜치(`be/*`)에 남고 `/deploy` 가 backend 로 보낸다.
> (구 `b-test-report` 는 이 스킬의 1단계로 흡수됐다.)

## 트리거 키워드

`docs sync`, `문서 동기화`, `문서 푸시`, `테스트 리포트`, `커버리지`, `API 문서 배포`, `명세 반영`, `피처 마감`, `마감`

> 구현 도중 빠르게 테스트만 돌릴 땐 스킬 없이 `cd backend/next && ./gradlew unitTest` 를 쓴다.
> 이 스킬은 **피처를 끝내고 문서까지 내보내는 한 방** 용도다.

## 대상 파일 (이것만 main 에 push)

1. **REST Docs API 명세**: `docs/api/**` (**HTML 산출물만**, adoc 소스는 backend 로컬에만)
2. **기획/계약 문서**: `docs/**/*.md` (prd.md, `docs/planning/` · `docs/guide/` 등)

> 위 경로 외 파일(코드·테스트·설계문서 `backend/docs/**`)은 **절대 main 에 커밋하지 않는다.**

---

## 동작 흐름

### Step 0: 사전 검증

```bash
src=$(git branch --show-current)      # be/* 아니면 중단 — 이 값을 Step 6 · 8 이 쓴다
```

- `be/*` 기능 브랜치가 아니면 경고 후 중단. `backend` 는 직접 커밋이 막혀 Step 4 를 못 한다 → [branch.md](../../../backend/docs/rule/branch.md)

### Step 1: 테스트 실행 + 커버리지 리포트 (구 b-test-report)

```bash
cd backend/next && ./gradlew clean check --console=plain
```

- 배포 대상은 `backend/next` 다. 현행 `backend/src` 의 `./gradlew test` 는 돌리지 않는다
- 컨트롤러 테스트 → `api/build/generated-snippets/` 스니펫
- 경계 검사 → `LayerConventionTest`(`api` · `domain/domain-core` — domain-admin 규칙은 `api` 쪽에 있다) — 규칙 표는 [modules.md](../../../backend/docs/rule/modules.md) "경계 검사"
- JaCoCo → 모듈마다 커버리지(`finalizedBy`), 게이트 `jacocoTestCoverageVerification` 이 `check` 에 걸려 있다
  - **게이트 수치는 여기 적지 않는다.** 정본은 [testing.md](../../../backend/docs/rule/testing.md) 이고,
    수치를 복사하면 사본이 먼저 낡아 실제 빌드와 어긋난다

**테스트 실패 → 여기서 중단.** 깨진 상태로 문서를 내보내지 않는다.

**이번 피처 범위 식별** — 무엇을 리포트할지:

```bash
git diff --name-only origin/backend..."$src"        # 이번 기능 브랜치의 변경 파일
git diff --name-only origin/backend..."$src" -- 'backend/next/**/src/main/**/*.java'   # 커버리지 대상
```

**커버리지 분석 (변경 파일 100% 기준)** — 전역 게이트는
[testing.md](../../../backend/docs/rule/testing.md) 가 정본이고, 그와 별개로
**이번 피처로 신규 생성·리팩터링한 `backend/next/**/src/main` 파일은 라인 100%** 를 확인한다.
전역 게이트는 실패선이고 변경 파일 100% 가 목표선이다 — 둘을 같은 값으로 읽지 않는다.
jacoco XML 을 파싱해 변경 파일만 뽑는 게 정확하다:

```bash
# 모듈마다 따로 나온다: backend/next/{모듈}/build/reports/jacoco/test/jacocoTestReport.xml
# 변경 파일이 속한 모듈의 XML 에서 해당 클래스의 LINE missed>0 를 추출
```

- 미달 라인이 있으면 → (a) 테스트 추가, (b) 죽은 코드 제거, (c) 도달 불가 방어선이면 근거 명시.
  **그냥 두지 않는다.**
- 요구 ↔ 테스트 대조는 **검증 대조 스크립트**로 한다 (2026-10-14 — workspace `requirements.md`·`REQ-{n}` 는 폐기).

  ```bash
  python backend/next/scripts/verification-coverage.py {domain} --strict   # 사람이 읽을 때는 -v, 에이전트는 --json
  python backend/next/scripts/verification-coverage.py global --strict     # 전역 요구 — 도메인과 함께 항상
  ```

  - 대조 상대는 요구 분석서 `backend/docs/requirements/{domain}.md` 의 `#### 검증` 과 테스트의 `@Verification` 이다
  - 테스트 없는 검증 · 어긋난 번호 · 형식 오류가 하나라도 있으면 커버리지가 100% 라도 마감이 아니다
  - `#### 검증` 없는 `###` 은 시험할 수 없는 규칙인지만 확인한다. 아니면 `/usecase` 로 검증을 채우게 한다

### Step 2: 리포트 작성 (사용자에게 보고)

아래 형식으로 **이번 피처** 결과를 보고한다. 파일로 남기지 않고 응답 본문에 싣는다.

```
## {피처} 테스트 리포트

- 전체: N개 (성공 N / 실패 0) · 경계 검사(LayerConventionTest) 통과 · 소요 Ns
- 이번 피처 테스트 케이스:
  - {Domain}ControllerTest — vote/cancel + 실패 스니펫(409/400/404/401)
  - {Service}Test — 멱등·409·집계
  - {Domain}ConcurrencyTest — {domain}-012·{domain}-013 (동시성)
  - ...
- REST Docs 스니펫(신규): {name}-vote, {name}-cancel, ...
- 검증 대조: {n}/{n} 덮임 · 테스트 없음 0 · 어긋난 번호 0 · 형식 오류 0 (검증 절 없는 요구 {m}건 — 시험 불가 규칙)
- 커버리지: 전체 라인 N% · 브랜치 N% — 게이트 통과 (기준은 testing.md)
  - **이번 변경 파일: {n}/{n}줄 = 100%** ✅  (또는 미달 라인과 사유)
```

- 테스트 이름 옆의 `{domain}-{NNN}` 은 요구 분석서의 검증 번호(`@Verification`)다. 리포트에서 이 번호를 그대로 쓰면
  "어느 요구가 어느 테스트로 덮였는가"를 읽는 사람이 되짚을 수 있다.
- 구조 규칙을 인용할 때는 `modules.md B1` 처럼 문서명을 앞에 붙인다.

### Step 3: REST Docs(API 명세) 빌드

API 명세가 바뀐 경우 HTML 을 재생성한다:

```bash
cd backend/next && ./gradlew :api:asciidoctor --console=plain   # api/src/docs/asciidoc → docs/api/index.html
```

- adoc(`backend/next/api/src/docs/asciidoc/*.adoc`)을 이번 피처에 맞게 갱신했는지 먼저 확인
  (**신규 도메인이고 HTTP 컨트롤러가 있으면** `{name}.adoc` + `index.adoc` include 한 줄).
  컨트롤러가 없는 모듈(이벤트 구독 전용 등)은 이 항목이 **N/A** 다.

### Step 4: 빌드 산출물 기능 브랜치 커밋

`docs/api/` HTML 은 **기능 브랜치에 커밋되어 있어야** Step 6 에서 `git checkout "$src" -- docs/api/` 로 가져올 수 있고, `/deploy` 때 backend 로 함께 머지된다.

```bash
git add docs/api/ && git commit -m "docs(api): {name} REST Docs HTML 재생성"
```

- adoc 소스는 기능 브랜치 커밋만(main push X, rest-docs 규칙).

### Step 5: 임시 main 워크트리

기능 브랜치를 체크아웃한 폴더에서 브랜치를 바꾸지 않는다(stash 도 하지 않는다) — main 은 임시 워크트리에서 다룬다 → [branch.md "폴더"](../../../backend/docs/rule/branch.md).

```bash
M="$TEMP/ytc-docs-sync-$(date +%s)"                 # 프로젝트 폴더 밖
git worktree add "$M" main
git -C "$M" pull --rebase origin main
```

- 브랜치 이름이 `main` 이어야 훅의 main 규칙(문서만)이 걸린다 — 임시 브랜치 · detached HEAD 로 우회하지 않는다.
- `main` 이 이미 다른 워크트리에 체크아웃돼 있어 `worktree add` 가 거부되면 중단하고 그 경로를 보고한다.
- 이후 Step 6 · 7 의 git 명령은 전부 `git -C "$M"` 로 실행한다.

### Step 6: 문서 파일만 기능 브랜치에서 가져오기

```bash
git -C "$M" checkout "$src" -- docs/api/    # REST Docs 산출물(HTML)
# 필요 시 docs/prd.md 등 개별 지정 — docs/ 전체를 무분별하게 가져오지 않는다
```

### Step 7: 커밋 + push (사용자 확인 후)

- 변경 파일만 구체적으로 `git add` (`git add .` 금지).
- **push 전에 대상 파일 목록을 사용자에게 보여주고 확인받는다.**
- 커밋: `docs(api): {name} 명세 반영` / `docs(prd): ...` 형식.

```bash
git -C "$M" diff --cached --name-only        # 대상 경로(docs/**) 외 파일 있으면 즉시 abort
git -C "$M" commit -m "docs(api): {name} API 명세 반영"
git -C "$M" push origin main
```

### Step 8: 임시 main 워크트리 정리

```bash
git worktree remove "$M"            # 성공 · 실패 · 중단 어느 경우든 마지막에 반드시
```

- 기능 브랜치 폴더는 처음부터 건드리지 않았으므로 복귀할 것이 없다.

---

## 안전장치

- **테스트 실패 시 전체 중단** — 리포트만 보고하고 문서는 내보내지 않는다.
- **변경 파일 커버리지 100% 확인** — 미달이면 사용자에게 알리고, 마감 진행 여부를 확인받는다.
- **대상 파일 외 변경 감지 시 중단** — `git diff --cached --name-only` 에 `docs/**` 외 경로가 있으면 abort.
- **docs/api/ 미커밋 시 중단** — HTML 이 기능 브랜치에 커밋되어 있지 않으면 Step 4 를 먼저.
- **임시 워크트리는 남기지 않는다** — 중단할 때도 `git worktree remove "$M"`(미커밋이 남았으면 `--force` 전에 묻는다).
- **코드는 main 에 안 올린다** — backend 코드/설계문서(`backend/docs/**`)는 기능 브랜치 → `/deploy` → backend 로만.
- **push 전 반드시 사용자 확인.**

## 주의

- 이 스킬은 **문서를 main 에 내보내는 것**까지다. **backend 머지 · push(배포 트리거)는 `/deploy`** 의 몫이다.
- 코드 커밋은 기능 브랜치에 `/git-commit` 으로. 이 스킬은 문서 산출물만 다룬다.

## 자주 쓰는 변형

```bash
cd backend/next
./gradlew :api:test --tests "*LayerConventionTest" :domain:domain-core:test --tests "*LayerConventionTest"   # 경계 검사만
./gradlew :api:test --tests "*{Name}ControllerTest"   # 특정 도메인 컨트롤러만
./gradlew unitTest          # 스프링을 띄우지 않는 테스트만
./gradlew contextTest       # @Tag("context") 테스트만
./gradlew clean :api:asciidoctor   # 테스트 + 문서까지 로컬 빌드
```
