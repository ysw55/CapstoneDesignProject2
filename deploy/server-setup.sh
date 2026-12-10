#!/usr/bin/env bash
# 새 오라클 Ubuntu 22.04 VM 을 흔적 배포용으로 한 번 준비한다 (여러 번 돌려도 안전)
#   1) 2GB 스왑 (1GB 메모리 보완)  2) Docker + compose  3) 방화벽 80/443 열기  4) 비밀 값(.env) 생성
set -euo pipefail
APP_DIR="$HOME/heunjeok"
SITE_HOST="${1:?사용법: server-setup.sh <SITE_HOST 예: 129-225-243-119.sslip.io>}"

# 1) 스왑
if ! swapon --show | grep -q /swapfile; then
  sudo fallocate -l 2G /swapfile
  sudo chmod 600 /swapfile
  sudo mkswap /swapfile >/dev/null
  sudo swapon /swapfile
  grep -q '^/swapfile' /etc/fstab || echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
  echo 'vm.swappiness=20' | sudo tee /etc/sysctl.d/99-swap.conf >/dev/null
  sudo sysctl -p /etc/sysctl.d/99-swap.conf >/dev/null
fi

# 2) Docker
if ! command -v docker >/dev/null; then
  curl -fsSL https://get.docker.com | sudo sh
  sudo usermod -aG docker "$USER"
fi

# 3) 오라클 Ubuntu 이미지는 iptables 가 22 번 말고 다 막는다 → 80/443 허용 후 저장
for port in 80 443; do
  if ! sudo iptables -C INPUT -p tcp -m state --state NEW --dport "$port" -j ACCEPT 2>/dev/null; then
    sudo iptables -I INPUT 5 -p tcp -m state --state NEW --dport "$port" -j ACCEPT
  fi
done
if command -v netfilter-persistent >/dev/null; then sudo netfilter-persistent save >/dev/null; fi

# 4) 비밀 값 — 서버에서만 만들고 밖으로 내보내지 않는다
mkdir -p "$APP_DIR/site"
if [ ! -f "$APP_DIR/.env" ]; then
  umask 077
  cat > "$APP_DIR/.env" <<EOF
SITE_HOST=$SITE_HOST
DB_ROOT_PASSWORD=$(openssl rand -hex 24)
DB_PASSWORD=$(openssl rand -hex 24)
JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')
YES24_API_KEY=
GEMINI_API_KEY=
DEMO_SEED_ENABLED=true
DEMO_LOGIN_ENABLED=false
EOF
fi
chmod 600 "$APP_DIR/.env"
echo "준비 완료: $APP_DIR (swap: $(swapon --show --noheadings | awk '{print $3}'))"
