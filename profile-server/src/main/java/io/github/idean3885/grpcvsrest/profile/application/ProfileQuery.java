package io.github.idean3885.grpcvsrest.profile.application;

import io.github.idean3885.grpcvsrest.profile.domain.Profile;
import java.util.List;
import org.springframework.stereotype.Service;

/** 프로필 조회. REST 컨트롤러와 gRPC 서비스가 함께 호출하며, 전송 방식에 따른 분기가 없다. */
@Service
public class ProfileQuery {

  private final ProfileRepository profileRepository;

  public ProfileQuery(ProfileRepository profileRepository) {
    this.profileRepository = profileRepository;
  }

  public Profile get(String userId) {
    return profileRepository
        .findById(userId)
        .orElseThrow(() -> new ProfileNotFoundException(userId));
  }

  public List<Profile> list(int size) {
    return profileRepository.findFirst(size);
  }
}
