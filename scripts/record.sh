#!/bin/bash
# usage: scripts/record.sh start | status | stop
set -euo pipefail

cd "$(dirname "$0")/.."
data_dir="$PWD/data"
pid_file="$data_dir/recorder.pid"
log_file="$data_dir/recorder.log"

is_running() {
  [[ -f "$pid_file" ]] && ps -p "$(cat "$pid_file")" -o command= | grep -q recorder.jar
}

# cuts it off from vs code, quitting that used to stop the recording
detach() {
  exec python3.11 -c 'import os, sys; os.setsid(); os.execvp(sys.argv[1], sys.argv[1:])' "$@"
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

  detach java -Xmx1g -jar "$data_dir/recorder.jar" \
    --recorder.enabled=true \
    --detector.enabled=false \
    --spring.flyway.enabled=false \
    --recorder.directory="$data_dir/raw" \
    --spring.main.web-application-type=none \
    >>"$log_file" 2>&1 </dev/null &
  echo $! >"$pid_file"

  # keeps the mac awake
  detach caffeinate -is -w "$(cat "$pid_file")" >/dev/null 2>&1 </dev/null &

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

  local pid
  pid="$(cat "$pid_file")"
  kill "$pid"

  while ps -p "$pid" >/dev/null; do
    sleep 0.2
  done

  rm "$pid_file"
  echo "Stopped. Saved: $(du -sh "$data_dir/raw" | cut -f1)"
}

case "${1:-}" in
  start | status | stop) "$1" ;;
  *)
    echo "Usage: scripts/record.sh start | status | stop"
    exit 1
    ;;
esac
