package io.github.idean3885.grpcvsrest.identity.web;

import io.github.idean3885.grpcvsrest.identity.application.ProfileLookup;
import io.github.idean3885.grpcvsrest.identity.application.Transport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 전송 방식을 경로로 나눠 같은 프로세스에서 두 방식을 호출할 수 있게 한다. */
@RestController
public class ProfileLookupController {

  private final ProfileLookup profileLookup;

  public ProfileLookupController(ProfileLookup profileLookup) {
    this.profileLookup = profileLookup;
  }

  @GetMapping("/lookup/rest")
  public ProfileLookup.Result rest(@RequestParam(defaultValue = "1") int size) {
    return profileLookup.lookup(Transport.REST, size);
  }

  @GetMapping("/lookup/grpc")
  public ProfileLookup.Result grpc(@RequestParam(defaultValue = "1") int size) {
    return profileLookup.lookup(Transport.GRPC, size);
  }
}
