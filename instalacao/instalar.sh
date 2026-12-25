IP_FIXO=${MIBOX_IP:-}
BASE=${MIBOX_BASE:-/root/mibox}
IMG=mibox-adb:1
REV=@@REV@@
SOMA=@@SOMA@@
URL=${CASA_URL:-https://raw.githubusercontent.com/igotheigo/Casa_TV/$REV/Casa.apk}
echo "== Mi Box: tela inicial Casa =="
for C in tailscale docker awk timeout curl sha256sum; do
  if command -v "$C" > /dev/null 2>&1; then :; else echo "ERRO: $C nao encontrado nesta VM. Nada foi feito."; exit 1; fi
done
TMP=$(mktemp -d)
if [ -d "$TMP" ]; then :; else echo "ERRO: nao consegui criar a pasta temporaria. Nada foi feito."; exit 1; fi
trap 'rm -rf "$TMP"' EXIT
mkdir "$TMP/p" "$TMP/saida" "$TMP/img"
cat > "$TMP/img/Dockerfile" <<'DOCKERFILE'
@@DOCKERFILE@@
DOCKERFILE
cat > "$TMP/p/casa.sh" <<'CASA'
@@CASA@@
CASA
if tail -1 "$TMP/p/casa.sh" | grep -q '^exit 0$' && bash -n "$TMP/p/casa.sh"; then :; else
  echo "ERRO: o bloco foi colado pela metade. Copie tudo e cole de novo. Nada foi feito."; exit 1; fi
if timeout 20 tailscale status > "$TMP/ts.txt" 2> /dev/null < /dev/null; then :; else
  echo "ERRO: 'tailscale status' falhou. Nada foi feito."; exit 1; fi
# aparelhos da mesma conta desta VM (a 1a linha do status e a propria VM). Um PC com Windows pode ser a ponte ate a box.
awk '$1 ~ /^100[.][0-9.]+$/ {
  if (++n==1) { u=$3; next }
  if ($4=="android" || $4=="windows")
    print $1, $2, ((u ~ /@/ && $3 ~ /@/ && ($3==u)==0) ? "outra" : ($0 ~ /offline/) ? "desligado" : "ligado"), $4 }' "$TMP/ts.txt" > "$TMP/aparelhos.txt"
if [ -n "$IP_FIXO" ]; then echo "$IP_FIXO escolhido ligado android" > "$TMP/aparelhos.txt"; fi
aberta() { timeout 8 bash -c "exec 3<>/dev/tcp/$1/5555" 2> /dev/null < /dev/null; }
: > "$TMP/abertos.txt"; : > "$TMP/pontes.txt"
echo "Procurando a box no Tailscale:"
while read -r I NOME ST TIPO; do
  if [ "$TIPO" = windows ]; then
    if [ "$ST" = ligado ] && aberta "$I"; then echo "  $NOME ($I): ponte ate a box"; echo "$I $NOME" >> "$TMP/pontes.txt"; fi
  elif [ "$ST" = ligado ] && aberta "$I"; then
    echo "  $NOME ($I): depuracao ligada"; echo "$I $NOME" >> "$TMP/abertos.txt"
  elif [ "$ST" = ligado ]; then echo "  $NOME ($I): sem depuracao"
  elif [ "$ST" = outra ]; then echo "  $NOME ($I): de outra conta do Tailscale, nao mexo"
  else echo "  $NOME ($I): fora do Tailscale agora"; fi
done < "$TMP/aparelhos.txt"
if [ -s "$TMP/abertos.txt" ]; then :; else cp "$TMP/pontes.txt" "$TMP/abertos.txt"; fi
N=$(awk 'END{print NR}' "$TMP/abertos.txt")
if [ "$N" -gt 1 ]; then
  grep -iE 'mi-?box|tv|oneday' "$TMP/abertos.txt" > "$TMP/f.txt"
  if [ "$(awk 'END{print NR}' "$TMP/f.txt")" = 1 ]; then cp "$TMP/f.txt" "$TMP/abertos.txt"; N=1; fi
fi
if [ "$N" = 0 ]; then
  echo "ERRO: nao cheguei na box. Confira uma destas duas:"
  echo "  - na TV: Tailscale conectado e Depuracao USB ligada (Configuracoes, Preferencias do dispositivo, Opcoes do desenvolvedor)"
  echo "  - ou, de longe: a ponte ligada no PC de casa (bloco do PowerShell)"
  echo "Depois cole o bloco de novo. Nada foi feito."; exit 1
