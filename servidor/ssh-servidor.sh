#!/usr/bin/env bash
# Wrapper SSH p/ rsync usar a mesma conexão (chave + proxy + porta do túnel)
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck disable=SC1091
[ -f "$ROOT/servidor/.env.local" ] && set -a && . "$ROOT/servidor/.env.local" && set +a
PORT="${RODANORTE_SSH_PORT:-8022}"
KEY="${RODANORTE_SSH_KEY:-$HOME/.ssh/id_ed25519}"
PROXY_CMD=()
if [ -n "${HTTPS_PROXY:-${https_proxy:-}}" ]; then
  PROXY_HOSTPORT="$(python3 -c "import os,urllib.parse; u=urllib.parse.urlparse(os.environ.get('HTTPS_PROXY') or os.environ.get('https_proxy')); print(f'{u.hostname}:{u.port}')")"
  PROXY_CMD=(-o "ProxyCommand=nc -X connect -x $PROXY_HOSTPORT %h %p")
fi
exec ssh -p "$PORT" -i "$KEY" -o StrictHostKeyChecking=accept-new \
  -o BatchMode=yes -o ConnectTimeout=20 "${PROXY_CMD[@]}" "$@"
