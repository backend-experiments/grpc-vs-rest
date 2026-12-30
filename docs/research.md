# 사전 조사

이 문서는 Spring 의 gRPC 지원이 언제 시작됐고, 브라우저와 게이트웨이에 어떤 제약이 있는지 답합니다. 측정 전에 조사한 내용이며 버전 지원 정보는 2026-12 에 다시 확인했습니다.

## gRPC 와 Spring 의 지원 시점

| 시점 | 사건 | 출처 |
|---|---|---|
| 2015 | Google 이 내부 RPC 프레임워크 Stubby 를 바탕으로 gRPC 공개 | [gRPC Motivation and Design Principles](https://grpc.io/blog/principles/) |
| 2022 | Kubernetes 1.24 에서 gRPC 헬스 프로브 beta, 1.27 에서 정식 지원 | [beta 공지](https://kubernetes.io/blog/2022/05/13/grpc-probes-now-in-beta/), [프로브 문서](https://kubernetes.io/docs/tasks/configure-pod-container/configure-liveness-readiness-startup-probes/) |
| 2024-04 | 커뮤니티 스타터 3.1.0 릴리스 (Spring Boot 3.2.4 기준) | [grpc-spring 릴리스](https://github.com/grpc-ecosystem/grpc-spring/releases) |
| 2024 | Kubernetes Gateway API v1.1 에서 `GRPCRoute` 정식 지원 | [Gateway API](https://gateway-api.sigs.k8s.io/reference/api-types/grpcroute/) |
| 2025-05-13 | Spring gRPC 가 실험 프로젝트에서 정식 프로젝트로 승격 | [Spring gRPC Promoted!](https://spring.io/blog/2025/05/13/spring-grpc-promoted/) |
| 2025-11-05 | 자동 설정의 Spring Boot 병합을 4.0 에서 4.1 로 연기 | [Spring gRPC Next Steps for 1.0.0](https://spring.io/blog/2025/11/05/spring-grpc-next-steps/) |
| 2025-12-04 | Spring gRPC 1.0.0 정식 릴리스 (Spring Boot 4 · Java 17 이상) | [Spring gRPC 1.0.0 goes GA](https://spring.io/blog/2025/12/04/spring-grpc-1/) |
| 2026-06 | Spring Boot 4.1 릴리스에 gRPC 스타터 포함 | [Spring Boot 4.1 문서](https://github.com/spring-projects/spring-boot/blob/v4.1.0/documentation/spring-boot-docs/src/docs/antora/modules/reference/pages/io/grpc.adoc) |

gRPC 는 2015년에 공개됐고 grpc-gateway v2 도 2020년에 나왔습니다. Spring 의 공식 프로젝트는 2024년에 시작돼 그 전에는 커뮤니티 스타터가 사용됐습니다.

Spring Boot 4.1 로 연기한 이유는 기술적 제약이 아니라 일정이었습니다. Spring 팀의 공지는 아래와 같습니다.

> "The original plan was to move the autoconfiguration from Spring gRPC into Spring Boot in time for the 4.0 release. Unfortunately we haven't been able to find the time to merge that change (...) most likely in an early milestone of Spring Boot 4.1."

### Spring Boot 4.1 의 gRPC 지원

Spring Boot 4.1 부터 `spring-boot-starter-grpc-server` 와 `spring-boot-starter-grpc-client` 를 제공합니다. 이 실험은 두 스타터를 사용합니다.

| Spring Boot 버전 | gRPC 스타터 |
|---|---|
| 3.5 이하 | 정식 릴리스된 공식 스타터 없음. 커뮤니티 스타터는 3.2.4 기준 릴리스가 마지막 |
| 4.0 | `org.springframework.grpc:spring-grpc-spring-boot-starter` 1.0 |
| 4.1 이상 | `org.springframework.boot:spring-boot-starter-grpc-server` · `spring-boot-starter-grpc-client` |

4.1.4 에서 설정을 확인하며 비교 조건에 영향을 주는 동작 2가지를 찾았습니다.

- **스레드 모델**: `spring.threads.virtual.enabled` 가 gRPC 서버에는 적용되지 않습니다. 가상 스레드를 사용하려면 `GrpcServerExecutorProvider` 를 등록해야 합니다.
- **커넥션 수**: 클라이언트 채널의 기본 부하 분산 정책이 `round_robin` 이라 주소마다 커넥션을 엽니다. `localhost` 는 IPv4 · IPv6 주소로 해석돼 커넥션이 2개 열렸습니다. 이 실험은 `127.0.0.1` 을 지정해 1개로 고정했습니다.

## 브라우저의 gRPC 제약

gRPC 는 호출 상태(`grpc-status` · `grpc-message`)를 응답 본문 뒤의 HTTP/2 trailer 에 담습니다. 브라우저의 `fetch` 와 `XMLHttpRequest` 는 trailer 를 읽는 API 를 제공하지 않고 HTTP/2 프레임을 제어할 수도 없습니다. 그래서 브라우저와 gRPC 서버 사이에는 변환 계층이 필요합니다.

| 방식 | 브라우저 → 중간 계층 | 중간 계층 → 서버 | 개발자 도구에 보이는 것 |
|---|---|---|---|
| REST | HTTP/1.1 · JSON | 중간 계층 없음 | JSON |
| grpc-gateway | HTTP/1.1 · JSON | HTTP/2 · Protobuf | JSON |
| grpc-web 과 Envoy | HTTP/1.1 · Protobuf 프레임 | HTTP/2 · Protobuf | 바이너리 |

## 공개된 성능 수치가 서로 다른 이유

「REST 대비 7 ~ 10배」, 「작은 페이로드에서 지연 최대 77% 감소, 큰 페이로드에서는 15%」, 「직렬화 크기 10배 감소」 같은 수치가 함께 인용되고 gRPC 가 더 느렸다는 결과도 있습니다. 이 수치들의 출처는 기록에 남아 있지 않아, 여기서는 수치가 다양하다는 예로만 적습니다. 차이를 만드는 조건은 아래와 같습니다.

- **커넥션 재사용**: REST 의 keep-alive 를 끄면 REST 에만, 요청마다 gRPC 채널을 만들면 gRPC 에만 연결 비용이 반복됩니다.
- **워밍업**: JVM 의 첫 호출에는 클래스 로딩과 JIT 컴파일 전 실행이 포함됩니다.
- **응답 크기**: 응답이 작으면 직렬화 비용의 비중이 작아 차이가 작게 나타날 수 있습니다.
- **DB 조회**: DB 왕복이 수 밀리초이면 전송 방식의 차이가 전체 지연에서 차지하는 비중이 작습니다.

이 실험은 조건을 고정하고 조건별 수치를 따로 기록했습니다. 조건은 [method.md](method.md) 에 있습니다.

## grpc-gateway 와 서비스 메시

Istio 의 데이터 플레인인 Envoy 에는 grpc-gateway 처럼 JSON 과 gRPC 를 변환하는 `grpc_json_transcoder` 필터가 있습니다. 그래서 서비스 메시가 있으면 grpc-gateway 가 중복으로 보이지만 적용하는 위치가 다릅니다.

| 항목 | grpc-gateway | Envoy `grpc_json_transcoder` |
|---|---|---|
| 형태 | 빌드할 때 생성되는 Go 코드 | 프록시에 내장된 필터 |
| 배포 단위 | Go 서버이면 같은 프로세스에 포함 가능 | 사이드카 설정 |
| 계약 전달 | 서비스와 함께 배포 | 컴파일된 descriptor 를 프록시 설정에 전달 |
| 계약 변경 | 서비스 재배포 | 메시 설정 변경 |

이 실험은 서버가 Java 이므로 grpc-gateway 를 별도 Go 프로세스로 실행합니다.

Istio 에서 변환 필터를 사용할 때는 관리할 것이 늘어납니다.

- **전용 API 없음**: `EnvoyFilter` 로 설정합니다. Istio 의 내부 구현에 의존하므로 Envoy 버전이 바뀌면 동작이 달라질 수 있습니다.
- **descriptor 전달**: Envoy 는 `.proto` 를 직접 읽지 않아 컴파일된 descriptor 가 필요합니다. Kubernetes 애노테이션에 넣으면 256KB 제한을 받습니다.
- **계약마다 설정 필요**: 계약을 바꿀 때 인프라 설정도 변경해야 합니다.

서비스 메시는 JSON 변환과 별개로 gRPC 에 도움이 됩니다. HTTP/2 는 커넥션을 오래 유지하므로 L4 로드밸런싱에서는 요청이 일부 서버에 몰릴 수 있습니다. Envoy 는 요청 단위(L7)로 분산하고 mTLS · 재시도 · 타임아웃 · 관측 기능을 제공합니다.

이 실험에서 Envoy 는 JSON 변환이 아니라 직접 구현한 grpc-web 프록시의 응답을 표준 구현과 비교하는 데 사용했습니다.

출처: [Envoy grpc_json_transcoder](https://www.envoyproxy.io/docs/envoy/latest/configuration/http/http_filters/grpc_json_transcoder_filter) · [grpc-gateway 튜토리얼](https://grpc-ecosystem.github.io/grpc-gateway/docs/tutorials/adding_annotations/) · [grpc-transcoder](https://github.com/tetratelabs/istio-tools/blob/master/grpc-transcoder/README.md) · [Istio 1.9 업그레이드 노트](https://istio.io/latest/news/releases/1.9.x/announcing-1.9/upgrade-notes/) · [istio#18371](https://github.com/istio/istio/issues/18371)
