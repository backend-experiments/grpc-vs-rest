package io.github.idean3885.grpcvsrest.profile.grpc;

import io.github.idean3885.grpcvsrest.profile.application.ProfileNotFoundException;
import io.github.idean3885.grpcvsrest.profile.application.ProfileQuery;
import io.github.idean3885.grpcvsrest.profile.v1.GetProfileRequest;
import io.github.idean3885.grpcvsrest.profile.v1.ListProfilesRequest;
import io.github.idean3885.grpcvsrest.profile.v1.ListProfilesResponse;
import io.github.idean3885.grpcvsrest.profile.v1.Profile;
import io.github.idean3885.grpcvsrest.profile.v1.ProfileServiceGrpc;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.springframework.stereotype.Service;

/** gRPC 요청을 받아 REST 컨트롤러와 같은 조회를 호출한다. 도메인 예외는 gRPC 상태 코드로 바꾼다. */
@Service
public class ProfileGrpcService extends ProfileServiceGrpc.ProfileServiceImplBase {

  private final ProfileQuery profileQuery;

  public ProfileGrpcService(ProfileQuery profileQuery) {
    this.profileQuery = profileQuery;
  }

  @Override
  public void getProfile(GetProfileRequest request, StreamObserver<Profile> observer) {
    try {
      observer.onNext(ProfileMessages.from(profileQuery.get(request.getUserId())));
      observer.onCompleted();
    } catch (ProfileNotFoundException e) {
      observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
    }
  }

  @Override
  public void listProfiles(
      ListProfilesRequest request, StreamObserver<ListProfilesResponse> observer) {
    var profiles = profileQuery.list(request.getSize());
    observer.onNext(
        ListProfilesResponse.newBuilder()
            .addAllProfiles(profiles.stream().map(ProfileMessages::from).toList())
            .setTotal(profiles.size())
            .build());
    observer.onCompleted();
  }
}
