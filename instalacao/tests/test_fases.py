"""O que o casa.sh faz em cada situacao da box, com um adb de mentira (rapido). O Android de verdade e no emulador."""
import os,subprocess,tempfile,sys
A=r'''#!/bin/bash
c="$*"; st() { [ -e $PX/$1 ]; }; echo "$c" >> $PX/log
case "$c" in
  devices) echo "1.1.1.1:5555 device";;
  *install*Casa.apk*|*"install -r"*) if [ "$CASO" = naoinstala ]; then echo "Failure [X]"; else touch $PX/nova; echo Success; fi;;
  *"getprop ro.product.model") if [ "$CASO" = outra ]; then echo TV9; else echo MIBOX4; fi;;
  *"pm list packages -e") for p in br.casa.tv com.tailscale.ipn com.google.android.tts com.google.android.katniss com.google.android.apps.mediashell com.google.android.tvlauncher; do
      [ -e $PX/off-$p ] || echo package:$p; done;;
  *"pm list packages"*) if [ "$CASO" = vazia ]; then :; else for p in br.casa.tv com.tailscale.ipn com.google.android.tts com.google.android.katniss com.google.android.apps.mediashell com.google.android.tvlauncher; do
      if [ $p = br.casa.tv ] && [ "$CASO" = primeira ] && ! st nova; then :; else echo package:$p; fi; done; fi;;
  *"pm disable-user --user 0 "*) touch $PX/off-${c##* };; *"pm enable --user 0 "*) rm -f $PX/off-${c##* };;
  *"pm uninstall-system-updates "*) [ "$CASO" = teimosa ] || touch $PX/fab-${c##* };; *"pm uninstall "*) echo Success;;
  *"pm path "*) p=${c##* }; if st fab-$p; then echo package:/product/app/x.apk; else echo package:/data/app/x.apk; fi;;
  *pidof*) if [ "$CASO" = cai ] && st nova; then echo $RANDOM; else echo 77; fi;; *"appops get"*) echo allow;;
  *"dumpsys package"*) echo "versionName=1.2"; echo "READ_TV_LISTINGS: granted=true";;
  *"get secure enabled_accessibility_services") cat $PX/acc 2>/dev/null || echo ${ACC:-null};; *"put secure enabled_acc"*) echo "$c" | grep -o "'.*'" | tr -d "'" > $PX/acc;;
  *"dumpsys accessibility") if [ "$CASO" = semajudante ]; then echo " Bound services:{}"; else echo " Bound services:{Service[label=Casa: botao Home]}"; fi;;
  *"get secure screensaver_components") cat $PX/ss 2>/dev/null || echo com.mitv.dream/.X;; *"put secure screensaver_components "*) x=${c##*screensaver_components }; echo "${x%%;*}" > $PX/ss;; *"delete secure screensaver_components") echo null > $PX/ss;;
  *Somnambulator*) [ "$CASO" = semsono ] || touch $PX/dorme;; *"input keyevent 23") [ "$CASO" = naoacorda ] || rm -f $PX/dorme;;
  *"input keyevent 3") rm -f $PX/dorme;; *"dumpsys dreams") echo "mCurrentDreamName=br.casa.tv/x";;
  *"dumpsys activity activities") if st dorme; then echo " mResumedActivity: ActivityRecord{1 u0 br.casa.tv/android.service.dreams.DreamActivity t1}"; else echo " mResumedActivity: ActivityRecord{1 u0 br.casa.tv/.Inicio t1}"; fi;;
  *resolve-activity*) if [ -e $PX/off-com.google.android.tvlauncher ]; then echo br.casa.tv/.Inicio; else echo com.google.android.tvlauncher/.M; fi;;
  *"settings get secure always_on_vpn_app") echo com.tailscale.ipn;; *"ip -4 addr") echo "    inet 100.77.1.2/32 scope global tun0";;
  *"df -k /data") if st fab-com.google.android.katniss; then echo "/dev/x 5000000 3000000 1536000 66% /data"; else echo "/dev/x 5000000 4000000 1024000 80% /data"; fi;;
  *framestats) printf 'Total frames rendered: 94\nJanky frames: 3 (3.19%%)\n50th percentile: 24ms\n95th percentile: 29ms\nFlags,IntendedVsync,Vsync,A,B,C,D,DrawStart,SyncQueued,SyncStart,IssueDrawCommandsStart,FrameCompleted,\n0,1,1,1,1,1,1,1000000,5000000,5000000,6000000,16000000,\n0,1,1,1,1,1,1,1000000,3000000,5000000,6000000,14000000,\n1,1,1,1,1,1,1,1000000,90000000,5000000,6000000,99000000,\n1,1,1,1,1,1,1,1000000,90000000,5000000,6000000,99000000,\n1,1,1,1,1,1,1,1000000,90000000,5000000,6000000,99000000,\n0,1,1,1,1,1,1,1000000,9000000,5000000,6000000,26000000,\n';;
  *"cat /proc/meminfo") echo "MemAvailable: 984064 kB";; *"dumpsys meminfo"*) echo "TOTAL PSS: 21504";;
  *"logcat -d -s Casa:I") printf 'x I Casa    : destaques: a=1\nx I Casa    : versao: a ultima e a 1.2\n';;
esac'''
VO,CR,TT='com.google.android.katniss','com.google.android.apps.mediashell','com.google.android.tts'; OFF=(VO,CR,'com.google.android.tvlauncher')
F=0
def caso(nome,cod,tem=(),nao=(),off=OFF,extra=None,acc='com.outro/.S',src=None,modo='instalar',pre=None):
    global F
    d=tempfile.mkdtemp(); os.mkdir(d+'/bin'); open(d+'/bin/adb','w').write(A); os.chmod(d+'/bin/adb',0o755); open(d+'/bin/sleep','w').write('#!/bin/sh\n/usr/bin/sleep 0.01\n'); os.chmod(d+'/bin/sleep',0o755)
    for x in('saida','estado'): os.mkdir(d+'/'+x)
    for p in off: open(d+'/off-'+p,'w')
    if pre: pre(d)
    s=(src or open('casa.sh').read()).replace('/saida',d+'/saida').replace('S=/estado','S='+d+'/estado').replace('/p/Casa.apk','/etc/hostname')
    r=subprocess.run(['bash','-c',s,'x',modo,'1.1.1.1','20'],capture_output=True,text=True,env=dict(PATH=d+'/bin:/usr/bin:/bin',PX=d,CASO=nome,ACC=acc,CALMA='0',MOSTRA='0'),timeout=120)
    rel=open(d+'/saida/relatorio.txt').read() if os.path.exists(d+'/saida/relatorio.txt') else ''; t=r.stdout+rel; le=lambda f:open(d+'/'+f).read().strip() if os.path.exists(d+'/'+f) else None; log=le('log')
    b=[x for x in tem if x not in t]+['NAO:'+x for x in nao if x in t]+([] if r.returncode==cod else [f'codigo {r.returncode}'])
    if extra: b+=[k for k,v in extra(d,le,log).items() if not v]
    F+=bool(b); return b,t+r.stderr
