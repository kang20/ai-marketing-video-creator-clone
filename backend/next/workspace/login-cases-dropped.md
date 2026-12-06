# login 이행 — 체크리스트 대조 결과 (2026-10-19)

`login-cases.txt`(현행 `bootstrap` 5케이스) ↔ `login-cases-next.txt`(새 구조) 를 `comm -23` 으로 대조했다.

## 의도적으로 빠뜨린 케이스 — 0건

## 문구는 그대로 두고 뜻이 바뀐 케이스 — 1건

| 케이스 | 지금 뜻 |
|---|---|
| 부트스트랩은 등록 결과와 토큰 쌍을 한 응답으로 준다 — userId 는 싣지 않는다 | 경로가 `POST /api/v1/bootstrap` → `POST /api/v1/auth/login` (`api.auth` 의 `AuthController`) |

## 단언이 바뀐 케이스

- **응답 봉투** — `ApiResponse<T>` 도입으로 `$.code` → `$.error.code`, `$.newUser` → `$.data.newUser`, `$.auth.*` → `$.data.auth.*`.
- **스니펫 식별자** — `bootstrap-entry*` → `auth-login*`.
