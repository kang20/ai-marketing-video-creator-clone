# 학습 자료 선정 기준

## 우선순위

| 순위 | 종류 | 고르는 조건 |
|---|---|---|
| 1 | 공식 레퍼런스·공식 튜토리얼 | 우리가 쓰는 **버전**의 문서. 절 anchor 까지 링크 |
| 2 | 공식 교육 과정·스펙(RFC) | 개념의 정의가 필요할 때. 무료·공개된 것 |
| 3 | 기업 기술 블로그 | 공식 문서의 주장을 **실제 장애·실험으로 보여 주는** 글만 |
| 4 | 그 외(개인 블로그·영상) | 1~3 에 같은 내용이 없을 때만. 그렇다고 표시한다 |

- 항목당 **주 자료 1개 + 보조 0~1개**. 같은 내용을 여러 링크로 늘어놓지 않는다.
- 각 링크 옆에 **이 자료에서 볼 것**을 한 줄로 쓴다("§Timeouts 절의 connect/read 구분").
- 링크는 WebFetch 로 열어 확인하고 **조회일**을 적는다. 열리지 않거나 내용이 다르면 빼거나 `[확인 필요]`.
- 버전이 다른 문서(예: Spring Boot 3.x 문서로 4.x 를 설명)는 쓰지 않는다. 불가피하면 버전 차이를 적는다.

## 출발점 후보

로드맵을 만들 때 **여기서 시작해 해당 절을 찾는다.** 이 표 자체가 근거가 아니다 — 쓸 때마다 다시 열어 확인한다.
(2026-10-17 응답 200 확인. 우아한형제들 블로그는 curl 에 403 — 브라우저로 확인)

| 영역 | 공식 | 보조 |
|---|---|---|
| HTTP 기초 | [MDN HTTP](https://developer.mozilla.org/en-US/docs/Web/HTTP) | [High Performance Browser Networking](https://hpbn.co/) — TCP·TLS·HTTP 성능 |
| 외부 API 호출 | [Spring Framework REST Clients](https://docs.spring.io/spring-framework/reference/integration/rest-clients.html) · [Spring Boot RestClient](https://docs.spring.io/spring-boot/reference/io/rest-client.html) | [WireMock 문서](https://wiremock.org/docs/) — 가짜 외부 API |
| TLS·mTLS | [Spring Boot SSL](https://docs.spring.io/spring-boot/reference/features/ssl.html) | hpbn.co TLS 장 |
| 소켓 | [Oracle Java Sockets 튜토리얼](https://docs.oracle.com/javase/tutorial/networking/sockets/index.html) | [Beej's Guide to Network Programming](https://beej.us/guide/bgnet/) · [Netty 4.x User Guide](https://netty.io/wiki/user-guide-for-4.x.html) |
| Redis | [Redis Docs](https://redis.io/docs/latest/) · [Spring Data Redis](https://docs.spring.io/spring-data/redis/reference/) | [Redis University](https://redis.io/university/) |
| Kafka | [Apache Kafka Documentation](https://kafka.apache.org/documentation/) · [Spring for Apache Kafka](https://docs.spring.io/spring-kafka/reference/) | [Confluent Developer Courses](https://developer.confluent.io/courses/) |
| 통합 테스트 | [Testcontainers for Java](https://java.testcontainers.org/) | — |
| 기업 블로그 | [토스 기술 블로그](https://toss.tech/) · [카카오 기술 블로그](https://tech.kakao.com/) · [우아한형제들 기술 블로그](https://techblog.woowahan.com/) | 사례 검색용 |
