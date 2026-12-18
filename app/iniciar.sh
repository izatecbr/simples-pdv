#!/usr/bin/env bash
# Simples PDV no Linux e no macOS: sobe a API e abre o sistema no navegador.
#   ./iniciar.sh            (ou dois cliques, se o gerenciador de arquivos permitir executar scripts)
# Precisa só do Java 21 (ou mais novo). Os dados (banco e chave do token) ficam na pasta "dados", ao lado.
# Para encerrar: Ctrl+C (ou feche o terminal).
set -e
cd "$(dirname "$0")"

# ─── porta do sistema (troque aqui se precisar; a variável PORT, se existir, vale mais) ───
PORTA_PADRAO=9191

versao=$(java -version 2>&1 | awk -F'"' '/version/ { split($2, v, "."); print v[1]; exit }' || true)
if ! command -v java >/dev/null 2>&1 || [ -z "$versao" ] || [ "$versao" -lt 21 ]; then
  echo
  echo " O Simples PDV precisa do Java 21 (ou mais novo) instalado."
  echo " Baixe em https://adoptium.net (Temurin 21) ou pelo gerenciador de pacotes do sistema."
  echo
  exit 1
fi

if [ ! -f simples-pdv.jar ]; then
  echo
  echo " Não achei o simples-pdv.jar nesta pasta."
  echo " Baixe o zip pronto na página de Releases do projeto, ou gere com: cd api && mvn package"
  echo
  exit 1
fi

mkdir -p dados
# chave do token só desta instalação, gerada na primeira vez (nunca vai para o Git)
if [ ! -f dados/jwt.chave ]; then
  (openssl rand -base64 64 2>/dev/null || head -c 64 /dev/urandom | base64) | tr -d '\n' > dados/jwt.chave
  chmod 600 dados/jwt.chave
fi
export JWT_SECRET="$(cat dados/jwt.chave)"
export PORT="${PORT:-$PORTA_PADRAO}"

echo
echo " Simples PDV iniciando em http://localhost:$PORT"
echo " Nos outros computadores da rede, use o endereço desta máquina:"
for ip in $( (hostname -I 2>/dev/null || ipconfig getifaddr en0 2>/dev/null) | tr ' ' '\n' | grep -E '^[0-9]+\.' | grep -v '^127\.'); do echo "   http://$ip:$PORT"; done
echo " (o navegador abre sozinho quando estiver pronto; para encerrar, Ctrl+C)"
echo

# espera a porta responder e abre o navegador
(
  for _ in $(seq 1 180); do
    if (exec 3<>"/dev/tcp/localhost/$PORT") 2>/dev/null; then
      if command -v xdg-open >/dev/null 2>&1; then xdg-open "http://localhost:$PORT" >/dev/null 2>&1
      elif command -v open >/dev/null 2>&1; then open "http://localhost:$PORT"
      fi
      break
    fi
    sleep 1
  done
) &

exec java -jar simples-pdv.jar
