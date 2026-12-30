# 브라우저 구간의 gRPC 응답

이 문서는 브라우저가 게이트웨이나 프록시를 거쳐 받는 gRPC 응답이 어떤 형태인지 답합니다. curl 로 받은 응답을 정리했으며, 원자료는 `bench/results/gateway-responses.txt` 입니다. 브라우저 화면으로 확인하는 방법은 [bench/README.md](../bench/README.md) 「브라우저 관측」에 있습니다.

## 비교한 경로

```mermaid
flowchart LR
  B["브라우저 또는 curl"]
  B -->|"HTTP/1.1 · JSON"| R["profile-server REST :8081"]
  B -->|"HTTP/1.1 · JSON"| GW["grpc-gateway :8090"]
  B -->|"HTTP/1.1 · grpc-web"| GP["Go 프록시 :8091"]
  B -->|"HTTP/1.1 · grpc-web"| EV["Envoy :8092"]
  GW -->|"HTTP/2 · Protobuf"| G["profile-server gRPC :9090"]
  GP -->|"HTTP/2 · Protobuf"| G
  EV -->|"HTTP/2 · Protobuf"| G
```

Go 프록시는 프레임 구조를 확인하려고 Envoy `grpc_web` 필터의 역할을 최소로 구현한 것입니다(`gateway/grpcweb.go`). 경로별 본문 크기는 [results.md](results.md) 「직렬화 크기 비교」에 있습니다.

## grpc-gateway 의 응답

클라이언트는 JSON 을 받습니다. 게이트웨이를 경유했다는 것은 응답 헤더로 알 수 있습니다. `Grpc-Metadata-` 헤더는 grpc-gateway 가 서버의 gRPC 메타데이터를 전달한 것이고, `X-Served-By` 는 구분하기 쉽도록 이 실험이 추가한 것입니다.

```text
Grpc-Metadata-Content-Type: application/grpc
Grpc-Metadata-Grpc-Accept-Encoding: gzip
X-Served-By: grpc-gateway
```

같은 데이터를 REST 응답과 비교하면 두 가지가 다릅니다.

```text
REST         : "verified":false,"joinedAt":1700000000000
grpc-gateway : "verified":false, "joinedAt":"1700000000000"
```

- **따옴표 (건당 2 B)**: Protobuf 의 JSON 변환 규칙은 64비트 정수를 문자열로 표현합니다. JavaScript 의 `number` 가 2^53 을 넘는 정수를 정확히 표현하지 못하기 때문입니다.
- **쉼표 뒤의 공백 (건당 6 B)**: Go 의 `protojson` 은 출력 형식에 의존하지 못하도록 공백을 넣을지를 빌드마다 다르게 정합니다. 다시 빌드하면 본문 크기가 달라질 수 있습니다.

grpc-gateway 를 사용하면 클라이언트 구간의 본문은 작아지지 않습니다. 대신 기존 REST 클라이언트를 유지하면서 서버를 gRPC 로 바꿀 수 있습니다.

## grpc-web 의 프레임 구조

3건을 요청한 응답의 앞부분입니다.

```text
00 00 00 00 90 0a 2c 0a 0a 75 73 65 72 2d 30 30 30 30 30 ...

00              프레임 종류: 데이터
00 00 00 90     프레임 길이 144
0a              필드 1 (profiles), 길이가 있는 타입
2c              Profile 메시지 길이 44
0a              필드 1 (user_id), 길이가 있는 타입
0a              문자열 길이 10
75 73 ... 30    "user-00000"
```

필드 이름은 없고 필드 번호와 타입을 나타내는 태그만 있습니다. JSON 은 항목마다 `"userId"` · `"nickname"` 같은 이름을 반복하므로 본문이 커집니다.

응답 끝에는 호출 상태를 담은 trailer 프레임이 있습니다.

```text
80 00 00 00 10  grpc-status: 0

80              프레임 종류: trailer
00 00 00 10     길이 16
```

Go 프록시와 Envoy 의 응답은 1 B 다릅니다. Envoy 는 `grpc-status:0` 처럼 콜론 뒤에 공백을 넣지 않습니다. 데이터 프레임은 같습니다.

요청도 같은 형식입니다. 첫 5바이트가 프레임 종류와 길이이고, `08 03` 이 필드 1(`size`)의 값 3 입니다.

```bash
printf '\x00\x00\x00\x00\x02\x08\x03' | curl -X POST \
  -H 'Content-Type: application/grpc-web+proto' --data-binary @- \
  "http://localhost:8091/profile.v1.ProfileService/ListProfiles" | xxd
```

base64 모드는 같은 프레임을 문자열로 변환하므로 100건에서 4,886 B 가 6,516 B 로 33% 커집니다.

## CORS 사전 요청

페이지와 API 의 출처(origin)가 다르면 브라우저는 grpc-web 호출 전에 `OPTIONS` 요청(CORS 사전 요청)을 보냅니다. `Content-Type: application/grpc-web+proto` 와 `X-Grpc-Web` 헤더가 단순 요청(simple request)의 조건을 만족하지 않기 때문입니다. REST 와 grpc-gateway 의 GET 요청은 조건을 만족해 사전 요청이 없습니다.

본문이 작아져도 사전 요청의 왕복 비용이 추가됩니다. 줄이는 방법은 2가지입니다.

- **캐시**: `Access-Control-Max-Age` 로 사전 요청 결과를 캐시합니다. 지정하지 않으면 5초입니다. Go 프록시는 `1728000`(20일)을 응답하지만 브라우저에 상한이 있어 Chromium 은 2시간, Firefox 는 24시간까지만 캐시합니다([MDN](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Access-Control-Max-Age)).
- **같은 출처**: 프록시를 페이지와 같은 출처에 두면 사전 요청이 발생하지 않습니다.

curl 은 CORS 를 적용하지 않습니다. 이 실험에서는 두 프록시가 사전 요청에 응답하는 것까지 확인했고, 브라우저에서의 왕복 시간은 측정하지 않았습니다.

브라우저가 gRPC 를 직접 호출할 수 없는 이유는 [research.md](research.md) 「브라우저의 gRPC 제약」에 있습니다.
