# AI 마케팅 영상 크리에이터 — 백엔드 공개용 사본

비공개로 운영 중인 토스 미니앱(앱인토스) 서비스의 백엔드를 이력서 제출용으로 옮긴 사본임.

| 경로 | 내용 |
|---|---|
| `backend/next/` | API 서버 (Spring Boot · Spring Modulith 멀티모듈 — api · domain · storage · core-model · support) |
| `backend/docs/requirements/` | 도메인별 요구사항 분석서 · 용어 사전 · 변경 기록 |
| `.claude/skills/`, `.claude/agents/` | 요구 분석 → 구현 → 검수 → 문서화를 돌리는 Claude Code 스킬 · 에이전트 |

- 인프라 · 배포 · 운영자 도구와 프론트엔드 · 워커는 보안상 제외함
- 시크릿은 모두 환경변수로 주입하며 이 저장소에는 값이 없음
- 일부 문서 · 스킬이 가리키는 파일(인프라 문서 등)은 이 사본에 없음
