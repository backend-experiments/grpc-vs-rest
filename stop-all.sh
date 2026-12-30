#!/usr/bin/env bash
# run-all.sh 가 실행한 프로세스와 컨테이너를 종료한다.
set -uo pipefail
cd "$(dirname "$0")"

for file in .run/*.pid; do
  [ -e "$file" ] || continue
  pid=$(cat "$file")
  kill "$pid" 2>/dev/null && echo "종료: $(basename "$file" .pid)"
  while kill -0 "$pid" 2>/dev/null; do sleep 0.2; done
  rm "$file"
done
docker stop grpc-vs-rest-envoy >/dev/null 2>&1 && echo "종료: Envoy"
exit 0
