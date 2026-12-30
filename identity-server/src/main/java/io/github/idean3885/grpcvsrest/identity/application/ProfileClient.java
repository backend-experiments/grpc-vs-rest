package io.github.idean3885.grpcvsrest.identity.application;

/** 프로필 서비스 호출. 전송 방식마다 구현이 하나씩 있다. */
public interface ProfileClient {

  Transport transport();

  ProfileSummary list(int size);

  /**
   * @param count 받은 건수
   * @param firstNickname 첫 건의 닉네임. 응답을 실제로 역직렬화했는지 확인하는 값
   */
  record ProfileSummary(int count, String firstNickname) {}
}
