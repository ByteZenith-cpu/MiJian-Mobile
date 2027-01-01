package fun.mijian.ime;

import android.content.*;
import android.view.*;
import android.widget.*;
import fun.mijian.ime.voice.VoiceCodes;

final class SecureBar extends LinearLayout implements Panel.Target, VoiceTarget {
    private final Identity identity;
    private final Panel.Target editor;
    private final VoiceDelivery.Host hostSink;
    private final VoiceDelivery.Memory draftSink;
    private final TextView preview;
    private final StringBuilder draft = new StringBuilder();
    private final LinearLayout menu;
    private boolean privateMode;
    private final ModeMemory modes;
    private final Runnable hideKeyboard;
    private final VoiceHost voice;
    private int voiceState = VoiceCodes.IDLE;
    private boolean reading,watching;
    private final ScrollView letter;
    private final TextView body;
    private final ClipboardManager clipboard;
    private final ClipboardManager.OnPrimaryClipChangedListener changed=()->checkClipboard();
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private String recipient;
    private Panel panel;

    SecureBar(Context context,Panel.Target editor,Identity identity,ModeMemory modes,Runnable hideKeyboard,VoiceHost voice) {
        super(context);
        this.editor = editor;
        this.hostSink = editor::insert;
        this.modes=modes;
        this.hideKeyboard=hideKeyboard;
        this.voice=voice;
        this.identity = identity;
        setOrientation(VERTICAL);
        setBackgroundColor(0xfff6f8ff);
        clipboard=context.getSystemService(ClipboardManager.class);
        letter=new ScrollView(context);
        letter.setVisibility(GONE);
        letter.setBackgroundColor(0xfff6f8ff);
        body=new TextView(context);
        body.setTextSize(18);
        body.setTextColor(0xff192842);
        body.setLineSpacing(dp(5),1);
        body.setPadding(dp(18),dp(14),dp(18),dp(18));
        body.setSaveEnabled(false);
        letter.addView(body);
        addView(letter,-1,dp(getResources().getConfiguration().orientation==2 ? 202 : 254));
        preview = new TextView(context);
        preview.setTextSize(17);
        preview.setTextColor(0xff162347);
        preview.setPadding(24,12,24,12);
        preview.setMaxLines(4);
        preview.setMovementMethod(android.text.method.ScrollingMovementMethod.getInstance());
        addView(preview);
        menu = new LinearLayout(context);
        addView(menu);
        panel = new Panel(context,this);
        addView(panel);
        this.draftSink = text -> {
            draft.append(text);
            preview.setText(draft.toString());
            preview.post(() -> {
                if (preview.getLayout()!=null && !reading)
                    preview.scrollTo(0,Math.max(0,preview.getLayout().getHeight()-preview.getHeight()+24));
            });
        };
        voice.attach(this);
    }
    private TextView action(String title,Runnable click) {
        TextView button = new TextView(getContext());
        button.setText(title);
        button.setMaxLines(1);
        button.setEllipsize(android.text.TextUtils.TruncateAt.END);
        button.setTextSize(15);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(privateMode ? 0xff962345 : 0xff3158bf);
        if (menu.getChildCount()==0) {
            button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            button.setBackgroundColor(privateMode ? 0xffffc5d3 : 0xffd5e0f4);
        }
        button.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        button.setOnClickListener(v -> click.run());
        button.setContentDescription(title);
        menu.addView(button,new LayoutParams(0,(int)(44*getResources().getDisplayMetrics().density),1));
        return button;
    }
    private void rememberMode() {
        modes.select(privateMode,android.os.SystemClock.elapsedRealtime());
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked()==MotionEvent.ACTION_DOWN) rememberMode();
        return super.dispatchTouchEvent(event);
    }
    void reset(android.view.inputmethod.EditorInfo info) {
        voice.cancel();
        draft.setLength(0);
        privateMode = modes.reopen(android.os.SystemClock.elapsedRealtime());
        recipient = identity.selected();
        panel.reset(info,privateMode);
        refresh();
        if (isShown() && getWindowVisibility()==VISIBLE) watch();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (clipboard==null) return;
        if (visibility==VISIBLE) watch();
        else { voice.cancel(); unwatch(); }
    }
    void watch() {
        unwatch();
        if (!getContext().getSharedPreferences("typing",0).getBoolean("autoRead",true)) return;
        clipboard.addPrimaryClipChangedListener(changed);
        watching=true;
        post(check);
    }
    private final Runnable check=this::checkClipboard;
    private void unwatch() {
        removeCallbacks(check);
        if (watching) clipboard.removePrimaryClipChangedListener(changed);
        watching=false;
    }
    @Override protected void onDetachedFromWindow() {
        voice.detach(this);
        unwatch();
        super.onDetachedFromWindow();
    }
    private void checkClipboard() {
        if (!watching || !isShown() || getWindowVisibility()!=VISIBLE || reading ||
                voice.active() || draft.length()!=0 || !panel.allowAutoRead() ||
                getContext().getSystemService(android.app.KeyguardManager.class).isKeyguardLocked()) return;
        read(true);
    }
    void finish() {
        voice.cancel();
        unwatch();
        draft.setLength(0);
        panel.finish();
        refresh();
    }
    private void refresh() {
        setBackgroundColor(privateMode ? 0xffffedf1 : 0xfff6f8ff);
        preview.setHintTextColor(0xff88415a);
        reading = false;
        body.setText("");
        letter.setVisibility(GONE);
        panel.setVisibility(VISIBLE);
        menu.removeAllViews();
        preview.setVisibility(privateMode ? VISIBLE : GONE);
        preview.setHint("密信草稿 · 仅密文上屏");
        preview.setText(draft.toString());
        if (recording()) {
            // Recording replaces the toolbar: mode stays visible, stop/cancel/collapse remain reachable.
            TextView label=action(privateMode ? "🔒 密信 · 录音中" : "⌨ 普通 · 录音中",() -> {});
            label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            action("■ 停止",voice::stop).setContentDescription("停止录音并上屏");
            action("✕ 取消",voice::cancel).setContentDescription("取消录音，不改动草稿");
            action("⌄ 收起",() -> { voice.cancel(); hideKeyboard.run(); });
            return;
        }
        action(privateMode ? "🔒 密信 ▾" : "⌨ 普通 ▾",() -> {
            voice.cancel();
            if (draft.length()>0) { tip("请先加密或清空草稿"); return; }
            privateMode = !privateMode;
            rememberMode();
            panel.ordinary(!privateMode);
            refresh();
        });
        if (privateMode) action(recipient.isEmpty() ? "选联系人" : (identity.name(recipient).isEmpty() ? "未保存" : identity.name(recipient))+" ▾",this::choose);
        action("读信",()->read(false));
        action("🎙 语音",voice::start).setContentDescription("离线中文语音输入");
        if (privateMode) action("加密 ↑",this::encrypt);
        else {
            action("切换键盘",() -> { voice.cancel(); getContext().getSystemService(android.view.inputmethod.InputMethodManager.class).showInputMethodPicker(); });
            action("⌄ 收起",() -> { voice.cancel(); hideKeyboard.run(); });
        }
    }
    private boolean recording() {
        return voiceState==VoiceCodes.PREPARING || voiceState==VoiceCodes.RECORDING
                || voiceState==VoiceCodes.FINALIZING;
    }
    @Override public boolean voiceInputAllowed() {
        return !reading && panel.allowVoice() && isShown() && getWindowVisibility()==VISIBLE
                && !getContext().getSystemService(android.app.KeyguardManager.class).isKeyguardLocked();
    }
    @Override public boolean voicePrivateMode() { return privateMode; }
    @Override public void voiceDeliver(String text) {
        try { insert(text); }
        catch (RuntimeException failed) { tip("上屏失败，未自动重试"); }
    }
    @Override public void voiceState(int state,int code) {
        int before=voiceState;
        voiceState=state;
        if (code==VoiceCodes.NO_MODEL) tip("未安装语音模型：密笺 → 键盘设置 → 离线语音 → 语音模型管理");
        else if (code==VoiceCodes.BUSY) tip("有语音或模型操作正在进行，请稍后再试");
        else if (code!=VoiceCodes.OK && code!=VoiceCodes.CANCELLED) tip(voiceError(code));
        if (!reading && before!=state) refresh();
    }
    private String voiceError(int code) {
        switch (code) {
            case VoiceCodes.UNSUPPORTED_ABI: return "当前设备不支持 ARM64 语音运行库";
            case VoiceCodes.ENGINE_FAILED: return "语音引擎加载失败，可继续手动输入";
            case VoiceCodes.PERMISSION_DENIED: return "未获得麦克风权限，可继续手动输入";
            case VoiceCodes.RECORDER_FAILED: return "麦克风不可用或被占用，可继续手动输入";
            case VoiceCodes.DECODE_FAILED: return "识别未完成，可继续手动输入";
            default: return "语音不可用，可继续手动输入";
        }
    }
    private void tip(String text) { Toast.makeText(getContext(),text,Toast.LENGTH_SHORT).show(); }
    private void choose() {
        voice.cancel();
        if (identity.contacts().isEmpty()) { tip("请打开密笺输入法 App 添加名片"); return; }
        PopupMenu popup = new PopupMenu(getContext(),menu);
        for (String card:identity.contacts()) {
            popup.getMenu().add(identity.name(card)).setOnMenuItemClickListener(item -> {
                identity.select(card);
                recipient = card;
                refresh();
                return true;
            });
        }
        popup.show();
    }
    private void encrypt() {
        voice.cancel();
        if (recipient.isEmpty()) { choose(); return; }
        if (panel.pending()) { tip("请先选词"); return; }
        if (draft.toString().trim().isEmpty()) { tip("请输入正文"); return; }
        try {
            String token = identity.mail.send(draft.toString(),recipient);
            editor.insert(token);
            panel.ordinary(false);
            draft.setLength(0);
            refresh();
        } catch (Exception error) { tip("加密失败，请检查收件人和长度（最多 2986 字节）"); }
    }
    private void read(boolean automatic) {
        voice.cancel();
        if (panel.pending()) { if (!automatic) tip("请先选词"); return; }
        try {
            LetterClipboard clip=LetterClipboard.snapshot(clipboard);
            String error=LetterCheck.error(clip.text);
            if (error!=null) { if (!automatic) tip(error); return; }
            if (automatic && clip.seen()) return;
            String[] result=identity.mail.read(clip.text);
            String name=identity.name(result[0]);
            String title=name.isEmpty() ? "未保存 · "+Mail.fingerprint(result[0]) : name;
            panel.finish();
            reading=true;
            clip.processed(clipboard,automatic);
            panel.setVisibility(GONE);
            preview.setVisibility(GONE);
            letter.setVisibility(VISIBLE);
            android.text.SpannableStringBuilder content=new android.text.SpannableStringBuilder(title);
            content.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),0,title.length(),33);
            content.setSpan(new android.text.style.ForegroundColorSpan(0xff3158bf),0,title.length(),33);
            content.append("\n\n").append(result[1]);
            body.setText(content);
            letter.scrollTo(0,0);
            menu.removeAllViews();
            action("关闭",()->{ panel.ordinary(!privateMode); refresh(); });
            action("复制",()->{
                try { LetterClipboard.copy(getContext(),result[1]); tip("已复制正文"); }
                catch (RuntimeException e) { tip("无法复制正文"); }
            });
            action("回复 "+(name.isEmpty() ? "未保存" : name),()->{
                if (draft.length()!=0) { tip("请先关闭读信并处理当前草稿"); return; }
                recipient=result[0];
                privateMode=true;
                rememberMode();
                panel.ordinary(false);
                refresh();
            });
        } catch (Exception error) {
            if (!automatic) tip(LetterCheck.FAILED);
        }
    }
    public void insert(String text) {
        if (reading) { refresh(); return; }
        VoiceDelivery.deliver(reading, privateMode, hostSink, draftSink, text);
    }
    public boolean erase() {
        if (reading) { refresh(); return false; }
        if (!privateMode) return editor.erase();
        if (draft.length()>0) draft.setLength(draft.offsetByCodePoints(draft.length(),-1));
        preview.setText(draft.toString());
        return draft.length()>0;
    }
}
