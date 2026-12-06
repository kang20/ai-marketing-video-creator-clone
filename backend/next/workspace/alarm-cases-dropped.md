# alarm 이행 — 체크리스트 대조 결과 (2026-11-11)

`alarm-cases.txt`(현행 30케이스) ↔ `alarm-cases-next.txt`(새 구조) 를 `comm -23` 으로 대조했다.

## 의도적으로 빠뜨린 케이스 — 2건

| 케이스 | 사유 |
|---|---|
| 설정이 없을 때(UnavailableAlarmSender) | 테스트 묶음 이름이다. `UnavailableAlarmSender` 클래스가 없어졌다 — 발송 꺼짐은 `TossAlarmSender` 가 발송 클라이언트가 없을 때의 분기로 다룬다(payment 의 `TossOrderClient` 와 같은 모양). 묶음 안의 케이스 "외부를 부르지 않고 거부한다 — …" 는 `TossAlarmSenderTest` 에 남겼다 |
| 완료 사실 수신(JobCompletedListener) | 테스트 묶음 이름이다. `JobCompletedListener` 클래스가 없어졌다 — 사건 수신은 `AlarmEventListener`, 별도 실행기로 넘기기는 `AlarmDispatchService.dispatch` 의 `@Async` 가 한다. 묶음 안의 두 케이스는 아래 "뜻이 바뀐 케이스" 로 남겼다 |

## 문구는 그대로 두고 뜻이 바뀐 케이스

| 케이스 | 지금 뜻 |
|---|---|
| 대본 완료는 대본 알림으로, 자막 완료는 영상 알림으로 옮긴다 | alarm 의 리스너가 아니라 자막 체인의 알림 선언이다(`SubtitleChainTest`, subtitle-061) — 무엇을 알릴지는 상품이 정하고 alarm 은 사건에 실린 알림 키를 그대로 보낸다(2026-11-11 사용자 결정) |
| 같은 작업의 같은 종류는 두 번 보내지 않는다 — … · 같은 작업이라도 종류가 다르면 각각 보낸다 · 발송 코드는 종류별로 찾고, 없으면 비어 있다 | "종류" 는 알림 키(`Notice`)다. `AlarmType` 은 없어졌다 |
| 완료 사실이 오면 익명키 원문으로 발송하고 접수 결과를 남긴다 | 익명키 원문으로 발송하는 축만 본다. 접수 결과는 "접수되면 발송 결과가 접수이고 사유가 없는 이력을 남긴다" 로 나눴다 |
| 접수되지 않아도 이력이 남고 재시도하지 않는다 | 다시 보내지 않는 축만 본다. 이력은 "접수되지 않으면 접수 안 됨과 사유를 이력에 남긴다" 로 나눴다 |
| 익명키를 찾지 못하면 보내지 않고 그 사유를 남긴다 | 사유를 남기는 축만 본다. 보내지 않는 축은 "익명키를 찾지 못하면 토스를 부르지 않는다" 로 나눴다 |
| 발송이 터져도 밖으로 던지지 않는다 — 던지면 작업 처리가 되돌아간다 | 운영에서는 `@Async` 가 사건을 낸 쪽과 발송을 떼어 놓고, 리스너도 넘기다 터진 예외를 삼킨다 |
| 외부를 부르지 않고 거부한다 — 없는 설정으로 부르면 실패가 네트워크 오류로 위장된다 | `UnavailableAlarmSender` 가 아니라 발송 클라이언트가 없는 `TossAlarmSender` 다 |
| mTLS 번들로 클라이언트를 조립한다 — 번들이 없으면 여기서 기동이 실패한다 | `TossAlarmSender` 생성자가 아니라 `AlarmClientConfig` 가 조립한다. 번들이 없을 때의 기동 실패는 "발송을 켰는데 인증서 번들이 없으면 기동이 실패한다" 로 나눴다 |
| 호출이 터져도 예외를 밖으로 던지지 않는다 — 던지면 보조 채널이 본류를 멈춘다 | HTTP 5xx 가 아니라 연결 실패로 본다. 5xx 는 "토스가 서버 오류로 답하면 …" 으로 나눠 서버 오류 사유를 남긴다 |
| 실패 사유에 익명키 원문이 실리지 않는다 | 토스 응답의 사유에 익명키가 섞여 와도 가려서 남기는지 본다 |
| 빈 값은 만들 수 없다 — 중복 방지 키의 절반이라 비면 키가 성립하지 않는다 | 공백 값만 본다. 없는 값은 "값이 없는 알림 대상은 만들 수 없다" 로 나눴다 |
| 알림 발송(AlarmDispatch) · 자리를 잡은 직후는 … · 접수되면 사유가 지워진다 · 긴 사유는 … · 사유가 없어도 실패로 기록된다 | 대상은 엔티티 `AlarmHistoryEntity` 다(db-core, 테이블 `alarm_histories`). 묶음 이름은 대조 키라 그대로 둔다. `claim` 팩토리 대신 생성자로 자리를 잡는다 |
| 동시에 같은 완료 통지가 둘 들어와도 발송은 한 번뿐이다 — UNIQUE 가 유일한 근거다 | 유일성 키가 (알림 대상, 알림 종류) → (알림 대상, 알림 키)다. 경쟁 스레드는 4 → 8 이다 |

## 단언이 바뀐 케이스

- **진입점** — `AlarmDispatchPort.dispatch(long, AlarmType, UserId)` → `AlarmDispatchService.dispatch(Long jobId, Long userId, JobNotice)`. 현행처럼 돌려주는 값이 없다 — 이력 단언은 저장된 이력(리포지토리)으로 한다.
- **값 타입** — `AlarmType` → `Notice`(core-model) · `JobNotice`(알림 키 + 템플릿 변수), `UserId` → `Long`.
- **발송 결과** — `SendReceipt` 는 `SendResult` 로 이름을 바꾸고 발송 코드가 더해졌다. `ok()` · `rejected(reason)` → `accepted(code)` · `rejected(code, reason)` · `unsent(reason)`. 엔티티의 `succeed` · `fail` 도 발송 코드를 받는다.
- **시각** — `Clock` 을 주입하지 않는다. 엔티티 단위 테스트는 시각을 인자로 준다.
- **발송 설정** — `AlarmProperties` 는 setter 빈이 아니라 record 다. `ssl-bundle` 설정은 없어졌다(번들 이름은 payment 와 같은 `toss-partner` 고정).
