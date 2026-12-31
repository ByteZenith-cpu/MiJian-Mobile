package fun.mijian.ime;

import android.content.*;
import android.view.*;
import android.widget.*;

final class SecureBar extends LinearLayout implements Panel.Target {
    private final Identity identity;
    private final Panel.Target editor;
    private final TextView preview;
    private final StringBuilder draft = new StringBuilder();
    private final LinearLayout menu;
    private boolean privateMode;
    private final ModeMemory modes;
    private final Runnable hideKeyboard;
    private boolean reading,watching;
    private final ScrollView letter;
    private final TextView body;
    private final ClipboardManager clipboard;
    private long seen=-1;
    private final ClipboardManager.OnPrimaryClipChangedListener changed=()->checkClipboard();
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private String recipient;
    private Panel panel;

    SecureBar(Context context,Panel.Target editor,Identity identity,ModeMemory modes,Runnable hideKeyboard) {
        super(context);
        this.editor = editor;
        this.modes=modes;
        this.hideKeyboard=hideKeyboard;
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

    }
    private void action(String title,Runnable click) {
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
        menu.addView(button,new LayoutParams(0,(int)(44*getResources().getDisplayMetrics().density),1));
    }
    private void rememberMode() {
        modes.select(privateMode,android.os.SystemClock.elapsedRealtime());
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked()==MotionEvent.ACTION_DOWN) rememberMode();
        return super.dispatchTouchEvent(event);
    }
    void reset(android.view.inputmethod.EditorInfo info) {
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
        else unwatch();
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
        unwatch();
        super.onDetachedFromWindow();
    }
    private void checkClipboard() {
        if (!watching || !isShown() || getWindowVisibility()!=VISIBLE || reading ||
                draft.length()!=0 || !panel.allowAutoRead() ||
                getContext().getSystemService(android.app.KeyguardManager.class).isKeyguardLocked()) return;
        read(true);
    }
    void finish() {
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
        action(privateMode ? "🔒 密信 ▾" : "⌨ 普通 ▾",() -> {
            if (draft.length()>0) { tip("请先加密或清空草稿"); return; }
            privateMode = !privateMode;
            rememberMode();
            panel.ordinary(!privateMode);
            refresh();
        });
        if (privateMode) action(recipient.isEmpty() ? "选联系人" : (identity.name(recipient).isEmpty() ? "未保存" : identity.name(recipient))+" ▾",this::choose);
        action("读信",()->read(false));
        if (privateMode) action("加密 ↑",this::encrypt);
        else {
            action("切换键盘",() -> getContext().getSystemService(android.view.inputmethod.InputMethodManager.class).showInputMethodPicker());
            action("⌄ 收起",hideKeyboard);
        }
    }
    private void tip(String text) { Toast.makeText(getContext(),text,Toast.LENGTH_SHORT).show(); }
    private void choose() {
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
        if (panel.pending()) { if (!automatic) tip("请先选词"); return; }
        try {
            ClipDescription description=clipboard.getPrimaryClipDescription();
            if (description==null) throw new IllegalArgumentException();
            long stamp=description.getTimestamp();
            if (automatic && stamp>0 && stamp==seen) return;
            String token=LetterClipboard.token(clipboard);
            if (token==null) throw new IllegalArgumentException();
            String[] result=identity.mail.read(token);
            String name=identity.name(result[0]);
            String title=name.isEmpty() ? "未保存 · "+Mail.fingerprint(result[0]) : name;
            seen=stamp;
            panel.finish();
            reading=true;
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
            if (!automatic) tip("请复制发给这台手机的完整 MJA1. 私信");
        }
    }
    public void insert(String text) {
        if (reading) { refresh(); return; }
        if (!privateMode) { editor.insert(text); return; }
        draft.append(text);
        preview.setText(draft.toString());
        preview.post(() -> {
            if (preview.getLayout()!=null && !reading)
                preview.scrollTo(0,Math.max(0,preview.getLayout().getHeight()-preview.getHeight()+24));
        });
    }
    public boolean erase() {
        if (reading) { refresh(); return false; }
        if (!privateMode) return editor.erase();
        if (draft.length()>0) draft.setLength(draft.offsetByCodePoints(draft.length(),-1));
        preview.setText(draft.toString());
        return draft.length()>0;
    }
}
