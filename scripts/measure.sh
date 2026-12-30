#!/bin/bash
# runs the detector on live prices and prints how fast it was
# usage: scripts/measure.sh [minutes]
set -euo pipefail

cd "$(dirname "$0")/.."
minutes="${1:-10}"
log_file="data/measure.log"

echo "Building..."
(cd engine && ./gradlew --quiet bootJar)
cp engine/build/libs/engine-0.1.0.jar data/measure.jar

echo "Measuring for $minutes min..."
java -Xmx1g -jar data/measure.jar --spring.main.web-application-type=none >"$log_file" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT

# keeps the mac awake
caffeinate -is -w "$pid" &

sleep $((minutes * 60 + 5))

if ! grep -q MetricsStatus "$log_file"; then
  echo "No results, here's the end of $log_file:"
  tail -5 "$log_file"
  exit 1
fi

grep MetricsStatus "$log_file" | tail -1 | sed 's/.* : //'
