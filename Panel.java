package fun.mijian.ime;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

final class Panel extends LinearLayout {
    interface Target {
        void insert(String text);
        boolean erase();
    }
    /** Voice gesture callbacks supplied by SecureBar; no InputConnection or draft access. */
    interface VoiceControl {
        /** Long-press threshold reached: returns true when a voice session started. */
        boolean voiceBegin();
        /** Upward slide or touch cancellation: discard the current result. */
        void voiceCancel();
        /** Release after an active voice session: stop capture and decode the tail. */
        void voiceFinish();
    }
    private final Target target;
    private final VoiceControl voiceControl;
    private final CandidateBar bar;
    private boolean chinese = true, numbers, composing;
    private final Shift shift=new Shift();
    private int theme;
    private final NameHints hints = new NameHints();
    private int layout;
    private CustomWords custom=new CustomWords();
    private String customSource="";
    private boolean sensitive=true;
    private boolean secure=true;
    private int accent() {
        if (theme==1) return secure ? 0xffffa6bd : 0xffabcaff;
        return secure ? 0xffa02b50 : 0xff345bc2; }
    void ordinary(boolean ordinary) {
        stopDelete();
        secure=!ordinary;
        shift.reset();
        theme=getContext().getSharedPreferences("typing",0).getInt("theme",0);
        setBackgroundColor(theme==1 ? 0xff101113 : theme==2 ? 0xfff6f6f6 : theme==3 ? 0xffc9cbd0 :
                secure ? 0xffffdce4 : 0xffeaf0fa);
        drawKeys();
        hints.load(getContext(),sensitive,ordinary);
        update(0);
    }
    void finish() { stopDelete(); hints.clear(); update(0); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    Panel(Context context, Target target, VoiceControl voiceControl) {
        super(context);
        this.target = target;
        this.voiceControl = voiceControl;
        setOrientation(VERTICAL);
        setBackgroundColor(0xffeaf0fa);
        setPadding(dp(2),0,dp(2),dp(6));
        bar=new CandidateBar(context,this::resizeKeys);
        addView(bar,-1,-2);
    }
    private void resizeKeys() {
        if (bar.expanded()) stopDelete();
        for (int i=1;i<getChildCount();i++) getChildAt(i).setVisibility(bar.expanded()?GONE:VISIBLE);
    }
    private void resetBar(boolean more) {
        bar.reset(theme==1 ? -1 : 0xff121e38,accent(),more ? ()->{
            String[] words=Pinyin.page();
            for (int i=0;i<words.length;i++) {
                int index=i;
                String word=words[i];
                if (word!=null) bar.extra(word,()->select(index,word));
            }
        } : null);
    }
    private void select(int position,String word) {
        String[] next=Pinyin.select(position,word);
        render(next,next[0]);
    }

    void reset(EditorInfo info,boolean secureMode) {
        int kind = info == null ? 1 : info.inputType & 15;
        int variation = info == null ? 0 : info.inputType & 4080;
        numbers = kind == 2 || kind == 3;
        chinese = !numbers && variation != 128 && variation != 144 && variation != 224 && variation != 32 &&
                getContext().getSharedPreferences("typing",0).getBoolean("chinese",true);
        layout = getContext().getSharedPreferences("typing",0).getInt("layout",0);
        sensitive=info==null || kind!=1 || variation==128 || variation==144 || variation==224 ||
            (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0;
        shift.reset();
        String source=getContext().getSharedPreferences("custom_words",0).getString("tsv","");
        if (!customSource.equals(source)) {
            custom=CustomWords.parse(source);
            customSource=source;
        }
        ordinary(!secureMode);
    }

    private void update(int code) {
        english.clear();
        String[] data = Pinyin.press(code);
        if (useEnglish() && code==0) { composing=false; showEnglish(); return; }
        render(data,data[0]);
    }
    private void render(String[] data,String selected) {
        if (data[0] != null) {
            target.insert(data[0]);
            hints.remember(data[0]);
        }
        composing = data[1] != null && !data[1].isEmpty();
        resetBar(composing);
        if (composing) {
            TextView spell = new TextView(getContext());
            spell.setText(data[1]);
            spell.setGravity(Gravity.CENTER);
            spell.setPadding(dp(10),0,dp(10),0);
            spell.setTextColor(accent());
            spell.setTextSize(15);
            bar.spelling(spell);
        }
        java.util.Set<String> words=new java.util.LinkedHashSet<>();
        java.util.List<String> local=composing && !sensitive ? custom.find(data[1]) : java.util.Collections.emptyList();
        words.addAll(local);
        if (composing && layout==0 && Pinyin.completion())
            words.addAll(Pinyin.dictionary.completion(data[1]));
        words.addAll(Pinyin.dictionary.merge(data,hints.find(getContext(),data[1]),
                Pinyin.suggestions(data[1]),layout==0));
        if (!composing && !sensitive && chinese && !numbers && !shift.active)
            words.addAll(Pinyin.dictionary.idle(selected,
                    getContext().getSharedPreferences("typing",0).getBoolean("predict",true)));
        firstChoice=null;
        for (String word:words) {
            int position=java.util.Arrays.asList(data).subList(2,data.length).indexOf(word);
            Runnable choose=()->{
                if (position>=0 && !local.contains(word)) {
                    select(position,word);
                }
                else {
                    Pinyin.clear();
                    target.insert(word);
                    if (!local.contains(word)) hints.remember(word);
                    render(new String[2],word);
                }
            };
            bar.add(word,choose);
            if (firstChoice==null) firstChoice=choose;
        }
    }

    private final EnglishInput english=new EnglishInput();
    private boolean useEnglish() { return !chinese && !numbers && !sensitive; }
    private void showEnglish() {
        resetBar(false);
        firstChoice=null;
        boolean predict=getContext().getSharedPreferences("typing",0).getBoolean("predict",true);
        for (String candidate:english.choices(Pinyin.english,predict)) {
            String word=english.display(candidate,shift);
            bar.add(word,()->{
                String suffix=english.select(word);
                if (shift.consume()) drawKeys();
                if (!suffix.isEmpty()) target.insert(suffix);
                showEnglish();
            });
        }
    }

    private Runnable firstChoice;

    private void key(LinearLayout row, String label, float weight) {
        String alt=numbers ? null : KeySymbols.forKey(label,chinese);
        TextView button = new TextView(getContext()) {
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                super.onDraw(canvas);
                if (alt==null) return;
                android.graphics.Paint p=getPaint();
                float size=p.getTextSize();
                int color=p.getColor();
                p.setTextSize(dp(10));
                p.setColor(theme==1 ? 0xffc3c6ce : 0xff536075);
                canvas.drawText(alt,getWidth()-dp(3)-p.measureText(alt),dp(10),p);
                p.setTextSize(size);
                p.setColor(color);
            }
        };
        if (alt!=null) {
            button.setPadding(0,dp(5),0,0);
            button.setOnLongClickListener(v->{ tap(alt); return true; });
        }
        button.setGravity(Gravity.CENTER);
        if (label.equals("空格")) {
            android.text.SpannableStringBuilder title = new android.text.SpannableStringBuilder("空格\n长按说话");
            title.setSpan(new android.text.style.RelativeSizeSpan(0.72f),3,title.length(),0);
            button.setText(title);
            button.setTextSize(14);
            button.setContentDescription("空格，长按说话");
        } else {
            button.setText(label.equals("⇧") && shift.locked ? "⇪" : label);
            button.setTextSize(label.length()>1 ? 15 : 19);
        }
        boolean accent = label.equals("回车") || (label.equals("⇧") && shift.active);
        button.setTextColor(accent ? (theme==1 ? 0xff101113 : -1) : theme==1 ? -1 : 0xff152344);
        GradientDrawable base = new GradientDrawable();
        base.setCornerRadius(dp(7));
        int special=theme==1 ? 0xff44464b : theme==2 ? 0xffe1e3e6 : theme==3 ? 0xffaeb2ba :
                secure ? 0xffffbdce : 0xffd5e0f4;
        int normal=theme==1 ? 0xff282a2e : theme==3 ? 0xffe6e7ea : -1;
        base.setColor(accent ? accent() : weight>1 && weight<3 ? special : normal);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x554065cf),base,null));
        button.setOnClickListener(v -> tap(label));
        if (label.equals("空格")) button.setOnTouchListener((v,event)->{
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    stopDelete();
                    spaceHeld=v;
                    spaceDownY=event.getY();
                    spaceLongFired=false;
                    spaceVoiceStarted=false;
                    v.setPressed(true);
                    postDelayed(spaceLongPress,android.view.ViewConfiguration.getLongPressTimeout());
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (spaceHeld!=v) break;
                    if (!spaceLongFired) {
                        // Sliding before the threshold cancels the pending voice start and click.
                        if (event.getX()<0 || event.getX()>=v.getWidth() || event.getY()<0
                                || event.getY()>=v.getHeight() || Math.abs(event.getY()-spaceDownY)>dp(12)) {
                            removeCallbacks(spaceLongPress);
                            spaceLongFired=true;
                            v.setPressed(false);
                        }
                    } else if (spaceVoiceStarted) {
                        boolean up=spaceDownY-event.getY()>dp(28);
                        boolean off=event.getX()<-dp(8) || event.getX()>v.getWidth()+dp(8)
                                || event.getY()<-dp(8) || event.getY()>v.getHeight()+dp(8);
                        if (up || off) clearSpace(true);
                    }
                    break;
                case android.view.MotionEvent.ACTION_UP:
                    if (spaceHeld!=v) break;
                    boolean started=spaceVoiceStarted;
                    boolean fired=spaceLongFired;
                    clearSpace(false);
                    if (started) {
                        if (voiceControl!=null) voiceControl.voiceFinish();
                    } else if (!fired) {
                        v.performClick();
                    }
                    break;
                case android.view.MotionEvent.ACTION_CANCEL:
                case android.view.MotionEvent.ACTION_POINTER_DOWN:
                    if (spaceHeld==v) clearSpace(true);
                    break;
            }
            return true;
        });
        if (label.equals("⌫")) button.setOnTouchListener((v,event)->{
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    stopDelete();
                    v.setPressed(true);
                    held=v;
                    postDelayed(repeat,android.view.ViewConfiguration.getLongPressTimeout());
                    break;
                case android.view.MotionEvent.ACTION_UP:
                    boolean click=held==v && !repeated;
                    stopDelete();
                    if (click) v.performClick();
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (event.getX()<0 || event.getX()>=v.getWidth() || event.getY()<0 || event.getY()>=v.getHeight()) stopDelete();
                    break;
                case android.view.MotionEvent.ACTION_CANCEL:
                case android.view.MotionEvent.ACTION_POINTER_DOWN:
                    stopDelete();
            }
            return true;
        });
        LayoutParams params = new LayoutParams(0,-1,weight);
        params.setMargins(dp(2),dp(3),dp(2),dp(3));
        row.addView(button,params);
    }

    private android.view.View held,spaceHeld;
    private boolean repeated,spaceLongFired,spaceVoiceStarted;
    private float spaceDownY;
    private final Runnable spaceLongPress=new Runnable() {
        public void run() {
            if (spaceHeld==null || !isShown() || !isAttachedToWindow()) return;
            spaceLongFired=true;
            spaceVoiceStarted=voiceControl!=null && voiceControl.voiceBegin();
        }
    };
    private void clearSpace(boolean cancelVoice) {
        removeCallbacks(spaceLongPress);
        boolean active=spaceVoiceStarted;
        if (spaceHeld!=null) spaceHeld.setPressed(false);
        spaceHeld=null;
        spaceLongFired=false;
        spaceVoiceStarted=false;
        if (cancelVoice && active && voiceControl!=null) voiceControl.voiceCancel();
    }
    private final Runnable repeat=new Runnable() {
        public void run() {
            if (held==null || !isShown() || !isAttachedToWindow()) { stopDelete(); return; }
            repeated=true;
            if (eraseOne() && held!=null) postDelayed(this,75);
            else stopDelete();
        }
    };
    private boolean eraseOne() {
        if (composing) { update(0xff08); return true; }
        if (useEnglish()) {
            boolean more=target.erase();
            english.erase();
            showEnglish();
            return more;
        }
        update(0);
        return target.erase();
    }
    void stopDelete() {
        removeCallbacks(repeat);
        if (held!=null) held.setPressed(false);
        held=null;
        repeated=false;
        clearSpace(true);
    }
    @Override protected void onDetachedFromWindow() { stopDelete(); super.onDetachedFromWindow(); }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (!focus) { stopDelete(); bar.cancelSlide(); }
    }
    private void drawKeys() {
        stopDelete();
        removeViews(1,getChildCount()-1);
        String[] lines = numbers ? new String[]{"1234567890","@#￥%&-+()","!?:;_./"} :
                new String[]{"qwertyuiop","asdfghjkl","zxcvbnm"};
        for (int i=0; i<4; i++) {
            LinearLayout row = new LinearLayout(getContext());
            int height = getResources().getConfiguration().orientation == 2 ? 39 : 52;
            addView(row,new LayoutParams(-1,dp(height)));
            if (i==3) {
                key(row,numbers ? "ABC" : "123",1.5f);
                key(row,chinese ? "中" : "英",1.3f);
                key(row,chinese && !numbers && (layout==3 || layout==6) ? ";" : chinese ? "，" : ",",1);
                key(row,"空格",4);
                key(row,chinese ? "。" : ".",1);
                key(row,"回车",1.7f);
                continue;
            }
            if (i==1) row.setPadding(dp(16),0,dp(16),0);
            if (i==2) key(row,numbers ? "=" : "⇧",1.5f);
            for (char c : lines[i].toCharArray())
                key(row,String.valueOf(shift.active ? Character.toUpperCase(c) : c),1);
            if (i==2) key(row,"⌫",1.5f);
        }
    }

    boolean pending() { return composing; }
    boolean hasComposition() { return composing; }
    boolean isSensitive() { return sensitive; }
    boolean allowAutoRead() { return !sensitive && !composing && held==null && !bar.expanded(); }
    /** Minimal read-only hook for the voice gesture: sensitive box, password and unfinished spelling block it. */
    boolean allowVoice() { return allowAutoRead(); }

    private void tap(String key) {
        switch (key) {
            case "⌫":
                eraseOne();
                return;
            case "空格":
                if (useEnglish()) {
                    if (english.space()) target.insert(" ");
                    showEnglish();
                    return;
                }
                if (composing && firstChoice!=null) firstChoice.run();
                else if (composing) update(32);
                else { update(0); target.insert(" "); }
                return;
            case "回车":
                if (composing) update(0xff0d);
                else { update(0); target.insert("\n"); }
                return;
            case "中": case "英":
                chinese = !chinese;
                getContext().getSharedPreferences("typing",0).edit().putBoolean("chinese",chinese).apply();
                numbers = false;
                shift.reset();
                break;
            case "123": case "ABC":
                numbers = !numbers;
                shift.reset();
                break;
            case "⇧":
                shift.tap(android.os.SystemClock.uptimeMillis(),android.view.ViewConfiguration.getDoubleTapTimeout());
                if (useEnglish()) { drawKeys(); showEnglish(); return; }
                break;
            default:
                char c = key.charAt(0);
                if (useEnglish() && Character.isLetter(c)) {
                    target.insert(key);
                    english.letter(c);
                    if (shift.consume()) drawKeys();
                    showEnglish();
                    return;
                }
                if (chinese && !numbers && !shift.active && ((c>='a' && c<='z') || c==';')) update(c);
                else {
                    if (composing && firstChoice!=null) firstChoice.run();
                    else if (composing) update(32);
                    if (!composing) {
                        if (Character.isLetter(c) && shift.consume()) drawKeys();
                        update(0);
                        target.insert(key);
                    }
                }
                return;
        }
        update(0);
        drawKeys();
    }
}
