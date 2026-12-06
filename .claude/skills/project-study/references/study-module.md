# 실습 모듈 규칙 — study/

## 루트 (이미 있으면 건드리지 않는다)

```
study/                       ← 레포 루트. .gitignore 의 /study/ 로 제외
├── settings.gradle.kts      build.gradle.kts 가 있는 하위 폴더를 자동 include
├── build.gradle.kts         Spring Boot·Java 버전을 backend/next 와 맞춘다
├── gradlew, gradlew.bat, gradle/wrapper/   backend/next 에서 복사
└── README.md                모듈 목록 · 실행법
```

- 없으면 만든다. 버전이 `backend/next/build.gradle.kts` 와 달라졌으면 루트 `build.gradle.kts` 만 맞춘다.
- `backend/next` 빌드와 섞지 않는다 — `backend/next/settings.gradle.kts` 에 include 하지 않는다.

## 모듈

```
study/{slug}/
├── README.md                과제 목록 — 번호 · 로드맵 단계 · 할 일 · 관찰할 것 · 완료 기준
├── build.gradle.kts         필요한 의존성만
├── compose.yaml             외부 플랫폼이 필요할 때만 (redis, kafka, wiremock …)
└── src/
    ├── main/java/study/{패키지}/   돌아가는 출발점
    └── test/java/study/{패키지}/   출발점 테스트(통과) + 과제 테스트(@Disabled("과제 n"))
```

- **출발점**: 연결·호출이 한 번 성공하는 최소 코드. 빌드·테스트가 통과해야 한다.
- **과제**: 로드맵 단계와 1:1. `README.md` 에 쓰고, 검증할 수 있는 과제는 `@Disabled` 테스트로 둔다.
  사용자가 `@Disabled` 를 지우고 구현해 통과시키는 방식이다. 정답 코드는 요청할 때만.
- **바꿔 볼 값**을 과제에 넣는다 — 타임아웃을 줄이기, 컨테이너를 내렸다 올리기, 응답을 느리게 하기. 외부 통신은 실패를 겪어 봐야 배운다.
- 외부 플랫폼은 로컬 컨테이너만. 실제 외부 서비스·토스 API·운영 주소·실제 키를 쓰지 않는다.
  가짜 외부 API 는 WireMock(컨테이너 또는 라이브러리), Redis·Kafka 는 `compose.yaml` 또는 Testcontainers.

## 실행·확인

```bash
cd study && ./gradlew :{slug}:test
docker compose -f study/{slug}/compose.yaml up -d
```

- 모듈을 만든 뒤 위 명령으로 출발점 테스트가 통과하는지 **직접 돌려 확인**한다. 실패하면 고친 뒤 보고한다.
- Docker 가 꺼져 있어 확인하지 못했으면 그렇다고 보고한다.
