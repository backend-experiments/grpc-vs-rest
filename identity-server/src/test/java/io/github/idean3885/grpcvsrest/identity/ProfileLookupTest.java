package io.github.idean3885.grpcvsrest.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.idean3885.grpcvsrest.identity.application.ProfileClient;
import io.github.idean3885.grpcvsrest.identity.application.ProfileLookup;
import io.github.idean3885.grpcvsrest.identity.application.Transport;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ProfileLookupTest {

  @ParameterizedTest
  @EnumSource(Transport.class)
  void 요청한_전송_방식의_구현을_호출한다(Transport transport) {
    var lookup =
        new ProfileLookup(List.of(client(Transport.GRPC, 0), client(Transport.REST, 0)));

    var result = lookup.lookup(transport, 3);

    assertThat(result.transport()).isEqualTo(transport);
    assertThat(result.firstNickname()).isEqualTo(transport.name());
    assertThat(result.count()).isEqualTo(3);
  }

  @Test
  void 구현이_없는_전송_방식은_거부한다() {
    var lookup = new ProfileLookup(List.of(client(Transport.REST, 0)));

    assertThatThrownBy(() -> lookup.lookup(Transport.GRPC, 1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 프로필_서비스를_호출한_시간을_기록한다() {
    var lookup = new ProfileLookup(List.of(client(Transport.REST, 20)));

    assertThat(lookup.lookup(Transport.REST, 1).upstreamMicros()).isGreaterThanOrEqualTo(20_000);
  }

  private static ProfileClient client(Transport transport, long delayMillis) {
    return new ProfileClient() {
      @Override
      public Transport transport() {
        return transport;
      }

      @Override
      public ProfileSummary list(int size) {
        try {
          Thread.sleep(delayMillis);
        } catch (InterruptedException e) {
          throw new IllegalStateException(e);
        }
        return new ProfileSummary(size, transport.name());
      }
    };
  }
}
