import http from 'k6/http';
import { check } from 'k6';
import { Trend } from 'k6/metrics';

// 호출 서비스(identity-server)를 호출한다. 호출 서비스는 REST 또는 gRPC 로 프로필 서비스를 조회하고
// 짧은 요약만 응답한다. 부하 도구가 받는 응답은 두 방식이 같으므로 도구의 처리 비용도 같다.
//
// TRANSPORT       rest | grpc
// SIZE            조회 건수
// CONCURRENT      동시 사용자 수를 고정할 때의 값
// RATE            초당 요청 수를 고정할 때의 값. 지정하면 CONCURRENT 는 무시한다
// MAX_CONCURRENT  초당 요청 수를 고정할 때 k6 가 사용할 최대 동시 요청 수
const { TRANSPORT, SIZE, CONCURRENT, RATE, MAX_CONCURRENT, DURATION } = __ENV;

// 호출 서비스가 측정한 프로필 서비스 왕복 시간 (마이크로초)
const upstream = new Trend('upstream_micros');

export const options = {
  scenarios: {
    lookup: RATE
      ? {
          executor: 'constant-arrival-rate',
          rate: Number(RATE),
          timeUnit: '1s',
          duration: DURATION,
          preAllocatedVUs: Number(MAX_CONCURRENT),
          maxVUs: Number(MAX_CONCURRENT),
        }
      : {
          executor: 'constant-vus',
          vus: Number(CONCURRENT),
          duration: DURATION,
        },
  },
};

export default function () {
  const response = http.get(`http://localhost:8080/lookup/${TRANSPORT}?size=${SIZE}`);
  const ok = check(response, {
    'status is 200': (r) => r.status === 200,
    'count matches': (r) => r.status === 200 && r.json('count') === Number(SIZE),
  });
  if (ok) {
    upstream.add(response.json('upstreamMicros'));
  }
}
