# Mi Box: instala a Casa (tela inicial) e so entao desliga a original; ou desfaz. Roda no conteiner mibox-adb.
# Uso: casa.sh instalar IP ESPERA | casa.sh voltar IP ESPERA
MODO=$1; IP=$2; ESPERA=${3:-180}
D="$IP:5555"
export ANDROID_ADB_SERVER_PORT=50377
CASA=br.casa.tv; VELHA=com.google.android.tvlauncher; TAIL=com.tailscale.ipn
S=/estado
W=$(mktemp -d)
fim() { timeout 10 adb disconnect "$D" > /dev/null 2>&1; timeout 10 adb kill-server > /dev/null 2>&1; }
trap fim EXIT
estado() { timeout 15 adb devices 2> /dev/null < /dev/null | awk -v d="$D" '$1==d{print $2}'; }
box() { timeout "${T:-40}" adb -s "$D" shell "$1" 2> /dev/null < /dev/null | tr -d '\r'; }
religa() {
  timeout 10 adb disconnect "$D" > /dev/null 2>&1 < /dev/null
  timeout 40 adb connect "$D" > /dev/null 2>&1 < /dev/null
}
timeout 30 adb start-server > /dev/null 2>&1 < /dev/null
timeout 40 adb connect "$D" > /dev/null 2>&1 < /dev/null
AVISOU=0; INI=$SECONDS; ULT=$SECONDS
while :; do
  E=$(estado)
  if [ "$E" = device ]; then break; fi
  if [ $((SECONDS-INI)) -ge "$ESPERA" ]; then echo "ERRO: a box nao respondeu (estado: ${E:-nenhum})."; exit 4; fi
  if [ "$E" = unauthorized ] && [ "$AVISOU" = 0 ]; then
    AVISOU=1; echo; echo "   >>> OLHE PARA A TV: marque 'Sempre permitir' e aperte OK. Estou esperando..."; echo
  fi
  if [ $((SECONDS-ULT)) -ge 45 ] || { [ -z "$E" ] && [ $((SECONDS-ULT)) -ge 10 ]; }; then religa; ULT=$SECONDS; fi
  sleep 2
done
M=$(box 'getprop ro.product.model')
if [ "$M" = "${MODELO:-MIBOX4}" ]; then :; else echo "ERRO: esperava a Mi Box S (MIBOX4) e achei '$M'."; exit 5; fi

