package io.github.idean3885.grpcvsrest.identity.rest;

import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

/** 프로필 서비스의 REST 계약. 피호출 서비스의 클래스에 의존하지 않도록 응답 타입을 다시 선언한다. */
interface ProfileHttpApi {

  @GetExchange("/v1/profiles")
  Page list(@RequestParam("size") int size);

  record Page(List<Item> profiles, int total) {}

  record Item(
      String userId,
      String nickname,
      String region,
      int trustScore,
      boolean verified,
      long joinedAt) {}
}
