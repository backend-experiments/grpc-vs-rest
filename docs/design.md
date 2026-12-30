# 실험 구성 설계

이 문서는 실험이 어떤 서비스와 모듈로 이루어지고, 전송 방식만 바꿔 비교할 수 있는 구조를 어떻게 만들었는지 답합니다. 측정 조건은 [method.md](method.md), 사례 도메인은 [domain.md](domain.md) 에 있습니다.

## 시스템 컨텍스트 다이어그램

실험 시스템을 사용하는 쪽과 주고받는 것을 보입니다.

```mermaid
flowchart LR
  U(["실험 실행자"])
  K["k6<br/>부하 도구"]
  B["브라우저<br/>개발자 도구"]
  S["실험 시스템<br/>같은 프로필 조회를<br/>REST 와 gRPC 로 제공"]
  U -->|"측정 실행"| K
  U -->|"응답 관측"| B
  K -->|"HTTP"| S
  B -->|"HTTP"| S
```

## 컨테이너 다이어그램

따로 실행되는 프로세스와 그 사이의 통신을 보입니다. 성능 측정에는 `identity-server` 와 `profile-server` 만 사용하고, 나머지는 브라우저 관측에 사용합니다.

```mermaid
flowchart LR
  K["k6"]
  B["브라우저"]
  I["identity-server<br/>호출 서비스<br/>Spring Boot :8080"]
  G["gateway<br/>grpc-gateway :8090<br/>grpc-web 프록시 :8091<br/>Go"]
  E["Envoy<br/>grpc-web 프록시<br/>:8092"]
  P["profile-server<br/>피호출 서비스<br/>Spring Boot<br/>REST :8081 · gRPC :9090"]
  K -->|"HTTP/1.1 · JSON"| I
  I -->|"HTTP/1.1 · JSON"| P
  I -->|"HTTP/2 · Protobuf"| P
  B -->|"HTTP/1.1 · JSON"| P
  B -->|"JSON 또는 grpc-web"| G
  B -->|"grpc-web"| E
  G -->|"HTTP/2 · Protobuf"| P
  E -->|"HTTP/2 · Protobuf"| P
```

게이트웨이가 Go 프로세스인 이유는 grpc-gateway 가 Go 코드를 생성하는 protoc 플러그인이고 Java 구현이 없기 때문입니다. Java 와 Go 는 `.proto` 파일 하나를 공유하고 각자 코드를 생성합니다.

## 컴포넌트 다이어그램

두 서비스의 내부를 보입니다. 육각형은 인터페이스입니다.

```mermaid
flowchart LR
  subgraph IDENTITY["identity-server"]
    direction TB
    IC["ProfileLookupController"] --> IU["ProfileLookup<br/>왕복 시간 측정"]
    IU --> PORT{{"ProfileClient"}}
    PORT --> RI["RestProfileClient<br/>RestClient · 커넥션 풀"]
    PORT --> GI["GrpcProfileClient<br/>gRPC 스텁 · 채널 1개"]
  end
  subgraph PROFILE["profile-server"]
    direction TB
    PC["ProfileController"] --> PQ["ProfileQuery"]
    PG["ProfileGrpcService"] --> PQ
    PQ --> RP{{"ProfileRepository"}}
    RP --> MEM[("InMemoryProfileRepository<br/>1,000건")]
  end
  RI -->|"HTTP/1.1 · JSON"| PC
  GI -->|"HTTP/2 · Protobuf"| PG
```

## 측정 요청의 흐름

업스트림 지연은 호출 서비스가 `ProfileClient` 를 호출하기 전후의 시각으로 계산합니다. 클라이언트의 직렬화 · 역직렬화와 커넥션을 기다린 시간이 포함됩니다.

```mermaid
sequenceDiagram
  participant K as k6
  participant I as identity-server
  participant P as profile-server
  K->>I: GET /lookup/rest 또는 /lookup/grpc (size=N)
  Note over I: 측정 시작
  alt REST
    I->>P: GET /v1/profiles (size=N)
    P-->>I: JSON N건
  else gRPC
    I->>P: ListProfiles(size=N)
    P-->>I: Protobuf N건
  end
  Note over I: 측정 끝
  I-->>K: 건수 · 첫 건 닉네임 · 업스트림 지연
```

