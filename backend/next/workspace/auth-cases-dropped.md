# auth 이행 — 체크리스트 대조 결과 (2026-09-13)

`auth-cases.txt`(현행 98케이스 = auth 88 + 익명키 형식 10) ↔ `auth-cases-next.txt`(새 구조) 를 `comm -23` 으로 대조했다.

## 의도적으로 빠뜨린 케이스 — 5건

검사 대상 자체가 없어진 것들이다. 리팩터링 계획 §7 "의도적으로 빠뜨리는 케이스는 사유와 함께 남긴다".

| 케이스 | 사유 |
|---|---|
| UserId 는 final 이다 — 하위 타입 금지 | 타입 ID 폐기 — `long userId` 로 전환 (계획 §2 결정) |
| toString 은 'UserId(값)' 형식이다 | 같음 |
| 같은 값이면 동등하고 다른 값이면 다르다 | 같음 |
| 박싱 Long 1개짜리 public 생성자가 있다 — Hibernate 리플렉션 계약 | 같음 — `LongTypeIdentifierJavaType` 도 함께 폐기 |
| auth 의 허용 의존은 shared 하나뿐이다 — subscription 이 끼면 실패한다 | Modulith `@ApplicationModule` 제거. 같은 규칙은 `LayerConventionTest` B1 의 `ALLOWED("auth" → {})` 가 바이트코드로 강제한다. B1 은 `domain.auth` 와 `api.auth` 양쪽에 걸리고, 컨트롤러가 그 두 곳 밖으로 나가지 못하는 것은 B6 가 따로 막는다 — 셋이 합쳐야 현행 Modulith 의 적용 범위(모듈 전체)와 같아진다 |

## 문구는 그대로 두고 뜻이 바뀐 케이스 — 3건

DisplayName 은 기계 대조 키라 그대로 뒀다. 문구의 `UserId` 는 타입 ID 폐기 전 이름이다.

| 케이스 | 지금 뜻 |
|---|---|
| @CurrentUser 가 붙은 UserId 파라미터만 지원한다 | `UserContext` 파라미터 |
| 인증돼 있으면 게이트가 확정한 UserId 를 주입한다 | `UserContext(userId, role)` |
| principal 은 익명키가 아니라 UserId 다 — 마스킹 면제의 전제 | principal 은 원시 `userId` — `toString` 이 `"42"` |

## 단언이 바뀐 케이스

- **응답 봉투** — `ApiResponse<T>` 도입으로 `$.code` → `$.error.code`, `$.accessToken` → `$.data.accessToken` (계획 §7 "케이스는 같고 단언 경로만 바뀐다").
- **LoginResult 는 … userId 는 저장 행의 id 다** — `getRecordComponents()[2].getType()` 단언이 `UserId.class` → `long.class`.
- **만료 토큰 생성** (`SecurityGateTest.expiredBearer`) — 실제 시각이 아니라 컨텍스트 시계(`Clock.offset(clock, -31m)`) 기준. 컨텍스트 시계가 고정이라 실제 시각 기준으로 만들면 파서가 만료로 보지 않는다.
- **`spring.datasource.hikari.maximum-pool-size`** → `storage.datasource.core.maximum-pool-size` (커넥션 풀 키 이동).
- **검증 실패(400)의 문구 자리** — 현행은 `message` 에 필드 메시지가 실렸는데, 새 구조는 `error.message` 가 계약 문구로 고정되고 필드 메시지는 `error.data` 로 간다. `ApiResponse` 봉투 도입에 딸린 변경이며, 전환 시 프론트가 함께 바뀌어야 한다(계획 §8 ②).
- **등록 시각 케이스의 시계** — `ContextTest` 의 공유 시계가 고정이라 같은 순간에 두 번 부르면 "행에서 읽은 값"과 "그때 만든 값"이 구분되지 않는다. `AuthServiceTest`·`AuthConcurrencyTest` 는 재호출 전에 시계를 옮겨 그 구분을 되살렸다.

