#!/bin/bash
# start.sh — start the KPI Portal (portal-kpi-new) in the foreground-detached
# mode via nohup. Use stop.sh to stop it, or start-persistant.sh to install
# it as a systemd service that survives reboots.
set -euo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_JAR="$APP_DIR/kpi.war"
APP_PORT="${APP_PORT:-8117}"
PID_FILE="$APP_DIR/app.pid"
LOG_DIR="$APP_DIR/logs"
LOG_FILE="$LOG_DIR/app.log"

mkdir -p "$LOG_DIR"

if [ -f "$PID_FILE" ]; then
  OLD_PID="$(cat "$PID_FILE")"
  if ps -p "$OLD_PID" > /dev/null 2>&1; then
    echo "portal-kpi-new is already running (PID $OLD_PID)."
    exit 1
  fi
  echo "Stale PID file found (PID $OLD_PID not running), removing."
  rm -f "$PID_FILE"
fi

if [ ! -f "$APP_JAR" ]; then
  echo "ERROR: $APP_JAR not found."
  echo "kpi.war adalah hasil build dan tidak disimpan di git (63 MB per versi)."
  echo
  echo "Ambil dari Gitea Releases (server tidak perlu JDK/Maven):"
  echo "  curl -fL -o $APP_JAR https://gitea.badaklng.com/PTB_IT/kpi/releases/download/<TAG>/kpi.war"
  echo
  echo "Atau build dari source:"
  echo "  cd $APP_DIR/src/portal-kpi && mvn -Pprod clean package -DskipTests"
  echo "  cp $APP_DIR/src/portal-kpi/target/kpi.war $APP_JAR"
  echo
  echo "Publikasi rilis baru: src/portal-kpi/scripts/prod/publish_release.sh"
  exit 1
fi

# Oracle datasource (office XE — BADAK_UTIL schema)
export KPI_DB_HOST="${KPI_DB_HOST:-10.10.1.187}"
export KPI_DB_PORT="${KPI_DB_PORT:-1521}"
export KPI_DB_SID="${KPI_DB_SID:-XE}"
export KPI_DB_USER="${KPI_DB_USER:-BADAK_UTIL}"
export KPI_DB_PASS="${KPI_DB_PASS:-Badak2026}"

# KPI static document mirror lives alongside the app so it works regardless
# of the current working directory the script is invoked from.
export KPI_ROOT="${KPI_ROOT:-$APP_DIR/kpi/2025}"

nohup java \
  -Duser.timezone=UTC \
  -Doracle.jdbc.timezoneAsRegion=false \
  -jar "$APP_JAR" \
  --spring.profiles.active=dev \
  --server.port="$APP_PORT" \
  >> "$LOG_FILE" 2>&1 &

echo $! > "$PID_FILE"
sleep 3

if ps -p "$(cat "$PID_FILE")" > /dev/null 2>&1; then
  echo "portal-kpi-new started (PID $(cat "$PID_FILE")) on port $APP_PORT."
  echo "Logs: $LOG_FILE"
else
  echo "portal-kpi-new failed to start. Check $LOG_FILE"
  rm -f "$PID_FILE"
  exit 1
fi