# lista ARQUIVO OPCOES: nomes dos pacotes; tenta 2 vezes, porque lista vazia quer dizer conexao caida
lista() {
  for _ in 1 2; do
    box "pm list packages $2" | sed -n 's/^package://p' | sort > "$W/$1"
    if [ -s "$W/$1" ]; then return 0; fi
    religa
  done
  return 1
}
tem() { grep -qxF "$2" "$W/$1"; }
# quem atende o botao Home, e quem esta na tela
home() { box 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' | awk -F/ 'NF==2{print $1}' | tail -1; }
tela() { box 'dumpsys activity activities' | awk '/mResumedActivity|topResumedActivity/ {for(i=1;i<=NF;i++) if($i ~ /\//) {split($i,p,"/"); print p[1]; exit}}'; }
# ate_que SEGUNDOS COMANDO VALOR: espera o comando responder o valor
ate_que() {
  for _ in $(seq 1 "$1"); do if [ "$($2)" = "$3" ]; then return 0; fi; sleep 1; done
  return 1
}
tun() { box 'ip -4 addr' | awk '$1=="inet" && $2 ~ /^100[.]/ {split($2,p,"/"); print p[1]; exit}'; }
anota() { if grep -qxF "$1" "$S/desligados.txt" 2> /dev/null; then :; else echo "$1" >> "$S/desligados.txt"; fi; }
risca() { if [ -f "$S/desligados.txt" ]; then grep -vxF "$1" "$S/desligados.txt" > "$W/resta"; cat "$W/resta" > "$S/desligados.txt"; fi; }
velha_volta() {
  box "pm enable --user 0 $VELHA" > /dev/null
  box 'input keyevent 3' > /dev/null
  if ate_que 20 home "$VELHA"; then risca "$VELHA"; return 0; fi
  return 1
}

if [ "$MODO" = voltar ]; then
  if velha_volta; then echo "  tela inicial original: de volta"; else echo "ERRO: a original nao voltou. A Casa continua no lugar. Me mande esta tela."; exit 8; fi
  if [ -f "$S/vpn.txt" ]; then
    V=$(cat "$S/vpn.txt")
    if [ "$V" = null ]; then box 'settings delete secure always_on_vpn_app' > /dev/null; else box "settings put secure always_on_vpn_app $V" > /dev/null; fi
    echo "  Tailscale: como estava antes"
  fi
  if [ -f "$S/descanso.txt" ]; then
    V=$(cat "$S/descanso.txt")
    if [ "$V" = null ]; then box 'settings delete secure screensaver_components' > /dev/null; else box "settings put secure screensaver_components $V" > /dev/null; fi
    rm -f "$S/descanso.txt"; echo "  descanso de tela: o de antes"
  fi
  V=$(box 'settings get secure enabled_accessibility_services' | tr ':' '\n' | grep -v "^$CASA/" | paste -sd: -)
  if [ "${V:-null}" = null ]; then box 'settings delete secure enabled_accessibility_services' > /dev/null; else box "settings put secure enabled_accessibility_services '$V'" > /dev/null; fi
  if lista terceiros '-3'; then :; else echo "ERRO: a box parou de responder."; exit 7; fi
  if tem terceiros "$CASA"; then
    if box "pm uninstall $CASA" | grep -q '^Success'; then echo "  Casa: desinstalada"; else echo "  Casa: nao saiu"; fi
  fi
  echo "PRONTO: tela inicial original de volta."; exit 0
fi

echo "Conectado na Mi Box S."
if lista todos '' && lista ligados '-e'; then :; else echo "ERRO: a box nao me deu a lista de apps. Nada mudou nela."; exit 7; fi
if tem todos "$VELHA"; then :; else echo "ERRO: nao achei a tela inicial original. Nada mudou na box."; exit 5; fi
touch "$S/desligados.txt"

# mede TITULO: anda pela fileira e resume os quadros (metade deles leva ate o numero mostrado)
mede() {
  box 'input keyevent 3' > /dev/null; sleep 3
  box "dumpsys gfxinfo $CASA reset" > /dev/null
  T=90 box 'for k in 22 22 22 22 22 22 21 21 21 22 21 21 21 21; do input keyevent $k; done' > /dev/null
  sleep 2
  box "dumpsys gfxinfo $CASA framestats" > "$W/gfx"
  awk -F, '/^Flags,/ {for(i=1; i<=NF; i++) c[$i]=i; next}
    NF>10 && $1 ~ /^[0-9]+$/ && $1%2==0 {
      print "cpu", ($c["SyncQueued"]-$c["DrawStart"])/1000000; print "gpu", ($c["FrameCompleted"]-$c["IssueDrawCommandsStart"])/1000000 }' "$W/gfx" > "$W/fases"
  meio() { awk -v q="$1" '$1==q {print $2}' "$W/fases" | sort -n | awk '{v[NR]=$1} END{if(NR) printf "%.1f", v[int((NR+1)/2)]; else printf "?"}'; }
  num() { sed -n "s/^$1: \([0-9]*\).*/\1/p" "$W/gfx" | head -1; }
  echo "Fileira, $1: $(num 'Total frames rendered') quadros, $(num 'Janky frames') atrasados, metade em $(num '50th percentile') ms, 95% em $(num '95th percentile') ms" \
    "(desenho $(meio cpu), placa $(meio gpu))" >> "$W/fileira"
}
livre() { box 'df -k /data' | awk 'NF>4{l=$4} END{printf "%d", l/1024}'; }
: > "$W/fileira"
ANTES=$(livre)
if tem todos "$CASA"; then echo "0/5 Medindo a Casa de agora (a TV vai se mexer sozinha)..."; mede "antes"; fi

echo "1/5 Instalando a Casa..."
timeout 180 adb -s "$D" install -r /p/Casa.apk > "$W/inst" 2>&1 < /dev/null
if grep -q '^Success' "$W/inst"; then :; else
  religa; timeout 180 adb -s "$D" install -r /p/Casa.apk > "$W/inst" 2>&1 < /dev/null; fi
if grep -q '^Success' "$W/inst"; then :; else
  echo "ERRO: a box nao instalou a Casa:"; tail -2 "$W/inst"; echo "A tela inicial continua a original."; exit 6; fi
AVISO=""
box "pm grant $CASA android.permission.READ_TV_LISTINGS" > /dev/null
box "appops set $CASA GET_USAGE_STATS allow" > /dev/null
box "appops set $CASA REQUEST_INSTALL_PACKAGES allow" > /dev/null
if box "appops get $CASA REQUEST_INSTALL_PACKAGES" | grep -q allow; then :; else AVISO="$AVISO atualizar-sozinha"; fi
T=120 box "cmd package compile -m speed -f $CASA" > /dev/null
if box "appops get $CASA GET_USAGE_STATS" | grep -q allow; then :; else AVISO="$AVISO uso-dos-apps"; fi
if box "dumpsys package $CASA" | grep -q 'READ_TV_LISTINGS: granted=true'; then :; else AVISO="$AVISO destaques"; fi

echo "2/5 Testando a Casa..."
box 'logcat -b crash -c; logcat -c' > /dev/null
box 'input keyevent 224' > /dev/null
box "am start -W -n $CASA/.Inicio" > "$W/abriu"
sleep "${CALMA:-10}"
P1=$(box "pidof $CASA")
sleep 3
if [ -n "$P1" ] && [ "$(box "pidof $CASA")" = "$P1" ] && ate_que 20 tela "$CASA"; then :; else
  box 'logcat -b crash -d -t 30' > /saida/queda.txt
  if tem ligados "$VELHA"; then box "pm uninstall $CASA" > /dev/null; box 'input keyevent 3' > /dev/null
    echo "ERRO: a Casa nao ficou de pe. Tirei ela; a tela inicial continua a original."
  elif velha_volta; then echo "ERRO: a versao nova da Casa nao ficou de pe. Religuei a tela inicial original."
  else echo "ERRO: a versao nova da Casa nao ficou de pe e a original nao voltou. Rode o comando de desfazer."; fi
  exit 9
fi

echo "3/5 Conferindo a tela inicial..."
if tem ligados "$VELHA"; then
  anota "$VELHA"
  box "pm disable-user --user 0 $VELHA" > /dev/null
fi
box 'input keyevent 3' > /dev/null
if ate_que 20 home "$CASA" && ate_que 30 tela "$CASA"; then :; else
  if velha_volta; then echo "ERRO: o botao Home nao abriu a Casa. Religuei a tela original."; else
    echo "ERRO: o botao Home nao abriu a Casa e a original nao voltou. Rode o comando de desfazer."; fi
  exit 9
fi

if tem todos "$TAIL"; then
  V=$(box 'settings get secure always_on_vpn_app')
  if [ "$V" = "$TAIL" ]; then :; else
    if [ -f "$S/vpn.txt" ]; then :; else echo "${V:-null}" > "$S/vpn.txt"; fi
    box "settings put secure always_on_vpn_app $TAIL; settings put secure always_on_vpn_lockdown 0" > /dev/null
  fi
  if [ "$(box 'settings get secure always_on_vpn_app')" = "$TAIL" ]; then :; else AVISO="$AVISO tailscale"; fi
fi

# o ajudante do botao Apps entra na lista sem tirar outro que ja esteja la
SV=$CASA/$CASA.BotaoHome
V=$(box 'settings get secure enabled_accessibility_services')
case ":$V:" in *":$SV:"*|*":$CASA/.BotaoHome:"*) : ;; *)
  if [ -z "$V" ] || [ "$V" = null ]; then V=$SV; else V="$V:$SV"; fi
  box "settings put secure enabled_accessibility_services '$V'; settings put secure accessibility_enabled 1" > /dev/null; sleep 5 ;;
