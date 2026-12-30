package io.github.idean3885.grpcvsrest.profile.memory;

import io.github.idean3885.grpcvsrest.profile.application.ProfileRepository;
import io.github.idean3885.grpcvsrest.profile.domain.Profile;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Repository;

/** DB 왕복 지연이 전송 방식의 차이를 가리지 않도록 메모리에서 조회한다. 값은 순번으로 정해 실행마다 같다. */
@Repository
public class InMemoryProfileRepository implements ProfileRepository {

  private static final int PROFILE_COUNT = 1_000;
  private static final List<String> REGIONS = List.of("지역A", "지역B", "지역C", "지역D");

  private final List<Profile> profiles =
      IntStream.range(0, PROFILE_COUNT).mapToObj(InMemoryProfileRepository::create).toList();
  private final Map<String, Profile> profilesById =
      profiles.stream().collect(Collectors.toMap(Profile::userId, Function.identity()));

  private static Profile create(int index) {
    return new Profile(
        "user-%05d".formatted(index),
        "사용자%05d".formatted(index),
        REGIONS.get(index % REGIONS.size()),
        index % 101,
        1_700_000_000_000L + index * 1_000L);
  }

  @Override
  public Optional<Profile> findById(String userId) {
    return Optional.ofNullable(profilesById.get(userId));
  }

  @Override
  public List<Profile> findFirst(int size) {
    return profiles.subList(0, Math.clamp(size, 0, profiles.size()));
  }
}