def mostra(n,b): print('OK   ' if not b[0] else 'FALHA',n,b[0] or ''); 
off=lambda d,p:os.path.exists(d+'/off-'+p)
def bom(d,le,log): return dict(acc=le('acc')=='com.outro/.S:br.casa.tv/br.casa.tv.BotaoHome',ss=le('ss')=='br.casa.tv/br.casa.tv.Descanso',guardou=le('estado/descanso.txt')=='com.mitv.dream/.X',tts=off(d,TT) and TT in le('estado/desligados.txt') and f'pm clear {TT}' in log,voz=off(d,VO) and off(d,CR) and f'uninstall-system-updates {VO}' in log and f'uninstall-system-updates {CR}' in log,
    instalar='appops set br.casa.tv REQUEST_INSTALL_PACKAGES allow' in log,aot='compile -m speed -f br.casa.tv' in log,ip=le('estado/ip-direto.txt')=='100.77.1.2',mi='am force-stop com.mitv.dream' in log,outros=log.count('pm clear')==3)
REL=['Casa: 1.2, 21 MB','RAM livre: 961 MB','Fileira, antes: 94 quadros, 3 atrasados, metade em 24 ms, 95% em 29 ms (desenho 4.0, placa 10.0)','Fileira, agora: 94','Descanso: abriu e acordou','antes 1000 MB, agora 1500 MB','Nao saiu: nada','destaques: a=1','Atualizacao: a ultima e a 1.2','Faltou: nada']
def usada(d): open(d+'/ss','w').write('br.casa.tv/br.casa.tv.Descanso'); open(d+'/estado/descanso.txt','w').write('com.mitv.dream/.X'); open(d+'/estado/desligados.txt','w').write(TT+'\n'); open(d+'/off-'+TT,'w'); open(d+'/estado/vpn.txt','w').write('null'); open(d+'/estado/desligados.txt','a').write('com.google.android.tvlauncher\n')
CASOS=[('bom',0,REL,[],dict(extra=bom)),
 ('primeira',0,['Fileira, agora'],['Fileira, antes','0/5'],{}),
 ('vozligada',0,[VO+': esta ligado, nao mexi',CR+': limpo','Nao saiu: '+VO+'-ligado'],[],dict(off=(CR,'com.google.android.tvlauncher'),extra=lambda d,le,log:dict(quieta=f'pm clear {VO}' not in log and not off(d,VO)))),
 ('talkback',0,['leitor de tela esta ligado','Nao saiu: '+TT+'-ligado'],[],dict(acc='com.google.android.marvin.talkback/.S',extra=lambda d,le,log:dict(tts=not off(d,TT) and f'pm clear {TT}' not in log))),
 ('teimosa',0,['a atualizacao dele nao saiu','Nao saiu: '+VO+' '+CR],[],dict(extra=lambda d,le,log:dict(off=off(d,VO)))),
 ('semsono',10,['nao deu para abrir na hora','Faltou: descanso'],[],{}),('naoacorda',10,['Faltou: descanso-nao-acordou'],[],{}),
 ('semajudante',10,['Faltou: botao-apps'],[],{}),('outra',5,['achei \'TV9\''],['Instalando'],{}),('vazia',7,['Nada mudou'],['Instalando'],{}),
 ('naoinstala',6,['nao instalou'],['5/5'],dict(extra=lambda d,le,log:dict(nada='pm clear' not in log and le('ss') is None))),
 ('cai',9,['nao ficou de pe'],['5/5'],dict(extra=lambda d,le,log:dict(nada='pm clear' not in log and le('ss') is None))),
 ('denovo',0,['Faltou: nada'],[],dict(pre=usada,extra=lambda d,le,log:dict(guarda=le('estado/descanso.txt')=='com.mitv.dream/.X',tts=f'pm clear {TT}' not in log))),
 ('voltar',0,['descanso de tela: o de antes','PRONTO: tela inicial original'],[],dict(modo='voltar',pre=usada,extra=lambda d,le,log:dict(ss=le('ss')=='com.mitv.dream/.X',limpo=le('estado/descanso.txt') is None,ordem=log.find('screensaver_components')<log.find('pm uninstall br.casa.tv'),lista=le('estado/desligados.txt')==TT))),
]
def todos(src=None,cala=False):
    global F; F=0
    for n,c,t,x,k in CASOS:
        b=caso(n,c,t,x,src=src,**k)
        if not cala:
            mostra(n,b)
            if b[0]: print(b[1][-1500:])
        elif b[0]: return n,b[0]
    return None
