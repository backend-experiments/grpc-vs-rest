#!/usr/bin/env bash
# .proto 에서 Go 코드를 생성하고 게이트웨이를 빌드한다.
# google/api/annotations.proto 는 Gradle 이 추출한 것을 사용하므로 ./gradlew build 를 먼저 실행한다.
set -euo pipefail
cd "$(dirname "$0")"

MODULE=github.com/backend-experiments/grpc-vs-rest/gateway
GOOGLE_PROTOS=../proto/build/extracted-include-protos/main

# 코드 생성기의 버전은 go.mod 의 tool 항목이 정한다.
mkdir -p bin gen
go build -o bin/ tool

PATH="$PWD/bin:$PATH" protoc \
  -I ../proto/src/main/proto -I "$GOOGLE_PROTOS" \
  --go_out=gen --go_opt=module=$MODULE/gen \
  --go-grpc_out=gen --go-grpc_opt=module=$MODULE/gen \
  --grpc-gateway_out=gen --grpc-gateway_opt=module=$MODULE/gen \
  profile/v1/profile.proto

go build -o bin/gateway .
