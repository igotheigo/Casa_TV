# Casa

Tela inicial leve para Android TV, feita para uma Xiaomi Mi Box S. Um app de menos de 100 KB, sem anúncios e sem bibliotecas.

- **Destaque em cima:** mostra o que o app selecionado tem para continuar ou recomendar (o que ele mesmo publica para a TV), ou o app em si. Seta para cima entra no destaque.
- **Fundo escuro** que muda para a cor do app.
- **Canto:** relógio, data, clima (Open-Meteo), RAM livre e se a VM responde.
- **Fecha os apps de verdade** depois do tempo escolhido (na hora, 5, 10, 30, 60 minutos ou nunca).
- **Uma fileira só**, em ordem alfabética, com Personalizar no fim (da ponta, um toque a mais dá a volta).
- **Segurar OK** num app: abrir do começo, fechar agora, esconder, informações.
- **Descanso de tela** próprio: hora, data e clima no preto, trocando de lugar a cada minuto.
- **Atualiza sozinha**: avisa no canto quando sai versão nova; um OK em Personalizar instala.
- **Personalizar**, no fim da lista: tempo para fechar, cidade, o que aparece no canto, apps escondidos.

## Onde fica cada coisa
| Arquivo | O que tem |
|---|---|
| `src/.../Inicio.java` | vida da tela, controle remoto, painéis, abrir apps, modo simples |
| `src/.../Palco.java` | todo o desenho e as molas |
| `src/.../Faxina.java` | quem está aberto, há quanto tempo, e fechar |
| `src/.../Vitrine.java` | destaques que os apps publicam (TvProvider) e as imagens |
| `src/.../Apps.java` | achar os apps, pintar capas, cor de cada um |
| `src/.../Canto.java` | relógio, clima, RAM, VM |
| `src/.../Cidade.java` | escolher a cidade |
| `src/.../Descanso.java` | descanso de tela |
| `src/.../Atualiza.java` | versão nova: olhar, baixar, conferir e instalar |
| `versao.json` | qual é a última versão (é o que a box lê) |
| `publicar.sh` | compila e publica uma versão nova |
| `build.sh` | compila sem Gradle |
| `testes/` | apps de mentira e percurso no emulador |
| `instalacao/` | bloco que instala pela VM, por ADB |

## Permissões que só entram por ADB
```
adb shell appops set br.casa.tv GET_USAGE_STATS allow          # saber há quanto tempo cada app saiu da tela
adb shell pm grant br.casa.tv android.permission.READ_TV_LISTINGS   # ler os destaques dos apps
adb shell appops set br.casa.tv REQUEST_INSTALL_PACKAGES allow      # atualizar a si mesma sem perguntas do Android
```
Sem elas a Casa funciona, mas só fecha os apps que ela mesma abriu e não mostra destaques.
