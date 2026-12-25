"""A Casa se atualizando de verdade no emulador. Precisa de /tmp/Casa-1.3.apk (codigo 4) e /tmp/Casa-1.4.apk (codigo 5), do servidor_falso.py e de TESTE_APK (1.2 depuravel)."""
import os,sys; AQUI=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,AQUI)
from e2e import *
ver=lambda: re.search(r'versionName=(\S+)',sh('dumpsys package br.casa.tv'))[1]
def pub(*a): subprocess.run(['bash',AQUI+'/publica_de_mentira.sh',*map(str,a)],capture_output=True)
SV='settings put secure enabled_accessibility_services br.casa.tv/br.casa.tv.BotaoHome; settings put secure accessibility_enabled 1'
def netflix(): sh('am start -n com.netflix.ninja/.Tela'); time.sleep(6); casa()
def procura(): topo(); tecla(ESQ,OK); tecla(*[BAIXO]*7,pausa=.6); tecla(OK); time.sleep(1.5)
def up(alvo,t=60):
    p=pid(C); tecla(OK,pausa=0); time.sleep(2.5)
    r=espera(lambda:ver()==alvo and pid(C) not in('',p),t); print('  logo depois:',frente()); r=r and espera(lambda:frente()==C,15); time.sleep(8); return r and frente()==C
def serv(): return 'br.casa.tv/.BotaoHome' in (d:=sh('dumpsys accessibility | grep -iE "bound services" -A2')) or 'Casa' in d
subprocess.run([ADB,'install','-r','-d','-g',os.environ['TESTE_APK']],capture_output=True)
pub(3,'1.3'); pref(fonte='http://10.0.2.2:9000/rep/',versaoNova=None,versaoVista=None,fechar=10,escondidos=None,quedas=None,quedaEm=None); time.sleep(6)
procura(); foto('w1'); time.sleep(4); foto('w2')
pub(4,'1.3','errada'); procura(); time.sleep(4); foto('w3'); tecla(OK); time.sleep(5); foto('w4'); ok('soma errada: nao instala',ver()=='1.2',ver())
sh('appops set br.casa.tv REQUEST_INSTALL_PACKAGES deny'); pub(4,'1.3'); topo(); tecla(ESQ,OK,OK); time.sleep(8); foto('w5'); print('sem permissao:',frente(),ver()); sh('input keyevent 4; input keyevent 3; appops set br.casa.tv REQUEST_INSTALL_PACKAGES allow'); time.sleep(5)
netflix(); topo(); tecla(ESQ,OK); time.sleep(1); ok('1.2 para 1.3, sem o ajudante, com o Netflix atras',up('1.3'),(ver(),frente()))
sh(SV); time.sleep(6); print('ajudante',serv())
netflix(); pub(5,'1.4'); procura(); time.sleep(4); foto('w6'); ok('1.3 para 1.4, com o ajudante',up('1.4'),(ver(),frente())); time.sleep(10); ok('ajudante religou sozinho',serv(),sh('settings get secure enabled_accessibility_services; dumpsys accessibility | head -40'))
pub(4,'1.3'); procura(); time.sleep(4); foto('w7'); ok('versao velha no repositorio: ignora',lepref('x') is None and ver()=='1.4')
# modo simples: a versao nova conserta
subprocess.run([ADB,'install','-r','-d','-g',os.environ['TESTE_APK']],capture_output=True); pub(4,'1.3')
pref(quedas=None,quedaEm=None,versaoNova=None,versaoVista=None)
for i in 1,2: sh(f'am crash {C}'); time.sleep(12); casa()
time.sleep(3); foto('m1'); tecla(BAIXO); foto('m2'); tecla(OK)
r=espera(lambda:ver()=='1.3' and frente()==C and pid(C),60); time.sleep(10); foto('m3'); ok('modo simples instala o conserto',r,ver())
print(sh('logcat -d -b crash | tail -5; logcat -d -s Casa:I | grep versao | tail')); print('FALHAS',F)
