"""Apps de mentira para o emulador, com os mesmos nomes de pacote da box do Igor: cada um mostra o pid e um contador (setas somam),
para provar que o app fechou de verdade. O do Jellyfin publica 'continuar assistindo' e recomendados, como um app real."""
import os,subprocess,sys
from PIL import Image,ImageDraw,ImageFont
SDK=os.path.expanduser('~/android-sdk'); BT=SDK+'/build-tools/36.1.0'; JAR=SDK+'/platforms/android-34/android.jar'
A=[('com.netflix.ninja','Netflix',(12,12,12),(214,30,38)),('com.google.android.youtube.tv2','YouTube',(245,245,245),(230,30,30)),('org.jellyfin.androidtv','Jellyfin',(16,18,34),(120,110,220)),
('br.waveviwer.app','Waveviwer',(24,22,30),(222,150,60)),('com.spotify.tv.android','Spotify',(20,20,20),(40,200,95)),('br.picocluster.app','PicoCluster',(30,20,60),(255,80,150)),
('tv.pluto.android','Pluto TV',(20,20,26),(250,220,60)),('com.mercadolibre.android.mplay_tv','Mercado Play',(255,225,70),(40,50,120)),('com.megaflixtv','Megaflix',(60,10,20),(255,90,60)),
('com.internet.tvbrowser','Navegador',None,(60,140,235)),('com.retroarch','RetroArch',(35,35,40),(210,210,220)),('com.tailscale.ipn','Tailscale',(28,28,32),(240,240,240)),
('com.alphainventor.filemanager','Gerenciador de arquivos',None,(245,170,50))]
T='/tmp/falsos'; os.makedirs(T,exist_ok=True)
SRC='''package %(p)s; import android.app.*; import android.os.*; import android.view.*; import android.widget.*; import android.content.*; import android.net.Uri;
public class Tela extends Activity { int n; TextView t;
 public void onCreate(Bundle b){ super.onCreate(b); if(b!=null)n=b.getInt("n"); t=new TextView(this); t.setTextSize(30); t.setBackgroundColor(0xff%(c)s); t.setGravity(17); setContentView(t); v(); %(x)s }
 void v(){ t.setText("%(n)s pid="+android.os.Process.myPid()+" n="+n+" "+getIntent().getData()); android.util.Log.i("FALSO","%(p)s pid="+android.os.Process.myPid()+" n="+n+" d="+getIntent().getData()); }
 public boolean onKeyDown(int k, KeyEvent e){ if(k==KeyEvent.KEYCODE_DPAD_RIGHT){n++;v();return true;} return super.onKeyDown(k,e);} 
 public void onSaveInstanceState(Bundle b){ super.onSaveInstanceState(b); b.putInt("n",n);} 
 void publicar(){ try { ContentResolver r=getContentResolver(); r.delete(Uri.parse("content://android.media.tv/channel"),null,null); ContentValues c=new ContentValues(); c.put("type","TYPE_PREVIEW"); c.put("display_name","Recomendados"); c.put("app_link_intent_uri",new Intent(this,Tela.class).toUri(Intent.URI_INTENT_SCHEME));
  Uri u=r.insert(Uri.parse("content://android.media.tv/channel"),c); long id=ContentUris.parseId(u); String[] f={"A Travessia do Vale","Noite em Marte","O Jardineiro de Tempestades"};
  for(int i=0;i<f.length;i++){ ContentValues p=new ContentValues(); p.put("channel_id",id); p.put("type",0); p.put("title",f[i]); p.put("short_description","Uma equipe parte para o interior em busca de um rio que n\\u00e3o aparece em nenhum mapa."); p.put("poster_art_uri","http://10.0.2.2:9000/arte"+i+".jpg"); p.put("weight",100-i); p.put("intent_uri",new Intent(this,Tela.class).setData(Uri.parse("filme://"+i)).toUri(Intent.URI_INTENT_SCHEME)); r.insert(Uri.parse("content://android.media.tv/preview_program"),p);} 
  ContentValues w=new ContentValues(); w.put("type",3); w.put("watch_next_type",0); w.put("title","Os Far\\u00f3is do Norte"); w.put("episode_title","T1 E4: O sinal na neblina"); w.put("poster_art_uri","http://10.0.2.2:9000/arte3.jpg"); w.put("last_engagement_time_utc_millis",System.currentTimeMillis()); w.put("intent_uri",new Intent(this,Tela.class).setData(Uri.parse("filme://continuar")).toUri(Intent.URI_INTENT_SCHEME)); r.insert(Uri.parse("content://android.media.tv/watch_next_program"),w);
  android.util.Log.i("FALSO","publicou"); } catch(Exception e){ android.util.Log.e("FALSO","publicar",e);} } }'''
