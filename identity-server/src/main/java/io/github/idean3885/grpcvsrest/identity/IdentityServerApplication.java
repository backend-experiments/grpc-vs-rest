package io.github.idean3885.grpcvsrest.identity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** 호출 서비스. 프로필 서비스를 REST 와 gRPC 로 각각 호출한다. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class IdentityServerApplication {

  public static void main(String[] args) {
    SpringApplication.run(IdentityServerApplication.class, args);
  }
}
