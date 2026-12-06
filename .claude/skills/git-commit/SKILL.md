---
name: git-commit
description: Git 커밋 수행. "커밋", "commit", "커밋해줘" 요청 시 활성화. 커밋 전 pull 강제, main은 .md 문서만, frontend/backend 영역 분리, 백엔드 코드는 be/<기능> 브랜치에만(backend 직접 커밋 금지). 변경을 결정 단위로 나눠 여러 커밋으로 남기고, 커밋 본문에 목적 · 결정 · 이유를 적어 커밋 이력이 의사결정 기록이 되게 한다.
---

# git-commit (ytcreator 레포 규칙)

- **docs 최신화는 `main`에서** 각자 진행해요. 단 **`main`에는 문서(`.md`)·`assets/`만** 커밋/푸시할 수 있어요. (프론트/백엔드 코드는 금지)
- **코드 작업은 `frontend` / `be/<기능>` 브랜치**에서. `backend` 에는 직접 커밋하지 않는다 — `/deploy` 가 머지한다 → [branch.md](../../../backend/docs/rule/branch.md)
- **커밋하기 전에는 항상 `git pull`** 로 최신화해요.
- **커밋 이력은 의사결정 기록이다.** 나중에 `git log` 만 읽어도 "무엇을 왜 바꿨는지" 알 수 있어야 해요. 그래서 변경을 결정 단위로 쪼개고, 본문에 목적과 이유를 남겨요. `/why` 스킬이 이 이력을 근거로 읽어요.

## 🔒 강제 규칙 (위반 시 커밋 거부)

1. **커밋 전 pull 필수.** `origin/<현재 브랜치>` 보다 뒤처져 있으면 커밋이 거부돼요 → `git pull` 먼저.
2. **`main` = 문서 전용.** `.md` 파일만 커밋 가능(`.githooks/` 운영 파일만 예외). 코드·이미지 등 비-문서 파일은 거부돼요.
3. **브랜치–영역 분리.** `frontend` 브랜치는 `backend/` 변경 금지, `backend` · `be/*` 브랜치는 `frontend/` 변경 금지.
4. **`backend` 직접 커밋 금지.** 머지 충돌을 푸는 커밋만 허용. 백엔드 변경은 `be/<기능>` 에서 커밋한다.
5. **커밋은 무조건 이 스킬을 거쳐서.** `git add -A`/`git add .` 금지(구체 파일명만), `--amend` 금지, 시크릿(`.env` 등) 제외.

> 위 규칙은 `.githooks/pre-commit`로 **실제 강제**됩니다.
> **클론 후 최초 1회** 반드시: `git config core.hooksPath .githooks`

## 트리거 키워드

`커밋`, `commit`, `커밋해줘`, `커밋 해줘`, `변경사항 저장`

## 커밋 나누기 — 결정 하나 = 커밋 하나

| 규칙 | 내용 |
|---|---|
| 결정 단위 | 서로 다른 결정·목적은 다른 커밋이다. "A 도 바꾸고 B 도 바꿨다" 가 되면 둘로 나눈다 |
| 문서 → 코드 순 | 한 결정이 요구 문서와 코드를 함께 바꾸면 요구 문서(`docs`) 커밋을 먼저, 그것을 구현한 코드 커밋을 다음에 둔다. 코드 커밋의 `참조:` 가 문서 커밋을 가리킨다 |
| 컴파일 단위는 쪼개지 않는다 | 프로덕션과 그것을 검증하는 테스트는 한 커밋이다. 중간 커밋도 빌드돼야 한다 (선례: `d6253ee` ↔ `d9ea7ae`) |
| 엔티티와 마이그레이션은 한 커밋 | 매핑을 바꾼 엔티티와 그 마이그레이션(`db/migration/`)을 가르면 중간 커밋에서 `FlywayMigrationTest` 의 validate 가 깨진다 → `backend/docs/rule/migration.md` |
| 기계적 변경은 따로 | 이름 바꾸기 · 포맷 · 생성물 재생성(`docs/api/`) · 테스트 태그(`@Verification`) 재연결처럼 판단이 없는 변경은 결정 커밋과 섞지 않는다 |
| 사용자의 미커밋 수정은 건드리지 않는다 | 같은 파일에 사용자의 수정이 섞여 있으면 내 변경 hunk 만 스테이징한다(`git add -p` 대신 blob 을 만들어 `git update-index --cacheinfo`). 사용자 것으로 보이면 묻는다 |

