#!/usr/bin/env bash
# Falha se codigo nosso abrir listener TCP ou usar localhost.
# Comentarios que apenas mencionam a proibicao sao ignorados.
set -euo pipefail
cd "$(dirname "$0")/.."
PATTERN='Bun\.serve|createServer|\.listen\(|127\.0\.0\.1|localhost|opencode serve'
HITS=$(grep -RInE "$PATTERN" host/src app/src --include='*.ts' --include='*.kt' \
  | grep -vE 'proibido|NENHUM|sem listener|no-tcp|Sem localhost' || true)
if [ -n "$HITS" ]; then
  echo "$HITS"
  echo "FALHA: padrao de servidor TCP/localhost encontrado" >&2
  exit 1
fi
echo "OK: nenhum listener TCP/localhost no codigo (host/src, app/src)"
