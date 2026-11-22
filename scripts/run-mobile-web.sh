#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FRONTEND_DIR="$(cd "$SCRIPT_DIR/../frontend" && pwd)"
PORT="${MOBILE_WEB_PORT:-4173}"
PUBLIC_TUNNEL=false

for arg in "$@"; do
  case "$arg" in
    --public|-p)
      PUBLIC_TUNNEL=true
      ;;
  esac
done

detect_lan_ip() {
  local ip=""
  if command -v ip >/dev/null 2>&1; then
    ip="$(ip route get 1.1.1.1 2>/dev/null | awk '{for(i=1;i<=NF;i++) if($i=="src") {print $(i+1); exit}}' || true)"
    if [[ -z "$ip" ]]; then
      ip="$(ip -4 addr show scope global 2>/dev/null | awk '/inet / {sub(/\/.*/, "", $2); print $2; exit}' || true)"
    fi
  fi
  if [[ -z "$ip" ]] && command -v hostname >/dev/null 2>&1; then
    ip="$(hostname -I 2>/dev/null | awk '{print $1}' || true)"
  fi
  echo "${ip:-127.0.0.1}"
}

cd "$FRONTEND_DIR"

echo "============================================================"
echo "  Đang build bản Web cho Mobile (frontend/dist)..."
echo "============================================================"
npm run build

LAN_IP="$(detect_lan_ip)"
LAN_URL="http://${LAN_IP}:${PORT}"

echo ""
echo "============================================================"
echo "  BẢN WEB MOBILE ĐÃ SẴN SÀNG!"
echo "------------------------------------------------------------"
echo "  1. Điện thoại cùng mạng Wi-Fi (LAN) bấm vào link:"
echo "     👉  ${LAN_URL}"
echo ""
echo "  2. Trên máy tính này:"
echo "     👉  http://localhost:${PORT}"
echo "------------------------------------------------------------"
echo "  (Mọi request /api/* từ điện thoại được tự động chuyển tiếp"
echo "   về Backend http://127.0.0.1:8080 qua cùng 1 đường link)"
echo "============================================================"

if command -v qrencode >/dev/null 2>&1 && [[ "$LAN_IP" != "127.0.0.1" ]]; then
  echo ""
  echo "Quét mã QR này bằng camera điện thoại (cùng Wi-Fi):"
  qrencode -t ansiutf8 "$LAN_URL" || true
  echo ""
fi

TUNNEL_PID=""
cleanup() {
  if [[ -n "$TUNNEL_PID" ]] && kill -0 "$TUNNEL_PID" 2>/dev/null; then
    kill "$TUNNEL_PID" 2>/dev/null || true
  fi
}
trap cleanup EXIT INT TERM

if [[ "$PUBLIC_TUNNEL" == "true" ]]; then
  echo "------------------------------------------------------------"
  echo "  Đang mở Public HTTPS Link (dùng được cả 4G/5G/Wi-Fi khác)..."
  echo "------------------------------------------------------------"
  if command -v cloudflared >/dev/null 2>&1; then
    cloudflared tunnel --url "http://127.0.0.1:${PORT}" &
    TUNNEL_PID=$!
  elif command -v ssh >/dev/null 2>&1; then
    ssh -o StrictHostKeyChecking=no -o ServerAliveInterval=30 -R "80:127.0.0.1:${PORT}" nokey@localhost.run &
    TUNNEL_PID=$!
  else
    echo "  [!] Không tìm thấy ssh hoặc cloudflared để tạo link public."
  fi
fi

exec npx vite preview --host 0.0.0.0 --port "$PORT" --strictPort
