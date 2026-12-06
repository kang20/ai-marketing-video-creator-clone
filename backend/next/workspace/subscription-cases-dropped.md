# subscription 이행 — 체크리스트 대조 결과 (2026-10-13)

`subscription-cases.txt`(현행 81케이스) ↔ `subscription-cases-next.txt`(새 구조) 를 `comm -23` 으로 대조했다.

## 의도적으로 빠뜨린 케이스 — 6건

| 케이스 | 사유 |
|---|---|
| S6 — 같은 주문의 재지급은 오류가 아니라 멱등 성공이다 — 구독은 한 행뿐 | 사용자 결정(2026-10-13, subscription 요구 "구독 개시") — 같은 주문의 개시가 다시 오면 실패한다(credit 선례). 재요청·동시 요청은 payment 가 거른다. 대체 케이스: "같은 주문의 개시가 다시 오면 실패한다" · "같은 주문의 개시가 다시 와도 구독은 한 행뿐이고 만료를 다시 밀지 않는다" |
| S6 — 같은 주문의 동시 개시는 한 행으로 수렴하고 아무도 예외로 끝나지 않는다 | 같은 결정 — 진 쪽은 유일성 제약으로 실패한다. 대체 케이스: "같은 주문의 동시 개시는 한 행으로 수렴하고 진 쪽은 실패한다" |
| S6 — order_id 경쟁에 지면 승자 행으로 접어 멱등 성공한다 — 예외가 나가지 않는다 | 같은 결정 — 경쟁에서 진 쪽을 승자로 접는 `UniqueRace` 를 구독 개시에서 쓰지 않는다 |
| 경쟁이 아닌 제약 위반(NOT NULL)은 멱등 성공으로 둔갑하지 않고 그대로 터진다 | 같은 결정 — 구독 개시가 `UniqueRace` 를 쓰지 않아 제약 위반은 종류와 무관하게 그대로 실패한다. 검사 대상이 없다 |
| S6 — 이미 그 주문의 구독이 있으면 삽입을 시도하지 않는다 | 같은 결정 — 선판정 조회(`findByOrderId`)를 없앴다. 유일성 제약이 판정한다 |
| S4 — 두 지급 이벤트 모두 동기 수신이라 발행 레지스트리에 기록되지 않는다 | 지급 사실 이벤트(`SubscriptionGranted`)와 발행 레지스트리(`event_publication`)가 없다(refactoring.md "옮기면서 바꾸는 것" — payment 가 이용권 지급을 같은 트랜잭션에서 직접 호출한다) |

## 문구는 그대로 두고 뜻이 바뀐 케이스

| 케이스 | 지금 뜻 |
|---|---|
| 개시 시 추정 만료는 주입된 Clock 기준 +31일이다 | `Clock` 을 주입하지 않는다. 추정 만료가 개시 직전·직후 JVM 시각 +31일 사이에 있는지 본다 |
| S1 — 개시하면 ACTIVE · 결제일+31일 추정 만료 · 웹훅 미수신으로 태어난다 | "결제일+31일" 축은 위 케이스가 본다. 이 케이스는 활성 · 자동 갱신 · 웹훅 미수신 · 사용자 · 주문 식별자를 본다 |
| S3 — 같은 구독 주문의 재요청은 이벤트를 다시 발행하지 않고 구독도 하나뿐이다 | 이벤트가 아니라 이용권 지급 직접 호출이다. payment 가 재요청에서 이용권 지급을 다시 요청하지 않아 구독은 하나뿐이다 |
| S13 — 구독 이력이 없으면(null) 닫힌다 · S14 — 구독 이력이 없으면(null) 미확인이 아니다 | 판정에 null 계약을 넘기지 않는다. 그 사용자의 계약이 없으면 기간권 판정이 살아 있지 않음으로 답한다(`SubscriptionCheckService.check`) |
| S13 · S14 · S15 의 accessible · stale · 게이트 | `AccessGate` 를 도메인 모델 `Subscription` 의 `isAlive(now)` · `isStale(now)` 로 옮겼다. 상태를 갖지 않는 record 이고 판정 시각을 인자로 받는다 |
| start · applyClientSnapshot · applyWebhook · hasMissedWebhook | 엔티티 `SubscriptionEntity` 의 생성자와 메서드다. 구독 상태 필드는 `BaseEntity.status` 와 겹치지 않게 `subscriptionStatus`(`subscription_status` 열)다 |
| 구독 지급은 이벤트를 발행하지 않고 잔량 행도 생기지 않는다 (credit) | credit 이행에서 7 단계로 미룬 케이스다. 기간권 지급이 횟수권 잔고 · 지급 이력을 건드리지 않는다는 뜻으로 되살렸다(`SubscriptionGrantFlowTest`) |

## 단언이 바뀐 케이스

- **예외 타입** — `BusinessException(ErrorCode.AUTH_002 · COMMON_001)` → `CoreException(ErrorType.INVALID_TOKEN · INVALID_REQUEST)`. 코드 값(`AUTH_002` · `COMMON_001`)은 그대로다.
- **응답 봉투** — 오류 응답은 `$.code` → `$.error.code`. 성공은 그대로 204 본문 없음이다.
- **진입점** — `SubscriptionGrantPort.start(UserId, OrderId)` → `SubscriptionService.grant(Long, String)`, `SubscriptionStatusPort.handleWebhook · recheck` → `SubscriptionStatusService.handleWebhook(String, SubscriptionWebhook)` · `recheck(UserContext, SubscriptionRecheck)`. 흐름 테스트는 `PaymentPurchasePort.grant` → `PaymentService.grant(UserContext, String)`.
- **로그 확인** — logback `ListAppender` → `OutputCaptureExtension`. 경고 문구는 "웹훅을 놓쳤다" · "클라이언트 값으로 구독을 임시 보정했다"로 바뀌었다.
- **시각** — 고정 `Clock` 대신 지난 만료(지금 −10일)의 데이터를 직접 만들어 상태 미확인을 재현한다.