- 나누는 기준이 애매하면 "이 커밋 하나만 되돌리면 결정 하나가 깔끔하게 취소되는가" 로 판단한다.
- 한 번에 커밋 수가 많아져도 괜찮다. 반대로 결정이 없는 사소한 변경을 억지로 쪼개지 않는다.

## 커밋 메시지 형식

```
type(scope): 무엇을 바꿨는지 — 결정이 보이는 한 줄

목적: 왜 바꿔야 했나 — 문제 · 계기 (사용자 리뷰 · 버그 · 요구 변경)
결정: 무엇을 택했나 — 바뀐 규칙 · 동작
이유: 왜 그 안인가 — 근거
기각: 고려했지만 택하지 않은 안 — 그 이유
영향: 동작 · 계약 · 운영 · 데이터에 생기는 변화
참조: backend/docs/requirements/changes/… · decisions/…-adr.html · 검증 subtitle-028 · 커밋 abc1234

Co-Authored-By: {현재 에이전트 이름} <noreply@anthropic.com>
```

- **제목**: `type(scope): …`. type 은 `feat` · `fix` · `refactor` · `test` · `docs` · `chore` · `ci`. 50자 안팎, 결과가 아니라 결정을 쓴다 ("CREATED 상태 수정" ✗ → "업로드 전 이탈한 작업은 방치로 보고 이용권 차감" ✓).
- **본문 줄**: `목적` · `결정` · `이유` 는 결정 커밋이면 반드시 쓴다. `기각` · `영향` · `참조` 는 있을 때만. 기계적 변경 커밋은 `목적` 한 줄이면 된다.
- 각 줄은 한두 문장. 길어지면 그 내용은 changes · ADR 의 몫이고 커밋에는 `참조:` 만 남긴다.
- 근거를 지어내지 않는다. 사용자가 말한 이유 · changes · ADR · 대화에서 확인된 것만 쓴다. 이유를 모르면 커밋 전에 사용자에게 묻는다.
- 이유는 결정을 내린 사람의 말을 따른다. 사용자가 고른 안이면 "사용자 결정 — …" 으로 출처를 남긴다.

### 예

```
docs(subtitle): 생성 상태를 사용자 대기로 — 업로드 전 이탈은 방치

목적: 생성(CREATED)이 시스템 처리 구간으로 돼 있었고 근거 기록이 없었다
결정: 구간 종류를 사용자 대기로, 24시간 마감 예외를 사용자 응답 없음(방치)으로 바꾼다
이유: 사용자 결정 — 생성은 사용자가 원본을 올리기를 기다리는 구간이다
기각: 시스템 처리 유지(마감 시 반환) — 업로드는 클라이언트 단계라 서버 귀책으로 볼 근거가 없다
영향: 원본을 올리지 않고 24시간이 지난 작업은 이용권이 차감된다
참조: backend/docs/requirements/changes/2026-10-21-subtitle-job-template.md · 검증 subtitle-002 · subtitle-028
```

## 커밋 워크플로우

### Step 0: 최신화 + 브랜치/영역 검증 (먼저!)

```bash
branch=$(git branch --show-current)
git pull --rebase --autostash origin "$branch"   # 커밋 전 항상 최신화
```

