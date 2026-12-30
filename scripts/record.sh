#!/bin/bash
# usage: scripts/record.sh start | status | stop
set -euo pipefail

cd "$(dirname "$0")/.."
data_dir="$PWD/data"
log_file="$data_dir/recorder.log"
job="io.github.saisyscmd.arbitrage.recorder"

recorder_pid() {
  launchctl list "$job" 2>/dev/null | sed -n 's/.*"PID" = \([0-9]*\);/\1/p'
}

is_running() {
  [[ -n "$(recorder_pid)" ]]
}

remove_job() {
  launchctl remove "$job" 2>/dev/null || true

  while launchctl list "$job" >/dev/null 2>&1; do
    sleep 0.2
  done
}

start() {
  if is_running; then
    echo "Already recording."
    return
  fi

  echo "Building..."
  (cd engine && ./gradlew --quiet bootJar)

  # run a copy so rebuilding doesn't break the recording
  mkdir -p "$data_dir"
  cp engine/build/libs/engine-0.1.0.jar "$data_dir/recorder.jar"

  remove_job

  # start this from terminal, macos stops it when vs code quits
  # caffeinate keeps the mac awake
  launchctl submit -l "$job" -o "$log_file" -e "$log_file" -- \
    /bin/bash -c 'caffeinate -is -w $$ & exec "$@"' recorder \
    /usr/bin/java -Xmx1g -jar "$data_dir/recorder.jar" \
    --recorder.enabled=true \
    --detector.enabled=false \
    --spring.flyway.enabled=false \
    --recorder.directory="$data_dir/raw" \
    --spring.main.web-application-type=none

  sleep 15
  status
}

status() {
  if ! is_running; then
    echo "Not recording."
    return
  fi

  echo "Recording."
  grep "RecorderStatus" "$log_file" | tail -2 | sed 's/ INFO .* : / /' || true
  echo "Saved so far: $(du -sh "$data_dir/raw" | cut -f1)"
}

stop() {
  if ! is_running; then
    echo "Not recording."
    return
  fi

  remove_job
  echo "Stopped. Saved: $(du -sh "$data_dir/raw" | cut -f1)"
}

case "${1:-}" in
  start | status | stop) "$1" ;;
  *)
    echo "Usage: scripts/record.sh start | status | stop"
    exit 1
    ;;
esac
