package io.github.idean3885.grpcvsrest.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.idean3885.grpcvsrest.profile.application.ProfileNotFoundException;
import io.github.idean3885.grpcvsrest.profile.application.ProfileQuery;
import io.github.idean3885.grpcvsrest.profile.domain.Profile;
import io.github.idean3885.grpcvsrest.profile.memory.InMemoryProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 두 전송 방식이 함께 사용하는 조회를 서버 없이 확인한다. */
class ProfileQueryTest {

  private final ProfileQuery profileQuery = new ProfileQuery(new InMemoryProfileRepository());

  @ParameterizedTest
  @CsvSource({"0,false", "69,false", "70,true", "100,true"})
  void 신뢰_점수_70점부터_인증된다(int trustScore, boolean verified) {
    assertThat(new Profile("user", "닉네임", "지역A", trustScore, 0).verified()).isEqualTo(verified);
  }

  @Test
  void 요청한_건수만큼_순서대로_조회한다() {
    assertThat(profileQuery.list(3))
        .extracting(Profile::userId)
        .containsExactly("user-00000", "user-00001", "user-00002");
    assertThat(profileQuery.list(0)).isEmpty();
  }

  @Test
  void 없는_사용자는_예외로_알린다() {
    assertThatThrownBy(() -> profileQuery.get("absent"))
        .isInstanceOf(ProfileNotFoundException.class);
  }
}
