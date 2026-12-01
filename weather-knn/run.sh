#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/home/atharv/.vscode/extensions/redhat.java-1.58.0-linux-x64/jre/25.0.4.1-linux-x86_64}"
exec java -jar target/weather-knn-1.0.0.jar "$@"
