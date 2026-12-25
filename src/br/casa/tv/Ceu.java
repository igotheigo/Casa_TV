package br.casa.tv;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** O desenho do ceu (sol, lua, nuvem, chuva...), usado na tela inicial e no descanso de tela. u = tamanho de uma unidade. */
final class Ceu {
    private final Paint forma = new Paint(Paint.ANTI_ALIAS_FLAG), fio = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path traco = new Path();
    private final RectF q = new RectF();

    Ceu() { fio.setStyle(Paint.Style.STROKE); fio.setStrokeCap(Paint.Cap.ROUND); fio.setStrokeJoin(Paint.Join.ROUND); }

    void desenha(Canvas k, float u, float x, float y, int tipo, boolean dia) {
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
}
