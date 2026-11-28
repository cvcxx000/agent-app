#!/usr/bin/env bash
set -euo pipefail

PORT="${PORT:-8787}"
DEFAULT_CREDITS="${DEFAULT_CREDITS:-400}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:-}"
INSTALL_DIR="${INSTALL_DIR:-/opt/agent-server}"
RAW="https://raw.githubusercontent.com/cvcxx000/agent-app/main/server/server.js"

while [ $# -gt 0 ]; do
  case "$1" in
    --port) PORT="$2"; shift 2 ;;
    --credits) DEFAULT_CREDITS="$2"; shift 2 ;;
    --admin-pass) ADMIN_PASSWORD="$2"; shift 2 ;;
    --dir) INSTALL_DIR="$2"; shift 2 ;;
    *) echo "未知参数: $1"; exit 1 ;;
  esac
done

if ! command -v node >/dev/null 2>&1; then
  echo "需要 Node.js 18+。Ubuntu/Debian 可先执行: curl -fsSL https://deb.nodesource.com/setup_20.x | sudo bash - && sudo apt-get install -y nodejs"
  exit 1
fi
NODE_MAJOR="$(node -p 'process.versions.node.split(".")[0]')"
if [ "$NODE_MAJOR" -lt 18 ]; then
  echo "Node.js 版本太低: $(node -v)，需要 18+"
  exit 1
fi

mkdir -p "$INSTALL_DIR/data"
curl -fsSL "$RAW" -o "$INSTALL_DIR/server.js"

cat > "$INSTALL_DIR/.env" <<EOF
PORT=$PORT
DEFAULT_CREDITS=$DEFAULT_CREDITS
DATA_DIR=$INSTALL_DIR/data
ADMIN_EMAIL=admin@local
ADMIN_PASSWORD=$ADMIN_PASSWORD
EOF
chmod 600 "$INSTALL_DIR/.env"

if [ "$(id -u)" -eq 0 ] && [ -d /run/systemd/system ] && command -v systemctl >/dev/null 2>&1; then
  cat > /etc/systemd/system/agent-server.service <<EOF
[Unit]
Description=Agent server
After=network.target

[Service]
Type=simple
WorkingDirectory=$INSTALL_DIR
EnvironmentFile=$INSTALL_DIR/.env
ExecStart=$(command -v node) $INSTALL_DIR/server.js
Restart=always
RestartSec=3

[Install]
WantedBy=multi-user.target
EOF
  systemctl daemon-reload
  systemctl enable agent-server >/dev/null 2>&1 || true
  systemctl restart agent-server
else
  if [ -f "$INSTALL_DIR/server.pid" ]; then
    kill "$(cat "$INSTALL_DIR/server.pid")" >/dev/null 2>&1 || true
    rm -f "$INSTALL_DIR/server.pid"
  fi
  cd "$INSTALL_DIR"
  set -a
  . "$INSTALL_DIR/.env"
  set +a
  nohup node "$INSTALL_DIR/server.js" > "$INSTALL_DIR/server.log" 2>&1 &
  echo $! > "$INSTALL_DIR/server.pid"
fi

sleep 1
if curl -fsS "http://127.0.0.1:$PORT/api/health" >/dev/null 2>&1; then
  echo "部署成功。"
  echo "健康检查: http://127.0.0.1:$PORT/api/health"
  echo "App 里填服务器地址: http://<服务器公网IP>:$PORT"
  if [ -z "$ADMIN_PASSWORD" ]; then
    echo "管理员还没初始化，请在 App 的「部署」页设置管理员密码。"
  else
    echo "管理员已初始化: admin@local"
  fi
else
  echo "服务已启动但健康检查失败，查看日志: $INSTALL_DIR/server.log"
  exit 1
fi
