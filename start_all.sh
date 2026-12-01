#!/usr/bin/env bash
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
JAVA="${JAVA_HOME:-/home/atharv/.vscode/extensions/redhat.java-1.58.0-linux-x64/jre/25.0.4.1-linux-x86_64}/bin/java"

echo "Starting weather server (pulls data + runs model + serves /getweather)..."
"$JAVA" -jar "$ROOT/server/target/weather-server-1.0.0.jar" > "$ROOT/server/server.log" 2>&1 &
SRV_PID=$!

echo "Server PID: $SRV_PID"
echo "Server: http://localhost:8080/getweather"
wait
