#!/usr/bin/env bash
# Conexão rápida Muse <-> servidor Termux (RodaPro/RodaNorte)
# Uso: ./servidor/conectar.sh [status|logs|shell|pull|deploy]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$ROOT/servidor/.env.local"

# shellcheck disable=SC1090
[ -f "$ENV_FILE" ] && set -a && . "$ENV_FILE" && set +a

# Caminho padrão permanente: Tailscale (rede privada do Eliezer), direto no
# J5 Pro pelo nome na tailnet — sem túnel temporário que expira.
# Fallback: RODANORTE_SSH_VIA=pinggy + RODANORTE_SSH_HOST/PORT em
# servidor/.env.local (túnel aberto no Termux:
# ssh -p 443 -R0:localhost:8022 tcp@a.pinggy.io).
VIA="${RODANORTE_SSH_VIA:-tailscale}"
USER_SSH="${RODANORTE_SSH_USER:-u0_a167}"
KEY="${RODANORTE_SSH_KEY:-$HOME/.ssh/id_ed25519}"
if [ "$VIA" = "pinggy" ]; then
  HOST="${RODANORTE_SSH_HOST:-}"
  PORT="${RODANORTE_SSH_PORT:-8022}"
  if [ -z "$HOST" ]; then
    echo "Falta RODANORTE_SSH_HOST em servidor/.env.local (fallback pinggy)" >&2
    exit 1
  fi
else
  HOST="galaxy-j5-pro"
  PORT="8022"
fi
export RODANORTE_SSH_VIA="$VIA" RODANORTE_SSH_HOST="$HOST" RODANORTE_SSH_PORT="$PORT"

# A VM do Muse sai via proxy HTTP; SSH precisa de CONNECT. No Tailscale, a
# porta do proxy é trocada para 3130, que seleciona a tailnet.
PROXY_CMD=()
if [ -n "${HTTPS_PROXY:-${https_proxy:-}}" ]; then
  if [ "$VIA" = "pinggy" ]; then
    PROXY_HOSTPORT="$(python3 -c "import os,urllib.parse; u=urllib.parse.urlparse(os.environ.get('HTTPS_PROXY') or os.environ.get('https_proxy')); print(f'{u.hostname}:{u.port}')")"
  else
    PROXY_HOSTPORT="$(python3 -c "import os,urllib.parse; u=urllib.parse.urlparse(os.environ.get('HTTPS_PROXY') or os.environ.get('https_proxy')); print(f'{u.hostname}:3130')")"
  fi
  PROXY_CMD=(-o "ProxyCommand=nc -X connect -x $PROXY_HOSTPORT %h %p")
fi

SSH_OPTS=(-p "$PORT" -i "$KEY" -o StrictHostKeyChecking=accept-new
          -o BatchMode=yes -o ConnectTimeout=20 "${PROXY_CMD[@]}")
REMOTE_PATH='export PATH=/data/data/com.termux/files/usr/bin:$PATH'

ssh_remote() { ssh "${SSH_OPTS[@]}" "$USER_SSH@$HOST" "$REMOTE_PATH; $1"; }

cmd="${1:-status}"
case "$cmd" in
  status|health)
    ssh_remote 'echo "usuario: $(whoami)"; node --version; node -e "fetch(\"http://127.0.0.1:3100/api/v1/health\",{headers:{\"x-forwarded-proto\":\"https\"}}).then(async r=>console.log(\"health:\",r.status,(await r.text()).slice(0,200))).catch(e=>console.log(\"health ERRO\",e.message))"; ps -ef | grep -E "node server.ts|ngrok http" | grep -v grep; df -h ~ | tail -n 1; uptime'
    ;;
  logs)
    ssh_remote 'tail -n 40 ~/painel-run.log'
    ;;
  shell)
    exec ssh -t "${SSH_OPTS[@]}" "$USER_SSH@$HOST" "$REMOTE_PATH; exec bash -l"
    ;;
  pull)
    # Snapshot do runtime do servidor em painel-servidor/ (fora do Git).
    # Não sobrescreve painel/, que é o código-fonte do GitHub.
    mkdir -p "$ROOT/painel-servidor"
    rsync -az --rsync-path=/data/data/com.termux/files/usr/bin/rsync \
      --exclude '.env' --exclude 'node_modules/' --exclude 'data/' \
      --exclude '*.log' --exclude '*.db' --exclude '*.db-shm' --exclude '*.db-wal' \
      -e "$ROOT/servidor/ssh-servidor.sh" \
      "$USER_SSH@$HOST:painel/" "$ROOT/painel-servidor/"
    echo "pull ok -> $ROOT/painel-servidor"
    ;;
  deploy)
    if [ "${2:-}" != "--yes" ]; then
      read -r -p "Deploy para o servidor (backup + enviar painel/ + reiniciar)? Digite DEPLOY: " ans
      [ "$ans" = "DEPLOY" ] || { echo "cancelado"; exit 1; }
    fi
    STAMP="$(date +%Y%m%d-%H%M%S)"
    echo "1) backup do código atual no servidor..."
    ssh_remote "mkdir -p ~/backups && tar --exclude=painel/node_modules --exclude=painel/data --exclude=painel/.env -czf ~/backups/painel_predeploy_$STAMP.tar.gz -C ~ painel && ls -lh ~/backups/painel_predeploy_$STAMP.tar.gz"
    echo "2) enviando runtime do painel/ (server.ts, server/, shared/, dist/)..."
    # Só runtime: não manda src/tests/geo/db/scripts nem o package.json de
    # desenvolvimento (o celular usa um package.json mínimo próprio).
    rsync -az --rsync-path=/data/data/com.termux/files/usr/bin/rsync \
      --exclude '.env' --exclude 'node_modules/' --exclude 'data/' \
      --exclude 'src/' --exclude 'tests/' --exclude 'geo/' --exclude 'db/' \
      --exclude 'scripts/' --exclude 'public/' --exclude 'index.html' \
      --exclude 'package.json' --exclude 'package-lock.json' \
      --exclude 'tsconfig.json' --exclude 'vite.config.ts' \
      --exclude 'metadata.json' --exclude 'README.md' \
      --exclude '*.log' --exclude '*.db' --exclude '*.db-shm' --exclude '*.db-wal' \
      -e "$ROOT/servidor/ssh-servidor.sh" \
      "$ROOT/painel/" "$USER_SSH@$HOST:painel/"
    echo "3) reiniciando painel e conferindo health..."
    ssh_remote '~/start_painel.sh'
    echo "deploy ok (backup: ~/backups/painel_predeploy_$STAMP.tar.gz)"
    ;;
  *)
    echo "Uso: $0 [status|logs|shell|pull|deploy]" >&2; exit 1 ;;
esac
