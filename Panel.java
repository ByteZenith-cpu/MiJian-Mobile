package fun.mijian.ime;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

final class Panel extends LinearLayout {
    interface Target {
        void insert(String text);
        void erase();
    }
    private final Target target;
    private final LinearLayout choices;
    private final HorizontalScrollView strip;
    private boolean chinese = true, numbers, upper, composing;
    private final NameHints hints = new NameHints();
    private int layout;
    private boolean sensitive=true;
    void ordinary(boolean ordinary) {
        hints.load(getContext(),sensitive,ordinary);
        update(0);
    }
    void finish() { hints.clear(); update(0); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    Panel(Context context, Target target) {
        super(context);
        this.target = target;
        setOrientation(VERTICAL);
        setBackgroundColor(0xffeaf0fa);
        setPadding(dp(2),0,dp(2),dp(6));
        choices = new LinearLayout(context);
        strip = new HorizontalScrollView(context);
        strip.addView(choices);
        addView(strip,new LayoutParams(-1,dp(46)));
        drawKeys();
    }

    void reset(EditorInfo info) {
        int kind = info == null ? 1 : info.inputType & 15;
        int variation = info == null ? 0 : info.inputType & 4080;
        numbers = kind == 2 || kind == 3;
        chinese = !numbers && variation != 128 && variation != 144 && variation != 224 && variation != 32;
        layout = getContext().getSharedPreferences("typing",0).getInt("layout",0);
        sensitive=info==null || kind!=1 || variation==128 || variation==144 || variation==224 ||
            (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0;
        ordinary(false);
        upper = false;
        update(0);
        drawKeys();
    }

    private void update(int code) {
        String[] data = Pinyin.press(code);
        if (data[0] != null) {
            target.insert(data[0]);
            hints.remember(data[0]);
        }
        composing = data[1] != null && !data[1].isEmpty();
        choices.removeAllViews();
        strip.scrollTo(0,0);
        TextView spell = new TextView(getContext());
        spell.setText(composing ? data[1] : "密笺   ·   " + (chinese ? Pinyin.layouts[layout] : "ABC"));
        spell.setGravity(Gravity.CENTER);
        spell.setPadding(dp(10),0,dp(10),0);
        spell.setTextColor(0xff345bc2);
        spell.setTextSize(15);
        choices.addView(spell,-2,-1);
        java.util.LinkedHashSet<String> words = new java.util.LinkedHashSet<>(hints.find(getContext(),data[1]));
        java.util.List<String> mixed=Pinyin.suggestions(data[1]);
        if (data.length>2 && data[2].length()>1 && !mixed.contains(data[2])) words.add(data[2]);
        words.addAll(mixed);
        for (int i=2;i<data.length;i++) words.add(data[i]);
        firstChoice=null;
        for (String word:words) {
            int position=java.util.Arrays.asList(data).subList(2,data.length).indexOf(word);
            Runnable choose=()->{
                if (position>=0) update(-1-position);
                else {
                    update(0);
                    target.insert(word);
                    hints.remember(word);
                }
            };
            TextView item = new TextView(getContext());
            item.setText(word);
            item.setGravity(Gravity.CENTER);
            item.setTextSize(21);
            item.setTextColor(firstChoice==null ? 0xff2451ce : 0xff121e38);
            item.setPadding(dp(12),0,dp(12),0);
            item.setOnClickListener(v -> choose.run());
            choices.addView(item,-2,-1);
            if (firstChoice==null) firstChoice=choose;
        }
    }

    private Runnable firstChoice;

    private void key(LinearLayout row, String label, float weight) {
        TextView button = new TextView(getContext());
        button.setGravity(Gravity.CENTER);
        button.setText(label);
        boolean accent = label.equals("回车");
        button.setTextColor(accent ? -1 : 0xff152344);
        button.setTextSize(label.length()>1 ? 15 : 19);
        GradientDrawable base = new GradientDrawable();
        base.setCornerRadius(dp(7));
        base.setColor(accent ? 0xff4165cf : weight>1 && weight<3 ? 0xffd5e0f4 : -1);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x554065cf),base,null));
        button.setOnClickListener(v -> tap(label));
        LayoutParams params = new LayoutParams(0,-1,weight);
        params.setMargins(dp(2),dp(3),dp(2),dp(3));
        row.addView(button,params);
    }

    private void drawKeys() {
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
                key(row,String.valueOf(upper ? Character.toUpperCase(c) : c),1);
            if (i==2) key(row,"⌫",1.5f);
        }
    }

    boolean pending() { return composing; }

    private void tap(String key) {
        switch (key) {
            case "⌫":
                if (composing) update(0xff08);
                else target.erase();
                return;
            case "空格":
                if (composing && firstChoice!=null) firstChoice.run();
                else if (composing) update(32);
                else target.insert(" ");
                return;
            case "回车":
                if (composing) update(0xff0d);
                else target.insert("\n");
                return;
            case "中": case "英":
                chinese = !chinese;
                numbers = upper = false;
                break;
            case "123": case "ABC":
                numbers = !numbers;
                upper = false;
                break;
            case "⇧":
                upper = !upper;
                break;
            default:
                char c = key.charAt(0);
                if (chinese && !numbers && !upper && ((c>='a' && c<='z') || c==';')) update(c);
                else {
                    if (composing && firstChoice!=null) firstChoice.run();
                    else if (composing) update(32);
                    if (!composing) target.insert(key);
                }
                return;
        }
        update(0);
        drawKeys();
    }
}
