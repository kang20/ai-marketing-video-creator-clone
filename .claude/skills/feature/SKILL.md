---
name: feature
description: 백엔드 기능 하나를 위한 be/<기능> 브랜치를 origin/backend 에서 따서 원래 폴더를 그 브랜치로 바꾸고 · 기능 브랜치 목록을 보여 주고 · 배포 뒤 정리한다. "/feature", "기능 시작", "새 기능 브랜치", "브랜치 목록", "기능 브랜치 정리" 요청 시 활성화.
---

# feature — 기능 = 브랜치

> 흐름 정본: [backend/docs/rule/branch.md](../../../backend/docs/rule/branch.md). 배포는 `/deploy`.
> 2026-11-18 — 기능마다 워크트리를 두던 방식을 접고 원래 폴더에서 브랜치만 바꾼다(사용자 결정).

## 인자

| 호출 | 하는 일 |
|---|---|
| `/feature <기능>` | `be/<기능>` 브랜치를 만들고(또는 있으면) 원래 폴더를 그 브랜치로 바꾼다 |
| `/feature list` | 기능 브랜치 · 미배포 커밋 현황 |
| `/feature done <기능>` | 배포(머지)된 기능의 로컬 브랜치 삭제 |

`<기능>` 은 소문자 kebab-case(`alarm-retry`). 한글 · 공백이 오면 kebab-case 이름을 제안하고 그 이름으로 진행한다.

## 시작 — `/feature <기능>`

```bash
git fetch origin --prune
git status --porcelain                                    # 지금 브랜치의 미커밋 변경
git show-ref --verify --quiet "refs/heads/be/<기능>" && echo "이미 있음"
git switch -c "be/<기능>" origin/backend                 # 새로 만들 때
git switch "be/<기능>"                                    # 이미 있을 때
```

- 미커밋 변경이 있으면 바꾸기 전에 멈추고 묻는다 — 그 변경이 새 기능의 것인지(그대로 들고 간다) 지금 기능의 것인지(먼저 커밋하거나 `git stash push -u -m "<기능>-보관"` 으로 치운다). 묻지 않고 들고 가면 두 기능이 섞인다.
- stash 는 이름을 붙이고, 되돌릴 때는 `git stash list --format='%H %gs'` 로 찾은 SHA 로 `apply` 한 뒤 그 항목만 지운다. 맨 `git stash pop` 은 쓰지 않는다.
- 훅은 `git config core.hooksPath` 가 `.githooks` 인지 확인만 한다.

보고:

```
기능 브랜치 준비 — be/<기능>
- 원래 폴더가 be/<기능> 을 체크아웃했다
- 끝나면: /git-commit → /docs-sync(API 명세가 바뀌었으면) → /deploy
```

## 목록 — `/feature list`

```bash
git for-each-ref --format='%(refname:short)' refs/heads/be/
```

| 기능 | 지금 체크아웃 | 미배포 커밋 |
|---|---|---|
| `be/<기능>` | `git branch --show-current` 와 같으면 ✅ | `git rev-list --count origin/backend..be/<기능>` |

- 예외로 둔 워크트리가 있으면(`git worktree list`) "기타" 로 한 줄씩 적는다.

## 정리 — `/feature done <기능>`

```bash
git fetch origin
git merge-base --is-ancestor "be/<기능>" origin/backend   # 배포(머지)됐나
git switch backend                                          # 지우려는 브랜치에 있으면 먼저
git branch -d "be/<기능>"
```

- 머지 안 됐으면 지우지 않고 보고한다. `branch -D` 는 사용자가 명시할 때만.
- 원격에 `be/<기능>` 이 있으면 지울지 묻는다(`git push origin --delete be/<기능>`).

## 하지 않는 것

- 미커밋 변경을 묻지 않고 들고 브랜치 바꾸기
- `git stash pop` (다른 세션의 stash 를 꺼낼 수 있다)