fi
if [ "$N" -gt 1 ]; then echo "ERRO: ha mais de um aparelho com a porta aberta. Me mande esta lista que eu escolho o certo. Nada foi feito."; exit 1; fi
IP=$(awk '{print $1}' "$TMP/abertos.txt")
if curl -fsSL --max-time 120 -o "$TMP/p/Casa.apk" "$URL" < /dev/null && [ "$(sha256sum < "$TMP/p/Casa.apk" | awk '{print $1}')" = "$SOMA" ]; then :; else
  echo "ERRO: nao consegui baixar a Casa do GitHub (ou veio diferente). Nada foi feito na box."; exit 1; fi
if docker image inspect "$IMG" > /dev/null 2>&1 < /dev/null; then :; else
  echo "Preparando o ADB num conteiner (so na primeira vez, 1 a 3 minutos)..."
  if timeout 900 docker build -t "$IMG" "$TMP/img" > "$TMP/build.log" 2>&1 < /dev/null; then :; else
    echo "ERRO: nao consegui preparar o ADB:"; tail -5 "$TMP/build.log"; echo "Nada foi feito na box."; exit 1; fi
fi
if mkdir -p "$BASE/chave" "$BASE/estado" "$BASE/bin" && chmod 700 "$BASE" "$BASE/chave" && cp "$TMP/p/casa.sh" "$BASE/bin/casa.sh"; then :; else
  echo "ERRO: nao consegui gravar em $BASE. Nada foi feito na box."; exit 1; fi
cat > "$BASE/voltar-casa.sh" <<VOLTAR
# Devolve a tela inicial original da Mi Box e tira a Casa.
docker run --rm --init --network host -e MODELO="${MIBOX_MODELO:-MIBOX4}" -v "$BASE/chave":/root/.android -v "$BASE/bin":/p:ro \\
  -v "$BASE/estado":/estado "$IMG" bash /p/casa.sh voltar "$IP" 120 < /dev/null
VOLTAR
if grep -q 'casa.sh voltar "1' "$BASE/voltar-casa.sh" && bash -n "$BASE/voltar-casa.sh"; then :; else
  echo "ERRO: nao consegui gravar o comando de desfazer. Nada foi feito na box."; exit 1; fi
docker run --rm --init --network host -e MODELO="${MIBOX_MODELO:-MIBOX4}" -e CALMA="${MIBOX_CALMA:-10}" -e TEMPO="${MIBOX_TEMPO:-40}" -e VOLTA="${MIBOX_VOLTA:-300}" \
  -v "$BASE/chave":/root/.android -v "$TMP/p":/p:ro \
  -v "$BASE/estado":/estado -v "$TMP/saida":/saida "$IMG" bash /p/casa.sh instalar "$IP" "${MIBOX_ESPERA:-180}" < /dev/null
COD=$?
# se entrou pela ponte e a box ja responde direto, o comando de desfazer passa a usar o endereco dela
DIR=$(cat "$BASE/estado/ip-direto.txt" 2> /dev/null)
if [ -n "$DIR" ] && [ "$DIR" = "$IP" ]; then :; elif [ -n "$DIR" ] && aberta "$DIR"; then
  sed -i "s/casa.sh voltar \"$IP\"/casa.sh voltar \"$DIR\"/" "$BASE/voltar-casa.sh"; echo "A VM ja fala direto com a box ($DIR). A ponte do PC pode ser desligada."
fi
if [ -s "$TMP/saida/queda.txt" ]; then echo "[O que deu errado]"; tail -15 "$TMP/saida/queda.txt" | cut -c1-160; fi
if [ -s "$TMP/saida/relatorio.txt" ]; then
  cp "$TMP/saida/relatorio.txt" "$BASE/casa-$(date +%Y%m%d-%H%M%S).txt"
  echo
  echo "---------- COPIE DAQUI ----------"
  cat "$TMP/saida/relatorio.txt"
  echo "---------- ATE AQUI ----------"
fi
echo
case "$COD" in
  0) echo "PRONTO: Casa atualizada, com o botao Home funcionando." ;;
  10) echo "ATENCAO: a Casa esta no lugar, mas faltou algo (veja Faltou e Reinicio, acima). Me mande esta tela." ;;
  11) echo "ATENCAO: a Casa esta no lugar, mas a box nao respondeu depois de reiniciar. Me mande esta tela." ;;
  7) echo "ATENCAO: a box parou de responder. Cole o bloco de novo." ;;
  *) echo "Me mande esta tela." ;;
esac
if [ "$COD" = 0 ] || [ "$COD" = 10 ] || [ "$COD" = 11 ]; then
  echo "Para desfazer (volta a tela original): bash $BASE/voltar-casa.sh"; exit 0; fi
if [ "$COD" = 9 ]; then echo "Comando de desfazer: bash $BASE/voltar-casa.sh"; fi
exit 1
