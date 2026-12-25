"""Percurso no emulador (Android 12 TV), com o controle remoto de verdade (input keyevent)."""
import subprocess,time,re,sys,os
ADB=os.path.expanduser('~/android-sdk/platform-tools/adb'); C='br.casa.tv'
def sh(c,t=120): return subprocess.run([ADB,'shell',c],capture_output=True,text=True,timeout=t).stdout.replace('\r','')
def tecla(*k,pausa=1.5):
    for x in k: sh(f'input keyevent {x}'); time.sleep(pausa)
def longa(k): sh(f'input keyevent --longpress {k}'); time.sleep(3)
ESQ,DIR,CIMA,BAIXO,OK,VOLTA,HOME=21,22,19,20,23,4,3
def pid(p): return sh(f'pidof {p}').strip()
def frente():
    m=re.search(r'mResumedActivity.*? u0 (\S+)/',sh('dumpsys activity activities | grep mResumedActivity')); return m[1] if m else ''
def espera(f,t=40):
    a=time.time()
    while time.time()-a<t:
        r=f()
        if r: return r
        time.sleep(1)
    return False
def pref(**k):
    """fecha a Casa, muda preferencias, abre de novo"""
    x=sh(f'run-as {C} cat shared_prefs/casa.xml'); sh(f'am force-stop {C}')
    for n,v in k.items():
        x=re.sub(rf'\s*<(int|boolean|string|long) name="{n}"[^>]*?(/>|>[^<]*</\1>)','',x); x=re.sub(rf'\s*<set name="{n}">.*?</set>','',x,flags=re.S)
        if v is None: continue
        l=f'<int name="{n}" value="{v}" />' if isinstance(v,int) and not isinstance(v,bool) else f'<boolean name="{n}" value="{str(v).lower()}" />' if isinstance(v,bool) else f'<string name="{n}">{v}</string>'
        x=x.replace('</map>',l+'\n</map>')
    subprocess.run([ADB,'shell',f'cat > /data/local/tmp/casa.xml'],input=x,text=True); sh(f'run-as {C} cp /data/local/tmp/casa.xml shared_prefs/casa.xml')
    casa()
def lepref(n):
    x=sh(f'run-as {C} cat shared_prefs/casa.xml'); m=re.search(rf'name="{n}"(?: value="([^"]*)"|>([^<]*)<)',x); return (m[1] or m[2]) if m else None
def casa():
    novo=not pid(C); sh('input keyevent 3'); r=espera(lambda:frente()==C,60); time.sleep(30 if novo else 4); return r
def topo(): 
    if frente()!=C: casa()
    sh('input keyevent 3'); time.sleep(3)
def ultimo(p):
    l=[x for x in sh('logcat -d -s FALSO:I').split('\n') if f': {p} pid' in x]; m=re.search(r'pid=(\d+) n=(\d+) d=(.*)',l[-1]) if l else None; return (m[1],int(m[2]),m[3].strip()) if m else None
def foto(n): open(f'/tmp/{n}.png','wb').write(subprocess.run([ADB,'exec-out','screencap -p'],capture_output=True).stdout)
def abre(col):
    """abre o app da coluna col (0 a 4) da primeira fileira"""
    topo(); tecla(*[DIR]*col,pausa=.8); tecla(OK,pausa=0)
def usar(p):
    """espera o app p estar na frente e ja ter desenhado (o emulador e lento)"""
    return espera(lambda:frente()==p and (ultimo(p) or ('',))[0]==pid(p) and pid(p),60)
F=[]
def ok(n,c,o=''):
    print('OK   ' if c else 'FALHA',n,'' if c else o,flush=True)
    if not c: F.append(n)
N,J,S='com.netflix.ninja','org.jellyfin.androidtv','com.spotify.tv.android'; T='com.tailscale.ipn'
ABRE='am start -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -n %s/.Tela'
def grupo_fechar():
    for p in (N,J,T,'com.retroarch','com.megaflixtv'): sh(f'am force-stop {p}')
    pref(fechar=0,ordem=None,escondidos=None,quedas=None); sh('logcat -c')
    abre(0); ok('OK abre o Netflix',usar(N)); time.sleep(1); tecla(DIR,DIR,DIR); a=ultimo(N); ok('app em uso, contador 3',a and a[1]==3,a)
    casa(); ok('na hora: processo fechou',espera(lambda:not pid(N),40),pid(N)); foto('e1')
    abre(0); usar(N); time.sleep(3); b=ultimo(N); ok('reabre do comeco (processo novo, contador 0)',b and b[0]!=a[0] and b[1]==0,(a,b))
    casa(); sh(ABRE%T); usar(T); p=pid(T); casa(); time.sleep(6); ok('Tailscale nunca fecha',p and pid(T)==p,(p,pid(T)))
    sh(ABRE%'com.retroarch'); usar('com.retroarch'); ok('aberto por fora',bool(pid('com.retroarch'))); casa(); ok('aberto por fora tambem fecha',espera(lambda:not pid('com.retroarch'),40))
    pref(fechar=10); abre(0); usar(N); time.sleep(2); tecla(DIR,DIR); a=ultimo(N); casa(); time.sleep(5); ok('10 min: continua aberto',pid(N)==a[0],(pid(N),a)); foto('e2')
    abre(0); usar(N); time.sleep(3); tecla(DIR); b=ultimo(N); ok('10 min: volta de onde parou',b and b[0]==a[0] and b[1]==3,(a,b)); casa()
    topo(); longa(OK); tecla(BAIXO); foto('e3'); tecla(OK); ok('Fechar agora, pelo painel',espera(lambda:not pid(N),15))
    pref(fechar=1); abre(0); usar(N); p=pid(N); casa(); sh(ABRE%'com.megaflixtv'); usar('com.megaflixtv'); time.sleep(25); ok('1 min: antes da hora, aberto',pid(N)==p); ok('1 min: fecha com outro app na frente',espera(lambda:not pid(N),75)); ok('o da frente nao fecha',bool(pid('com.megaflixtv')))
    pref(fechar=-1); abre(0); usar(N); p=pid(N); casa(); time.sleep(8); ok('nunca: fica aberto',pid(N)==p)
