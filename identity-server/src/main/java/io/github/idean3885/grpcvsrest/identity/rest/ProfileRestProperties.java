package io.github.idean3885.grpcvsrest.identity.rest;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param baseUrl 프로필 서비스의 REST 주소
 * @param maxConnections REST 커넥션 풀의 최대 커넥션 수
 */
@ConfigurationProperties("profile.rest")
public record ProfileRestProperties(String baseUrl, int maxConnections) {}
