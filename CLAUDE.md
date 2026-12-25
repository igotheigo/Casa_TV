# Casa - regras (leia antes de mexer)

Tela inicial própria para a Mi Box S do Igor (Android 12, 2 GB de RAM, tela 1280x720, densidade 213). Fecha de verdade os apps que ficam para trás.

1. **Leveza vem primeiro.** Sem bibliotecas, sem WebView, sem desfoque ao vivo. A tela é um desenho só (`Palco.java`): imagens prontas que a placa de vídeo move. Parada, não desenha nada.
2. **Esta tela é a única porta da box.** Se ela cair, a pessoa fica sem controle: por isso existe o modo simples (2 quedas em 2 minutos). Código novo que pode falhar vai dentro de `try` e fora da linha principal.
3. Visual no jeito da Apple TV e do `APPLE.md` dos outros projetos: molas sem balanço que mudam de alvo no meio do caminho, resposta na hora, letra do sistema.
4. **Nunca fechar o Tailscale** (derruba a VM na TV) nem o Spotify enquanto toca.
5. "Fechado" quer dizer começar do início: depois de fechar, o app abre com `CLEAR_TASK`.
6. Textos na tela em português simples.
7. O repositório é **público**: nada de senha, chave de assinatura ou dado pessoal. A chave fica no Projeto (`mibox/casa-chave-assinatura.txt`); atualizar o app exige a mesma chave.
8. Responder ao Igor em português. Na VM: UM bloco colável, testado, com desfazer.
9. Antes de publicar: `testes/e2e.py` no emulador (Android 12 TV) e `instalacao/tests`. Depois: `build.sh`, copiar para `Casa.apk`, commit, e só então gerar o bloco com o commit e o sha256 (`instalacao/make_block.py`).
