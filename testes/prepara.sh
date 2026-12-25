# emulador pronto para os testes: Casa de teste, permissoes, preferencias com o servidor de mentira
. /tmp/f.sh; cd "$(dirname "$0")/.."
$ADB uninstall br.casa.tv > /dev/null 2>&1; bash testes/mont.sh
$ADB shell 'cat > /data/local/tmp/casa.xml' <<'X'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="cidade">Fortaleza</string><string name="lat">-3.71722</string><string name="lon">-38.54306</string>
    <string name="clima">http://10.0.2.2:9000/clima</string><string name="lugares">http://10.0.2.2:9000/lugares</string><string name="vm">10.0.2.2</string>
</map>
X
$ADB shell 'run-as br.casa.tv sh -c "mkdir -p shared_prefs; cp /data/local/tmp/casa.xml shared_prefs/casa.xml"; appops set br.casa.tv GET_USAGE_STATS allow; pm disable-user --user 0 com.google.android.tvlauncher; input keyevent 3'
