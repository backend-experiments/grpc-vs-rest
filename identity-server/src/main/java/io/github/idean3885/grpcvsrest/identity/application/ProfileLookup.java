package io.github.idean3885.grpcvsrest.identity.application;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** 요청받은 전송 방식으로 프로필 서비스를 호출하고 왕복 시간을 측정한다. */
@Service
public class ProfileLookup {

  private final Map<Transport, ProfileClient> clients;

  public ProfileLookup(List<ProfileClient> clients) {
    this.clients =
        clients.stream().collect(Collectors.toMap(ProfileClient::transport, Function.identity()));
  }

  public Result lookup(Transport transport, int size) {
    var client = clients.get(transport);
    if (client == null) {
      throw new IllegalArgumentException("unsupported transport: " + transport);
    }
    var startedAt = System.nanoTime();
    var summary = client.list(size);
    var elapsed = System.nanoTime() - startedAt;
    return new Result(
        transport,
        summary.count(),
        summary.firstNickname(),
        TimeUnit.NANOSECONDS.toMicros(elapsed));
  }

  /**
   * 호출 결과의 요약. 프로필 원본을 담지 않아야 부하 도구까지의 직렬화 비용이 측정 구간을 가리지 않는다.
   *
   * @param upstreamMicros 프로필 서비스 왕복 시간 (마이크로초)
   */
  public record Result(
      Transport transport, int count, String firstNickname, long upstreamMicros) {}
}