if 'mutar' in sys.argv:
    S=open('casa.sh').read(); M=[('REQUEST_INSTALL_PACKAGES allow"','X allow"'),('compile -m speed','x'),('V="$V:$SV"','V=$SV'),("grep -q 'Casa: bot'","true"),('echo "${V:-null}" > "$S/descanso.txt"',':'),('screensaver_components $DV;','x $DV;'),('ate_que 15 dorme sim &&','true &&'),('if ate_que 15 dorme nao;','if true;'),
     ('if tem ligados "$P"; then echo "  $P: esta ligado, nao mexi"; continue; fi',''),('pm uninstall-system-updates $P','x $P'),("grep -qi talkback","false"),('box "pm clear $P" > /dev/null; anota "$P"','box "pm clear $P" > /dev/null'),('SOBROU="$SOBROU $P"; echo','echo'),('for P in com.google.android.katniss com.google.android.apps.mediashell com.google.android.tts; do','for P in x; do'),
     ('$1%2==0 {','1 {'),('l/1024}','l/1000}'),('box "settings put secure screensaver_components $V" > /dev/null','true'),('rm -f "$S/descanso.txt"; echo','echo'),('am force-stop ${V%%/*}','x'),('if tem todos "$CASA"; then echo "0/5','if true; then echo "0/5'),('if [ "$V" = "$DV" ] || [ "$V" = "$CASA/.Descanso" ]; then','if false; then'),('AVISO="$AVISO descanso"','AVISO="$AVISO"')]
    for a,b in M:
        assert S.count(a)==1,(S.count(a),a); r=todos(S.replace(a,b),True); print('pega  ' if r else 'ESCAPOU',a[:60],r)
else: todos(); print('FALHAS',F)
