package io.github.idean3885.grpcvsrest.profile.rest;

import io.github.idean3885.grpcvsrest.profile.application.ProfileNotFoundException;
import io.github.idean3885.grpcvsrest.profile.application.ProfileQuery;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 경로는 .proto 의 google.api.http 옵션과 같아 grpc-gateway 와 같은 주소로 비교할 수 있다. */
@RestController
@RequestMapping("/v1/profiles")
public class ProfileController {

  private final ProfileQuery profileQuery;

  public ProfileController(ProfileQuery profileQuery) {
    this.profileQuery = profileQuery;
  }

  @GetMapping("/{userId}")
  public ProfileResponse get(@PathVariable String userId) {
    return ProfileResponse.from(profileQuery.get(userId));
  }

  @GetMapping
  public ProfileResponse.Page list(@RequestParam(defaultValue = "1") int size) {
    return ProfileResponse.Page.from(profileQuery.list(size));
  }

  @ExceptionHandler
  public ProblemDetail handle(ProfileNotFoundException e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
  }
}
