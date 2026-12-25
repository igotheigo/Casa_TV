package br.casa.tv;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * O destaque de cima: o que cada app publica para a tela inicial da TV ("continuar assistindo", recomendados).
 * Quem publica e o proprio app; aqui so lemos.
 */
final class Vitrine {
    static final class Item {
        String titulo, texto, arte, abrir;
        boolean continuar;
        long peso;
    }

    static final int MAX = 6;
    private Vitrine() {}

    static Map<String, List<Item>> ler(Context c) {
        Map<String, List<Item>> m = new HashMap<String, List<Item>>();
        juntar(c, m, "content://android.media.tv/watch_next_program", true);
        juntar(c, m, "content://android.media.tv/preview_program", false);
        for (List<Item> l : m.values()) {
            Collections.sort(l, new Comparator<Item>() {
                @Override public int compare(Item a, Item b) {
                    if (a.continuar != b.continuar) return a.continuar ? -1 : 1;
                    return Long.compare(b.peso, a.peso);
                }
            });
            while (l.size() > MAX) l.remove(l.size() - 1);
        }
        StringBuilder b = new StringBuilder("destaques:");
        for (Map.Entry<String, List<Item>> e : m.entrySet()) b.append(' ').append(e.getKey()).append('=').append(e.getValue().size());
        android.util.Log.i("Casa", b.toString());
        return m;
    }

    private static void juntar(Context c, Map<String, List<Item>> m, String uri, boolean continuar) {
        Cursor k = null;
        try {
            k = c.getContentResolver().query(Uri.parse(uri), null, null, null, null);
            if (k == null) return;
            while (k.moveToNext()) {
                String p = texto(k, "package_name"), t = texto(k, "title"), a = texto(k, "poster_art_uri");
                if (a == null) a = texto(k, "thumbnail_uri");
                if (p == null || t == null || t.trim().length() == 0 || a == null || "0".equals(texto(k, "browsable"))) continue;
                Item i = new Item();
                String ep = texto(k, "episode_title");
                i.titulo = t.trim(); i.arte = a; i.abrir = texto(k, "intent_uri"); i.continuar = continuar;
                i.texto = ep != null && ep.trim().length() > 0 ? ep.trim() : texto(k, "short_description");
                i.peso = continuar ? numero(k, "last_engagement_time_utc_millis") : numero(k, "weight");
                List<Item> l = m.get(p);
                if (l == null) { l = new ArrayList<Item>(); m.put(p, l); }
                boolean repetido = false;
                for (Item o : l) if (o.titulo.equals(i.titulo)) repetido = true;
                if (!repetido) l.add(i);
            }
        } catch (Exception e) {
            // sem permissao ou sem essa parte na box: o destaque mostra so o app
        } finally { if (k != null) k.close(); }
    }

    private static String texto(Cursor k, String coluna) { int i = k.getColumnIndex(coluna); return i < 0 || k.isNull(i) ? null : k.getString(i); }
    private static long numero(Cursor k, String coluna) { int i = k.getColumnIndex(coluna); return i < 0 || k.isNull(i) ? 0 : k.getLong(i); }

    static byte[] baixar(Context c, String uri, int limite) {
        InputStream e = null;
        HttpURLConnection h = null;
        try {
            if (uri.startsWith("http")) {
                h = (HttpURLConnection) new URL(uri).openConnection();
                h.setConnectTimeout(6000); h.setReadTimeout(8000);
                if (h.getResponseCode() != 200) return null;
                e = h.getInputStream();
            } else e = c.getContentResolver().openInputStream(Uri.parse(uri));
            if (e == null) return null;
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = e.read(b)) > 0) { o.write(b, 0, n); if (o.size() > limite) return null; }
            return o.toByteArray();
        } catch (Exception x) { return null; }
        finally {
            try { if (e != null) e.close(); } catch (Exception x) { /* ja fechou */ }
            if (h != null) h.disconnect();
        }
    }

    /** Arte pronta para o destaque: 16:9, sumindo para a esquerda e para baixo dentro do fundo. */
    static Bitmap arte(Context c, String uri, int w, int h) {
        byte[] d = baixar(c, uri, 6000000);
        Bitmap b = d == null ? null : Apps.reduzida(d, w, h);
        if (b == null) return null;
        Bitmap r = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(r);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        float e = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
        float dw = b.getWidth() * e, dh = b.getHeight() * e, topo = dh > h * 1.4f ? (h - dh) * .22f : (h - dh) / 2;   // cartaz em pe: mostra a parte de cima
        k.drawBitmap(b, null, new RectF((w - dw) / 2, topo, (w + dw) / 2, topo + dh), p);
        b.recycle();
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        p.setShader(new LinearGradient(0, 0, w * .62f, 0, new int[] {0, 0x66000000, 0xf0000000}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, w, h, p);
        p.setShader(new LinearGradient(0, h * .42f, 0, h, new int[] {0xff000000, 0x88000000, 0}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, w, h, p);
        // escurece a faixa do relogio
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        p.setShader(new LinearGradient(0, 0, 0, h * .34f, 0xa6000000, 0, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, w, h * .34f, p);
        r.prepareToDraw();
        return r;
    }
}
