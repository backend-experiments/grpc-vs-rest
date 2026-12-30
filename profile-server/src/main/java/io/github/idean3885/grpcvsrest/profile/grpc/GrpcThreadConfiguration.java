package io.github.idean3885.grpcvsrest.profile.grpc;

import java.util.concurrent.Executors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnThreading;
import org.springframework.boot.grpc.server.autoconfigure.GrpcServerExecutorProvider;
import org.springframework.boot.thread.Threading;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 가상 스레드를 켜면 gRPC 요청도 가상 스레드에서 처리한다.
 *
 * <p>Spring Boot 4.1 의 gRPC 자동 설정은 spring.threads.virtual.enabled 를 반영하지 않는다. 이 설정이 없으면 REST 만
 * 가상 스레드를 사용해 비교 조건이 달라진다.
 */
@Configuration
public class GrpcThreadConfiguration {

  @Bean
  @ConditionalOnThreading(Threading.VIRTUAL)
  GrpcServerExecutorProvider virtualThreadGrpcServerExecutor() {
    var executor = Executors.newVirtualThreadPerTaskExecutor();
    return () -> executor;
  }
}