esac
if box 'dumpsys accessibility' | grep -A2 'Bound services' | grep -q 'Casa: bot'; then :; else AVISO="$AVISO botao-apps"; fi

echo "4/5 Descanso de tela (vai aparecer na TV por uns segundos)..."
DV=$CASA/$CASA.Descanso
V=$(box 'settings get secure screensaver_components')
if [ "$V" = "$DV" ] || [ "$V" = "$CASA/.Descanso" ]; then :; else
  echo "${V:-null}" > "$S/descanso.txt"
  box "settings put secure screensaver_components $DV; settings put secure screensaver_enabled 1" > /dev/null
  case "$V" in */*) box "am force-stop ${V%%/*}" > /dev/null ;; esac
fi
dorme() { if box 'dumpsys activity activities' | grep -E 'mResumedActivity|topResumedActivity' | grep -q 'DreamActivity'; then echo sim; else echo nao; fi; }
box 'am start -n com.android.systemui/.Somnambulator' > /dev/null
if ate_que 15 dorme sim && box 'dumpsys dreams' | grep -q "$CASA/"; then
  DESCANSO="abriu"; sleep "${MOSTRA:-10}"
  box 'input keyevent 23' > /dev/null
  if ate_que 15 dorme nao; then DESCANSO="abriu e acordou"; else box 'input keyevent 3' > /dev/null; AVISO="$AVISO descanso-nao-acordou"; fi
else DESCANSO="ligado, mas nao deu para abrir na hora"; AVISO="$AVISO descanso"; fi
box 'input keyevent 3' > /dev/null

echo "5/5 Liberando espaco..."
SOBROU=""
# voz e Chromecast: so se continuam desligados. Saem os dados e as atualizacoes; o app de fabrica fica, desligado.
for P in com.google.android.katniss com.google.android.apps.mediashell; do
  if tem todos "$P"; then :; else continue; fi
  if tem ligados "$P"; then echo "  $P: esta ligado, nao mexi"; continue; fi
  box "pm clear $P" > /dev/null
  if box "pm path $P" | grep -q '/data/app/'; then T=120 box "pm uninstall-system-updates $P" > /dev/null; fi
  box "pm disable-user --user 0 $P" > /dev/null
  if box "pm path $P" | grep -q '/data/app/'; then SOBROU="$SOBROU $P"; echo "  $P: a atualizacao dele nao saiu"; else echo "  $P: limpo"; fi
done
P=com.google.android.tts
if tem ligados "$P"; then
  if box 'settings get secure enabled_accessibility_services' | grep -qi talkback; then echo "  vozes do Google: o leitor de tela esta ligado, nao mexi"; else
    box "pm clear $P" > /dev/null; anota "$P"
    box "pm disable-user --user 0 $P" > /dev/null; echo "  vozes do Google: apagadas"
  fi
fi
if lista ligados '-e'; then
  for P in com.google.android.katniss com.google.android.apps.mediashell com.google.android.tts; do if tem ligados "$P"; then SOBROU="$SOBROU $P-ligado"; fi; done
fi
if [ "$(home)" = "$CASA" ]; then :; else AVISO="$AVISO tela-inicial"; fi
DEPOIS=$(livre)

echo "Medindo a Casa nova (a TV vai se mexer sozinha)..."
box "am start -n $CASA/.Inicio" > /dev/null; sleep 6
mede "agora"
box 'input keyevent 3' > /dev/null
T=90 box "dumpsys meminfo $CASA" > "$W/mem"
box 'cat /proc/meminfo' > "$W/ram"
{
MB=$(awk '/TOTAL PSS:/{print int($3/1024+.5); exit} /^ *TOTAL +[0-9]/{print int($2/1024+.5); exit}' "$W/mem")
echo "Casa: $(box "dumpsys package $CASA" | awk -F= '/versionName/{print $2; exit}'), ${MB:-?} MB de RAM"
echo "RAM livre: $(awk '/MemAvailable/{print int($2/1024)}' "$W/ram") MB"
cat "$W/fileira"
echo "Descanso: $DESCANSO"
echo "Espaco livre: antes $ANTES MB, agora $DEPOIS MB"
echo "Nao saiu:${SOBROU:- nada}"
L=$(box 'logcat -d -s Casa:I')
echo "$L" | grep 'destaques:' | tail -1 | sed 's/.*Casa *: //'
echo "Atualizacao: $(echo "$L" | grep 'versao:' | tail -1 | sed 's/.*versao: //')"
echo "Faltou:${AVISO:- nada}"
} > /saida/relatorio.txt
tun > "$S/ip-direto.txt"
if [ -n "$AVISO" ]; then exit 10; fi
exit 0
