rootProject.name = "grpc-vs-rest"

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

include("proto", "profile-server", "identity-server")