## 조회 코드를 하나로 둔 이유

REST 서버와 gRPC 서버를 따로 만들면 조회 코드가 2벌이 되어, 측정된 차이가 전송 방식의 차이인지 구현의 차이인지 구분할 수 없습니다. 그래서 `ProfileController` 와 `ProfileGrpcService` 는 같은 `ProfileQuery` 를 호출하고 두 가지 일만 합니다.

- 도메인 객체를 응답 형식(JSON 응답 객체, Protobuf 메시지)으로 변환
- 도메인 예외를 전송 방식의 오류로 변환 (`ProfileNotFoundException` → REST 는 HTTP 404, gRPC 는 `NOT_FOUND`)

호출 서비스도 전송 방식을 `ProfileClient` 의 구현 2개로 나눴습니다. 전송 방식을 추가할 때 `ProfileLookup` 은 수정하지 않습니다.

## 레포 구성

```text
proto/             계약 (.proto 1개)과 생성된 Java 코드
profile-server/    피호출 서비스
identity-server/   호출 서비스
gateway/           grpc-gateway · grpc-web 프록시 (Go)
envoy/envoy.yaml   Envoy 설정
web/               브라우저 관측 페이지
bench/             측정 스크립트와 원자료
docs/              문서
```

두 서비스는 `proto` 에만 의존하고 서로의 코드에는 의존하지 않습니다. 레포를 나눠도 코드가 바뀌지 않아야 하기 때문입니다. 그래서 호출 서비스는 REST 응답 타입을 `ProfileHttpApi` 에 다시 선언합니다.

빌드는 Gradle 버전 카탈로그(`gradle/libs.versions.toml`)로 버전을 관리합니다. 모듈이 3개뿐이라 공통 빌드 스크립트는 두지 않았습니다.

## REST 클라이언트와 gRPC 클라이언트 비교

| 항목 | REST | gRPC |
|---|---|---|
| 계약 정의 | 인터페이스에 `@GetExchange` 선언 | `.proto` 파일 |
| 클라이언트 생성 시점 | 런타임 (`HttpServiceProxyFactory` 프록시) | 컴파일 전 (protoc 플러그인) |
| 계약 변경을 발견하는 시점 | 응답을 역직렬화하거나 값을 사용할 때 | `.proto` 를 갱신해 다시 생성한 뒤 컴파일할 때 |
| 커넥션 관리 | 커넥션 풀 | 채널 (HTTP/2 다중화) |
| 호출 코드 | `api.list(size)` | `stub.listProfiles(request)` |

사용 중인 필드가 삭제되거나 이름이 바뀌면 gRPC 는 코드를 다시 생성했을 때 컴파일 오류가 납니다. 호출 서비스가 `.proto` 를 갱신하지 않았거나 필드의 의미만 바뀐 경우는 컴파일로 발견할 수 없습니다.

## 테스트가 확인하는 것

| 테스트 | 확인하는 전제 |
|---|---|
| `ProfileServerTest` | 1,000건을 조회했을 때 REST 와 gRPC 의 응답 내용이 같음. 없는 사용자는 각 전송 방식의 오류로 응답. Protobuf 는 기본값을 직렬화하지 않음 |
| `ProfileQueryTest` | 인증 판정의 경계(70점)와 조회 순서 |
| `ProfileLookupTest` | 요청한 전송 방식의 구현을 호출하고 그 시간을 기록 |

측정 스크립트와 Go 게이트웨이에는 테스트가 없습니다.

## 게이트웨이와 관측 페이지

| 구성 요소 | 역할 |
|---|---|
| grpc-gateway `:8090` | `.proto` 의 `google.api.http` 옵션으로 생성된 코드가 JSON 요청을 gRPC 호출로 변환 |
| grpc-web 프록시 `:8091` | grpc-web 프레임의 구조를 확인하려고 직접 구현한 Go 프록시 |
| Envoy `:8092` | 직접 구현한 프록시의 응답을 표준 구현과 비교 |
| 관측 페이지 `:8000` | 5개 경로를 차례로 호출하고 본문 크기를 표로 표시 |
