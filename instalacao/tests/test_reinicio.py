"""O que o casa.sh diz depois de reiniciar a box, com um adb de mentira (rapido): volta tudo; Tailscale so abre a mao; nao liga; box nao volta; ja ligado."""
import os,subprocess,tempfile,sys
A=r'''#!/bin/bash
E=$X/e; c="$*"; st() { [ -e $X/$1 ]; }
case "$c" in
  devices) if st reb && [ "$CASO" = sumiu ]; then echo; else echo "1.1.1.1:5555 device"; fi;; *install*) echo Success;; *reboot) touch $X/reb;;
  *"getprop ro.product.model") echo MIBOX4;; *boot_completed) echo 1;;
  *"pm list packages"*) for p in br.casa.tv com.google.android.tvlauncher com.tailscale.ipn; do if [ $p = com.google.android.tvlauncher ] && st desl && [[ "$c" = *-e* ]]; then :; else echo package:$p; fi; done;;
  *disable-user*) touch $X/desl;; *pidof*) echo 77;; *"appops get"*) echo allow;; *"dumpsys package"*) echo "versionName=1.0 READ_TV_LISTINGS: granted=true";;
  *"dumpsys activity activities") echo " mResumedActivity: ActivityRecord{1 u0 br.casa.tv/.Inicio t1}";;
  *LEANBACK_LAUNCHER*) echo "com.tailscale.ipn/.MainActivity";; *resolve-activity*) if st desl; then echo br.casa.tv/.Inicio; else echo com.google.android.tvlauncher/.M; fi;;
  *"am start -n com.tailscale.ipn/.MainActivity"*) touch $X/abriu;; *"settings get secure always_on_vpn_app") if st vpn; then echo com.tailscale.ipn; else echo null; fi;; *"settings put secure always_on"*) touch $X/vpn;;
  *"ip -4 addr") if [ "$CASO" = jaligado ] || { st reb && [ "$CASO" = bom ]; } || { st abriu && [ "$CASO" = mao ]; }; then echo "    inet 100.77.1.2/32 scope global tun0"; fi;;
esac'''
F=0
for caso,cod,tem,nao in(('bom',0,['Casa abriu sozinha: sim','Tailscale ligou: sim'],[]),('mao',0,['Tailscale ligou: so depois de abrir o app'],[]),('nada',10,['Tailscale ligou: nao'],[]),('sumiu',11,['nao voltou a responder'],['Tailscale ligou']),('jaligado',0,[],['Reinicio'])):
    d=tempfile.mkdtemp(); os.mkdir(d+'/bin'); open(d+'/bin/adb','w').write(A); os.chmod(d+'/bin/adb',0o755); open(d+'/bin/sleep','w').write('#!/bin/sh\n/usr/bin/sleep 0.02\n'); os.chmod(d+'/bin/sleep',0o755)
    s=open('casa.sh').read().replace('/saida',d+'/saida').replace('S=/estado','S='+d+'/estado').replace('/p/Casa.apk','/etc/hostname')
    for x in('saida','estado'): os.mkdir(d+'/'+x)
    r=subprocess.run(['bash','-c',s,'x','instalar','1.1.1.1','20'],capture_output=True,text=True,env=dict(PATH=d+'/bin:/usr/bin:/bin',X=d,CASO=caso,VOLTA='3',CALMA='0'),timeout=120)
    rel=open(d+'/saida/relatorio.txt').read(); ok=r.returncode==cod and all(t in rel for t in tem) and not any(t in rel for t in nao) and (caso=='jaligado')!=os.path.exists(d+'/reb')
    ok=ok and open(d+'/estado/ip-direto.txt').read().strip()==('100.77.1.2' if caso in('bom','mao','jaligado') else '') if caso!='sumiu' else ok
    print('OK ' if ok else 'FALHA',caso,r.returncode); F+=not ok
    if not ok: print(r.stdout[-800:],r.stderr[-400:],rel[-400:])
print('FALHAS',F)
