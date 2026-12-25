package br.casa.tv;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.view.View;
import android.widget.FrameLayout;
import java.util.Random;

/**
 * Descanso de tela: hora, data e clima no preto. A cada minuto some, muda de lugar e volta, para nao marcar a TV.
 * Entre um minuto e outro nao desenha nada. Roda no mesmo processo da tela inicial.
 */
public final class Descanso extends DreamService {
    /** O descanso esta na tela agora. */
    static volatile boolean ativo;
    private static Descanso este;
    static void acordar() { if (este != null) este.wakeUp(); }
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random sorte = new Random();
    private Relogio relogio;
    private FrameLayout tela;

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        tela = new FrameLayout(this);
        tela.setBackgroundColor(Color.BLACK);
        relogio = new Relogio(this);
        relogio.setAlpha(0);
        tela.addView(relogio, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        setContentView(tela);
    }

    @Override public void onDreamingStarted() { super.onDreamingStarted(); ativo = true; este = this; ui.post(minuto); }

    @Override public void onDreamingStopped() {
        super.onDreamingStopped();
        ativo = false;
        ui.removeCallbacksAndMessages(null);
        // o app que ficou pausado atras do descanso ja foi fechado: volta para a tela inicial, e nao para um app recomecando
        if (Faxina.fechouAtras) try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(this, Inicio.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) { /* fica no app */ }
        Faxina.fechouAtras = false;
    }

    @Override public void onDetachedFromWindow() { super.onDetachedFromWindow(); ativo = false; este = null; ui.removeCallbacksAndMessages(null); }

    private final Runnable minuto = new Runnable() {
        @Override public void run() {
            ui.removeCallbacks(this);
            relogio.animate().alpha(0).setDuration(relogio.getAlpha() == 0 ? 0 : 900).withEndAction(new Runnable() { @Override public void run() { mudarDeLugar(); } }).start();
            relogio.buscarClima();
            ui.postDelayed(apps, 4000);                                       // da tempo de o Android anotar quem saiu da tela
            ui.postDelayed(this, 60000 - System.currentTimeMillis() % 60000 + 30);
        }
    };

    private final Runnable apps = new Runnable() { @Override public void run() { Inicio.olharApps(); } };

    private void mudarDeLugar() {
        relogio.requestLayout();
        relogio.post(new Runnable() { @Override public void run() {
            float m = tela.getHeight() * .08f, cw = Math.max(1, tela.getWidth() - relogio.getWidth() - 2 * m), ch = Math.max(1, tela.getHeight() - relogio.getHeight() - 2 * m);
            float x = 0, y = 0, longe = -1;
            for (int i = 0; i < 4; i++) {                                     // de quatro lugares sorteados, fica o mais longe de onde estava
                float a = m + sorte.nextFloat() * cw, b = m + sorte.nextFloat() * ch, d = (float) Math.hypot(a - relogio.getX(), b - relogio.getY());
                if (d > longe) { longe = d; x = a; y = b; }
            }
            relogio.setX(x); relogio.setY(y);
            relogio.animate().alpha(1).setDuration(1400).withEndAction(null).start();
        } });
    }

    /** Hora grande, com data e clima embaixo. */
    static final class Relogio extends View {
        private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Typeface fina = Typeface.create("sans-serif-light", Typeface.NORMAL), normal = Typeface.create("sans-serif", Typeface.NORMAL);
        private final Canto canto = new Canto();
        private final Ceu ceu = new Ceu();
        private final Prefs prefs;
        private final float u;
        private boolean buscando;

        Relogio(Context c) { super(c); prefs = new Prefs(c); u = getResources().getDisplayMetrics().heightPixels / 540f; }

        private boolean temClima() { return canto.graus != Integer.MIN_VALUE; }
        private float hora() { t.setTypeface(fina); t.setTextSize(136 * u); t.setLetterSpacing(-.03f); return t.measureText(canto.horaJa(System.currentTimeMillis())); }
        private float texto(String s) { t.setTypeface(normal); t.setTextSize(24 * u); t.setLetterSpacing(0); return t.measureText(s); }

        @Override protected void onMeasure(int a, int b) {
            float linha = texto(canto.dataJa(System.currentTimeMillis())) + (temClima() ? 74 * u + texto(canto.graus + "\u00b0") : 0);
            setMeasuredDimension(Math.round(Math.max(hora(), linha) + 12 * u), Math.round(170 * u));
        }

        @Override protected void onDraw(Canvas k) {
            long agora = System.currentTimeMillis();
            hora(); t.setColor(0xffe4e4ea);
            k.drawText(canto.horaJa(agora), 0, 108 * u, t);
            String d = canto.dataJa(agora);
            float x = 7 * u, y = 152 * u, l = texto(d);
            t.setColor(0xff9a9aa4);
            k.drawText(d, x, y, t);
            if (!temClima()) return;
            ceu.desenha(k, 1.35f * u, x + l + 38 * u, y - 8.5f * u, Canto.desenho(canto.ceu), canto.dia);
            k.drawText(canto.graus + "\u00b0", x + l + 59 * u, y, t);
        }

        @Override public boolean hasOverlappingRendering() { return false; }

        void buscarClima() {
            if (buscando || !prefs.liga("verClima")) return;
            buscando = true;
            new Thread("casa-clima") { @Override public void run() {
                final int antes = canto.graus;
                try { canto.verClima(getContext(), prefs, false); } catch (Throwable e) { /* fica sem clima */ }
                post(new Runnable() { @Override public void run() { buscando = false; if (antes != canto.graus) { requestLayout(); invalidate(); } } });
            } }.start();
        }
    }
}
