package br.casa.tv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** O que a pessoa escolheu. Fica so na box. */
final class Prefs {
    private static final String[] ESCONDIDOS = {"com.mitv.dream"};
    final SharedPreferences p;

    Prefs(Context c) { p = c.getSharedPreferences("casa", Context.MODE_PRIVATE); }

    Set<String> escondidos() {
        return new HashSet<String>(p.getStringSet("escondidos", new HashSet<String>(Arrays.asList(ESCONDIDOS))));
    }
    void esconder(String pacote, boolean sim) {
        Set<String> s = escondidos();
        if (sim) s.add(pacote); else s.remove(pacote);
        p.edit().putStringSet("escondidos", s).apply();
    }
    /** Minutos fora do app ate ele ser fechado. 0 = na hora; -1 = nunca. */
    int fecharApos() { return p.getInt("fechar", 10); }
    void fecharApos(int min) { p.edit().putInt("fechar", min).apply(); }
    boolean liga(String nome) { return p.getBoolean(nome, true); }
    void liga(String nome, boolean v) { p.edit().putBoolean(nome, v).apply(); }
    boolean nuncaFecha(String pacote) {
        return pacote.equals("com.tailscale.ipn") || p.getBoolean("manter:" + pacote, false);
    }
}
