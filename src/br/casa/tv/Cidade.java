package br.casa.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Escolher a cidade do clima, pelo nome. */
public final class Cidade extends Activity {
    private final List<String[]> achadas = new ArrayList<String[]>();
    private final List<String> nomes = new ArrayList<String>();
    private ArrayAdapter<String> lista;
    private TextView aviso;
    private ListView v;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        float d = getResources().getDisplayMetrics().density;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(Math.round(48 * d), Math.round(32 * d), Math.round(48 * d), 0);
        aviso = new TextView(this);
        aviso.setTextSize(22); aviso.setTextColor(0xffffffff);
        aviso.setText("Digite a cidade e aperte Buscar no teclado");
        l.addView(aviso);
        final EditText e = new EditText(this);
        e.setHint("Nome da cidade"); e.setSingleLine(true); e.setTextSize(20);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        l.addView(e);
        lista = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, nomes);
        v = new ListView(this);
        v.setAdapter(lista);
        v.setSelector(new ColorDrawable(0x40ffffff));
        l.addView(v, new LinearLayout.LayoutParams(-1, 0, 1));
        e.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView t, int a, KeyEvent k) {
                if (k != null && k.getAction() != KeyEvent.ACTION_DOWN) return true;
                procurar(t.getText().toString().trim());
                return false;
            }
        });
        v.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View x, int i, long id) {
                String[] c = achadas.get(i);
                setResult(RESULT_OK, new Intent().putExtra("nome", c[0]).putExtra("lat", c[1]).putExtra("lon", c[2]));
                finish();
            }
        });
        setContentView(l);
        e.requestFocus();
    }

    private void procurar(final String nome) {
        if (nome.length() < 2) return;
        aviso.setText("Procurando\u2026");
        new Thread() { @Override public void run() {
            final List<String[]> r = new ArrayList<String[]>();
            boolean falhou = false;
            try {
                String base = new Prefs(Cidade.this).p.getString("lugares", "https://geocoding-api.open-meteo.com/v1/search");
                byte[] d = Vitrine.baixar(Cidade.this, base + "?count=8&language=pt&format=json&name=" + URLEncoder.encode(nome, "UTF-8"), 300000);
                if (d == null) falhou = true;
                else {
                    JSONArray a = new JSONObject(new String(d, "UTF-8")).optJSONArray("results");
                    for (int i = 0; a != null && i < a.length(); i++) {
                        JSONObject o = a.getJSONObject(i);
                        r.add(new String[] {o.getString("name"), o.getString("latitude"), o.getString("longitude"),
                            o.getString("name") + ", " + o.optString("admin1", "") + (o.optString("country_code").equals("BR") ? "" : ", " + o.optString("country", ""))});
                    }
                }
            } catch (Exception e) { falhou = true; }
            final boolean f = falhou;
            runOnUiThread(new Runnable() { @Override public void run() {
                achadas.clear(); nomes.clear(); achadas.addAll(r);
                for (String[] c : r) nomes.add(c[3]);
                lista.notifyDataSetChanged();
                aviso.setText(f ? "Sem internet agora. Tente de novo." : r.isEmpty() ? "N\u00e3o achei. Confira o nome." : "Escolha a cidade");
                if (!r.isEmpty()) v.requestFocus();
            } });
        } }.start();
    }
}
