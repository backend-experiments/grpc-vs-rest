package io.github.idean3885.grpcvsrest.profile.application;

import io.github.idean3885.grpcvsrest.profile.domain.Profile;
import java.util.List;
import java.util.Optional;

public interface ProfileRepository {

  Optional<Profile> findById(String userId);

  /** 앞에서부터 size 건을 조회한다. */
  List<Profile> findFirst(int size);
}