def fonte(s): return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',s)
def r(*a): subprocess.run(a,check=True,stdout=subprocess.DEVNULL,stderr=subprocess.PIPE)
for p,n,fundo,cor in A:
    if len(sys.argv)>3 and p not in sys.argv[3:]: continue
    d=f'{T}/{p}'; os.makedirs(d+'/res/drawable-xhdpi',exist_ok=True); os.makedirs(d+'/src',exist_ok=True); os.makedirs(d+'/c',exist_ok=True)
    i=Image.new('RGBA',(384,384)); g=ImageDraw.Draw(i); g.rounded_rectangle((8,8,376,376),80,fill=cor+(255,)); g.text((192,192),n[0],font=fonte(220),fill=(255,255,255) if sum(cor)<560 else (20,20,20),anchor='mm'); i.save(d+'/res/drawable-xhdpi/ic.png')
    if fundo:
        b=Image.new('RGB',(320,180),fundo); g=ImageDraw.Draw(b); s=52
        while g.textlength(n,font=fonte(s))>270: s-=2
        g.text((160,90),n,font=fonte(s),fill=cor,anchor='mm'); b.save(d+'/res/drawable-xhdpi/ba.png')
    pub=p.startswith('org.jellyfin')
    open(d+'/M.xml','w').write(f'''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{p}"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="31"/>
<uses-permission android:name="com.android.providers.tv.permission.READ_EPG_DATA"/><uses-permission android:name="com.android.providers.tv.permission.WRITE_EPG_DATA"/>
<application android:label="{n}" android:icon="@drawable/ic" {'android:banner="@drawable/ba"' if fundo else ''}><activity android:name="{p}.Tela" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LEANBACK_LAUNCHER"/></intent-filter></activity>{'<service android:name="com.tailscale.ipn.Vpn" android:permission="android.permission.BIND_VPN_SERVICE" android:exported="true"><intent-filter><action android:name="android.net.VpnService"/></intent-filter></service>' if p=='com.tailscale.ipn' else ''}</application></manifest>''')
    vpn=p=='com.tailscale.ipn'      # com VPN de mentira, para provar que o Android liga ela junto com a box
    if vpn: open(d+'/src/Vpn.java','w').write('package com.tailscale.ipn; public class Vpn extends android.net.VpnService { public int onStartCommand(android.content.Intent i,int f,int s){ android.util.Log.i("FALSO","vpn ligou "+i); new Builder().addAddress("100.99.1.1",32).addRoute("100.80.17.50",32).setSession("ts").establish(); return START_STICKY; } }')
    open(d+'/src/Tela.java','w').write(SRC%dict(p=p,n=n,c='%02x%02x%02x'%tuple(x//3 for x in cor),x='publicar();' if pub else ''))
    r(BT+'/aapt2','compile','--dir',d+'/res','-o',d+'/r.zip'); r(BT+'/aapt2','link','-o',d+'/b.apk','-I',JAR,'--manifest',d+'/M.xml',d+'/r.zip')
    r('javac','-nowarn','-source','8','-target','8','-bootclasspath',JAR,'-d',d+'/c',*[d+'/src/'+f for f in os.listdir(d+'/src')])
    r(BT+'/d8','--min-api','26','--lib',JAR,'--output',d,*[os.path.join(x,f) for x,_,fs in os.walk(d+'/c') for f in fs]); subprocess.run(['zip','-q','-j',d+'/b.apk',d+'/classes.dex'],check=True)
    r(BT+'/zipalign','-f','4',d+'/b.apk',d+'/a.apk'); r(BT+'/apksigner','sign','--ks',sys.argv[1],'--ks-pass','file:'+sys.argv[2],'--out',f'{T}/{p}.apk',d+'/a.apk'); print(p)
