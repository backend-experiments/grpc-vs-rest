#!/usr/bin/env bash
# 브라우저 관측에 필요한 프로세스를 모두 실행한다. 종료는 ./stop-all.sh, 로그는 .run/
#
#   ./run-all.sh           이미 빌드한 결과로 실행
#   ./run-all.sh --build   빌드한 뒤 실행
set -euo pipefail
cd "$(dirname "$0")"

ENVOY_IMAGE=envoyproxy/envoy:v1.40.2
JAVA_21_HOME=${JAVA_21_HOME:-$(/usr/libexec/java_home -v 21)}
mkdir -p .run

if [ "${1:-}" = "--build" ]; then
  JAVA_HOME=$JAVA_21_HOME ./gradlew build
  ./gateway/build.sh
fi

for port in 8000 8080 8081 8090 8091 9090; do
  if lsof -ti ":$port" -sTCP:LISTEN >/dev/null; then
    echo "포트 $port 를 이미 사용하고 있습니다. ./stop-all.sh 를 먼저 실행합니다." >&2
    exit 1
  fi
done

start() {
  local name=$1
  shift
  nohup "$@" >".run/$name.log" 2>&1 &
  echo $! >".run/$name.pid"
}

wait_for() {
  curl -s --retry 60 --retry-delay 1 --retry-connrefused -o /dev/null "$2" && echo "실행됨: $1"
}

start profile-server "$JAVA_21_HOME/bin/java" -jar profile-server/build/libs/profile-server.jar
start identity-server "$JAVA_21_HOME/bin/java" -jar identity-server/build/libs/identity-server.jar
wait_for profile-server http://localhost:8081/actuator/health
wait_for identity-server http://localhost:8080/actuator/health

start gateway gateway/bin/gateway
wait_for gateway "http://localhost:8090/v1/profiles?size=1"

start web python3 -m http.server 8000 --bind 127.0.0.1 -d web
wait_for "관측 페이지" http://localhost:8000/

if docker run -d --rm --name grpc-vs-rest-envoy -p 127.0.0.1:8092:8092 \
  -v "$PWD/envoy/envoy.yaml:/etc/envoy/envoy.yaml:ro" "$ENVOY_IMAGE" >/dev/null; then
  echo "실행됨: Envoy"
else
  echo "Envoy 를 실행하지 못했습니다. 나머지 경로는 사용할 수 있습니다." >&2
fi

echo "브라우저에서 http://localhost:8000 을 엽니다."
