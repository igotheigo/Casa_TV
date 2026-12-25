#!/bin/bash
# Publica uma versao nova da Casa: compila, sobe o Casa.apk e, num segundo commit, o versao.json que aponta para o primeiro.
# E o versao.json que faz a box avisar que ha versao nova. So publique depois de testar no emulador.
# Uso: CHAVE=... SENHA=... ./publicar.sh CODIGO NOME "frase curta do que mudou"     (o CODIGO sempre sobe)
set -e
cd "$(dirname "$0")"
[ $# = 3 ] || { sed -n 2,4p "$0"; exit 1; }
ANTES=$(python3 -c 'import json; print(json.load(open("versao.json"))["codigo"])' 2>/dev/null || echo 0)
[ "$1" -gt "$ANTES" ] || { echo "ERRO: o codigo $1 precisa ser maior que $ANTES"; exit 1; }
./build.sh "$1" "$2"
cp build/Casa.apk Casa.apk
git add -A; git commit -qm "Casa $2: $3"; git push -q
C="$1" N="$2" F="$3" REV=$(git rev-parse HEAD) python3 - > versao.novo <<'P'
import hashlib, json, os
e = os.environ
print(json.dumps(dict(codigo=int(e["C"]), nome=e["N"], rev=e["REV"], sha256=hashlib.sha256(open("Casa.apk", "rb").read()).hexdigest(), novo=e["F"]), ensure_ascii=False, indent=1))
P
mv versao.novo versao.json
git add versao.json; git commit -qm "versao.json: Casa $2"; git push -q
cat versao.json
