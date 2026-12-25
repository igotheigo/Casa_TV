# pub.sh CODIGO NOME [soma errada]: publica no repositorio de mentira
R=$(printf '%040d' $1); mkdir -p /tmp/srv/rep/main /tmp/srv/rep/$R; cp /tmp/Casa-$2.apk /tmp/srv/rep/$R/Casa.apk
S=$(sha256sum < /tmp/Casa-$2.apk | cut -c1-64); [ -n "$3" ] && S=$(echo x | sha256sum | cut -c1-64)
echo "{\"codigo\":$1,\"nome\":\"$2\",\"rev\":\"$R\",\"sha256\":\"$S\",\"novo\":\"Fileira mais leve e descanso de tela\"}" > /tmp/srv/rep/main/versao.json; cat /tmp/srv/rep/main/versao.json
