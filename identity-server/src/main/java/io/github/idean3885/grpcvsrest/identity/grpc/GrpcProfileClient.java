package io.github.idean3885.grpcvsrest.identity.grpc;

import io.github.idean3885.grpcvsrest.identity.application.ProfileClient;
import io.github.idean3885.grpcvsrest.identity.application.Transport;
import io.github.idean3885.grpcvsrest.profile.v1.ListProfilesRequest;
import io.github.idean3885.grpcvsrest.profile.v1.ProfileServiceGrpc.ProfileServiceBlockingStub;
import org.springframework.stereotype.Component;

/** gRPC 호출. RestClient 와 조건을 맞추려고 동기 스텁을 사용한다. 채널은 하나를 계속 재사용한다. */
@Component
class GrpcProfileClient implements ProfileClient {

  private final ProfileServiceBlockingStub stub;

  GrpcProfileClient(ProfileServiceBlockingStub stub) {
    this.stub = stub;
  }

  @Override
  public Transport transport() {
    return Transport.GRPC;
  }

  @Override
  public ProfileSummary list(int size) {
    var response = stub.listProfiles(ListProfilesRequest.newBuilder().setSize(size).build());
    var first = response.getProfilesCount() == 0 ? null : response.getProfiles(0).getNickname();
    return new ProfileSummary(response.getTotal(), first);
  }
}
