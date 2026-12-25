. /tmp/f.sh; fr(){ $ADB shell 'dumpsys activity activities | grep mResumedActivity' | grep -o 'u0 [^ /]*'; }
uh(){ $ADB shell "uinput - << 'X'
{\"id\":1,\"command\":\"register\",\"name\":\"controle\",\"vid\":10007,\"pid\":20,\"bus\":\"bluetooth\",\"configuration\":[{\"type\":100,\"data\":[1]},{\"type\":101,\"data\":[172,$1,106,105,103,108,28,115]}]}
{\"id\":1,\"command\":\"delay\",\"duration\":4000}
{\"id\":1,\"command\":\"inject\",\"events\":[1,$1,1,0,0,0]}
{\"id\":1,\"command\":\"delay\",\"duration\":${2:-100}}
{\"id\":1,\"command\":\"inject\",\"events\":[1,$1,0,0,0,0]}
{\"id\":1,\"command\":\"delay\",\"duration\":3000}
X"; }
net(){ $ADB shell 'am start -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -n com.netflix.ninja/.Tela >/dev/null'; sleep 7; }
# o botao Apps chega pelo codigo HID 0x0c01A2, e nao por um numero de tecla do Linux
ap(){ $ADB shell "uinput - << 'X'
{\"id\":1,\"command\":\"register\",\"name\":\"controle\",\"vid\":10007,\"pid\":20,\"bus\":\"bluetooth\",\"configuration\":[{\"type\":100,\"data\":[1,4]},{\"type\":104,\"data\":[4]},{\"type\":101,\"data\":[240,172,106,105,103,108,28,115]}]}
{\"id\":1,\"command\":\"delay\",\"duration\":4000}
{\"id\":1,\"command\":\"inject\",\"events\":[4,4,786850,1,240,1,0,0,0]}
{\"id\":1,\"command\":\"delay\",\"duration\":100}
{\"id\":1,\"command\":\"inject\",\"events\":[4,4,786850,1,240,0,0,0,0]}
{\"id\":1,\"command\":\"delay\",\"duration\":3000}
X"; }
