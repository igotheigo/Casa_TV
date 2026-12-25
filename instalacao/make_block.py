import subprocess,sys,hashlib
r=lambda f:open(f).read().rstrip('\n')
rev=sys.argv[1]; soma=hashlib.sha256(open(sys.argv[2],'rb').read()).hexdigest(); saida=sys.argv[3]
s=r('instalar.sh').replace('@@DOCKERFILE@@',r('Dockerfile')).replace('@@CASA@@',r('casa.sh')).replace('@@REV@@',rev).replace('@@SOMA@@',soma)
b="# Mi Box - bloco 5: Casa 1.2 (mais leve, se atualiza, descanso de tela) e mais espaco. Cole tudo e de Enter.\nbash <<'INSTALAR'\n"+s+"\nINSTALAR\n"
assert b.isascii(); assert '!' not in b,[l for l in b.split('\n') if '!' in l]; assert '\t' not in b and '\r' not in b
L=b.split('\n'); m=max(L,key=len)
assert len(b)<25000 and '@@' not in b
assert L.count('INSTALAR')==1 and L.count('CASA')==1 and L.count('DOCKERFILE')==1 and L.count('VOLTAR')==1
print(len(b),'bytes',len(L),'linhas, maior',len(m)); assert len(m)<=200,m
subprocess.run(['bash','-n'],input=s,text=True,check=True); subprocess.run(['bash','-n','casa.sh'],check=True)
open(saida,'w').write(b)
