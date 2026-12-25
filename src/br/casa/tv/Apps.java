package br.casa.tv;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Acha os apps de TV e pinta as capas. Roda fora da tela, para nao travar. */
final class Apps {
    private Apps() {}

    /** Lista na ordem escolhida. Reaproveita os que ja existem (velhos), com a capa pronta. */
    static List<App> lista(Context c, Prefs prefs, List<App> velhos, boolean comEscondidos) {
        PackageManager pm = c.getPackageManager();
        Map<String, App> antes = new HashMap<String, App>();
        for (App a : velhos) antes.put(a.pacote, a);
        List<ResolveInfo> r = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0);
        final Map<String, App> achados = new HashMap<String, App>();
        Set<String> fora = prefs.escondidos();
        for (ResolveInfo i : r) {
            ActivityInfo ai = i.activityInfo;
            String p = ai.packageName;
            if (p.equals(c.getPackageName()) || achados.containsKey(p) || (!comEscondidos && fora.contains(p))) continue;
            App a = antes.get(p);
            if (a == null) a = new App(p, String.valueOf(i.loadLabel(pm)), new android.content.ComponentName(p, ai.name));
            achados.put(p, a);
        }
        List<App> l = new ArrayList<App>();
        for (String p : prefs.ordem()) { App a = achados.remove(p); if (a != null) l.add(a); }
        List<App> resto = new ArrayList<App>(achados.values());
        Collections.sort(resto, new Comparator<App>() {
            @Override public int compare(App a, App b) { return a.nome.compareToIgnoreCase(b.nome); }
        });
        l.addAll(resto);
        return l;
    }

    /** Pinta a capa do app em w x h: a faixa que o app traz ou, sem ela, o icone e o nome sobre a cor dele. */
    static void pintar(Context c, App a, int w, int h, float raio) {
        PackageManager pm = c.getPackageManager();
        Drawable d = null;
        try { d = pm.getActivityBanner(a.tela); } catch (Exception e) { /* sem faixa */ }
        if (d == null) try { d = pm.getApplicationBanner(a.pacote); } catch (Exception e) { /* sem faixa */ }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (d != null) {
            int iw = Math.max(1, d.getIntrinsicWidth()), ih = Math.max(1, d.getIntrinsicHeight());
            float e = Math.max(w / (float) iw, h / (float) ih);          // preenche sem deformar
            int dw = Math.round(iw * e), dh = Math.round(ih * e);
            d.setBounds((w - dw) / 2, (h - dh) / 2, (w - dw) / 2 + dw, (h - dh) / 2 + dh);
            d.draw(k);
            a.cor = cor(b, 0xff3a3a48);
        } else {
            Drawable ic = icone(c, a);
            int s = Math.round(h * .5f);
            Bitmap p = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
            if (ic != null) { ic.setBounds(0, 0, 48, 48); ic.draw(new Canvas(p)); }
            a.cor = cor(p, 0xff3a3a48);
            t.setShader(new LinearGradient(0, 0, 0, h, mistura(a.cor, Color.WHITE, .12f), mistura(a.cor, Color.BLACK, .35f), Shader.TileMode.CLAMP));
            k.drawRect(0, 0, w, h, t);
            t.setShader(null);
            Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
            tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tx.setTextSize(h * .17f); tx.setColor(Color.WHITE); tx.setTextAlign(Paint.Align.CENTER);
            if (ic != null) { ic.setBounds((w - s) / 2, Math.round(h * .12f), (w + s) / 2, Math.round(h * .12f) + s); ic.draw(k); }
            k.drawText(curto(a.nome, tx, w * .88f), w / 2f, h * .86f, tx);
        }
        // cantos redondos e um fio claro na borda, para capa preta nao sumir no fundo escuro
        Bitmap fim = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas f = new Canvas(fim);
        RectF q = new RectF(0, 0, w, h);
        Paint m = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.drawRoundRect(q, raio, raio, m);
        m.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        f.drawBitmap(b, 0, 0, m);
        m.setXfermode(null);
        m.setStyle(Paint.Style.STROKE); m.setStrokeWidth(Math.max(1.5f, h / 70f)); m.setColor(0x26ffffff);
        float o = m.getStrokeWidth() / 2;
        q.inset(o, o);
        f.drawRoundRect(q, raio - o, raio - o, m);
        b.recycle();
        fim.prepareToDraw();
        a.capa = fim;
    }

    static Drawable icone(Context c, App a) {
        PackageManager pm = c.getPackageManager();
        try {
            ActivityInfo ai = pm.getActivityInfo(a.tela, 0);
            int id = ai.getIconResource();
            Resources r = pm.getResourcesForApplication(a.pacote);
            Drawable d = id == 0 ? null : r.getDrawableForDensity(id, DisplayMetrics.DENSITY_XXXHIGH, null);
            if (d != null) return d;
        } catch (Exception e) { /* cai no icone comum */ }
        try { return pm.getApplicationIcon(a.pacote); } catch (Exception e) { return null; }
    }

    /** Icone grande do destaque, com cantos redondos se ele vier quadrado. */
    static Bitmap iconeGrande(Context c, App a, int s) {
        Drawable d = icone(c, a);
        if (d == null) return null;
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, s, s);
        d.draw(new Canvas(b));
        b.prepareToDraw();
        return b;
    }

    /** A cor mais marcante da imagem (peso para cor viva; cinza, preto e branco contam pouco). */
    static int cor(Bitmap b, int senao) {
        Bitmap p = Bitmap.createScaledBitmap(b, 32, 18, true);
        float[] peso = new float[24], r = new float[24], g = new float[24], z = new float[24], hsv = new float[3];
        for (int y = 0; y < 18; y++) for (int x = 0; x < 32; x++) {
            int px = p.getPixel(x, y);
            if (Color.alpha(px) < 128) continue;
            Color.colorToHSV(px, hsv);
            float w = hsv[1] * hsv[1] * hsv[2];
            if (w < .06f) continue;
            int i = Math.min(23, (int) (hsv[0] / 15));
            peso[i] += w; r[i] += w * Color.red(px); g[i] += w * Color.green(px); z[i] += w * Color.blue(px);
        }
        if (p != b) p.recycle();
        int m = 0;
        for (int i = 1; i < 24; i++) if (peso[i] > peso[m]) m = i;
        if (peso[m] < 3) return senao;
        return Color.rgb(Math.round(r[m] / peso[m]), Math.round(g[m] / peso[m]), Math.round(z[m] / peso[m]));
    }

    /** A mesma cor, na forca certa para o clarao do fundo: nunca clara a ponto de apagar o texto branco. */
    static int fundo(int cor) {
        float[] h = new float[3];
        Color.colorToHSV(cor, h);
        if (h[0] >= 38 && h[0] <= 75) h[0] = 30 + (h[0] - 38) * .25f;   // amarelo escuro vira verde-oliva; ambar continua quente
        h[1] = Math.min(h[1], .82f);
        h[2] = Math.max(.34f, Math.min(h[2], .62f));
        // verde, amarelo e ciano parecem mais claros que azul e vermelho com o mesmo valor
        float claro = (.2126f * Color.red(cor) + .7152f * Color.green(cor) + .0722f * Color.blue(cor)) / 255f;
        h[2] *= 1f - .38f * claro;
        return Color.HSVToColor(h);
    }

    static int mistura(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
            Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    static String curto(String s, Paint p, float w) {
        if (p.measureText(s) <= w) return s;
        int n = p.breakText(s, true, w - p.measureText("\u2026"), null);
        return s.substring(0, Math.max(0, n)).trim() + "\u2026";
    }

    /** Bitmap menor direto do arquivo, para nao gastar RAM com imagem maior que o lugar dela. */
    static Bitmap reduzida(byte[] dados, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(dados, 0, dados.length, o);
        if (o.outWidth <= 0) return null;
        int s = 1;
        while (o.outWidth / (s * 2) >= w && o.outHeight / (s * 2) >= h) s *= 2;
        o.inJustDecodeBounds = false; o.inSampleSize = s;
        return BitmapFactory.decodeByteArray(dados, 0, dados.length, o);
    }
}
