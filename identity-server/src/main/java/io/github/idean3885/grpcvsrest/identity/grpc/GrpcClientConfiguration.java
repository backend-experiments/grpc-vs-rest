package io.github.idean3885.grpcvsrest.identity.grpc;

import io.github.idean3885.grpcvsrest.profile.v1.ProfileServiceGrpc.ProfileServiceBlockingStub;
import org.springframework.context.annotation.Configuration;
import org.springframework.grpc.client.ImportGrpcClients;

/** 채널 설정은 application.yml 의 spring.grpc.client.channel.profile 에 있다. */
@Configuration
@ImportGrpcClients(target = "profile", types = ProfileServiceBlockingStub.class)
class GrpcClientConfiguration {}
