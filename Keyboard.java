package fun.mijian.ime;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.*;
import android.widget.*;

public class Keyboard extends InputMethodService {
    private FrameLayout host;
    private SecureBar panel;
    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public View onCreateInputView() {
        host = new FrameLayout(this);
        TextView hint = new TextView(this);
        hint.setPadding(32,48,32,48);
        hint.setText("密笺 · 准备离线词库…");
        host.addView(hint);
        FrameLayout current = host;
        Pinyin.prepare(this, ok -> {
            if (current != host) return;
            if (!ok) {
                hint.setText("离线词库加载失败，点此切换键盘");
                hint.setOnClickListener(v -> getSystemService(InputMethodManager.class).showInputMethodPicker());
                return;
            }
            Identity identity;
            try { identity = new Identity(this); }
            catch (Exception error) { hint.setText("本机密钥无法打开"); return; }
            panel = new SecureBar(this, new Panel.Target() {
                public void insert(String text) {
                    InputConnection input = getCurrentInputConnection();
                    if (input == null) throw new IllegalStateException();
                    if (text.equals("\n")) sendKeyChar('\n');
                    else if (!input.commitText(text,1)) throw new IllegalStateException();
                }
                public void erase() { sendDownUpKeyEvents(67); }
            },identity);
            current.removeAllViews();
            current.addView(panel);
            panel.reset(getCurrentInputEditorInfo());
        });
        return host;
    }
    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info,restarting);
        if (panel != null) panel.reset(info);
    }
    @Override public void onFinishInputView(boolean finishing) {
        if (panel != null) panel.reset(null);
        Pinyin.clear();
        super.onFinishInputView(finishing);
    }
    @Override public void onDestroy() {
        host = null;
        super.onDestroy();
    }
}
