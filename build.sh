#!/bin/bash
# Casa (tela inicial da Mi Box) - compila o APK so com as ferramentas do Android (sem Gradle, sem bibliotecas).
# Uso: CHAVE=/caminho/casa.jks SENHA=... ./build.sh [versionCode] [versionName]
# Baixa (1a vez) build-tools 36.1 (o d8 do 34 quebra com classes internas do javac 21) e a plataforma android-34 de dl.google.com para $ANDROID_SDK (padrao ~/android-sdk).
# A chave de assinatura NUNCA vai para o repositorio (o repositorio e publico).
set -euo pipefail
AQUI="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK:-$HOME/android-sdk}"
VC="${1:-1}"; VN="${2:-1.0}"
: "${CHAVE:?defina CHAVE=/caminho/da/chave.jks}"; : "${SENHA:?defina SENHA=senha da chave}"
mkdir -p "$SDK"
baixa() {   # baixa e descompacta o pacote $1 (nome no repositorio do Android) em $SDK/$2
  [ -d "$SDK/$2" ] && return 0
  local url
  url=$(python3 - "$1" <<'PY'
import re, sys, urllib.request
xml = urllib.request.urlopen("https://dl.google.com/android/repository/repository2-3.xml", timeout=60).read().decode()
pkg = re.search(r'<remotePackage path="%s">(.*?)</remotePackage>' % re.escape(sys.argv[1]), xml, re.S).group(1)
for arch in re.findall(r"<archive>(.*?)</archive>", pkg, re.S):
    if "<host-os>" in arch and "<host-os>linux</host-os>" not in arch:
        continue
    print("https://dl.google.com/android/repository/" + re.search(r"<url>(.*?)</url>", arch).group(1)); break
PY
)
  echo "baixando $1: $url"
  local t; t=$(mktemp -d); curl -fsSL -o "$t/p.zip" "$url"; unzip -q "$t/p.zip" -d "$t/x"
  mkdir -p "$(dirname "$SDK/$2")"; mv "$t/x/"* "$SDK/$2"; rm -rf "$t"
}
baixa "build-tools;36.1.0" build-tools/36.1.0
baixa "platforms;android-34" platforms/android-34
BT="$SDK/build-tools/36.1.0"; JAR="$SDK/platforms/android-34/android.jar"
O="$AQUI/build"; rm -rf "$O"; mkdir -p "$O/gen" "$O/classes" "$O/dex"
"$BT/aapt2" compile --dir "$AQUI/res" -o "$O/res.zip"
"$BT/aapt2" link -o "$O/base.apk" -I "$JAR" --manifest "$AQUI/AndroidManifest.xml" --java "$O/gen" "$O/res.zip" \
  --min-sdk-version 26 --target-sdk-version 31 --version-code "$VC" --version-name "$VN" --replace-version ${TESTE:+--debug-mode}
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -d "$O/classes" $(find "$AQUI/src" "$O/gen" -name '*.java') 2>&1 | grep -v "^warning\|^Note\|^1 warning\|bootstrap" || true
[ -n "$(find "$O/classes" -name '*.class')" ] || { echo "ERRO: javac nao gerou classes"; exit 1; }
(cd "$O/classes" && zip -q -r ../classes.zip .)
java -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 26 --lib "$JAR" --pg-conf "$AQUI/regras.pro" --pg-map-output "$O/mapa.txt" --output "$O/dex" "$O/classes.zip" 2>&1 | grep -v -E "Picked|^Warning" || true
(cd "$O/dex" && zip -q -0 -u "$O/base.apk" classes.dex)   # sem comprimir: o Android abre mais rapido, e o bloco comprime tudo junto
"$BT/zipalign" -p -f 4 "$O/base.apk" "$O/alinhado.apk"
"$BT/apksigner" sign --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled false --ks "$CHAVE" --ks-pass "pass:$SENHA" --out "$O/Casa.apk" "$O/alinhado.apk"
"$BT/apksigner" verify --verbose "$O/Casa.apk" | head -5
echo "PRONTO: $O/Casa.apk ($(du -k "$O/Casa.apk" | cut -f1) KB)"
