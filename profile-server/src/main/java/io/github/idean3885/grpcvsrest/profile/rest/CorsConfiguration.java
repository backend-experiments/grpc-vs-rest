package io.github.idean3885.grpcvsrest.profile.rest;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 다른 포트의 관측 페이지가 호출할 수 있게 모든 출처를 허용한다. 로컬 실험에서만 사용한다. */
@Configuration
public class CorsConfiguration implements WebMvcConfigurer {

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    registry.addMapping("/v1/**").allowedOrigins("*").allowedMethods("GET");
  }
}
