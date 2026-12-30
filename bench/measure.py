#!/usr/bin/env python3
"""실험을 측정한다. 조건마다 서버 2대를 새로 시작하고 결과를 bench/results/ 에 저장한다.

  bench/measure.py response-size   응답 크기 비교
  bench/measure.py connections     커넥션 제한 비교
  bench/measure.py body-size       직렬화 크기 비교 (run-all.sh 로 전체 구성을 먼저 실행)

옵션: --repeat 반복 횟수, --duration 측정 시간(초), --warmup 워밍업 시간(초), --output 저장할 디렉토리
"""

import argparse
import base64
import csv
import json
import os
import re
import subprocess
import sys
import time
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
K6_SCRIPT = ROOT / "bench" / "k6" / "lookup.js"

# 두 서버의 힙을 같은 크기로 고정해 조건마다 달라지지 않게 한다.
JVM_OPTIONS = ["-Xms1g", "-Xmx1g"]
CONCURRENT_REQUESTS = 50
MAX_CONCURRENT_REQUESTS = 400
REST_PORT, GRPC_PORT, IDENTITY_PORT = 8081, 9090, 8080

RESPONSE_SIZE_CONDITIONS = [
    {"transport": transport, "threads": threads, "size": size}
    for size in (1, 1000)
    for transport in ("rest", "grpc")
    for threads in ("platform", "virtual")
]
CONNECTION_CONDITIONS = [
    {"transport": transport, "threads": "platform", "size": 1, "connections": connections, "rate": rate}
    for rate in (6000, 12000)
    for transport, connections in (("rest", 1), ("rest", 4), ("grpc", 1))
]

COLUMNS = [
    "비교", "반복", "전송 방식", "스레드 모델", "응답 건수", "커넥션 상한", "목표 요청률(req/s)",
    "처리량(req/s)", "업스트림 지연 p50(µs)", "업스트림 지연 p95(µs)", "업스트림 지연 max(µs)",
    "요청 수", "실패한 요청", "처리하지 못한 요청",
    "TCP 커넥션", "요청 처리 스레드", "이벤트 루프 스레드",
    "피호출 서비스 CPU(s)", "호출 서비스 CPU(s)",
    "피호출 서비스 요청당 CPU(µs)", "호출 서비스 요청당 CPU(µs)", "시작 전 시스템 부하(1분)",
]


def java_home():
    if os.environ.get("JAVA_21_HOME"):
        return os.environ["JAVA_21_HOME"]
    return subprocess.check_output(["/usr/libexec/java_home", "-v", "21"], text=True).strip()


class Server:
    def __init__(self, name, port, environment):
        jar = ROOT / name / "build" / "libs" / f"{name}.jar"
        if not jar.exists():
            sys.exit(f"{jar} 가 없습니다. ./gradlew build 를 먼저 실행합니다.")
        if subprocess.run(["lsof", "-ti", f":{port}", "-sTCP:LISTEN"], capture_output=True).stdout:
            sys.exit(f"포트 {port} 를 다른 프로세스가 사용하고 있습니다. ./stop-all.sh 를 먼저 실행합니다.")
        log = ROOT / ".run" / f"{name}.log"
        log.parent.mkdir(exist_ok=True)
        with log.open("w") as output:
            self.process = subprocess.Popen(
                [f"{java_home()}/bin/java", *JVM_OPTIONS, "-jar", str(jar)],
                env={**os.environ, **environment}, stdout=output, stderr=subprocess.STDOUT)
        self.pid = self.process.pid
        self.wait_until_ready(name, port)

    def wait_until_ready(self, name, port):
        deadline = time.monotonic() + 60
        while time.monotonic() < deadline:
            try:
                urllib.request.urlopen(f"http://localhost:{port}/actuator/health", timeout=1).close()
                return
            except OSError:
                if self.process.poll() is not None:
                    break
                time.sleep(0.3)
        self.stop()
        sys.exit(f"{name} 를 시작하지 못했습니다. .run/{name}.log 를 확인합니다.")

    def stop(self):
        self.process.terminate()
        try:
            self.process.wait(timeout=40)
        except subprocess.TimeoutExpired:
            self.process.kill()
            self.process.wait()

    def cpu_seconds(self):
        value = subprocess.check_output(["ps", "-o", "time=", "-p", str(self.pid)], text=True).strip()
        seconds = 0.0
        for part in value.split(":"):
            seconds = seconds * 60 + float(part)
        return seconds

    def connections_to(self, port):
        output = subprocess.run(
            ["lsof", "-nP", "-a", "-p", str(self.pid), f"-iTCP:{port}", "-sTCP:ESTABLISHED"],
            capture_output=True, text=True).stdout
        return max(0, len(output.splitlines()) - 1)

    def thread_names(self):
        output = subprocess.check_output(
            [f"{java_home()}/bin/jcmd", str(self.pid), "Thread.print"], text=True)
        return re.findall(r'^"([^"]+)"', output, re.MULTILINE)


