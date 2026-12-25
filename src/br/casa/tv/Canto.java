package br.casa.tv;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONObject;

/** O canto de cima: relogio, clima, RAM e se a VM esta no ar. */
final class Canto {
    static final Locale BR = new Locale("pt", "BR");
    static final int VM_NAO_SEI = 0, VM_NO_AR = 1, VM_FORA = 2, SEM_TAILSCALE = 3;
    static final String VM = "100.80.17.50";
    static final int[] PORTAS = {8083, 22};
    volatile int vm = VM_NAO_SEI;
    volatile int graus = Integer.MIN_VALUE, ceu = -1;
    volatile boolean dia = true;
    int ram = -1;
    private long climaLido;

    static String hora(long t) { return new SimpleDateFormat("HH:mm", BR).format(new Date(t)); }
    static String data(long t) { return new SimpleDateFormat("EEE, d 'de' MMM", BR).format(new Date(t)).replace(".", ""); }

    // hora e data prontas: o desenho pede as duas a cada quadro, e elas so mudam a cada minuto (ou se mudar o fuso)
    private long minuto = -1;
    private String fuso, horaPronta, dataPronta;
    private void aprontar(long t) {
        String f = java.util.TimeZone.getDefault().getID();
        if (t / 60000 == minuto && f.equals(fuso)) return;
        minuto = t / 60000; fuso = f; horaPronta = hora(t); dataPronta = data(t);
    }
    String horaJa(long t) { aprontar(t); return horaPronta; }
    String dataJa(long t) { aprontar(t); return dataPronta; }

    void medirRam(Context c) {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        ram = (int) (m.availMem / 1048576);
    }

    /** Fora da tela: tenta falar com a VM. */
    void verVm(Context c, Prefs p) {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        boolean vpn = false;
        for (Network n : cm.getAllNetworks()) {
            NetworkCapabilities k = cm.getNetworkCapabilities(n);
            if (k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) vpn = true;
        }
        String host = p.p.getString("vm", VM);
        for (int porta : PORTAS) {
            Socket s = new Socket();
            try { s.connect(new InetSocketAddress(host, porta), 4000); vm = VM_NO_AR; return; }
            catch (Exception e) { /* tenta a proxima porta */ }
            finally { try { s.close(); } catch (Exception e) { /* nada */ } }
        }
        vm = vpn ? VM_FORA : SEM_TAILSCALE;
    }

    /** Fora da tela: clima da cidade escolhida, no maximo a cada 30 minutos. */
    void verClima(Context c, Prefs p, boolean ja) {
        long agora = System.currentTimeMillis();
        if (!p.p.contains("lat")) { graus = Integer.MIN_VALUE; ceu = -1; return; }
        if (!ja && agora - climaLido < 30 * 60000L) return;
        String u = p.p.getString("clima", "https://api.open-meteo.com/v1/forecast") + "?latitude=" + p.p.getString("lat", "0") + "&longitude=" + p.p.getString("lon", "0")
            + "&current=temperature_2m,weather_code,is_day&timezone=auto";
        byte[] d = Vitrine.baixar(c, u, 100000);
        if (d == null) return;
        try {
            JSONObject o = new JSONObject(new String(d, "UTF-8")).getJSONObject("current");
            graus = (int) Math.round(o.getDouble("temperature_2m")); ceu = o.getInt("weather_code"); dia = o.optInt("is_day", 1) == 1;
            climaLido = agora;
        } catch (Exception e) { /* resposta estranha: fica o que havia */ }
    }

    /** Desenho do ceu pelo codigo da OMM: 0 limpo, 1 pouca nuvem, 2 nublado, 3 neblina, 4 chuva, 5 neve, 6 raio. */
    static int desenho(int codigo) {
        if (codigo == 0) return 0;
        if (codigo <= 2) return 1;
        if (codigo == 3) return 2;
        if (codigo == 45 || codigo == 48) return 3;
        if (codigo >= 95) return 6;
        if ((codigo >= 71 && codigo <= 77) || codigo == 85 || codigo == 86) return 5;
        return 4;
    }
}
