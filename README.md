# grpc-vs-rest

서비스 간 호출을 REST 에서 gRPC 로 바꾸면 응답 크기와 커넥션 수에 따라 처리량 · 지연 · 자원 사용이 어떻게 달라지는지 측정합니다

## 동기

공개된 gRPC 성능 수치는 측정 조건에 따라 크게 달라, 조건을 모른 채 전환하면 성능이 나아지지 않아도 원인을 특정할 수 없습니다

## 방법

사용자 프로필 조회를 사례로 삼았습니다. 호출 서비스가 같은 조회를 REST(HTTP/1.1 · JSON)와 gRPC(HTTP/2 · Protobuf)로 각각 요청하게 하고, 응답 크기 · 스레드 모델 · 커넥션 수를 바꿔 가며 측정합니다.

| 비교 | 확인하는 것 | 비교한 대상 |
|---|---|---|
| 응답 크기 비교 | 응답이 1건일 때와 1,000건일 때 처리량 · 지연 · 요청당 CPU · 커넥션 수 | REST 와 gRPC, 각각 플랫폼 스레드 · 가상 스레드 |
| 커넥션 제한 비교 | 커넥션 수를 제한하고 요청률을 올릴 때 지연과 처리하지 못한 요청 수 | REST(커넥션 1개), REST(커넥션 4개), gRPC(커넥션 1개) |
| 직렬화 크기 비교 | 같은 응답의 본문 크기 | REST, grpc-gateway, grpc-web |

비교 기준은 「REST」입니다. 상세는 [docs/method.md](docs/method.md) 에 있습니다.

## 결과

측정 전입니다. 예측과 판정 기준은 [docs/method.md](docs/method.md) 에 있습니다.

## 문서

| 문서 | 답하는 질문 |
|---|---|
| [docs/method.md](docs/method.md) | 무엇을 같게 두고 무엇을 바꿨으며, 어떤 결과가 나오면 예측을 기각하나 |
| [docs/design.md](docs/design.md) | 실험은 어떤 서비스로 이루어지고, 전송 방식만 바꾸는 구조를 어떻게 만들었나 |
| [docs/domain.md](docs/domain.md) | 사례 도메인에 무엇을 두고 무엇을 제외했나 |
| [docs/research.md](docs/research.md) | Spring 의 gRPC 지원은 언제 시작됐고, 브라우저와 게이트웨이에는 어떤 제약이 있나 |
| [bench/README.md](bench/README.md) | 실험을 어떻게 실행하고 측정값을 어떻게 읽나 |
