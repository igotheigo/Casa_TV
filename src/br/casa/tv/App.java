package br.casa.tv;

import android.content.ComponentName;
import android.graphics.Bitmap;

/** Um app na tela inicial. */
final class App {
    final String pacote, nome;
    final ComponentName tela;
    /** Capa 16:9 ja com cantos redondos, no tamanho em que aparece com foco. */
    Bitmap capa;
    /** Icone grande do destaque; feito so quando o app ganha foco. */
    Bitmap icone;
    int cor = 0xff3a3a48;
    final Mola x = new Mola(0, .35f), y = new Mola(0, .35f), foco = new Mola(0, .28f);
    boolean novo = true;

    App(String pacote, String nome, ComponentName tela) { this.pacote = pacote; this.nome = nome; this.tela = tela; }
}
