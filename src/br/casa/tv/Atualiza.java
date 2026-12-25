package br.casa.tv;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.OutputStream;
import java.security.MessageDigest;
import org.json.JSONObject;

/**
 * Versao nova da Casa, direto do repositorio publico. versao.json diz qual e a ultima; o arquivo so e aceito com o sha256 que
 * esta la, e o Android so instala por cima se a assinatura for a mesma. Nada instala sozinho: a pessoa aperta OK.
 */
final class Atualiza {
    private static final String CASA = "https://raw.githubusercontent.com/igotheigo/Casa_TV/";
    static final long DE_QUANTO_EM_QUANTO = 6 * 3600000L;
    static final String RESPOSTA = "br.casa.tv.RESPOSTA";
    private static Fim esperando;
    private static boolean ocupado;

    interface Fim { void fim(String recado); }

    final int codigo;
    final String nome, novo;
    private final String rev, soma;

    private Atualiza(JSONObject o) throws Exception {
        codigo = o.getInt("codigo"); nome = o.getString("nome"); novo = o.optString("novo", ""); rev = o.getString("rev"); soma = o.getString("sha256");
        if (!rev.matches("[0-9a-f]{40}") || !soma.matches("[0-9a-f]{64}")) throw new Exception("versao.json estranho");
    }

    static int codigoDaqui(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return Integer.MAX_VALUE; } }
    static String nomeDaqui(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; } }

    /** A versao nova que ja foi vista, ou null se esta e a ultima. */
    static Atualiza vista(Context c, Prefs p) {
        try {
            Atualiza a = new Atualiza(new JSONObject(p.p.getString("versaoNova", "")));
            return a.codigo > codigoDaqui(c) ? a : null;
        } catch (Exception e) { return null; }
    }

    private static String base(Prefs p) { return p.p.getString("fonte", CASA); }

    /** Fora da tela: pergunta ao repositorio. Devolve falso se nao conseguiu. */
    static boolean olhar(Context c, Prefs p) {
        byte[] d = Vitrine.baixar(c, base(p) + "main/versao.json", 20000);
        if (d == null) { Log.i("Casa", "versao: sem resposta do repositorio"); return false; }
        try {
            String s = new String(d, "UTF-8");
            Log.i("Casa", "versao: a ultima e a " + new Atualiza(new JSONObject(s)).nome);
            p.p.edit().putString("versaoNova", s).putLong("versaoVista", System.currentTimeMillis()).apply();
            return true;
        } catch (Exception e) { return false; }
    }

    /** Baixa, confere e instala. O recado so chega se algo deu errado: dando certo, o Android fecha a Casa e abre a nova. */
    static void instalar(final Context tela, final Prefs p, final Fim fim) {
        if (ocupado) return;
        ocupado = true;
        final Context c = tela.getApplicationContext();
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread("casa-versao") { @Override public void run() {
            String r;
            try {
                olhar(c, p);                                                  // pode ter saido outra depois da que apareceu na tela
                Atualiza a = vista(c, p);
                r = a == null ? "Voc\u00ea j\u00e1 est\u00e1 na \u00faltima vers\u00e3o." : a.baixarEPor(c, p, fim);
            } catch (Throwable e) { Log.i("Casa", "versao: " + e); r = "N\u00e3o consegui instalar. A Casa continua como estava."; }
            ocupado = false;
            if (r != null) avisa(ui, fim, r);
        } }.start();
    }

    private static void avisa(Handler ui, final Fim fim, final String r) { ui.post(new Runnable() { @Override public void run() { fim.fim(r); } }); }

    private String baixarEPor(Context c, Prefs p, Fim fim) throws Exception {
        byte[] d = Vitrine.baixar(c, base(p) + rev + "/Casa.apk", 8000000);
        if (d == null) return "N\u00e3o consegui baixar. Confira a internet e tente de novo.";
        StringBuilder s = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(d)) s.append(String.format("%02x", b));
        if (!s.toString().equals(soma)) return "O arquivo veio diferente do esperado. Nada mudou.";
        PackageInstaller i = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams q = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        q.setAppPackageName(c.getPackageName());
        if (Build.VERSION.SDK_INT >= 31) q.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int n = i.createSession(q);
        PackageInstaller.Session z = i.openSession(n);
        try {
            OutputStream o = z.openWrite("Casa.apk", 0, d.length);
            o.write(d); z.fsync(o); o.close();
            esperando = fim;
            int modo = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            z.commit(PendingIntent.getBroadcast(c, n, new Intent(c, Trocou.class).setAction(RESPOSTA), modo).getIntentSender());
        } finally { z.close(); }
        return null;
    }

    /** O Android respondeu ao pedido de instalar (chega por Trocou, na linha principal). */
    static void resposta(Context c, Intent e) {
        int st = e.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        Log.i("Casa", "versao: resposta " + st + " " + e.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        if (st == PackageInstaller.STATUS_SUCCESS) return;
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {                      // o Android quer perguntar: mostra a pergunta dele
            Intent pede = e.getParcelableExtra(Intent.EXTRA_INTENT);
            if (pede != null) try { c.startActivity(pede.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception y) { /* cai no recado */ }
        }
        Fim f = esperando;
        esperando = null;
        if (f != null) f.fim(st == PackageInstaller.STATUS_FAILURE_ABORTED ? "Atualiza\u00e7\u00e3o cancelada." : "O Android n\u00e3o aceitou a vers\u00e3o nova. Nada mudou.");
    }
}
