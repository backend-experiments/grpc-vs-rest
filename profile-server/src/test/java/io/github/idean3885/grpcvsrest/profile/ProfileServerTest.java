package io.github.idean3885.grpcvsrest.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.idean3885.grpcvsrest.profile.v1.GetProfileRequest;
import io.github.idean3885.grpcvsrest.profile.v1.ListProfilesRequest;
import io.github.idean3885.grpcvsrest.profile.v1.ListProfilesResponse;
import io.github.idean3885.grpcvsrest.profile.v1.Profile;
import io.github.idean3885.grpcvsrest.profile.v1.ProfileServiceGrpc;
import com.google.protobuf.util.JsonFormat;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.grpc.server.lifecycle.GrpcServerLifecycle;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** 서버를 실행해 REST 와 gRPC 가 같은 내용을 응답하는지 확인한다. */
@SpringBootTest(
    webEnvironment = WebEnvironment.RANDOM_PORT,
    properties = {"spring.grpc.server.port=0", "spring.threads.virtual.enabled=true"})
class ProfileServerTest {

  @LocalServerPort private int restPort;
  @Autowired private GrpcServerLifecycle grpcServer;

  private ManagedChannel channel;
  private ProfileServiceGrpc.ProfileServiceBlockingStub grpc;
  private RestClient rest;

  @BeforeEach
  void connect() {
    channel =
        ManagedChannelBuilder.forAddress("localhost", grpcServer.getPort()).usePlaintext().build();
    grpc = ProfileServiceGrpc.newBlockingStub(channel);
    rest = RestClient.create("http://localhost:" + restPort);
  }

  @AfterEach
  void disconnect() {
    channel.shutdownNow();
  }

  @Test
  void REST_와_gRPC_의_응답_내용이_같다() throws Exception {
    var json = rest.get().uri("/v1/profiles?size=1000").retrieve().body(String.class);
    var fromRest = ListProfilesResponse.newBuilder();
    JsonFormat.parser().merge(json, fromRest);

    var fromGrpc = grpc.listProfiles(ListProfilesRequest.newBuilder().setSize(1000).build());

    assertThat(fromGrpc.getProfilesCount()).isEqualTo(1000);
    assertThat(fromRest.build()).isEqualTo(fromGrpc);
  }

  @Test
  void 없는_사용자는_전송_방식의_오류로_응답한다() {
    assertThatThrownBy(
            () -> rest.get().uri("/v1/profiles/absent").retrieve().toBodilessEntity())
        .isInstanceOf(HttpClientErrorException.NotFound.class);
    assertThatThrownBy(
            () -> grpc.getProfile(GetProfileRequest.newBuilder().setUserId("absent").build()))
        .satisfies(
            e ->
                assertThat(Status.fromThrowable(e).getCode()).isEqualTo(Status.Code.NOT_FOUND));
  }

  @Test
  void Protobuf_는_기본값을_직렬화하지_않는다() {
    var unset = Profile.newBuilder().setUserId("user").build();
    var zero = unset.toBuilder().setTrustScore(0).build();

    assertThat(zero.getSerializedSize()).isEqualTo(unset.getSerializedSize());
  }
}