- `main` 이면: 변경 파일이 **전부 `.md`(또는 `.githooks/`)** 인지 확인. 코드/이미지가 섞였으면 중단하고 `frontend`/`backend` 브랜치로 안내.
- `backend` 이면: 중단한다. 기능 이름을 변경 내용에서 제안하고, 승인되면 `/feature <기능>` 으로 같은 폴더를 `be/<기능>` 으로 바꾼다 — `backend` 와 같은 커밋에서 딴 브랜치라 미커밋 변경은 그대로 따라온다. 그 브랜치에서 이 스킬을 다시 진행한다(2026-11-18 — 워크트리 없이 브랜치만 바꾼다 → `backend/docs/rule/branch.md`).
- `be/*` 에 upstream 이 없으면 위 pull 대신 `git fetch origin` 만 한다(로컬 전용 기능 브랜치).
- `frontend`/`be/*` 이면: 반대 영역(`backend/` ↔ `frontend/`) 변경이 섞였는지 확인.

### Step 1: 현재 상태 확인 (병렬)

```bash
git status
git diff --staged
git diff
git log --format='%h %s' -10
```

### Step 2: 변경 분석 + 결정 찾기

- 변경이 없으면 "커밋할 변경 사항이 없습니다"라고 알린다.
- `.env`·`secrets.env`·인증서·키 등 시크릿이 포함되면 **경고**하고 제외한다. `secrets.env` 가 `git status` 에 보이면 gitignore 가 깨진 것이니 커밋을 멈추고 알린다.
- 이번 세션에서 내가 바꾼 파일과 사용자가 따로 바꾼 파일을 가른다. 어떤 파일을 커밋할지 애매하면 묻는다.
- 변경마다 "어떤 결정에서 나왔나" 를 찾는다. 근거 출처:
  - 이번 대화에서 사용자가 정한 것 · 말한 이유
  - `backend/docs/requirements/changes/` 의 새 변경 기록 (`계기:` 줄)
  - `backend/docs/decisions/` 의 ADR
  - 요구 분석서의 검증 번호

### Step 3: 커밋 계획 작성

결정별로 묶은 계획을 표로 만든다.

| # | 제목 | 파일 | 결정 |
|---|---|---|---|
| 1 | `docs(subtitle): …` | `subtitle.md` · `changes/…` | … |
| 2 | `feat(next): …` | `SubtitleState.java` · `SubtitleChainTest.java` | … (1 을 구현) |

### Step 4: 사용자 확인

- 계획 표와 각 커밋 메시지 초안을 보여주고 **확인을 받는다**.
- 사용자가 "그냥 해" 처럼 확인을 미리 면제했으면 건너뛴다. 그래도 이유를 모르는 커밋은 묻는다.

### Step 5: 커밋 실행 — 계획 순서대로 하나씩

```bash
git add <커밋 1 의 파일들>
git commit -F - <<'EOF'
type(scope): …

목적: …
결정: …
이유: …

Co-Authored-By: {현재 에이전트 이름} <noreply@anthropic.com>
EOF
git status
```

- 커밋마다 `git diff --cached --name-only` 로 그 커밋의 파일만 올라갔는지 확인한다.
- 코드 커밋 사이에 빌드가 깨지지 않게 순서를 지킨다. 의심되면 커밋 전에 그 상태로 빌드해 본다.
- 끝나면 `git log --format='%h %s' -<n>` 으로 만든 커밋 목록을 보고한다.

### Step 6: 푸시 (요청 시)

```bash
git push origin "$(git branch --show-current)"
```

- `be/*` push 는 배포를 일으키지 않는다(백업용). 요청할 때만 한다.
- `backend` 로의 머지 · push(= 배포)는 이 스킬이 하지 않는다 → `/deploy`.

## 주의 사항

- `git add -A` / `git add .` 금지 — 항상 **구체 파일명**.
- 기존 커밋 `--amend` 금지 — 항상 **새 커밋**. 메시지를 잘못 썼으면 다음 커밋이나 changes 에 바로잡는다.
- pre-commit hook 실패 시 메시지를 읽고 규칙에 맞게(특히 `git pull`) 처리한 뒤 다시 시도한다. `--no-verify`로 우회하지 않는다.
- 여러 커밋 중 하나가 훅에 걸리면 이미 만든 커밋은 그대로 두고, 걸린 커밋부터 고쳐 이어 간다.
