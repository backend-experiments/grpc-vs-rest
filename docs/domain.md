# 사례 도메인

이 문서는 사례 도메인에 무엇을 두고 무엇을 제외했는지 답합니다. 구성은 [design.md](design.md) 에 있습니다.

## 도메인을 2개로 나눈 이유

서비스 간 통신을 비교하려면 호출하는 쪽과 호출받는 쪽이 별개 프로세스여야 합니다.

| 도메인 | 역할 | 서버 |
|---|---|---|
| `profile` | 조회 대상 데이터를 가진 피호출 서비스. REST 와 gRPC 를 함께 제공 | `:8081` REST, `:9090` gRPC |
| `identity` | 프로필을 조회하는 호출 서비스. 같은 유스케이스를 두 전송 방식으로 실행 | `:8080` |

## 모델

도메인 객체는 `Profile` 하나이고 식별자는 `userId` 입니다.

| `Profile` 필드 | 타입 | 뜻 |
|---|---|---|
| `userId` | String | 사용자 식별자 |
| `nickname` | String | 닉네임 |
| `region` | String | 지역 |
| `trustScore` | int | 신뢰 점수. 인증 판정에 사용 |
| `joinedAt` | long | 가입 시각 (epoch milli) |

호출 서비스는 도메인 객체 없이 호출 결과의 요약(`ProfileLookup.Result`)만 응답합니다.

| `ProfileLookup.Result` 필드 | 타입 | 뜻 |
|---|---|---|
| `transport` | `REST` 또는 `GRPC` | 사용한 전송 방식 |
| `count` | int | 받은 프로필 건수 |
| `firstNickname` | String | 첫 건의 닉네임. 응답을 역직렬화했는지 확인하는 값 |
| `upstreamMicros` | long | 업스트림 지연 (µs) |

## 인증 판정

인증 여부 `verified` 는 저장하지 않고 신뢰 점수로 계산합니다.

```java
public boolean verified() {
  return trustScore >= VERIFIED_THRESHOLD;
}
```

기준은 70점입니다. 판정을 컨트롤러와 gRPC 서비스에 각각 구현하면 REST 와 gRPC 의 로직이 달라질 수 있으므로 도메인 한 곳에 두었습니다.

## 필드 이름 대응

`.proto` 는 `snake_case`, Java 는 `camelCase` 를 사용합니다. `nickname` 과 `region` 은 이름이 같습니다.

| `.proto` 필드 | 도메인 | 비고 |
|---|---|---|
| `user_id` | `userId` | |
| `trust_score` | `trustScore` | |
| `verified` | `verified()` | 도메인에는 필드가 없고, 메시지를 만들 때 계산한 값을 저장 |
| `joined_at` | `joinedAt` | |

## 제외한 것

| 제외한 것 | 이유 |
|---|---|
| 프로필 생성 · 수정 | 조회만으로 응답 크기를 바꿀 수 있음 |
| 트랜잭션 · 동시성 제어 | 상태를 바꾸지 않아 필요 없고, 잠금 대기가 측정값에 섞임 |
| DB · JPA | DB 왕복 지연이 전송 방식의 차이를 가림 |
| 도메인 이벤트 | 서비스 간 결합은 측정 대상이 아님 |
| 인증 · 인가 · TLS | 암호화와 토큰 검증 비용이 전송 방식의 차이에 섞임 |
