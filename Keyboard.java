package fun.mijian.ime;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.*;
import android.widget.*;

public class Keyboard extends InputMethodService {
    private FrameLayout host;
    private SecureBar panel;
    private final ModeMemory modes=new ModeMemory();
    private final android.content.BroadcastReceiver screenOff=new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context context,android.content.Intent intent) {
            modes.select(false,0);
            if (panel!=null) panel.finish();
        }
    };
    @Override public void onCreate() {
        super.onCreate();
        registerReceiver(screenOff,new android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF));
    }
    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public View onCreateInputView() {
        if (panel!=null) panel.finish();
        panel=null;
        host = new FrameLayout(this);
        host.setOnApplyWindowInsetsListener((v,insets)->{
            v.post(this::fitNavigation);
            return insets;
        });
        host.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->fitNavigation());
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
                public boolean erase() {
                    InputConnection input=getCurrentInputConnection();
                    if (input==null) return false;
                    CharSequence selection=input.getSelectedText(0);
                    if (selection!=null && selection.length()>0) return input.commitText("",1);
                    CharSequence before=input.getTextBeforeCursor(3,0);
                    if (before!=null && before.length()==0) return false;
                    if (input.deleteSurroundingTextInCodePoints(1,0))
                        return before!=null && Character.codePointCount(before,0,before.length())>1;
                    sendDownUpKeyEvents(67);
                    return before!=null;
                }
            },identity,modes,()->requestHideSelf(0));
            current.removeAllViews();
            current.addView(panel);
            panel.reset(getCurrentInputEditorInfo());
            if (isInputViewShown()) panel.watch();
        });
        return host;
    }
    private void fitNavigation() {
        if (host==null || !host.isLaidOut()) return;
        android.view.WindowInsets in=host.getRootWindowInsets();
        if (in==null) return;
        int bottom=android.os.Build.VERSION.SDK_INT>=30 ?
            in.getInsets(android.view.WindowInsets.Type.navigationBars() |
                android.view.WindowInsets.Type.mandatorySystemGestures()).bottom : in.getSystemWindowInsetBottom();
        int[] pos=new int[2];
        host.getLocationInWindow(pos);
        int gap=Math.max(0,host.getRootView().getHeight()-pos[1]-host.getHeight());
        int extra=Math.round(getSharedPreferences("typing",0).getInt("bottom",0)*getResources().getDisplayMetrics().density);
        int pad=Math.max(0,bottom-gap)+extra;
        if (host.getPaddingBottom()!=pad) host.setPadding(0,0,0,pad);
    }
    @Override public void onWindowShown() {
        super.onWindowShown();
        if (panel!=null) panel.watch();
    }
    @Override public void onWindowHidden() {
        if (panel!=null) panel.finish();
        super.onWindowHidden();
    }
    @Override public void onStartInput(EditorInfo info,boolean restarting) {
        if (panel!=null) panel.finish();
        super.onStartInput(info,restarting);
    }
    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info,restarting);
        fitNavigation();
        if (panel != null) panel.reset(info);
    }
    @Override public void onFinishInputView(boolean finishing) {
        if (panel != null) panel.finish();
        Pinyin.clear();
        super.onFinishInputView(finishing);
    }
    @Override public void onDestroy() {
        if (panel!=null) panel.finish();
        unregisterReceiver(screenOff);
        host = null;
        super.onDestroy();
    }
}
