package io.github.idean3885.grpcvsrest.profile.application;

public class ProfileNotFoundException extends RuntimeException {

  public ProfileNotFoundException(String userId) {
    super("profile not found: " + userId);
  }
}