## 새로 추가한 케이스 (현행에 없던 것)

새 구조에서만 검증할 게 생긴 자리다. 케이스 수 177 − 현행 이관분의 차이가 여기서 난다.

- `JwtSupport.verify` 의 사유 번역 2건 (AUTH_004 / AUTH_002) — 게이트가 필터에서 라이브러리 예외를 직접 보지 않게 된 자리
- `RoleTest` 3건 — `Role.authority()`·`from()` 이 core-model 로 옮겨와 그 모듈 커버리지가 따로 잡힌다
- db-core: `UserEntityTest` 2, `RefreshTokenEntityTest` 3, `RefreshTokenRepositoryTest` 2 — 엔티티·리포지토리가 별 모듈이라 core-api 테스트로는 커버리지가 잡히지 않는다
- `AnonymousKeyServiceTest` 2 — 현행은 alarm 쪽 테스트가 간접 커버했다
- `ErrorTypeTest` 401 네 종류 1건, `StorageWiringTest` import 검증 1건, `DbCoreAutoConfigurationTest` 3건(리뷰 후속)
- `TokenAuthenticationEntryPointTest` 2건 — 거부 사유가 필터에서 진입점으로 넘어가는 자리가 새로 생겼다
- `LayerConventionTest` B6 1건 — Modulith 가 하던 "컨트롤러도 모듈 경계 안" 을 대신한다

## 0단계에서 빠졌다가 이번에 되살린 것

- **접근 거부는 AUTH_003** — 현행 `GlobalExceptionHandler` 의 `AccessDeniedException` 핸들러가 `ApiControllerAdvice` 로 옮겨오지 않았다. 계획 §7 은 "예외 처리는 support/error" 로 옮기라고 했는데 이 한 건이 누락됐다. 그대로 두면 핸들러 안에서 난 접근 거부가 403 이 아니라 500 + ERROR 로그가 된다(필터 축의 403 은 `RoleAccessDeniedHandler` 가 처리하므로 지금 관측되는 차이는 없었다). auth 체크리스트 밖(shared 축)이라 대조에도 잡히지 않았다.

## 저장 행 공통(BaseEntity) 전환으로 빠진 케이스 — 2026-10-05

감사 시각을 `Clock` 대신 Hibernate 타임스탬프로 채우기로 바꿨다(사용자 결정). 검사 대상인 `JpaAuditingConfig` · `DateTimeProvider` 가 없어졌다.

| 케이스 | 사유 |
|---|---|
| 감사 시각은 시스템 시계가 아니라 Clock 빈을 따른다 — 아니면 테스트가 시간을 옮길 수 없다 | 시각을 JVM 시계로 채운다 |
| 감사 시각 제공자는 db-core 가 등록한다 — core-api 가 알 필요가 없다 | 제공자 삭제 |
| 감사 시각은 도메인 시계를 따른다 — 갈라지면 같은 행에서 등록 시각과 상태 시각이 어긋난다 | 같음 |
| 컴포넌트 스캔 없이 자동 설정만으로 데이터소스·EntityManagerFactory·감사 제공자가 올라온다 | 문구에서 "감사 제공자" 를 뺐다. 나머지 단언은 그대로다 |

## 요구 변경으로 문구를 바꾼 케이스 — 2026-10-05

refresh 수명이 14일에서 30일로 바뀌었다([changes/2026-10-05-auth-review-2.md](../../docs/requirements/changes/2026-10-05-auth-review-2.md)). 같은 케이스를 새 문구로 검증한다 — `comm -23` 에 옛 문구가 나온다.

| 옛 문구 | 새 문구 |
|---|---|
| 만료 직전(14일 - 1초)의 refresh 는 회전된다 | (Clock 제거로 삭제 — 아래 절) |
| 발급 +14일 정각부터 refresh 는 만료다 — expiresAt <= now | (Clock 제거로 삭제 — 아래 절) |
| refresh 만료 시각은 발급 +14일이다 | refresh 만료 시각은 발급 +30일이다 |

