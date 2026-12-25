package br.casa.tv;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.util.LruCache;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A tela inicial: junta tudo. O desenho esta em Palco; fechar apps, em Faxina. */
public final class Inicio extends Activity {
    static final int PEDE_CIDADE = 1;
    private Prefs prefs;
    private Palco palco;
    private Canto canto;
    private Faxina faxina;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private HandlerThread linha;
    private Handler fundo;
    private Map<String, List<Vitrine.Item>> vitrine = new HashMap<String, List<Vitrine.Item>>();
    private final Map<String, Integer> qual = new HashMap<String, Integer>();
    private LruCache<String, Bitmap> artes;
    private boolean naTela, parou, simples, okLongo;
    private int pedido;
    private long vitrineLida;
    private List<String> ordemAntes;

    // ---------- vida ----------
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        vigiarQuedas();
        if (quedasSeguidas() >= 2) { modoSimples(); return; }
        canto = new Canto();
        faxina = new Faxina(this, prefs);
        palco = new Palco(this, canto);
        palco.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        palco.semMovimento = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1) == 0;
        artes = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
            @Override protected int sizeOf(String k, Bitmap v) { return v.getByteCount(); }
        };
        linha = new HandlerThread("casa-fundo", Process.THREAD_PRIORITY_BACKGROUND);
        linha.start();
        fundo = new Handler(linha.getLooper());
        palco.aoMedir = new Runnable() { @Override public void run() { carregarApps(true); } };
        ajustesNoPalco();
        setContentView(palco);
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(mudouApp, f);
        registerReceiver(tique, new IntentFilter(Intent.ACTION_TIME_TICK));
        ui.postDelayed(new Runnable() { @Override public void run() { prefs.p.edit().remove("quedas").apply(); } }, 60000);
    }

    @Override protected void onResume() {
        super.onResume();
        if (simples) return;
        naTela = true; parou = false;
        long agora = System.currentTimeMillis();
        faxina.voltou(agora);
        limpeza.run();
        medir.run();
        fundo.removeCallbacks(rede); fundo.post(rede);
        if (agora - vitrineLida > 60000) { vitrineLida = agora; fundo.postDelayed(lerVitrine, 300); }
        mostrarAtual(false);
    }

    @Override protected void onPause() {
        super.onPause();
        if (simples) return;
        naTela = false;
        ui.removeCallbacks(medir);
        fundo.removeCallbacks(rede);
        soltarMover(false);
    }

    @Override protected void onStop() {
        super.onStop();
        parou = true;
        if (simples) return;
        if (palco.painel != null) { palco.fechar(); }
        // com outro app na frente, devolve a memoria das imagens grandes
        artes.evictAll();
        palco.cenaVelha = null;
        for (App a : palco.apps) a.icone = null;
        if (palco.cena != null) palco.cena.arte = null;
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (simples) return;
        unregisterReceiver(mudouApp); unregisterReceiver(tique);
        ui.removeCallbacksAndMessages(null);
        linha.quit();
    }

    /** Botao Home com a tela inicial ja aberta: volta ao comeco. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (simples || parou) return;
        palco.fechar(); soltarMover(false);
        palco.noDestaque = false; palco.foco = 0; palco.mirar(); mostrarAtual(true);
    }

    private final BroadcastReceiver mudouApp = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String p = i.getData() == null ? null : i.getData().getSchemeSpecificPart();
            for (App a : palco.apps) if (a.pacote.equals(p)) a.capa = null;
            carregarApps(false);
        }
    };
    private final BroadcastReceiver tique = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (naTela) { mudarEstado(); palco.invalidate(); } }
    };

    private final Runnable medir = new Runnable() {
        @Override public void run() {
            int antes = canto.ram;
            canto.medirRam(Inicio.this);
            if (Math.abs(antes - canto.ram) > 3) palco.invalidate(); else canto.ram = antes < 0 ? canto.ram : antes;
            ui.removeCallbacks(this);
            if (naTela) ui.postDelayed(this, 5000);
        }
    };
    private final Runnable rede = new Runnable() {
        @Override public void run() {
            int vm = canto.vm, graus = canto.graus;
            if (prefs.liga("verClima")) canto.verClima(Inicio.this, prefs, false);
            if (prefs.liga("verVm")) canto.verVm(Inicio.this, prefs);
            if (vm != canto.vm || graus != canto.graus) palco.postInvalidate();
            fundo.removeCallbacks(this);
            if (naTela) fundo.postDelayed(this, 45000);
        }
    };
    /** Roda tambem com outro app na frente, mas so enquanto ha app esperando para ser fechado. */
    private final Runnable limpeza = new Runnable() {
        @Override public void run() {
            ui.removeCallbacks(this);
            Set<String> meus = new HashSet<String>();
            for (App a : palco.apps) meus.add(a.pacote);
            if (meus.isEmpty()) { ui.postDelayed(this, 1500); return; }
            long falta = faxina.passar(meus, System.currentTimeMillis());
            if (falta >= 0) ui.postDelayed(this, falta);
            if (naTela) mudarEstado();
        }
    };

    // ---------- apps ----------
    private void carregarApps(final boolean primeira) {
        if (!palco.pronto()) return;
        final List<App> velhos = new ArrayList<App>(palco.apps);
        final int cw = palco.capaW(), ch = palco.capaH();
        final float raio = palco.raio();
        fundo.post(new Runnable() { @Override public void run() {
            final List<App> l = Apps.lista(Inicio.this, prefs, velhos, false);
            App aj = null;
            for (App a : velhos) if (a.pacote.equals(Palco.AJUSTES)) aj = a;
            if (aj == null) aj = new App(Palco.AJUSTES, "Personalizar", null);
            l.add(aj);
            ui.post(new Runnable() { @Override public void run() { trocarApps(l); } });
            for (App a : l) {
                if (a.capa != null && a.capa.getWidth() == cw) continue;
                try { if (a == aj) Palco.pintarAjustes(a, cw, ch, raio); else Apps.pintar(Inicio.this, a, cw, ch, raio); }
                catch (Throwable e) { /* capa com defeito: fica o quadro liso */ }
                final App pronta = a;
                ui.post(new Runnable() { @Override public void run() { if (pronta == palco.atual()) mostrarAtual(false); palco.invalidate(); } });
            }
        } });
    }

    private void trocarApps(List<App> l) {
        App antes = palco.atual();
        palco.apps = l;
        if (antes != null) { int i = achar(antes.pacote); if (i >= 0) palco.foco = i; }
        palco.arrumar(true);
        mostrarAtual(false);
        limpeza.run();
    }

    private int achar(String pacote) {
        for (int i = 0; i < palco.apps.size(); i++) if (palco.apps.get(i).pacote.equals(pacote)) return i;
        return -1;
    }

    // ---------- destaque ----------
    private final Runnable lerVitrine = new Runnable() {
        @Override public void run() {
            final Map<String, List<Vitrine.Item>> m = prefs.liga("destaques") ? Vitrine.ler(Inicio.this) : new HashMap<String, List<Vitrine.Item>>();
            ui.post(new Runnable() { @Override public void run() { vitrine = m; mostrarAtual(false); } });
        }
    };

    private List<Vitrine.Item> itens(App a) {
        List<Vitrine.Item> l = a == null ? null : vitrine.get(a.pacote);
        return l == null ? new ArrayList<Vitrine.Item>() : l;
    }

    /** Troca o destaque pelo app com foco. Se ja for o mesmo, so atualiza o texto de estado. */
    private void mostrarAtual(boolean ja) {
        final App a = palco.atual();
        if (a == null) return;
        List<Vitrine.Item> l = itens(a);
        int i = l.isEmpty() ? 0 : Math.min(l.size() - 1, qual.containsKey(a.pacote) ? qual.get(a.pacote) : 0);
        Vitrine.Item item = l.isEmpty() ? null : l.get(i);
        if (item == null && palco.noDestaque) { palco.noDestaque = false; palco.mirar(); }
        Palco.Cena c = palco.cena;
        if (c == null || c.app != a || c.item != item || c.quantos != l.size()) {
            c = new Palco.Cena();
            c.app = a; c.item = item; c.quantos = l.size(); c.qual = i; c.estado = estado(a);
            palco.mostrar(c);
        } else { c.estado = estado(a); palco.cor(a); }
        buscarImagens(c, ja ? 0 : 140);
    }

    private void buscarImagens(final Palco.Cena c, int espera) {
        final int n = ++pedido;
        final boolean querIcone = c.app.icone == null && !c.app.pacote.equals(Palco.AJUSTES);
        final Bitmap pronta = c.item == null ? null : artes.get(c.item.arte);
        if (c.arte == null && pronta != null) palco.arte(c, pronta);
        final boolean querArte = c.item != null && c.arte == null;
        if (!querIcone && !querArte) return;
        final int s = palco.iconeS(), aw = palco.arteW(), ah = palco.arteH();
        fundo.postDelayed(new Runnable() { @Override public void run() {
            if (n != pedido) return;                                         // o foco ja foi para outro app
            if (querIcone) {
                Bitmap ic = null;
                try { ic = Apps.iconeGrande(Inicio.this, c.app, s); } catch (Throwable e) { /* sem icone */ }
                final Bitmap fim = ic;
                ui.post(new Runnable() { @Override public void run() { if (naTela) { c.app.icone = fim; palco.invalidate(); } } });
            }
            if (!querArte || n != pedido) return;
            Bitmap ar = null;
            try { ar = Vitrine.arte(Inicio.this, c.item.arte, aw, ah); } catch (Throwable e) { /* sem arte */ }
            final Bitmap arte = ar;
            if (arte != null) ui.post(new Runnable() { @Override public void run() {
                if (!naTela) return;
                artes.put(c.item.arte, arte);
                if (palco.cena == c) palco.arte(c, arte);
            } });
        } }, espera);
    }

    private void mudarEstado() {
        if (palco.cena == null || palco.cena.app == null) return;
        String e = estado(palco.cena.app);
        if (!e.equals(palco.cena.estado)) { palco.cena.estado = e; palco.invalidate(); }
    }

    private String estado(App a) {
        if (a.pacote.equals(Palco.AJUSTES)) return "Tempo para fechar os apps, clima e o que aparece aqui";
        if (a.pacote.equals("com.tailscale.ipn")) return "Fica sempre ligado, para a VM funcionar na TV";
        long agora = System.currentTimeMillis(), f = faxina.falta(a.pacote, agora);
        if (f == 0) return "Fechando\u2026";
        if (f > 0) return f < 60000 ? "Aberto, fecha sozinho em menos de 1 min" : "Aberto, fecha sozinho em " + Math.round(Math.ceil(f / 60000.0)) + " min";
        if (faxina.abertos.contains(a.pacote)) return "Aberto em segundo plano";
        Long s = faxina.saiu.get(a.pacote);
        if (s == null) return "";
        Calendar h = Calendar.getInstance(), o = Calendar.getInstance();
        o.setTimeInMillis(s);
        return (h.get(Calendar.DAY_OF_YEAR) == o.get(Calendar.DAY_OF_YEAR) ? "Usado hoje \u00e0s " : "Usado ontem \u00e0s ") + Canto.hora(s);
    }

    // ---------- controle remoto ----------
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (simples || palco == null) return super.dispatchKeyEvent(e);
        int k = e.getKeyCode();
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
        boolean baixo = e.getAction() == KeyEvent.ACTION_DOWN;
        if (ok) {
            if (baixo && e.getRepeatCount() == 0) okLongo = false;
            if (baixo && e.isLongPress() && !okLongo && !palco.painelAberto() && !palco.movendo) { okLongo = true; opcoes(); }
            if (!baixo && !okLongo && !e.isCanceled()) apertouOk();
            return true;
        }
        if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE || k == KeyEvent.KEYCODE_BUTTON_B) { if (!baixo) voltarTecla(); return true; }
        if (k == KeyEvent.KEYCODE_MENU) { if (!baixo && !palco.painelAberto()) opcoes(); return true; }
        if (!baixo) return k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT || super.dispatchKeyEvent(e);
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: seta(-1, 0, e.getRepeatCount()); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: seta(1, 0, e.getRepeatCount()); return true;
            case KeyEvent.KEYCODE_DPAD_UP: seta(0, -1, e.getRepeatCount()); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: seta(0, 1, e.getRepeatCount()); return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private void seta(int dx, int dy, int repeticao) {
        if (palco.apps.isEmpty()) return;
        if (palco.painelAberto()) {
            Painel p = palco.painel;
            int n = p.foco + dy;
            if (dy != 0 && n >= 0 && n < p.linhas.size()) palco.linha(n);
            else if (dx < 0) fecharPainel();
            return;
        }
        int n = palco.apps.size(), f = palco.foco, c = f % Palco.COLUNAS;
        if (palco.noDestaque) {
            if (dy > 0) { palco.noDestaque = false; palco.mirar(); }
            else if (dx != 0) {
                App a = palco.atual();
                int i = palco.cena.qual + dx;
                if (i >= 0 && i < itens(a).size()) { qual.put(a.pacote, i); mostrarAtual(false); }
            }
            return;
        }
        int novo = f;
        if (dx != 0) {
            if ((dx < 0 && c == 0) || (dx > 0 && (c == Palco.COLUNAS - 1 || f == n - 1))) { if (repeticao == 0) palco.bater(dx); return; }
            novo = f + dx;
        } else if (dy < 0) {
            if (f < Palco.COLUNAS) {
                if (!palco.movendo && palco.cena != null && palco.cena.item != null && repeticao == 0) { palco.noDestaque = true; palco.mirar(); }
                return;
            }
            novo = f - Palco.COLUNAS;
        } else {
            if (f / Palco.COLUNAS == (n - 1) / Palco.COLUNAS) return;
            novo = Math.min(n - 1, f + Palco.COLUNAS);
        }
        if (palco.movendo) {
            if (novo >= n - 1) novo = n - 2;                                  // "Personalizar" fica sempre no fim
            if (novo == f) return;
            App a = palco.apps.remove(f);
            palco.apps.add(novo, a);
            palco.foco = novo;
            palco.arrumar(true);
            return;
        }
        palco.foco = novo;
        palco.mirar();
        mostrarAtual(false);
    }

    private void apertouOk() {
        if (palco.apps.isEmpty()) return;
        if (palco.painelAberto()) { palco.painel.linhas.get(palco.painel.foco).acao.vai(); return; }
        if (palco.movendo) { soltarMover(true); return; }
        App a = palco.atual();
        if (a.pacote.equals(Palco.AJUSTES)) { personalizar(0); return; }
        if (palco.noDestaque && palco.cena != null && palco.cena.item != null) { abrirItem(a, palco.cena.item); return; }
        abrirApp(a, false);
    }

    private void voltarTecla() {
        if (palco.painelAberto()) { fecharPainel(); return; }
        if (palco.movendo) { soltarMover(false); return; }
        if (palco.noDestaque) { palco.noDestaque = false; palco.mirar(); return; }
        if (palco.foco != 0) { palco.foco = palco.foco >= Palco.COLUNAS ? palco.foco % Palco.COLUNAS : 0; palco.mirar(); mostrarAtual(false); }
    }

    private void fecharPainel() {
        Painel antes = palco.painel.antes;
        if (antes != null) palco.abrir(antes); else palco.fechar();
    }

    // ---------- abrir ----------
    private Bundle animacao() {
        RectF q = palco.lugarDoFoco();
        return ActivityOptions.makeScaleUpAnimation(palco, Math.round(q.left), Math.round(q.top), Math.round(q.width()), Math.round(q.height())).toBundle();
    }

    /** Abre o app. Se ele ja tinha sido fechado por nos, comeca do inicio em vez de voltar para a tela antiga. */
    private void abrirApp(App a, boolean doComeco) {
        boolean vivo = faxina.abertos.contains(a.pacote);
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setComponent(a.tela);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | (vivo && !doComeco || !Faxina.temPermissao(this) && !doComeco ? Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED : Intent.FLAG_ACTIVITY_CLEAR_TASK));
        try { startActivity(i, animacao()); faxina.abriu(a.pacote); }
        catch (Exception e) { Toast.makeText(this, "N\u00e3o consegui abrir " + a.nome, Toast.LENGTH_LONG).show(); }
    }

    private void abrirItem(App a, Vitrine.Item item) {
        try {
            Intent i = Intent.parseUri(item.abrir, Intent.URI_INTENT_SCHEME);
            // so abre tela do proprio app, e sem emprestar as nossas permissoes
            i.setSelector(null); i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.getComponent() == null || !a.pacote.equals(i.getComponent().getPackageName())) { i.setComponent(null); i.setPackage(a.pacote); }
            startActivity(i, animacao());
            faxina.abriu(a.pacote);
        } catch (Exception e) { abrirApp(a, false); }
    }

    // ---------- opcoes ----------
    private void opcoes() {
        final App a = palco.atual();
        if (a == null || a.pacote.equals(Palco.AJUSTES)) { personalizar(0); return; }
        final boolean tail = a.pacote.equals("com.tailscale.ipn");
        Painel p = new Painel(a.nome, estado(a));
        p.mais("Abrir do come\u00e7o", null, new Painel.Acao() { @Override public void vai() { palco.fechar(); abrirApp(a, true); } });
        if (!tail) {
            if (faxina.abertos.contains(a.pacote)) p.mais("Fechar agora", null, new Painel.Acao() { @Override public void vai() { palco.fechar(); faxina.fechar(a.pacote); depoisDeFechar(); } });
            p.mais("Fechar sozinho", prefs.nuncaFecha(a.pacote) ? "N\u00e3o" : "Sim", new Painel.Acao() { @Override public void vai() {
                prefs.p.edit().putBoolean("manter:" + a.pacote, !prefs.nuncaFecha(a.pacote)).apply(); int f = palco.painel.foco; opcoes(); palco.linha(f); limpeza.run();
            } });
        }
        p.mais("Mudar de lugar", null, new Painel.Acao() { @Override public void vai() {
            palco.fechar(); palco.noDestaque = false; palco.movendo = true;
            ordemAntes = new ArrayList<String>(); for (App x : palco.apps) ordemAntes.add(x.pacote);
            palco.mirar();
        } });
        p.mais("Esconder", null, new Painel.Acao() { @Override public void vai() { palco.fechar(); prefs.esconder(a.pacote, true); carregarApps(false); } });
        p.mais("Informa\u00e7\u00f5es do app", null, new Painel.Acao() { @Override public void vai() {
            palco.fechar(); abrirTela(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pacote)));
        } });
        palco.abrir(p);
    }

    private void depoisDeFechar() { limpeza.run(); ui.postDelayed(new Runnable() { @Override public void run() { medir.run(); mudarEstado(); } }, 700); }

    private void abrirTela(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { Toast.makeText(this, "Esta box n\u00e3o tem essa tela", Toast.LENGTH_LONG).show(); }
    }

    private static final int[] TEMPOS = {0, 5, 10, 30, 60, -1};
    private static String tempo(int m) { return m < 0 ? "Nunca" : m == 0 ? "Na hora" : m == 60 ? "Ap\u00f3s 1 hora" : "Ap\u00f3s " + m + " min"; }

    private void personalizar(int foco) {
        Painel p = new Painel("Personalizar", "Casa 1.0");
        p.mais("Fechar os apps", tempo(prefs.fecharApos()), new Painel.Acao() { @Override public void vai() {
            int i = 0;
            while (i < TEMPOS.length - 1 && TEMPOS[i] != prefs.fecharApos()) i++;
            prefs.fecharApos(TEMPOS[(i + 1) % TEMPOS.length]); personalizar(palco.painel.foco); limpeza.run();
        } });
        p.mais("Fechar todos agora", null, new Painel.Acao() { @Override public void vai() {
            palco.fechar();
            for (App a : palco.apps) if (!a.pacote.equals("com.tailscale.ipn") && !a.pacote.equals(Palco.AJUSTES)) faxina.fechar(a.pacote);
            depoisDeFechar();
        } });
        p.mais("Cidade do clima", palco.cidade == null ? "Escolher" : palco.cidade, new Painel.Acao() { @Override public void vai() {
            startActivityForResult(new Intent(Inicio.this, Cidade.class), PEDE_CIDADE);
        } });
        chave(p, "Mostrar clima", "verClima"); chave(p, "Mostrar RAM livre", "verRam"); chave(p, "Mostrar VM", "verVm"); chave(p, "Destaques dos apps", "destaques");
        int n = escondidosAqui().size();
        if (n > 0) p.mais("Apps escondidos", String.valueOf(n), new Painel.Acao() { @Override public void vai() { escondidos(); } });
        p.mais("Ajustes da TV", null, new Painel.Acao() { @Override public void vai() { palco.fechar(); abrirTela(new Intent(Settings.ACTION_SETTINGS)); } });
        p.foco = Math.min(foco, p.linhas.size() - 1);
        palco.abrir(p);
    }

    private void chave(Painel p, String texto, final String nome) {
        p.mais(texto, prefs.liga(nome) ? "Sim" : "N\u00e3o", new Painel.Acao() { @Override public void vai() {
            prefs.liga(nome, !prefs.liga(nome)); ajustesNoPalco();
            if (nome.equals("destaques")) fundo.post(lerVitrine); else { fundo.removeCallbacks(rede); fundo.post(rede); }
            personalizar(palco.painel.foco);
        } });
    }

    private void ajustesNoPalco() {
        palco.verClima = prefs.liga("verClima"); palco.verRam = prefs.liga("verRam"); palco.verVm = prefs.liga("verVm");
        palco.cidade = prefs.p.getString("cidade", null);
        palco.invalidate();
    }

    private List<App> escondidosAqui() {
        List<App> l = new ArrayList<App>();
        Set<String> e = prefs.escondidos();
        for (App a : Apps.lista(this, prefs, new ArrayList<App>(), true)) if (e.contains(a.pacote)) l.add(a);
        return l;
    }

    private void escondidos() {
        Painel p = new Painel("Apps escondidos", "OK traz de volta para a tela inicial");
        p.antes = palco.painel.antes != null ? palco.painel.antes : palco.painel;
        for (final App a : escondidosAqui()) p.mais(a.nome, "Mostrar", new Painel.Acao() { @Override public void vai() {
            prefs.esconder(a.pacote, false); carregarApps(false);
            if (escondidosAqui().isEmpty()) personalizar(0); else escondidos();
        } });
        palco.abrir(p);
    }

    private void soltarMover(boolean guarda) {
        if (!palco.movendo) return;
        palco.movendo = false;
        if (guarda) {
            List<String> o = new ArrayList<String>();
            for (App a : palco.apps) if (!a.pacote.equals(Palco.AJUSTES)) o.add(a.pacote);
            for (String x : prefs.ordem()) if (!o.contains(x)) o.add(x);          // os escondidos nao perdem o lugar na lista
            prefs.ordem(o);
        } else {
            App a = palco.atual();
            List<App> l = new ArrayList<App>();
            for (String x : ordemAntes) { int i = achar(x); if (i >= 0) l.add(palco.apps.get(i)); }
            palco.apps = l; palco.foco = achar(a.pacote);
            palco.arrumar(true);
        }
        palco.mirar();
    }

    @Override protected void onActivityResult(int pede, int r, Intent d) {
        super.onActivityResult(pede, r, d);
        if (simples || pede != PEDE_CIDADE || r != RESULT_OK || d == null) return;
        prefs.p.edit().putString("cidade", d.getStringExtra("nome")).putString("lat", d.getStringExtra("lat")).putString("lon", d.getStringExtra("lon")).apply();
        ajustesNoPalco();
        fundo.post(new Runnable() { @Override public void run() { canto.verClima(Inicio.this, prefs, true); palco.postInvalidate(); } });
    }

    // ---------- se algo der errado ----------
    /** Esta tela e a unica porta da box: se ela cair duas vezes seguidas, a proxima abre so uma lista simples. */
    private void vigiarQuedas() {
        final Thread.UncaughtExceptionHandler padrao = Thread.getDefaultUncaughtExceptionHandler();
        if (padrao instanceof Queda) return;
        Thread.setDefaultUncaughtExceptionHandler(new Queda(prefs, padrao));
    }
    static final class Queda implements Thread.UncaughtExceptionHandler {
        private final Prefs prefs;
        private final Thread.UncaughtExceptionHandler padrao;
        Queda(Prefs p, Thread.UncaughtExceptionHandler d) { prefs = p; padrao = d; }
        @Override public void uncaughtException(Thread t, Throwable e) {
            try {
                long agora = System.currentTimeMillis();
                int n = agora - prefs.p.getLong("quedaEm", 0) < 120000 ? prefs.p.getInt("quedas", 0) + 1 : 1;
                prefs.p.edit().putInt("quedas", n).putLong("quedaEm", agora).putString("quedaFoi", String.valueOf(e)).commit();
            } catch (Throwable x) { /* nada a fazer */ }
            padrao.uncaughtException(t, e);
        }
    }
    private int quedasSeguidas() { return System.currentTimeMillis() - prefs.p.getLong("quedaEm", 0) < 120000 ? prefs.p.getInt("quedas", 0) : 0; }

    private void modoSimples() {
        simples = true;
        prefs.p.edit().remove("quedas").apply();
        final List<App> l = Apps.lista(this, prefs, new ArrayList<App>(), true);
        List<String> nomes = new ArrayList<String>();
        nomes.add("Tentar a tela normal de novo");
        for (App a : l) nomes.add(a.nome);
        ListView v = new ListView(this);
        v.setPadding(80, 40, 80, 40);
        v.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, nomes));
        v.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View x, int i, long id) {
                if (i == 0) { recreate(); return; }
                try { startActivity(new Intent(Intent.ACTION_MAIN).setComponent(l.get(i - 1).tela).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
                catch (Exception e) { Toast.makeText(Inicio.this, "N\u00e3o abriu", Toast.LENGTH_LONG).show(); }
            }
        });
        setContentView(v);
        v.setSelector(new android.graphics.drawable.ColorDrawable(0x40ffffff));
        v.requestFocus();
    }
    @Override public void onBackPressed() { /* a tela inicial nunca fecha */ }
}
