package br.casa.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A tela inteira num desenho so: fundo, destaque, apps, canto e painel. Cada peca e uma imagem pronta que a placa de
 * video so move e aumenta. Parado, nao desenha nada. Medidas em "u": a altura da tela tem 540 u.
 */
final class Palco extends View {
    static final int COLUNAS = 5;
    static final int FUNDO = 0xff08080b;
    static final String AJUSTES = "casa:ajustes";
    static final float MARGEM = 48, VAO = 20, TOPO = 372, ALTURA = 88, PASSO = 124, CRESCE = .13f;

    /** O que o destaque mostra. */
    static final class Cena {
        App app;
        Vitrine.Item item;
        int quantos, qual;
        String estado = "";
        Bitmap arte;
        StaticLayout titulo;
        final Mola arteAlfa = new Mola(0, .45f);
    }

    List<App> apps = new ArrayList<App>();
    int foco;
    boolean noDestaque, movendo, semMovimento;
    Cena cena, cenaVelha;
    Painel painel;
    Canto canto;
    boolean verClima = true, verRam = true, verVm = true;
    String cidade;

    private float u = 1;
    private int w, h;
    private long antes;
    private boolean andando;
    private final Mola rola = new Mola(0, .42f), troca = new Mola(1, .32f), abre = new Mola(0, .34f), borda = new Mola(0, .24f), botao = new Mola(0, .28f), linhaY = new Mola(0, .22f);
    private final Mola r = new Mola(0x16, .6f), g = new Mola(0x16, .6f), b = new Mola(0x22, .6f);
    private Bitmap clarao, sombra;
    private final Paint img = new Paint(Paint.FILTER_BITMAP_FLAG), forma = new Paint(Paint.ANTI_ALIAS_FLAG), fio = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF q = new RectF();
    private final Path traco = new Path();
    private final Typeface normal = Typeface.create("sans-serif", Typeface.NORMAL), medio = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    Palco(Context c, Canto canto) { super(c); this.canto = canto; setFocusable(true); fio.setStyle(Paint.Style.STROKE); fio.setStrokeCap(Paint.Cap.ROUND); fio.setStrokeJoin(Paint.Join.ROUND); }

