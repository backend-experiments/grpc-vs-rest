package io.github.idean3885.grpcvsrest.profile.grpc;

import io.github.idean3885.grpcvsrest.profile.domain.Profile;

/** 도메인 객체를 Protobuf 메시지로 변환한다. */
final class ProfileMessages {

  private ProfileMessages() {}

  static io.github.idean3885.grpcvsrest.profile.v1.Profile from(Profile profile) {
    return io.github.idean3885.grpcvsrest.profile.v1.Profile.newBuilder()
        .setUserId(profile.userId())
        .setNickname(profile.nickname())
        .setRegion(profile.region())
        .setTrustScore(profile.trustScore())
        .setVerified(profile.verified())
        .setJoinedAt(profile.joinedAt())
        .build();
  }
}