## Clock 주입 제거로 빠진 케이스 — 2026-10-05

프로덕션이 `Clock` 을 주입받지 않는다(사용자 결정). 시계를 옮겨야만 검증되는 케이스를 지웠다. 시각 경계 자체는 `RefreshTokenTest` 가 `now` 를 인자로 받아 검증한다.

| 케이스 | 사유 · 대체 |
|---|---|
| 발급 29분 뒤에는 아직 유효하다 | 시계 이동 전용 |
| 발급 31분 뒤에는 ExpiredJwtException 이다 — AUTH_004 축 | 시계 이동 전용. 대체: "만료 시각이 지난 토큰은 ExpiredJwtException 이다 — AUTH_004 축"(만료 토큰을 직접 서명) |
| 만료 직전(30일 - 1초)의 refresh 는 회전된다 | 시계 이동 전용 |
| 발급 +30일 정각부터 refresh 는 만료다 — expiresAt <= now | 시계 이동 전용. 대체: "만료 시각이 지난 refresh 는 AUTH_005 다"(만료 행을 직접 저장) |
| 시계가 흐른 뒤 다시 로그인해도 registeredAt 은 처음 저장된 시각이다 | 시계 이동 전용. "registeredAt 은 저장된 행의 createdAt 이다" 가 남는다 |
| 동시 등록 뒤 시계가 흐르고 다시 로그인해도 행의 등록 시각을 받는다 | 시계 이동 전용 |

- 수명 규칙은 시계 없이 남겼다 — access 는 exp − iat = 30분, refresh 는 로그인 전후 시각 +30일 구간 안.
- "refresh 는 새 쌍을 발급하고 요청에 쓴 refresh 를 그 순간 폐기한다" 는 폐기 시각을 호출 전후 시각 구간으로 단언한다.

## 이름 변경으로 문구를 바꾼 케이스 — 2026-10-05

`AuthService.register` 는 기존 사용자를 찾는 갈래도 가져 `findOrRegister` 로, 반환 record `Registration` 은 `IdentifiedUser` 로 이름을 바꿨다(사용자 결정). 검증 내용은 같다 — `comm -23` 에 옛 문구가 나온다.

| 옛 문구 | 새 문구 |
|---|---|
| AuthService.register 에는 @Transactional 이 없다 — 있으면 함정 ④ | AuthService.findOrRegister 에는 @Transactional 이 없다 — 있으면 함정 ④ |

## 메서드 이름 변경으로 문구를 바꾼 케이스 — 2026-10-05

| 옛 문구 | 새 문구 |
|---|---|
| AuthService.register 에는 @Transactional 이 없다 — 있으면 함정 ④ | AuthService.findOrRegister 에는 @Transactional 이 없다 — 있으면 함정 ④ |

- 개발자가 `register` 를 `findOrRegister` 로 바꿨다. 검증 대상은 같다.

## 트랜잭션 전파 변경으로 빠진 케이스 — 1건 (2026-10-06)

| 케이스 | 사유 |
|---|---|
| UserWriter.insert 는 @Transactional(REQUIRES_NEW) 다 | 사용자 결정(2026-10-06) — 호출자 `AuthService` 에 트랜잭션이 없어 `REQUIRES_NEW` 와 기본 전파가 같게 돈다. 바깥 트랜잭션이 있으면 `REQUIRES_NEW` 로도 승자 재조회가 옛 스냅샷에 갇혀 방어가 되지 않는다. 기본 `@Transactional` 로 바꾸고, "호출자에 트랜잭션이 없다"는 조건은 `AuthService` 의 트랜잭션 부재 케이스들이 고정한다. 새 케이스: "UserWriter.insert 는 기본 전파의 @Transactional 이다 — …" |

- "AuthService 에는 삽입 메서드가 없다 — 옮겨오면 self-invocation 으로 REQUIRES_NEW 가 죽는다" 는 문구를 그대로 둔다. 지금 뜻은 "옮겨오면 self-invocation 으로 `@Transactional` 이 죽는다"다.
