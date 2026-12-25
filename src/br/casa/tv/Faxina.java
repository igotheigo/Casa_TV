package br.casa.tv;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.media.AudioManager;
import android.os.Process;
import android.os.SystemClock;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Fecha de verdade o app que ficou para tras. O Android guarda o app parado na RAM; aqui, passado o tempo escolhido,
 * o processo dele termina e, na proxima vez, ele abre do comeco.
 */
final class Faxina {
    private static final long HORA = 3600000L;
    private final Context c;
    private final Prefs prefs;
    /** Quando cada app saiu da tela (relogio do sistema). */
    final Map<String, Long> saiu = new HashMap<String, Long>();
    /** Abertos por ultimo e ainda nao fechados por nos. */
    final Set<String> abertos = new HashSet<String>();
    /** Mandados fechar ha pouco: logo depois de sair da tela o Android ainda segura o app, entao insistimos por meio minuto. */
    private final Map<String, Long> insistir = new HashMap<String, Long>();
    /** O app pausado atras do descanso de tela foi fechado: ao acordar, a box deve mostrar a tela inicial. */
    static volatile boolean fechouAtras;
    private static final int PAUSA = 60;                                      // minutos que um app pausado espera, com o descanso na frente
    /** Quem saiu da tela por ultimo, e quem esta parado atras do descanso. */
    private String ultimo, atras;
    private long ultimoEm;
    private String naFrente;
    private long lidoAte;

    Faxina(Context c, Prefs prefs) { this.c = c; this.prefs = prefs; }

    static boolean temPermissao(Context c) {
        AppOpsManager o = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        return o.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    /** A tela inicial abriu este app. */
    void abriu(String pacote) { atras = null; fechouAtras = false; naFrente = pacote; abertos.add(pacote); saiu.remove(pacote); insistir.remove(pacote); }

    /** A tela inicial voltou: quem estava na frente saiu agora. */
    void voltou(long agora) {
        if (naFrente != null) saiu.put(naFrente, agora);
        atras = null; fechouAtras = false;
        naFrente = null;
        ler(agora);
    }

    /** Le do Android quem entrou e saiu da tela. Pega tambem o que foi aberto pelo botao do controle (Netflix) ou por outro app. */
    void ler(long agora) {
        if (!temPermissao(c)) return;
        UsageStatsManager u = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents ev = u.queryEvents(lidoAte == 0 ? agora - 24 * HORA : lidoAte - 2000, agora + 1000);
        lidoAte = agora;
        if (ev == null) return;
        UsageEvents.Event e = new UsageEvents.Event();
        long ligou = agora - SystemClock.elapsedRealtime();                 // o que rodava antes de a box reiniciar ja nao esta aberto
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            String p = e.getPackageName();
            if (p == null) continue;
            if (p.equals(c.getPackageName())) {
                // o descanso e uma tela da Casa; ele cobre o app, mas a pessoa so pausou
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND && e.getTimeStamp() >= ligou)
                    atras = String.valueOf(e.getClassName()).endsWith(".DreamActivity") && e.getTimeStamp() - ultimoEm < 10000 ? ultimo : null;
                continue;
            }
            if (e.getTimeStamp() < ligou) { if (e.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND) saiu.put(p, e.getTimeStamp()); continue; }
            if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                atras = null;
                if (naFrente != null && !naFrente.equals(p)) saiu.put(naFrente, e.getTimeStamp());
                naFrente = p; abertos.add(p); saiu.remove(p); insistir.remove(p);
            } else if (e.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                if (p.equals(naFrente)) naFrente = null;
                saiu.put(p, e.getTimeStamp());
                ultimo = p; ultimoEm = e.getTimeStamp();
            }
        }
    }

    /** Milissegundos que faltam para fechar o app; -1 se ele nao vai ser fechado (ou ja foi). */
    long falta(String pacote, long agora) {
        int min = prefs.fecharApos();
        Long s = saiu.get(pacote);
        if (min < 0 || s == null || !abertos.contains(pacote) || prefs.nuncaFecha(pacote)) return -1;
        if (pacote.equals(atras)) min = Math.max(min, prefs.p.getInt("pausa", PAUSA));
        return Math.max(0, s + min * 60000L - agora);
    }

    /** Fecha quem passou da hora. Devolve em quanto tempo vale olhar de novo, ou -1 se nao ha ninguem esperando. */
    long passar(Set<String> meus, long agora) {
        ler(agora);
        long proximo = -1;
        for (String p : new HashSet<String>(abertos)) {
            if (p.equals(naFrente)) { proximo = menor(proximo, 60000); continue; }
            if (!meus.contains(p)) { abertos.remove(p); continue; }
            long f = falta(p, agora);
            if (f < 0) continue;
            if (f == 0) {
                if (tocando(p)) proximo = menor(proximo, 60000); else fechar(p);
            } else proximo = menor(proximo, f + 500);
        }
        for (String p : new HashSet<String>(insistir.keySet())) {
            matar(p);
            if (agora - insistir.get(p) > 30000) insistir.remove(p); else proximo = menor(proximo, 4000);
        }
        return proximo;
    }

    private static long menor(long a, long b) { return a < 0 ? b : Math.min(a, b); }

    /** O Spotify continua tocando com a tela inicial aberta: enquanto houver musica, ele fica. */
    private boolean tocando(String p) {
        if (!p.equals("com.spotify.tv.android")) return false;
        return ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).isMusicActive();
    }

    void fechar(String pacote) {
        matar(pacote);
        if (pacote.equals(atras)) fechouAtras = true;
        abertos.remove(pacote);
        insistir.put(pacote, System.currentTimeMillis());
    }

    private void matar(String pacote) { ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).killBackgroundProcesses(pacote); }
}
