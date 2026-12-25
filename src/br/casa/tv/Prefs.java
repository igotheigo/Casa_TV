package br.casa.tv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** O que a pessoa escolheu. Fica so na box. */
final class Prefs {
    /** Ordem de fabrica. O que nao esta aqui entra depois, por nome. */
    private static final String[] ORDEM = {"com.netflix.ninja", "com.google.android.youtube.tv", "org.jellyfin.androidtv", "br.waveviwer.app",
        "com.spotify.tv.android", "br.picocluster.app", "tv.pluto.android", "com.mercadolibre.android.mplay_tv", "com.megaflixtv",
        "com.internet.tvbrowser", "com.retroarch", "com.tailscale.ipn", "com.alphainventor.filemanager", "com.android.vending", "com.android.tv.settings"};
    private static final String[] ESCONDIDOS = {"com.mitv.dream"};
    final SharedPreferences p;

    Prefs(Context c) { p = c.getSharedPreferences("casa", Context.MODE_PRIVATE); }

    List<String> ordem() {
        String s = p.getString("ordem", null);
        return new ArrayList<String>(Arrays.asList(s == null ? ORDEM : s.split(",")));
    }
    void ordem(List<String> l) {
        StringBuilder b = new StringBuilder();
        for (String s : l) { if (b.length() > 0) b.append(','); b.append(s); }
        p.edit().putString("ordem", b.toString()).apply();
    }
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
