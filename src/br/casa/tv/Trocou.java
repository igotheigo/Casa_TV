package br.casa.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Avisos do Android sobre a atualizacao. Terminada, a Casa volta para a tela, no lugar do app que tinha ficado atras dela. */
public final class Trocou extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Atualiza.RESPOSTA.equals(i.getAction())) { Atualiza.resposta(c, i); return; }
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return;
        try { c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(c, Inicio.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { /* o botao Home resolve */ }
    }
}
