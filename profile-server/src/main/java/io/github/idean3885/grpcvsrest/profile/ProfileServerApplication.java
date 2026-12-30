package io.github.idean3885.grpcvsrest.profile;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 피호출 서비스. 같은 조회를 REST(8081)와 gRPC(9090)로 제공한다. */
@SpringBootApplication
public class ProfileServerApplication {

  public static void main(String[] args) {
    SpringApplication.run(ProfileServerApplication.class, args);
  }
}
