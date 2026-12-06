---
name: pm
description: "현재 개발 단계 진단 + 미흡한 작업 + 다음 할 일 가이드. \"지금 어디\", \"진척도\", \"다음 뭐\", \"pm\", \"상태 점검\" 요청 시 활성화. 요구 분석서(backend/docs/requirements/)와 새 구조(backend/next/) 코드 · 검증 대조 · API 문서 · 백로그를 읽어 도메인마다 단계를 판정한다. 읽기 전용. backend · be/* 브랜치에서 쓴다."
---

# pm — 지금 어디인가, 다음은 무엇인가

도메인마다 **어느 단계까지 닫혔는지** 판정하고, 막힌 곳과 다음 할 일 하나를 제안한다. 아무것도 고치지 않는다.

## 정본 — 판정 근거

| 무엇 | 정본 |
|---|---|
| 요구 분석서 형식 · 🔶 · 📝 · 리뷰 절 | [requirements-format.md](../../../backend/docs/rule/requirements-format.md) · [requirements.md](../../../backend/docs/rule/requirements.md) |
| 모듈 구조 · 경계 검사 | [modules.md](../../../backend/docs/rule/modules.md) |
| 커버리지 게이트 · REST Docs | [testing.md](../../../backend/docs/rule/testing.md) · [rest-docs.md](../../../backend/docs/rule/rest-docs.md) |
| 문서 위치 · 백로그 | [docs-structure.md](../../../backend/docs/rule/docs-structure.md) |

`backend/src`(옛 Modulith 구조)와 `backend/docs/archive/` 는 판정에 쓰지 않는다. 배포 대상은 `backend/next` 다.

## 도메인 단계 (1~5)

| # | 단계 | 완료 신호 | 담당 |
|---|---|---|---|
| 1 | **요구** | `requirements/{domain}.md` 가 있고, 상단 `🔶 {n}건` 이 0 이며 본문 `> 🔶` 줄 수와 같다. 미반영 `리뷰` 절이 없다 | `/usecase {domain}` |
| 2 | **구현** | `domain/domain-core`(auth 는 `domain/domain-auth`, admin 은 `domain/domain-admin`)에 `domain/{domain}/` 패키지가 있다. HTTP 계약이 있는 도메인은 `api/{domain}/` 도 있다 | `/implement {domain}` |
| 3 | **검증 대조** | `verification-coverage.py {domain} --json` 의 `uncovered` · `strays` · `errors` 가 모두 비어 있다 | 테스트 보강 |
| 4 | **보안 리뷰** | auth · payment · subscription 만 해당. 흔적을 기계로 볼 수 없으면 "확인 필요" | `/security-review` |
| 5 | **마감** | `api/src/docs/asciidoc/{domain}.adoc` 이 있고 `index.adoc` 이 include 한다. `docs/api/` 가 main 과 같다. `api/{domain}/` 이 없는 도메인은 N/A | `/docs-sync` |

- 단계는 앞에서부터 닫는다. 1단계 🔶 가 남은 채 2단계가 열려 있으면 **역행**으로 보고한다.
- 코드는 있는데 요구 분석서가 없으면 역행이다. 단 로그인은 `api.auth` 안에 있고 요구는 `auth.md` 에 있다 — 역행이 아니다.
- `sectionsWithoutVerification` 이 비어 있지 않으면 시험할 수 없는 규칙인지만 확인하라고 적는다. 미흡으로 단정하지 않는다.
- 빌드(`check`)는 도메인 단위가 아니라 전역 신호다 — 아래 "전역 신호" 에서 한 번 본다.

## 전역 신호

| 신호 | 탐지 | 뜻 |
|---|---|---|
| 뼈대 | `backend/next/settings.gradle.kts` 의 모듈 · 두 `LayerConventionTest` · rule 문서 | 없으면 도메인 판정이 무의미하다 |
| 빌드 | `cd backend/next && ./gradlew check` | 사용자가 원할 때만 돌린다 — 오래 걸린다. 안 돌렸으면 "미확인" |
| 소속 미결 | `requirements/temp-*.md` 와 각 🔶 수 | 오염 냄새. 승격은 사용자가 정한다 — 에이전트가 정하지 않는다 |
| 백로그 | `backend/docs/backlog/*.md` | 미룬 일. 제목만 나열한다 |
| 미커밋 · 미배포 | `git status --short` · `git for-each-ref --format='%(refname:short)' refs/heads/be/` 마다 `git log --oneline origin/backend..<브랜치>` | 배포는 `/deploy` — 보고만 한다 |

