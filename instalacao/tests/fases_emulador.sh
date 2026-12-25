. /tmp/f.sh; cd /home/claude/mibox/casa/instalacao
st(){ $ADB shell 'echo "home=$(cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1) tela=$(dumpsys activity activities | grep mResumedActivity | cut -d" " -f8) desl=$(pm list packages -d | tr "\n" " ") casa=$(pm list packages br.casa) vpn=$(settings get secure always_on_vpn_app)"'; cat /tmp/mb3/estado/* 2>/dev/null | tr '\n' ' '; echo; ls /tmp | grep -c '^tmp\.'; }
echo "### desfazer"; bash /tmp/mb3/voltar-casa.sh; sleep 5; st
echo "### soma errada"; python3 make_block.py main ../build/Casa-teste.apk /tmp/b3.txt >/dev/null; CALMA=30 bash /tmp/roda3.sh | tail -4; st
for v in cai semhome; do echo "### $v"; python3 make_block.py main /tmp/var_$v/build/Casa.apk /tmp/b3.txt > /dev/null; CASA_URL=file:///tmp/var_$v/build/Casa.apk CALMA=30 bash /tmp/roda3.sh | tail -14; sleep 5; st; done
echo "### bom"; python3 make_block.py main ../build/Casa.apk /tmp/b3.txt; CALMA=30 bash /tmp/roda3.sh | tail -22; st
echo "### versao nova que cai, com a Casa ja no lugar"; python3 make_block.py main /tmp/var_cai/build/Casa.apk /tmp/b3.txt > /dev/null; CASA_URL=file:///tmp/var_cai/build/Casa.apk CALMA=30 bash /tmp/roda3.sh | tail -6; st
echo "### FIM"