def grupo_destaque():
    pref(fechar=10); sh('logcat -c'); sh(ABRE%J); usar(J); time.sleep(3); casa(); time.sleep(3)
    topo(); tecla(DIR,DIR); time.sleep(4); tecla(CIMA); time.sleep(1); foto('e4'); tecla(OK,pausa=0); time.sleep(8); u=ultimo(J); ok('Continuar abre o episodio',u and u[2]=='filme://continuar',u)
    casa(); tecla(CIMA,DIR,DIR); time.sleep(4); foto('e5'); tecla(OK,pausa=0); time.sleep(8); u=ultimo(J); ok('segundo recomendado',u and u[2]=='filme://1',u); casa()
def grupo_ordem():
    pref(ordem=None,escondidos=None,fechar=10)
    for p in ('com.netflix.ninja',J):                         # fecha antes, para o painel ter sempre as mesmas linhas
        topo(); tecla(*[DIR]*(0 if p==N else 2)); longa(OK); foto('e6')
        if p==N or True:
            if pid(p): tecla(BAIXO,OK); espera(lambda:not pid(p),15)
            else: tecla(VOLTA)
    topo(); longa(OK); tecla(BAIXO,BAIXO); foto('e6'); tecla(OK); tecla(DIR,DIR); foto('e7'); tecla(OK); o=(lepref('ordem') or '').split(','); ok('mudou de lugar',o[1:3]==[J,N],o[:4])
    topo(); tecla(DIR); longa(OK); tecla(BAIXO,BAIXO,BAIXO); foto('e8'); tecla(OK); time.sleep(5); foto('e9'); s=sh(f'run-as {C} cat shared_prefs/casa.xml'); ok('escondeu',J in s.split('escondidos')[-1] if 'escondidos' in s else False,s[-300:])
    x=lepref('ordem'); topo(); tecla(DIR); longa(OK); tecla(BAIXO,BAIXO,OK); tecla(DIR); foto('eb'); tecla(VOLTA); ok('Voltar desiste da mudanca',lepref('ordem')==x and 'youtube' not in (sh(f'run-as {C} cat shared_prefs/casa.xml').split('escondidos')+[''])[1],lepref('ordem')); foto('ea')
    pref(escondidos=None,ordem=None)
def grupo_queda():
    pref(quedas=None,quedaEm=None); p=pid(C); sh(f'am crash {C}'); time.sleep(12); casa(); ok('1a queda: volta normal',lepref('quedas')=='1' and pid(C)!=p,lepref('quedas')); foto('q1')
    sh(f'am crash {C}'); time.sleep(12); casa(); time.sleep(3); foto('q2'); d=sh('dumpsys activity top | grep -A400 "ACTIVITY br.casa.tv"'); ok('2a queda: modo simples','ListView' in d,d[-300:])
    tecla(BAIXO,BAIXO,OK); time.sleep(6); ok('modo simples abre app',frente() not in('',C),frente()); casa(); foto('q3')
    pref(quedas=None,quedaEm=None)
def grupo_teclas():
    import random; random.seed(5); pref(fechar=10,quedas=None,quedaEm=None); p=pid(C); sh('logcat -b crash -c')
    k=' '.join(str(random.choice([19,20,20,21,22,22,4])) for _ in range(150)); sh(f'for k in {k}; do input keyevent $k; done',900); time.sleep(3)
    ok('150 teclas ao acaso sem cair',pid(C)==p and 'casa' not in sh('logcat -d -b crash'),pid(C)); foto('k1')
def grupo_memoria():
    casa(); time.sleep(10); m=sh(f'dumpsys meminfo {C}'); print(re.search(r'TOTAL PSS:\s+\d+|TOTAL\s+\d+',m)); print(m[:1800])
if __name__=='__main__':
    for g in sys.argv[1:] or ['fechar','destaque','ordem','queda','teclas','memoria']: globals()['grupo_'+g]()
    print('FALHAS',F)
