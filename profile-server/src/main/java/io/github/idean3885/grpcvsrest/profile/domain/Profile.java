package io.github.idean3885.grpcvsrest.profile.domain;

/** 프로필. 인증 여부는 저장하지 않고 신뢰 점수로 계산한다. */
public record Profile(
    String userId, String nickname, String region, int trustScore, long joinedAt) {

  private static final int VERIFIED_THRESHOLD = 70;

  public boolean verified() {
    return trustScore >= VERIFIED_THRESHOLD;
  }
}
