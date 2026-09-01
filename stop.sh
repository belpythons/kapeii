#!/bin/bash
# stop.sh — stop the KPI Portal (portal-kpi-new) started via start.sh.
set -uo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PID_FILE="$APP_DIR/app.pid"

if [ ! -f "$PID_FILE" ]; then
  echo "PID file not found ($PID_FILE). Is portal-kpi-new running?"
  exit 1
fi

PID="$(cat "$PID_FILE")"

if ! ps -p "$PID" > /dev/null 2>&1; then
  echo "Process $PID not running. Removing stale PID file."
  rm -f "$PID_FILE"
  exit 0
fi

echo "Stopping portal-kpi-new (PID $PID)..."
kill "$PID"

for _ in $(seq 1 15); do
  ps -p "$PID" > /dev/null 2>&1 || break
  sleep 1
done

if ps -p "$PID" > /dev/null 2>&1; then
  echo "Process did not stop gracefully after 15s, forcing kill -9..."
  kill -9 "$PID" 2>/dev/null || true
fi

rm -f "$PID_FILE"
echo "portal-kpi-new stopped."