    // ---------- medidas ----------
    float u() { return u; }
    float larguraCapa() { return (w / u - 2 * MARGEM - (COLUNAS - 1) * VAO) / COLUNAS; }
    int capaW() { return Math.round(larguraCapa() * u * (1 + CRESCE)); }
    int capaH() { return Math.round(ALTURA * u * (1 + CRESCE)); }
    float raio() { return 9 * u * (1 + CRESCE); }
    int arteW() { return Math.round(600 * u); }
    int arteH() { return Math.round(337.5f * u); }
    int iconeS() { return Math.round(170 * u); }
    boolean pronto() { return w > 0; }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        w = nw; h = nh; u = h / 540f;
        fazClarao(); fazSombra();
        arrumar(false);
        if (aoMedir != null) aoMedir.run();
    }
    Runnable aoMedir;

    /** O clarao do fundo, sem cor: a cor entra na hora de desenhar. Com um grao fino, para nao aparecerem degraus. */
    private void fazClarao() {
        int cw = 480, ch = 270;
        Bitmap a = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(a);
        Paint p = new Paint();
        p.setShader(new RadialGradient(cw * .70f, ch * .12f, cw * .72f, new int[] {0xd8ffffff, 0x70ffffff, 0x1affffff, 0x00ffffff}, new float[] {0, .38f, .74f, 1}, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, cw, ch, p);
        p.setShader(new RadialGradient(cw * .04f, ch * 1.05f, cw * .5f, 0x40ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, cw, ch, p);
        int[] px = new int[cw * ch];
        a.getPixels(px, 0, cw, 0, 0, cw, ch);
        Random z = new Random(7);
        for (int i = 0; i < px.length; i++) {
            int v = Math.max(0, Math.min(255, (px[i] >>> 24) + z.nextInt(5) - 2));
            px[i] = v << 24 | 0xffffff;
        }
        a.setPixels(px, 0, cw, 0, 0, cw, ch);
        a.prepareToDraw();
        clarao = a;
    }

    private float sombraFolga;
    private void fazSombra() {
        float f = 26 * u; sombraFolga = f;
        int sw = Math.round(larguraCapa() * u + 2 * f), sh = Math.round(ALTURA * u + 2 * f);
        Bitmap s = Bitmap.createBitmap(Math.max(1, sw / 2), Math.max(1, sh / 2), Bitmap.Config.ALPHA_8);
        Canvas k = new Canvas(s);
        k.scale(.5f, .5f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setMaskFilter(new BlurMaskFilter(f * .55f, BlurMaskFilter.Blur.NORMAL));
        k.drawRoundRect(new RectF(f, f, sw - f, sh - f), 9 * u, 9 * u, p);
        sombra = s;
    }

    // ---------- mudancas ----------
    App atual() { return apps.isEmpty() ? null : apps.get(Math.min(foco, apps.size() - 1)); }

    /** Poe cada capa no lugar dela. Com anima, ela desliza ate la. */
    void arrumar(boolean anima) {
        if (w == 0) return;
        float lw = larguraCapa();
        for (int i = 0; i < apps.size(); i++) {
            App a = apps.get(i);
            float x = MARGEM + (i % COLUNAS) * (lw + VAO), y = TOPO + (i / COLUNAS) * PASSO;
            if (anima && !a.novo) { a.x.alvo = x; a.y.alvo = y; } else { a.x.pula(x); a.y.pula(y); a.novo = false; }
        }
        mirar();
    }

    /** O foco mudou: diz a cada mola para onde ir. */
    void mirar() {
        foco = Math.max(0, Math.min(foco, apps.size() - 1));
        for (int i = 0; i < apps.size(); i++) apps.get(i).foco.alvo = i == foco && !noDestaque ? 1 : 0;
        int linha = Math.max(0, foco / COLUNAS);
        rola.alvo = linha == 0 ? 0 : TOPO + linha * PASSO - 214;
        botao.alvo = noDestaque ? 1 : 0;
        anda();
    }

    void mostrar(Cena nova) {
        if (cena != null && troca.x > .5f) cenaVelha = cena;
        cena = nova;
        troca.pula(cenaVelha == null ? 1 : 0); troca.alvo = 1;
        cor(nova.app);
    }

    void cor(App a) {
        int c = Apps.fundo(a.cor);
        r.alvo = Color.red(c); g.alvo = Color.green(c); b.alvo = Color.blue(c);
        anda();
    }

    void arte(Cena c, Bitmap arte) { c.arte = arte; c.arteAlfa.pula(0); c.arteAlfa.alvo = 1; anda(); }

    void bater(int lado) { borda.v = lado * 230; anda(); }

    void abrir(Painel p) { painel = p; linhaY.pula(p.foco); abre.alvo = 1; anda(); }
    void fechar() { abre.alvo = 0; anda(); }
    boolean painelAberto() { return painel != null && abre.alvo == 1; }
    void linha(int i) { painel.foco = i; linhaY.alvo = i; anda(); }

    void anda() { if (!andando) { andando = true; antes = 0; } postInvalidateOnAnimation(); }

    RectF lugarDoFoco() {
        App a = atual();
        float lw = larguraCapa() * u, lh = ALTURA * u, x = a.x.x * u, y = (a.y.x - rola.x) * u, m = CRESCE / 2;
        return new RectF(x - lw * m, y - lh * m, x + lw * (1 + m), y + lh * (1 + m));
    }

    private boolean passo(float dt) {
        if (semMovimento) dt = 10;
        boolean m = rola.anda(dt, .1f) | troca.anda(dt, .004f) | abre.anda(dt, .002f) | borda.anda(dt, .1f) | botao.anda(dt, .004f) | linhaY.anda(dt, .004f)
            | r.anda(dt, .4f) | g.anda(dt, .4f) | b.anda(dt, .4f);
        for (int i = 0; i < apps.size(); i++) { App a = apps.get(i); m |= a.x.anda(dt, .1f) | a.y.anda(dt, .1f) | a.foco.anda(dt, .003f); }
        if (cena != null) m |= cena.arteAlfa.anda(dt, .004f);
        if (troca.x >= .996f) cenaVelha = null;
        if (abre.x <= .002f && abre.alvo == 0) painel = null;
        return m;
    }

    // ---------- desenho ----------
    @Override protected void onDraw(Canvas k) {
        long agora = System.nanoTime();
        if (andando) {
            float dt = antes == 0 ? .016f : Math.min(.05f, (agora - antes) / 1e9f);
            antes = agora;
            andando = passo(dt);
            if (andando) postInvalidateOnAnimation();
        }
        k.drawColor(FUNDO);
        img.setAlpha(255);
        img.setColorFilter(new PorterDuffColorFilter(Color.rgb(Math.round(r.x), Math.round(g.x), Math.round(b.x)), PorterDuff.Mode.SRC_IN));
        q.set(0, 0, w, h);
        k.drawBitmap(clarao, null, q, img);
        img.setColorFilter(null);

        float topo = Math.max(0, 1 - rola.x / 130);                     // o destaque sai de cena quando a lista sobe
        if (topo > 0) {
            float sobe = -rola.x * .5f * u;
            if (cenaVelha != null) desenhaCena(k, cenaVelha, (1 - troca.x) * topo, sobe, 0);
            if (cena != null) desenhaCena(k, cena, troca.x * topo, sobe, (1 - troca.x) * 10 * u);
        }
        desenhaApps(k);
        desenhaCanto(k);
        if (painel != null) desenhaPainel(k);
    }

    private void letra(float tam, boolean forte, int cor, float alfa) {
        t.setTypeface(forte ? medio : normal); t.setTextSize(tam * u); t.setColor(cor);
        t.setAlpha(Math.round(255 * Math.max(0, Math.min(1, alfa))));
        t.setLetterSpacing(tam >= 30 ? -.02f : tam <= 15 ? .01f : 0); t.setTextAlign(Paint.Align.LEFT);
    }

    private void desenhaCena(Canvas k, Cena c, float alfa, float dy, float dx) {
        if (alfa <= .004f || c.app == null) return;
        float ar = c.arteAlfa.x;
        if (c.arte != null && ar > 0) {
            img.setAlpha(Math.round(255 * alfa * ar));
            k.drawBitmap(c.arte, w - c.arte.getWidth(), dy * .4f, img);
        }
        if (c.app.icone != null && (c.arte == null || ar < 1)) {
            float s = c.app.icone.getWidth(), x = w - (MARGEM + 96) * u - s, y = 100 * u + dy;
            float al = alfa * (c.arte == null ? 1 : 1 - ar);
            forma.setColor(Color.BLACK); forma.setAlpha(Math.round(110 * al));
            q.set(x - s * .12f, y + s * .02f, x + s * 1.12f, y + s * 1.2f);
            k.drawBitmap(sombra, null, q, forma);
            img.setAlpha(Math.round(255 * al));
            k.drawBitmap(c.app.icone, x, y, img);
        }
        float x = MARGEM * u + dx, y = 322 * u + dy;
        boolean com = c.item != null;
        letra(16, false, Color.WHITE, alfa * .66f);
        if (c.estado.length() > 0) k.drawText(c.estado, x, y, t);
        if (com) {
            float alto = 24 * u;
            if (c.item.texto != null && c.item.texto.trim().length() > 0) {
                letra(16, false, Color.WHITE, alfa * .82f);
                k.drawText(Apps.curto(c.item.texto.trim().replace('\n', ' '), t, 470 * u), x, y - (c.estado.length() > 0 ? alto : 0), t);
                y -= alto;
            }
            if (c.titulo == null) c.titulo = titulo(c.item.titulo);
            y -= (c.estado.length() > 0 ? 24 : 0) * u + 2 * u + c.titulo.getHeight();
            k.save(); k.translate(x, y);
            c.titulo.getPaint().setAlpha(Math.round(255 * alfa));
            c.titulo.draw(k); k.restore();
            letra(15, true, Color.WHITE, alfa * .82f);
            k.drawText(c.app.nome + (c.item.continuar ? "  \u00b7  Continuar" : ""), x, y - 10 * u, t);
            // bolinhas dos destaques, com a seta que lembra que da para subir ate eles
            float by = 343 * u + dy, bx = x + 4 * u;
            fio.setColor(Color.WHITE); fio.setStrokeWidth(1.8f * u); fio.setAlpha(Math.round(255 * alfa * (.7f - .7f * botao.x)));
            traco.reset(); traco.moveTo(bx - 4 * u, by + 2 * u); traco.lineTo(bx, by - 2 * u); traco.lineTo(bx + 4 * u, by + 2 * u); k.drawPath(traco, fio);
            bx += 14 * u;
            for (int i = 0; i < c.quantos && c.quantos > 1; i++) {
                forma.setColor(Color.WHITE); forma.setAlpha(Math.round(255 * alfa * (i == c.qual ? .95f : .32f)));
                k.drawCircle(bx + i * 11 * u, by, 2.6f * u, forma);
            }
            if (botao.x > .01f) {
                letra(16, true, 0xff101014, alfa * botao.x);
                String s = c.item.continuar ? "Continuar" : "Abrir";
                float bw = t.measureText(s) + 34 * u, px = x + Math.max(0, c.quantos > 1 ? (24 + c.quantos * 11) * u : 14 * u);
                forma.setColor(Color.WHITE); forma.setAlpha(Math.round(255 * alfa * botao.x));
                q.set(px, by - 15 * u, px + bw, by + 15 * u);
                k.drawRoundRect(q, 15 * u, 15 * u, forma);
                k.drawText(s, px + 17 * u, by + 5.6f * u, t);
            }
        } else {
            letra(50, true, Color.WHITE, alfa);
            k.drawText(Apps.curto(c.app.nome, t, 520 * u), x - 2 * u, y - (c.estado.length() > 0 ? 34 * u : 6 * u), t);
        }
    }

    private StaticLayout titulo(String s) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(medio); p.setTextSize(36 * u); p.setColor(Color.WHITE); p.setLetterSpacing(-.02f);
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, Math.round(470 * u)).setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0, .98f).setIncludePad(false).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build();
    }

    private void desenhaApps(Canvas k) {
        if (apps.isEmpty()) return;
        App alto = atual();
        for (int i = 0; i < apps.size(); i++) if (apps.get(i) != alto) desenhaCapa(k, apps.get(i));
        desenhaCapa(k, alto);
    }

    private void desenhaCapa(Canvas k, App a) {
        float lw = larguraCapa() * u, lh = ALTURA * u, x = (a.x.x + borda.x) * u, y = (a.y.x - rola.x) * u, f = a.foco.x;
        float alfa = Math.max(0, Math.min(1, (y / u + 6) / 60));                 // some antes de chegar no relogio
        if (alfa <= 0 || y > h + lh) return;
        boolean levado = movendo && a == atual();
        float e = 1 + CRESCE * f + (levado ? .04f : 0), dw = lw * (e - 1) / 2, dh = lh * (e - 1) / 2;
        if (f > .01f) {
            float s = sombraFolga;
            forma.setColor(Color.BLACK); forma.setAlpha(Math.round(200 * f * alfa));
            q.set(x - dw - s, y - dh - s + 9 * u * f, x + lw + dw + s, y + lh + dh + s + 9 * u * f);
            k.drawBitmap(sombra, null, q, forma);
        }
        q.set(x - dw, y - dh, x + lw + dw, y + lh + dh);
        float apaga = movendo && !levado ? .45f : 1;
        if (a.capa != null) { img.setAlpha(Math.round(255 * alfa * apaga * (.86f + .14f * f))); k.drawBitmap(a.capa, null, q, img); }
        else { forma.setColor(0xff1c1c24); forma.setAlpha(Math.round(255 * alfa)); k.drawRoundRect(q, 9 * u * e, 9 * u * e, forma); }
        if (f > .01f) {
            fio.setColor(Color.WHITE); fio.setAlpha(Math.round(240 * f * alfa)); fio.setStrokeWidth(2.4f * u);
            float o = -2.6f * u; q.inset(o, o);
            k.drawRoundRect(q, 9 * u * e - o, 9 * u * e - o, fio);
            float nome = a.pacote.equals(AJUSTES) ? 0 : Math.max(0, Math.min(1, rola.x / 90)) * f;   // com o destaque fora de cena, o nome aparece embaixo da capa
            if (nome > .01f || levado) {
                letra(15, true, Color.WHITE, Math.max(nome, levado ? f : 0) * alfa); t.setTextAlign(Paint.Align.CENTER);
                k.drawText(levado ? "Setas mudam de lugar. OK solta." : Apps.curto(a.nome, t, lw * 1.3f), Math.max(x + lw / 2, levado ? 150 * u : 0), y + lh + dh + 21 * u, t);
            }
        }
    }

    private void desenhaCanto(Canvas k) {
        long agora = System.currentTimeMillis();
        float x = w - MARGEM * u, y = 50 * u;
        letra(27, true, Color.WHITE, 1); t.setTextAlign(Paint.Align.RIGHT);
        String s = Canto.hora(agora); k.drawText(s, x, y, t); x -= t.measureText(s) + 14 * u;
        letra(15, false, Color.WHITE, .78f); t.setTextAlign(Paint.Align.RIGHT);
        s = Canto.data(agora); k.drawText(s, x, y, t); x -= t.measureText(s) + 26 * u;
        if (verClima) {
            if (cidade == null) { s = "Escolha a cidade"; k.drawText(s, x, y, t); x -= t.measureText(s) + 26 * u; }
            else if (canto.graus != Integer.MIN_VALUE) {
                letra(15, true, Color.WHITE, .92f); t.setTextAlign(Paint.Align.RIGHT);
                s = canto.graus + "\u00b0"; k.drawText(s, x, y, t); x -= t.measureText(s) + 7 * u;
                desenhaCeu(k, x - 10 * u, y - 5.5f * u, Canto.desenho(canto.ceu), canto.dia); x -= 20 * u + 26 * u;
            }
        }
        letra(15, false, Color.WHITE, .78f); t.setTextAlign(Paint.Align.RIGHT);
        if (verRam && canto.ram >= 0) { s = "RAM " + canto.ram + " MB livres"; k.drawText(s, x, y, t); x -= t.measureText(s) + 26 * u; }
        if (verVm) {
            int v = canto.vm;
            s = v == Canto.VM_NO_AR ? "VM no ar" : v == Canto.VM_FORA ? "VM fora do ar" : v == Canto.SEM_TAILSCALE ? "Tailscale desligado" : "VM";
            k.drawText(s, x, y, t); x -= t.measureText(s) + 10 * u;
            forma.setColor(v == Canto.VM_NO_AR ? 0xff34c759 : v == Canto.VM_NAO_SEI ? 0xff8e8e93 : 0xffff453a);
            k.drawCircle(x, y - 5.2f * u, 4 * u, forma);
        }
    }

    private void desenhaCeu(Canvas k, float x, float y, int tipo, boolean dia) {
        fio.setColor(Color.WHITE); fio.setAlpha(235); fio.setStrokeWidth(1.7f * u);
        forma.setColor(Color.WHITE); forma.setAlpha(235);
        if (tipo == 0 || tipo == 1) {
            float s = tipo == 0 ? 1 : .72f, cx = x + (tipo == 0 ? 0 : 5 * u), cy = y - (tipo == 0 ? 0 : 4 * u);
            forma.setColor(dia ? 0xffffd60a : 0xffe5e5ea);
            if (dia) {
                k.drawCircle(cx, cy, 4.6f * u * s, forma);
                fio.setColor(0xffffd60a);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4;
                    k.drawLine(cx + (float) Math.cos(a) * 7 * u * s, cy + (float) Math.sin(a) * 7 * u * s, cx + (float) Math.cos(a) * 9.4f * u * s, cy + (float) Math.sin(a) * 9.4f * u * s, fio);
                }
            } else {
                traco.reset();
                float m = 7 * u * s;
                q.set(cx - m, cy - m, cx + m, cy + m); traco.arcTo(q, 300, -240, true);
                q.set(cx - m * .35f, cy - m * 1.1f, cx + m * 1.55f, cy + m * .8f); traco.arcTo(q, 118, 146, false);
                traco.close(); k.drawPath(traco, forma);
            }
            if (tipo == 0) return;
        }
        forma.setColor(Color.WHITE); forma.setAlpha(240);
        float cy = tipo == 2 || tipo == 1 ? y + 2 * u : y - 2 * u;
        k.drawCircle(x - 4.5f * u, cy + 1 * u, 3.6f * u, forma); k.drawCircle(x + .5f * u, cy - 1.6f * u, 5 * u, forma); k.drawCircle(x + 5.6f * u, cy + 1.2f * u, 3.4f * u, forma);
        q.set(x - 7 * u, cy + .5f * u, x + 8 * u, cy + 4.6f * u); k.drawRoundRect(q, 2 * u, 2 * u, forma);
        fio.setColor(tipo == 6 ? 0xffffd60a : 0xff8ec9ff);
        if (tipo == 4 || tipo == 5) for (int i = -1; i <= 1; i++) {
            float gx = x + i * 4.6f * u;
            if (tipo == 4) k.drawLine(gx + 1 * u, cy + 7 * u, gx - .8f * u, cy + 11 * u, fio); else { forma.setAlpha(240); k.drawCircle(gx, cy + 9 * u, 1.3f * u, forma); }
        }
        if (tipo == 6) { traco.reset(); traco.moveTo(x + 1.6f * u, cy + 5.6f * u); traco.lineTo(x - 1.6f * u, cy + 9 * u); traco.lineTo(x + 1.4f * u, cy + 9 * u); traco.lineTo(x - 1.4f * u, cy + 13 * u); k.drawPath(traco, fio); }
        if (tipo == 3) { fio.setColor(0xccffffff); k.drawLine(x - 6 * u, cy + 8 * u, x + 7 * u, cy + 8 * u, fio); k.drawLine(x - 4 * u, cy + 11.4f * u, x + 5 * u, cy + 11.4f * u, fio); }
    }

    private void desenhaPainel(Canvas k) {
        float a = abre.x, pw = 344 * u, x = w - pw * a;
        k.drawColor(Color.argb(Math.round(140 * a), 0, 0, 0));
        forma.setColor(0xff1a1a21); forma.setAlpha(255);
        k.drawRect(x, 0, x + pw + 2, h, forma);
        float m = x + 28 * u, lh = 44 * u;
        letra(24, true, Color.WHITE, 1);
        k.drawText(Apps.curto(painel.titulo, t, pw - 56 * u), m, 74 * u, t);
        letra(14, false, Color.WHITE, .6f);
        if (painel.nota != null) k.drawText(Apps.curto(painel.nota, t, pw - 56 * u), m, 97 * u, t);
        float topo = 118 * u, cabe = h - topo - 24 * u;
        float desce = Math.max(0, Math.min(linhaY.x * lh - cabe / 2 + lh / 2, painel.linhas.size() * lh - cabe));
        k.save(); k.clipRect(x, topo - 4 * u, w, h);
        forma.setColor(Color.WHITE);
        q.set(x + 14 * u, topo + linhaY.x * lh - desce, w - 14 * u, topo + linhaY.x * lh - desce + lh);
        k.drawRoundRect(q, 10 * u, 10 * u, forma);
        for (int i = 0; i < painel.linhas.size(); i++) {
            Painel.Linha l = painel.linhas.get(i);
            float ly = topo + i * lh - desce, perto = Math.max(0, 1 - Math.abs(linhaY.x - i));
            int cor = Apps.mistura(Color.WHITE, 0xff101014, perto);
            letra(16, true, cor, 1);
            float vw = 0;
            if (l.valor != null) {
                letra(15, false, cor, .66f); t.setTextAlign(Paint.Align.RIGHT);
                String v = Apps.curto(l.valor, t, 150 * u); vw = t.measureText(v) + 12 * u;
                k.drawText(v, w - 28 * u, ly + 27.6f * u, t);
                letra(16, true, cor, 1);
            }
            k.drawText(Apps.curto(l.texto, t, pw - 56 * u - vw), m, ly + 27.6f * u, t);
        }
        k.restore();
    }

    /** A capa de "Personalizar": tres controles deslizantes. */
    static void pintarAjustes(App a, int w, int h, float raio) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xff34343f, 0xff202028, Shader.TileMode.CLAMP));
        k.drawRoundRect(new RectF(0, 0, w, h), raio, raio, p);
        p.setShader(null); p.setColor(0xe6ffffff); p.setStrokeWidth(h * .026f); p.setStrokeCap(Paint.Cap.ROUND);
        float[] onde = {.68f, .36f, .58f};
        for (int i = 0; i < 3; i++) {
            float y = h * (.23f + i * .145f), x0 = w * .39f, x1 = w * .61f, c = x0 + (x1 - x0) * onde[i];
            k.drawLine(x0, y, x1, y, p); k.drawCircle(c, y, h * .048f, p);
        }
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); p.setTextSize(h * .17f); p.setTextAlign(Paint.Align.CENTER);
        k.drawText("Personalizar", w / 2f, h * .84f, p);
        b.prepareToDraw();
        a.capa = b; a.cor = 0xff4a4a5c;
    }
}
