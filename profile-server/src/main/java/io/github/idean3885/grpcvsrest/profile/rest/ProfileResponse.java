package io.github.idean3885.grpcvsrest.profile.rest;

import io.github.idean3885.grpcvsrest.profile.domain.Profile;
import java.util.List;

/** 필드 구성은 .proto 의 Profile 과 같다. 다르면 JSON 과 Protobuf 의 크기를 비교할 수 없다. */
public record ProfileResponse(
    String userId,
    String nickname,
    String region,
    int trustScore,
    boolean verified,
    long joinedAt) {

  static ProfileResponse from(Profile profile) {
    return new ProfileResponse(
        profile.userId(),
        profile.nickname(),
        profile.region(),
        profile.trustScore(),
        profile.verified(),
        profile.joinedAt());
  }

  public record Page(List<ProfileResponse> profiles, int total) {

    static Page from(List<Profile> profiles) {
      return new Page(profiles.stream().map(ProfileResponse::from).toList(), profiles.size());
    }
  }
}
