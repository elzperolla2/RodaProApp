#!/usr/bin/env bash
# Wrapper SSH p/ rsync usar a mesma conexão do conectar.sh.
# Padrão permanente: Tailscale (galaxy-j5-pro:8022, proxy porta 3130).
# Fallback: RODANORTE_SSH_VIA=pinggy + host/porta em servidor/.env.local.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VIA="${RODANORTE_SSH_VIA:-tailscale}"
if [ "$VIA" = "pinggy" ] && [ -z "${RODANORTE_SSH_HOST:-}" ]; then
  # shellcheck disable=SC1091
  [ -f "$ROOT/servidor/.env.local" ] && set -a && . "$ROOT/servidor/.env.local" && set +a
fi
if [ "$VIA" = "pinggy" ]; then
  PORT="${RODANORTE_SSH_PORT:-8022}"
else
  PORT="8022"
fi
KEY="${RODANORTE_SSH_KEY:-$HOME/.ssh/id_ed25519}"
PROXY_CMD=()
if [ -n "${HTTPS_PROXY:-${https_proxy:-}}" ]; then
  if [ "$VIA" = "pinggy" ]; then
    PROXY_HOSTPORT="$(python3 -c "import os,urllib.parse; u=urllib.parse.urlparse(os.environ.get('HTTPS_PROXY') or os.environ.get('https_proxy')); print(f'{u.hostname}:{u.port}')")"
  else
    PROXY_HOSTPORT="$(python3 -c "import os,urllib.parse; u=urllib.parse.urlparse(os.environ.get('HTTPS_PROXY') or os.environ.get('https_proxy')); print(f'{u.hostname}:3130')")"
  fi
  PROXY_CMD=(-o "ProxyCommand=nc -X connect -x $PROXY_HOSTPORT %h %p")
fi
exec ssh -p "$PORT" -i "$KEY" -o StrictHostKeyChecking=accept-new \
  -o BatchMode=yes -o ConnectTimeout=20 "${PROXY_CMD[@]}" "$@"
