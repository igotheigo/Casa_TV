package br.casa.tv;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * O botao Home do controle. Em algumas boxes o Android nao obedece ao Home com outra tela inicial instalada; aqui a tecla
 * chega antes dele. So olha a tecla Home (e a de "todos os apps"): nao le a tela nem o que se digita.
 */
public final class BotaoHome extends AccessibilityService {
    @Override protected void onServiceConnected() { Log.i("Casa", "botao Home ligado"); }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k != KeyEvent.KEYCODE_HOME && k != KeyEvent.KEYCODE_ALL_APPS) return false;
        if (Descanso.ativo) { Descanso.acordar(); return true; }              // com o descanso na tela, a tecla so acorda a TV
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            Log.i("Casa", "botao Home: tecla " + k);
            try {
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(this, Inicio.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            } catch (Exception x) { return false; }
        }
        return true;
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
}
