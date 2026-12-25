"""Cola o bloco num terminal de verdade (pty), com docker/tailscale/curl de mentira, em 4 jeitos; confere que o que chega ao docker e identico."""
import os,pty,sys,tempfile,time,select,hashlib,shutil
B=open(sys.argv[1]).read(); APK=sys.argv[2]; CASA=open(sys.argv[3]).read(); F=0
TS='100.80.17.50 vm igor@ linux -\n127.0.0.1 x igor@ android -\n'
def roda(col,cr,ap=APK,cod=0,src=B,ts=None,direto=''):
    d=tempfile.mkdtemp(prefix='col'); b=d+'/bin'; os.mkdir(b); os.mkdir(d+'/tmp'); os.mkdir(d+'/b2'); os.symlink('/usr/bin/rm',d+'/b2/rm')
    for c in 'bash sh cat awk sed grep head tail tr cp mkdir chmod rm mktemp timeout date sleep sha256sum cut dirname'.split(): os.symlink(shutil.which(c),b+'/'+c)
    f=lambda n,t:(open(b+'/'+n,'w').write(t),os.chmod(b+'/'+n,0o755))
    open(d+'/ts','w').write(ts or TS); f('tailscale',f'#!/bin/sh\ncat {d}/ts\n')
    f('curl',f'#!/bin/sh\necho "$@" > {d}/curl; while [ $# -gt 0 ]; do [ "$1" = -o ] && o=$2; shift; done; cp {ap} "$o"\n')
    f('docker',f'#!/bin/sh\n[ -z "$(cat)" ] || echo STDIN > {d}/stdin\n[ "$1" = image ] && exit 0\necho "$@" >> {d}/docker\nfor a in "$@"; do case "$a" in *:/p:ro) cp "${{a%:/p:ro}}"/* {d}/ ;; *:/saida) echo "Casa: teste" > "${{a%:/saida}}/relatorio.txt" ;; *:/estado) echo "{direto}" > "${{a%:/estado}}/ip-direto.txt" ;; esac; done\nexit {cod}\n')
    env=dict(PATH=b+':'+d+'/b2',**({} if ts else dict(MIBOX_IP='127.0.0.1')),MIBOX_BASE=d+'/mibox',TMPDIR=d+'/tmp',TERM='xterm',HOME=d,PS1='$ ')
    pid,fd=pty.fork()
    if pid==0: os.execve('/bin/bash',['bash','--norc','--noprofile','-i'],env)
    time.sleep(.3); t=src+'\necho FIM-$((40+2))\n'; t=t.replace('\n','\r') if cr else t; x=t.encode(); x=b'\x1b[200~'+x[:-1]+b'\x1b[201~\r' if col else x
    o=b'';t0=time.time()
    while time.time()-t0<40:
        r,w,_=select.select([fd],[fd] if x else [],[],.2)
        if r:
            try: o+=os.read(fd,65536)
            except OSError: break
        if w and x: n=os.write(fd,x[:512]); x=x[n:]
        if b'FIM-42' in o: break
    os.close(fd); os.waitpid(pid,0); o=o.decode(errors='replace').replace('\r',''); return o[o.rfind('== Mi Box: tela inicial Casa ==\n'):],d
import subprocess
s=subprocess.Popen([sys.executable,'-c','import socket,time;v=socket.socket();v.setsockopt(1,2,1);v.bind(("127.0.0.1",5555));v.listen(9);time.sleep(200)'],stderr=subprocess.DEVNULL); time.sleep(.5)
def ok(n,c,o=''):
    global F; print('OK ' if c else 'FALHA',n); F+=not c
    if not c: print(o[-1500:])
for col,cr in((1,0),(1,1),(0,0),(0,1)):
    o,d=roda(col,cr); ig=os.path.exists(d+'/casa.sh') and open(d+'/casa.sh').read()==CASA and open(d+'/Casa.apk','rb').read()==open(APK,'rb').read()
    ok(f'colado={col} cr={cr}',ig and 'PRONTO: a Casa' in o and 'COPIE DAQUI' in o and not os.listdir(d+'/tmp') and not os.path.exists(d+'/stdin') and 'raw.githubusercontent.com/igotheigo/Casa_TV/' in open(d+'/curl').read() and os.path.exists(d+'/mibox/voltar-casa.sh'),o)
o,d=roda(1,0,ap='/etc/hostname'); ok('arquivo diferente do esperado',' veio diferente' in o and not os.path.exists(d+'/docker') and 'PRONTO' not in o,o)
for c,t in((9,'Me mande esta tela'),(7,'Cole o bloco de novo'),(10,'ATENCAO: a Casa esta no lugar'),(125,'Me mande esta tela')): o,d=roda(1,0,cod=c); ok(f'codigo {c}',t in o and 'PRONTO' not in o and not os.listdir(d+'/tmp'),o)
L=B.split('\n'); i=L.index('CASA'); o,d=roda(1,0,src='\n'.join(L[:i-9]+L[i:])); ok('colado pela metade','pela metade' in o and not os.path.exists(d+'/docker'),o)
V='100.80.17.50 vm igor@ linux -\n'
def alvo(d): return open(d+'/mibox/voltar-casa.sh').read().split('voltar "')[1].split('"')[0] if os.path.exists(d+'/mibox/voltar-casa.sh') else None
W='100.99.0.7 pc igor@ windows active; direct\n'; M='100.99.0.2 mibox4 igor@ android idle\n'; MF='100.99.0.2 mibox4 igor@ android offline\n'; W2='100.99.0.4 pc2 igor@ windows idle\n'; WO='100.99.0.7 pc ana@ windows idle\n'
def abre(*ips): return subprocess.Popen([sys.executable,'-c','import socket,sys,time\nS=[]\nfor i in sys.argv[1:]:\n  v=socket.socket();v.setsockopt(1,2,1);v.bind((i,5555));v.listen(9);S.append(v)\ntime.sleep(60)',*ips])
x=abre('100.99.0.7'); time.sleep(.5)
o,d=roda(1,0,ts=V+MF+W2+W); ok('box fora, vai pela ponte','ponte ate a box' in o and 'pc2' not in o and alvo(d)=='100.99.0.7' and 'PRONTO: a Casa' in o,o)
o,d=roda(1,0,ts=V+MF+WO); ok('PC de outra pessoa nao vira ponte','nao cheguei na box' in o and alvo(d) is None,o)
x.kill(); x=abre('100.99.0.7','100.99.0.2'); time.sleep(.5)
o,d=roda(1,0,ts=V+W+M); ok('box direta tem preferencia',alvo(d)=='100.99.0.2' and 'PRONTO: a Casa' in o,o)
o,d=roda(1,0,ts=V+MF+W,direto='100.99.0.2'); ok('depois da ponte, desfazer usa o endereco da box','A VM ja fala direto' in o and alvo(d)=='100.99.0.2',o)
x.kill()
o,d=roda(1,0,ts=V+MF+W); ok('ponte desligada','nao cheguei na box' in o and 'PowerShell' in o and alvo(d) is None,o)
o,d=roda(1,0,cod=11); ok('codigo 11','nao respondeu depois de reiniciar' in o and 'Para desfazer' in o and 'PRONTO' not in o,o)
s.kill(); print('FALHAS',F)
