# compila (TESTE=1: versao que deixa mexer nas preferencias) e instala no emulador
cd "$(dirname "$0")/.."; TESTE=1 CHAVE=$PWD/../chave/casa.jks SENHA=$(cat ../chave/senha.txt) ANDROID_SDK=$HOME/android-sdk ./build.sh ${1:-1} ${2:-1.0} 2>&1 | grep -v -E 'Picked|^Veri'
mv build/Casa.apk build/Casa-teste.apk; timeout 200 $HOME/android-sdk/platform-tools/adb install -r -g build/Casa-teste.apk 2>&1 | tail -1