## 동작 흐름

### Step 0: 사전 확인

```bash
git branch --show-current          # backend 아니면 경고
git fetch origin --quiet
```

### Step 1: 목록 수집

```bash
ls backend/docs/requirements/*.md | grep -vE 'glossary|temp-'           # 요구 도메인
ls backend/docs/requirements/temp-*.md                                    # 소속 미결
ls backend/next/domain/domain-core/src/main/java/kang20/ytcreator/domain/ backend/next/domain/domain-auth/src/main/java/kang20/ytcreator/domain/ backend/next/domain/domain-admin/src/main/java/kang20/ytcreator/domain/
ls backend/next/api/src/main/java/kang20/ytcreator/api/                   # config · support 는 도메인이 아니다
ls backend/next/api/src/docs/asciidoc/
ls backend/docs/backlog/
```

- 요구 도메인과 코드 도메인의 **차집합**을 먼저 본다. 요구만 있으면 구현 대기, 코드만 있으면 역행이다.

### Step 2: 도메인별 판정

```bash
F=backend/docs/requirements/{domain}.md
grep -m1 -oE '🔶 [0-9]+건' $F                  # 상단 표기
grep -cE '^\s*> 🔶' $F                          # 본문 실제 수 — 둘이 다르면 표기 불일치로 보고
grep -nE '^#+ 리뷰' $F                           # 미반영 리뷰
PYTHONIOENCODING=utf-8 python backend/next/scripts/verification-coverage.py {domain} --json
grep -n 'include::{domain}.adoc' backend/next/api/src/docs/asciidoc/index.adoc
git diff --quiet origin/main backend -- docs/api/ && echo 'main 반영됨'
```

- JSON 의 필드는 목록이다 — 보고에는 각 목록의 길이만 쓰고, `uncovered` 는 번호까지 적는다.
- Windows 에서 한글 출력이 깨지면 `PYTHONIOENCODING=utf-8` 을 붙인다.

### Step 3: 보고

```
## 📍 현재 위치
- 한 줄 요약 — 가장 앞선 미완 단계와 도메인

## 도메인별 진척
| 도메인 | 요구(🔶) | 구현 | 검증 대조 | 보안 | 마감 |
|---|---|---|---|---|---|
| credit | ✅ 0 | ✅ | ✅ 37/37 | N/A | N/A |

## 전역
- 빌드 · 소속 미결(temp-) · 백로그 · 미커밋/미push

## ⚠️ 역행 · 불일치
- 🔶 표기 불일치, 요구 없는 코드, 미반영 리뷰 절

## ⏭️ 다음 할 일 하나
👉 {스킬 또는 행동} — {이유 한 줄}
```

- 다음 할 일은 **하나만** 제안한다. 우선순위: 역행 해소 > 앞 단계 미완 > 마감 > 백로그.

## 안전장치

- **읽기 전용** — 파일을 고치지 않고, 커밋 · push · 테스트 수정을 하지 않는다.
- **임의 확정 금지** — 🔶 와 temp- 승격은 판정만 하고 결정하지 않는다.
- **근거 없는 판정 금지** — 볼 수 없는 신호는 "확인 필요" 로 적는다.
- 개념도(`requirements/개념도.html`)는 개발자가 관리한다 — 진단 대상이 아니다.

## 다른 스킬과의 관계

```
/usecase {domain}     요구 분석서 → requirements/{domain}.md
/implement {domain}   backend/next 에 코드 · 테스트 · check
/security-review      auth · payment · subscription
/docs-sync            check · 검증 대조 · REST Docs → main
/why {대상}           결정의 근거 설명
```
