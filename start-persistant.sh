#!/bin/bash
# start-persistant.sh — install/refresh a systemd unit for portal-kpi-new so
# it starts automatically on boot and restarts on failure. Must be run as
# root (sudo ./start-persistant.sh).
set -euo pipefail

if [ "$(id -u)" -ne 0 ]; then
  echo "Please run this script with sudo: sudo ./start-persistant.sh"
  exit 1
fi

# Resolve the real (non-root) invocation directory/user so the unit runs
# as the app owner rather than root, even though the script itself needs
# root to write to /etc/systemd/system.
APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_USER="${SUDO_USER:-alfian}"
SERVICE_NAME="portal-kpi-new"
SERVICE_FILE="/etc/systemd/system/${SERVICE_NAME}.service"
APP_PORT="${APP_PORT:-8117}"
JAVA_BIN="$(command -v java || echo /usr/bin/java)"

mkdir -p "$APP_DIR/logs"
chown "$APP_USER":"$APP_USER" "$APP_DIR/logs"

cat > "$SERVICE_FILE" <<EOF
[Unit]
Description=KPI Portal (portal-kpi-new) - Spring Boot dev profile
After=network.target

[Service]
Type=simple
User=$APP_USER
WorkingDirectory=$APP_DIR
Environment=KPI_ROOT=$APP_DIR/kpi/2025
Environment=KPI_DB_HOST=10.10.1.187
Environment=KPI_DB_PORT=1521
Environment=KPI_DB_SID=XE
Environment=KPI_DB_USER=BADAK_UTIL
Environment=KPI_DB_PASS=Badak2026
ExecStart=$JAVA_BIN -Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false -jar $APP_DIR/kpi.war --spring.profiles.active=dev --server.port=$APP_PORT
SuccessExitStatus=143
Restart=on-failure
RestartSec=5
StandardOutput=append:$APP_DIR/logs/app.log
StandardError=append:$APP_DIR/logs/app.log

[Install]
WantedBy=multi-user.target
EOF

chmod 644 "$SERVICE_FILE"

systemctl daemon-reload
systemctl enable "$SERVICE_NAME"
systemctl restart "$SERVICE_NAME"

echo "Service '$SERVICE_NAME' installed, enabled at boot, and started."
echo "Check status with: systemctl status $SERVICE_NAME"
echo "View logs with:    journalctl -u $SERVICE_NAME -f    (or tail -f $APP_DIR/logs/app.log)"
