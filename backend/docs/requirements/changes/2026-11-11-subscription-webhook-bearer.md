# 구독 웹훅은 Bearer 스킴으로 온 시크릿도 받는다
> 2026-11-11 · subscription.md

- 변경: (subscription 웹훅 수신) 진위는 Basic 값을 대조한다 → Basic 또는 Bearer 값을 대조한다
- 추가: (subscription 웹훅 수신) 전제: 토스는 콘솔에 넣은 값을 인코딩하지 않고 Bearer 스킴으로 싣는다
- 변경: subscription-008 — Basic 스킴이 아니면 거부 → Basic · Bearer 스킴이 아니면 거부
- 추가: subscription-060
- 변경: (subscription 웹훅 시크릿) 설정 값에는 Basic 스킴을 넣지 않는다 → 스킴을 넣지 않는다. 콘솔에 넣은 값 그대로다
- 계기: 콘솔 콜백 검증이 계속 AUTH_002 로 실패했다. 진단 로그로 보니 토스가 `Bearer <콘솔 값>` 으로 보냈다(값 길이 일치). 문서의 "Basic · base64 인코딩" 과 달랐다
