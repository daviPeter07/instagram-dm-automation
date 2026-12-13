#!/usr/bin/env bash
# Confere o que abre com e sem senha em produção.
# Uso: scripts/smoke-proxy.sh <url> <usuario> <senha>
set -uo pipefail

if [ $# -ne 3 ]; then
  echo "Uso: $0 <url> <usuario> <senha>" >&2
  exit 2
fi

url=$1
user=$2
password=$3
failures=0

ok() {
  echo "ok     $1"
}

fail() {
  echo "FALHA  $1 (recebido: $2)"
  failures=$((failures + 1))
}

status() {
  curl -s -o /dev/null --max-time 15 --path-as-is -w '%{http_code}' "$@"
}

# expect <status> <descrição> <argumentos do curl>
expect() {
  local expected=$1 name=$2 got
  shift 2
  got=$(status "$@")
  if [ "$got" = "$expected" ]; then
    ok "$name"
  else
    fail "$name, esperado $expected" "$got"
  fi
}

expect 401 "painel sem senha" "$url/"
expect 401 "painel com senha errada" -u "$user:$password-errada" "$url/"
expect 200 "painel com senha" -u "$user:$password" "$url/"
expect 401 "actuator sem senha" "$url/actuator/health"
expect 401 "subcaminho do webhook sem senha" "$url/webhooks/meta/x"
expect 401 "POST em página pública sem senha" -X POST "$url/privacidade"
expect 401 "fuga de diretório a partir dos estáticos" "$url/_next/static/%2e%2e/%2e%2e/leads"

# As páginas públicas só chegam na fase 4; até lá um 404 do painel também serve.
got=$(status "$url/privacidade")
case $got in
  200 | 404) ok "página pública não pede senha" ;;
  *) fail "página pública não pede senha" "$got" ;;
esac

# Sem assinatura a API recusa com 403 e um ProblemDetail (JSON); um 401 ou HTML viria do Caddy ou do painel.
got=$(curl -s --max-time 15 -o /dev/null -w '%{http_code}' -X POST -H 'Content-Type: application/json' -d '{}' "$url/webhooks/meta")
body=$(curl -s --max-time 15 -X POST -H 'Content-Type: application/json' -d '{}' "$url/webhooks/meta")
case "$got $body" in
  '403 {'*'"status":403'*) ok "webhook chega à API sem senha e exige assinatura" ;;
  *) fail "webhook chega à API sem senha e exige assinatura" "$got $body" ;;
esac

# Volta do login sem state: a API manda o navegador para a tela Conta. Um 401 viria do Caddy.
location=$(curl -s --max-time 15 -o /dev/null -w '%{http_code} %{redirect_url}' "$url/oauth/meta/callback")
case "$location" in
  '302 '*'/conta?instagram=erro&motivo='*) ok "volta do login chega à API sem senha e exige o state" ;;
  *) fail "volta do login chega à API sem senha e exige o state" "$location" ;;
esac
expect 401 "volta do login só aceita GET" -X POST "$url/oauth/meta/callback"
expect 401 "início do login pede senha" "$url/conta/conectar"

if [ "$failures" -gt 0 ]; then
  echo "$failures verificação(ões) falharam" >&2
  exit 1
fi
