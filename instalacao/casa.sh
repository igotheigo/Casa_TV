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
tem_tun() { if [ -n "$(tun)" ]; then echo sim; else echo nao; fi; }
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

echo "1/5 Instalando a Casa..."
timeout 180 adb -s "$D" install -r /p/Casa.apk > "$W/inst" 2>&1 < /dev/null
if grep -q '^Success' "$W/inst"; then :; else
  religa; timeout 180 adb -s "$D" install -r /p/Casa.apk > "$W/inst" 2>&1 < /dev/null; fi
if grep -q '^Success' "$W/inst"; then :; else
  echo "ERRO: a box nao instalou a Casa:"; tail -2 "$W/inst"; echo "A tela inicial continua a original."; exit 6; fi
AVISO=""
box "pm grant $CASA android.permission.READ_TV_LISTINGS" > /dev/null
box "appops set $CASA GET_USAGE_STATS allow" > /dev/null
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

echo "4/5 Tailscale ligando junto com a box..."
if tem todos "$TAIL"; then
  V=$(box 'settings get secure always_on_vpn_app')
  if [ "$V" = "$TAIL" ]; then :; else
    if [ -f "$S/vpn.txt" ]; then :; else echo "${V:-null}" > "$S/vpn.txt"; fi
    box "settings put secure always_on_vpn_app $TAIL; settings put secure always_on_vpn_lockdown 0" > /dev/null
  fi
  if [ "$(box 'settings get secure always_on_vpn_app')" = "$TAIL" ]; then :; else AVISO="$AVISO tailscale"; fi
fi

echo "5/5 Botao Home..."
SV=$CASA/$CASA.BotaoHome; MARCAS=""
for X in 'global device_provisioned' 'secure user_setup_complete' 'secure tv_user_setup_complete'; do
  V=$(box "settings get $X"); MARCAS="$MARCAS ${X#* }=$V"
  if [ "$V" = 1 ]; then :; else box "settings put $X 1" > /dev/null; fi
done
ajustes() { box 'am start -a android.settings.SETTINGS' > /dev/null; sleep 4; }
# o servico entra na lista sem tirar outro que ja esteja la
servico() {
  V=$(box 'settings get secure enabled_accessibility_services')
  case ":$V:" in *":$SV:"*) return ;; esac
  if [ -z "$V" ] || [ "$V" = null ]; then V=$SV; else V="$V:$SV"; fi
  box "settings put secure enabled_accessibility_services '$V'; settings put secure accessibility_enabled 1" > /dev/null; sleep 6
}
# abre os Ajustes e espera a pessoa apertar Home no controle
aperta() {
  ajustes
  T=60 box 'timeout 45 getevent -lq' > "$W/teclas" &
  echo; echo "   >>> Pegue o controle da TV e aperte o botao HOME agora (espero ate 40 segundos)"; echo
  ate_que "${TEMPO:-40}" tela "$CASA"
}
ajustes; box 'input keyevent 3' > /dev/null
if ate_que 12 tela "$CASA"; then HAUTO=sim; else HAUTO=nao; fi
if aperta; then BOTAO="funcionou"; else
  servico
  echo "Ainda nao foi. Liguei o ajudante do botao Home. Mais uma vez:"
  if aperta; then BOTAO="funcionou com o ajudante"; else BOTAO="NAO respondeu"; AVISO="$AVISO botao-home"; fi
fi
echo "Botao Home: $BOTAO"
box 'input keyevent 3; am start -n '"$CASA/.Inicio" > /dev/null; sleep 2

echo "Medindo (a TV vai se mexer sozinha por uns segundos)..."
box "dumpsys gfxinfo $CASA reset" > /dev/null
box 'for k in 22 22 22 22 22 22 21 21 21 22 21 21 21 21; do input keyevent $k; done' > /dev/null
sleep 2
box "dumpsys gfxinfo $CASA" > "$W/gfx"
box 'input keyevent 3' > /dev/null
T=90 box "dumpsys meminfo $CASA" > "$W/mem"
box 'cat /proc/meminfo' > "$W/ram"
{
MB=$(awk '/TOTAL PSS:/{print int($3/1024+.5); exit} /^ *TOTAL +[0-9]/{print int($2/1024+.5); exit}' "$W/mem")
echo "Casa: $(box "dumpsys package $CASA" | awk -F= '/versionName/{print $2; exit}'), ${MB:-?} MB de RAM"
echo "RAM livre: $(awk '/MemAvailable/{print int($2/1024)}' "$W/ram") MB"
echo "Animacao: $(grep -E 'Total frames|Janky frames:|(50|90|95)th percentile:' "$W/gfx" | head -5 | tr -s ' ' | tr '\n' ';')"
box 'logcat -d -s Casa:I' | grep 'destaques:' | tail -1 | sed 's/.*Casa *: //'
echo "Faltou:${AVISO:- nada}"
echo "Botao Home: $BOTAO. Pela ferramenta: $HAUTO. Marcas antes:$MARCAS"
echo "Teclas vistas: $(grep -E 'EV_KEY' "$W/teclas" 2> /dev/null | awk '{print $3, $4}' | head -6 | tr '\n' ';')"
} > /saida/relatorio.txt
if tem todos "$TAIL" && [ "$(tem_tun)" = nao ]; then
  echo "O Tailscale da box esta desligado. Reiniciando a box para ele ligar sozinho (ate 5 minutos)..."
  sleep 3
  timeout 30 adb -s "$D" reboot > /dev/null 2>&1 < /dev/null
  sleep 25
  INI=$SECONDS; VOLTOU=0
  while [ $((SECONDS-INI)) -lt "${VOLTA:-300}" ]; do
    religa
    if [ "$(estado)" = device ] && [ "$(T=10 box 'getprop sys.boot_completed')" = 1 ]; then VOLTOU=1; break; fi
    sleep 5
  done
  if [ "$VOLTOU" = 0 ]; then
    echo "Reinicio: a box nao voltou a responder a tempo" >> /saida/relatorio.txt; exit 11; fi
  R="nao"
  if ate_que 60 tela "$CASA"; then R=sim; fi
  echo "Reinicio: Casa abriu sozinha: $R" >> /saida/relatorio.txt
  R=sim
  if ate_que 45 tem_tun sim; then :; else
    R="so depois de abrir o app"
    box "am start -n $TAIL/$(box "cmd package resolve-activity --brief -c android.intent.category.LEANBACK_LAUNCHER $TAIL" | awk -F/ 'NF==2{print $2}' | tail -1)" > /dev/null
    if ate_que 30 tem_tun sim; then :; else R=nao; fi
    box 'input keyevent 3' > /dev/null
  fi
  echo "Reinicio: Tailscale ligou: $R" >> /saida/relatorio.txt
  if [ "$R" = nao ]; then AVISO="$AVISO tailscale"; fi
fi
tun > "$S/ip-direto.txt"
if [ -n "$AVISO" ]; then exit 10; fi
exit 0
