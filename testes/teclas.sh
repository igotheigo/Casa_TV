ADB="$HOME/android-sdk/platform-tools/adb"
tecla(){ $ADB shell "for k in $*; do input keyevent \$k; done"; }
foto(){ $ADB exec-out screencap -p > /tmp/$1.png; }
junta(){ python3 - "$@" <<'P'
import sys
from PIL import Image
n=sys.argv[1:]; a=[Image.open(f'/tmp/{i}.png').convert('RGB').resize((960,540)) for i in n]; o=Image.new('RGB',(960,550*len(a))); [o.paste(x,(0,550*i)) for i,x in enumerate(a)]; o.save('/tmp/m.png')
P
}
