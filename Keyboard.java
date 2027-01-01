package fun.mijian.ime;

import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.*;
import android.widget.*;

import fun.mijian.ime.voice.ModelStore;
import fun.mijian.ime.voice.VoiceRuntime;

public class Keyboard extends InputMethodService implements VoiceEnvironment {
    private FrameLayout host;
    private SecureBar panel;
    private final ModeMemory modes=new ModeMemory();
    private int generation;
    private boolean windowShown;
    private VoiceHost voice;
    private final android.content.BroadcastReceiver screenOff=new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context context,android.content.Intent intent) {
            modes.select(false,0);
            generation++;
            if (voice!=null) voice.destroy();
            if (panel!=null) panel.finish();
        }
    };
    @Override public void onCreate() {
        super.onCreate();
        voice=new VoiceHost(this,ModelStore.shared(this));
        voice.attachController(VoiceRuntime.create(this,voice));
        registerReceiver(screenOff,new android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF));
    }
    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public View onCreateInputView() {
        generation++;
        if (voice!=null) voice.destroy();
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
            },identity,modes,()->requestHideSelf(0),voice);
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
        windowShown=true;
        super.onWindowShown();
        if (panel!=null) panel.watch();
    }
    @Override public void onWindowHidden() {
        windowShown=false;
        generation++;
        if (voice!=null) voice.cancel();
        if (panel!=null) panel.finish();
        super.onWindowHidden();
    }
    @Override public void onStartInput(EditorInfo info,boolean restarting) {
        generation++;
        if (voice!=null) voice.cancel();
        if (panel!=null) panel.finish();
        super.onStartInput(info,restarting);
    }
    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        generation++;
        super.onStartInputView(info,restarting);
        fitNavigation();
        if (voice!=null) voice.cancel();
        if (panel != null) panel.reset(info);
    }
    @Override public void onFinishInputView(boolean finishing) {
        generation++;
        if (voice!=null) voice.cancel();
        if (panel != null) panel.finish();
        Pinyin.clear();
        super.onFinishInputView(finishing);
    }
    @Override public void onDestroy() {
        generation++;
        if (voice!=null) voice.destroy();
        if (panel!=null) panel.finish();
        panel=null;
        unregisterReceiver(screenOff);
        host = null;
        super.onDestroy();
    }

    // VoiceEnvironment: read-only view of the service, never an InputConnection.
    @Override public int inputGeneration() { return generation; }
    @Override public boolean windowVisible() { return windowShown && isInputViewShown(); }
    @Override public boolean inputReady() {
        return windowVisible() && getCurrentInputConnection()!=null;
    }
    @Override public boolean keyguardLocked() {
        android.app.KeyguardManager guard=getSystemService(android.app.KeyguardManager.class);
        return guard!=null && guard.isKeyguardLocked();
    }
    @Override public boolean microphoneGranted() {
        return checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    @Override public void requestMicrophone() {
        try {
            startActivity(new Intent(this,VoicePermissionActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException restricted) {
            android.widget.Toast.makeText(this,"无法打开麦克风授权，请在密笺设置中开启权限",
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }
}