def run_k6(condition, duration, summary=None, warmup=False):
    environment = {**os.environ, "TRANSPORT": condition["transport"], "SIZE": str(condition["size"]),
                   "DURATION": f"{duration}s"}
    if condition.get("rate") and not warmup:
        environment |= {"RATE": str(condition["rate"]), "MAX_CONCURRENT": str(MAX_CONCURRENT_REQUESTS)}
    else:
        environment |= {"CONCURRENT": str(CONCURRENT_REQUESTS)}
    command = ["k6", "run", "--quiet", "--no-usage-report"]
    if summary:
        command += [f"--summary-export={summary}"]
    return subprocess.Popen(
        [*command, str(K6_SCRIPT)], env=environment,
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def measure(comparison, condition, repeat, options, output):
    system_load = os.getloadavg()[0]
    connections = condition.get("connections")
    profile = Server("profile-server", REST_PORT,
                     {"VIRTUAL_THREADS": str(condition["threads"] == "virtual").lower()})
    identity = None
    try:
        identity = Server("identity-server", IDENTITY_PORT,
                          {"REST_MAX_CONNECTIONS": str(connections)} if connections else {})
        name = "_".join([comparison, condition["transport"], condition["threads"], f"size{condition['size']}",
                         *([f"connections{connections}", f"rate{condition['rate']}"] if connections else []),
                         f"run{repeat}"])
        summary = output / f"{name}.json"
        run_k6(condition, options.warmup, warmup=True).wait()

        cpu_before = profile.cpu_seconds(), identity.cpu_seconds()
        load = run_k6(condition, options.duration, summary)
        time.sleep(options.duration / 2)
        port = REST_PORT if condition["transport"] == "rest" else GRPC_PORT
        open_connections = identity.connections_to(port)
        threads = profile.thread_names()
        load.wait()
        cpu_after = profile.cpu_seconds(), identity.cpu_seconds()
    finally:
        if identity:
            identity.stop()
        profile.stop()

    metrics = json.loads(summary.read_text())["metrics"]
    requests = metrics["iterations"]["count"]
    upstream = metrics["upstream_micros"]
    request_thread = {
        ("rest", "platform"): "http-nio-8081-exec-",
        ("grpc", "platform"): "grpc-default-executor-",
    }.get((condition["transport"], condition["threads"]), "ForkJoinPool-1-worker-")
    cpu = [after - before for before, after in zip(cpu_before, cpu_after)]
    return [
        {"response-size": "응답 크기 비교", "connections": "커넥션 제한 비교"}[comparison], repeat,
        {"rest": "REST", "grpc": "gRPC"}[condition["transport"]],
        {"platform": "플랫폼 스레드", "virtual": "가상 스레드"}[condition["threads"]],
        condition["size"], connections or "제한 없음", condition.get("rate", "해당 없음"),
        round(metrics["iterations"]["rate"]), round(upstream["med"]), round(upstream["p(95)"]), round(upstream["max"]),
        requests, metrics["http_req_failed"]["passes"] + metrics["checks"]["fails"],
        metrics.get("dropped_iterations", {}).get("count", 0),
        open_connections,
        sum(name.startswith(request_thread) for name in threads),
        sum("-ELG-" in name for name in threads) if condition["transport"] == "grpc" else "해당 없음",
        round(cpu[0], 2), round(cpu[1], 2),
        round(cpu[0] / requests * 1e6, 1), round(cpu[1] / requests * 1e6, 1), round(system_load, 1),
    ]


def measure_comparison(comparison, conditions, options):
    output = options.output
    output.mkdir(parents=True, exist_ok=True)
    with (output / f"{comparison}.csv").open("w", newline="") as file:
        writer = csv.writer(file, lineterminator="\n")
        writer.writerow(COLUMNS)
        for repeat in range(1, options.repeat + 1):
            # 측정 순서의 영향이 한 조건에 몰리지 않도록 반복마다 시작 조건을 바꾼다.
            shift = (repeat - 1) * len(conditions) // options.repeat
            for condition in conditions[shift:] + conditions[:shift]:
                row = measure(comparison, condition, repeat, options, output)
                writer.writerow(row)
                file.flush()
                print(time.strftime("%H:%M:%S"), *row, flush=True)


def measure_body_size(options):
    grpc_web = "/profile.v1.ProfileService/ListProfiles"
    paths = [
        ("REST", 8081, None), ("grpc-gateway", 8090, None),
        ("grpc-web (Go 프록시)", 8091, "application/grpc-web+proto"),
        ("grpc-web base64 (Go 프록시)", 8091, "application/grpc-web-text"),
        ("grpc-web (Envoy)", 8092, "application/grpc-web+proto"),
    ]
    options.output.mkdir(parents=True, exist_ok=True)
    with (options.output / "body-size.csv").open("w", newline="") as file:
        writer = csv.writer(file, lineterminator="\n")
        writer.writerow(["경로", "응답 건수", "본문(B)", "HTTP 헤더(B)"])
        for size in (1, 100, 1000):
            for name, port, content_type in paths:
                command = ["curl", "-s", "-f", "-o", "/dev/null", "-w", "%{size_download} %{size_header}"]
                body = None
                if content_type:
                    body = grpc_web_request(size)
                    if content_type.endswith("text"):
                        body = base64.b64encode(body)
                    command += ["-X", "POST", "-H", f"Content-Type: {content_type}", "-H", "X-Grpc-Web: 1",
                                "--data-binary", "@-", f"http://localhost:{port}{grpc_web}"]
                else:
                    command += [f"http://localhost:{port}/v1/profiles?size={size}"]
                result = subprocess.run(command, input=body, capture_output=True, check=True)
                row = [name, size, *result.stdout.decode().split()]
                writer.writerow(row)
                print(*row)


def grpc_web_request(size):
    """ListProfilesRequest{size} 를 grpc-web 데이터 프레임으로 만든다."""
    message = bytearray([0x08])  # 필드 1, varint
    while size > 0x7F:
        message.append(size & 0x7F | 0x80)
        size >>= 7
    message.append(size)
    return bytes([0]) + len(message).to_bytes(4, "big") + bytes(message)


def write_environment(options):
    def run(*command):
        result = subprocess.run(command, capture_output=True, text=True)
        return (result.stdout or result.stderr).strip()

    lines = [
        f"CPU: {run('sysctl', '-n', 'machdep.cpu.brand_string')} (논리 코어 {os.cpu_count()})",
        f"메모리: {int(run('sysctl', '-n', 'hw.memsize')) // 1024 ** 3} GB",
        f"macOS: {run('sw_vers', '-productVersion')}",
        f"Java: {run(java_home() + '/bin/java', '-version').splitlines()[1]}",
        f"JVM 옵션: {' '.join(JVM_OPTIONS)}",
        f"k6: {run('k6', 'version').split()[1]}",
        f"반복 {options.repeat}회, 측정 {options.duration}초, 워밍업 {options.warmup}초",
    ]
    options.output.mkdir(parents=True, exist_ok=True)
    (options.output / "environment.txt").write_text("\n".join(lines) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("comparison", choices=["response-size", "connections", "body-size"])
    parser.add_argument("--repeat", type=int, default=3)
    parser.add_argument("--duration", type=int, default=20)
    parser.add_argument("--warmup", type=int, default=10)
    parser.add_argument("--output", type=Path, default=ROOT / "bench" / "results")
    options = parser.parse_args()
    if options.comparison == "body-size":
        measure_body_size(options)
        return
    write_environment(options)
    measure_comparison(
        options.comparison,
        RESPONSE_SIZE_CONDITIONS if options.comparison == "response-size" else CONNECTION_CONDITIONS,
        options)


if __name__ == "__main__":
    main()
