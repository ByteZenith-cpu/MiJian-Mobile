package fun.mijian.ime;

import android.app.*;
import android.content.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class Demo extends Activity {
    private LinearLayout body;
    private Identity identity;
    private SharedPreferences prefs;
    private TextView status, recipient;
    private EditText draft;
    private int ink, muted, surface, tint, blue;
    private boolean writing=true;

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color,int radius) {
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }
    private LinearLayout group(LinearLayout parent,boolean horizontal,int padding) {
        LinearLayout view=new LinearLayout(this);
        view.setOrientation(horizontal?0:1);
        view.setGravity(Gravity.CENTER_VERTICAL);
        int p=dp(padding);
        view.setPadding(p,p,p,p);
        parent.addView(view,-1,-2);
        return view;
    }
    private LinearLayout card() {
        LinearLayout box=group(body,false,14);
        box.setBackground(shape(surface,20));
        return box;
    }
    private TextView text(LinearLayout box,String title,int size,int color) {
        TextView view=new TextView(this);
        view.setText(title);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(dp(4),dp(5),dp(4),dp(5));
        if (box.getOrientation()==0) box.addView(view,new LinearLayout.LayoutParams(0,-2,1));
        else box.addView(view,-1,-2);
        return view;
    }
    private Button button(LinearLayout box,String title,boolean primary,Runnable task) {
        Button v=new Button(this);
        v.setText(title);
        v.setTextSize(16);
        v.setAllCaps(false);
        v.setMinHeight(dp(48));
        v.setMinimumHeight(dp(48));
        v.setPadding(dp(6),dp(7),dp(6),dp(7));
        v.setTextColor(primary?-1:blue);
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x334b79dd),
                shape(primary?0xff295bc9:tint,13),null));
        v.setOnClickListener(w -> task.run());
        if (box.getOrientation()==0) box.addView(v,new LinearLayout.LayoutParams(0,-2,1));
        else box.addView(v,-1,-2);
        return v;
    }
    private void gap(LinearLayout box,int n) { box.addView(new View(this),dp(n),dp(n)); }
    private void tip(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
    private void copy(String value) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("密笺",value));
        tip("已复制");
    }
    private void prepare() {
        status.setText("正在准备离线词库…");
        Pinyin.prepare(this,ok -> {
            if (!isDestroyed()) status.setText(ok ? Pinyin.layouts[prefs.getInt("layout",0)]+"  ·  离线词库已就绪" : "输入方案加载失败，请重新选择");
        });
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        boolean dark=(getResources().getConfiguration().uiMode & 48)==32;
        ink=dark?0xfff4f6fc:0xff15213a;
        muted=dark?0xffb6bdcc:0xff53617a;
        surface=dark?0xff1c1d23:-1;
        tint=dark?0xff292f3f:0xffedf2ff;
        blue=dark?0xff9abaff:0xff254fb2;
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(dark?0xff101115:0xfff3f5fa);
        scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom());
            return insets;
        });
        body=new LinearLayout(this);
        body.setOrientation(1);
        body.setPadding(dp(20),dp(14),dp(20),dp(22));
        scroll.addView(body);
        setContentView(scroll);
        prefs=getSharedPreferences("typing",0);
        LinearLayout heading=group(body,true,0);
        ImageView logo=new ImageView(this);
        logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        heading.addView(logo,dp(42),dp(42));
        gap(heading,8);
        text(heading,"密笺",30,ink).setTypeface(null,1);
        status=text(body,"",14,muted);
        prepare();
        try { identity=new Identity(this); }
        catch(Exception error) { text(body,"无法打开本机密钥，请保留应用数据。",16,ink); return; }
        gap(body,14);
        LinearLayout box=card();
        LinearLayout tabs=group(box,true,0);
        Button write=button(tabs,"写信",false,()->{});
        gap(tabs,4);
        Button read=button(tabs,"读信",false,()->{});
        recipient=button(box,"",false,this::select);
        recipient.setBackgroundColor(0);
        recipient.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        draft=new EditText(this);
        draft.setTextColor(ink);
        draft.setHintTextColor(muted);
        draft.setGravity(Gravity.TOP);
        draft.setTextSize(18);
        draft.setMinLines(4);
        draft.setMaxLines(8);
        draft.setSaveEnabled(false);
        draft.setBackgroundColor(0);
        box.addView(draft,-1,-2);
        gap(box,8);
        Button submit=button(box,"",true,this::submit);
        String[] incoming={""};
        Runnable update=()->{
            write.setSelected(writing);
            read.setSelected(!writing);
            write.setBackground(shape(writing?tint:surface,12));
            read.setBackground(shape(writing?surface:tint,12));
            write.setTextColor(writing?blue:muted);
            read.setTextColor(writing?muted:blue);
            recipient.setVisibility(writing?View.VISIBLE:View.GONE);
            draft.setHint(writing?"在这里输入正文":"粘贴 MJA1. 开头的密文");
            submit.setText(writing?"加密并复制":"解密私信");
        };
        View.OnClickListener switchTab=v -> {
            if ((v==write)==writing) return;
            String saved=draft.getText().toString();
            draft.setText(incoming[0]);
            incoming[0]=saved;
            writing=!writing;
            update.run();
        };
        write.setOnClickListener(switchTab);
        read.setOnClickListener(switchTab);
        update.run();
        text(body,"此处使用当前键盘。私密输入请在密笺键盘的「密信」模式内完成。",13,muted);
        gap(body,14);
        text(body,"名片与联系人",18,ink).setTypeface(null,1);
        LinearLayout friends=group(body,true,0);
        button(friends,"我的名片",false,this::mine);
        gap(friends,10);
        button(friends,"添加联系人",false,this::add);
        gap(body,18);
        text(body,"输入法",18,ink).setTypeface(null,1);
        LinearLayout setup=card();
        button(setup,"键盘设置",false,this::settings);
        gap(setup,8);
        LinearLayout actions=group(setup,true,0);
        button(actions,"启用键盘",false,()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        gap(actions,8);
        button(actions,"切换键盘",false,()->getSystemService(InputMethodManager.class).showInputMethodPicker());
        gap(body,12);
        LinearLayout version=group(body,true,0);
        String current;
        try { current=getPackageManager().getPackageInfo(getPackageName(),0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { current="未知"; }
        text(version,"当前版本  "+current,14,muted);
        button(version,"检查更新",false,this::checkUpdates);
    }
    private void checkUpdates() {
        String url="https://github.com/ByteZenith-cpu/MiJian-Mobile/releases/latest";
        try { startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url))); }
        catch (ActivityNotFoundException error) {
            new AlertDialog.Builder(this).setTitle("未找到浏览器").setMessage(url)
                .setPositiveButton("复制地址",(d,i)->copy(url)).setNegativeButton("关闭",null).show();
        }
    }
    @Override protected void onResume() {
        super.onResume();
        if (identity!=null) showSelected();
    }
    private void showSelected() {
        String name=identity.name(identity.selected());
        recipient.setText("收件人    "+(name.isEmpty()?"选择联系人":name)+"  ▾");
    }
    private void select() {
        java.util.List<String> cards=identity.contacts();
        if (cards.isEmpty()) { add(); return; }
        String[] names=new String[cards.size()];
        for(int i=0;i<names.length;i++) names[i]=identity.name(cards.get(i));
        new AlertDialog.Builder(this).setTitle("选择收件人").setItems(names,(d,i)->{
            identity.select(cards.get(i));
            showSelected();
        }).show();
    }
    private void mine() {
        try {
            String card=identity.mail.mine();
            new AlertDialog.Builder(this).setTitle("我的名片").setMessage("本机安全码\n"+Mail.fingerprint(card)+
                "\n\n名片可以公开发送。卸载或清空数据会丢失本机私钥。")
                .setPositiveButton("复制名片",(d,i)->copy(card)).setNegativeButton("关闭",null).show();
        } catch(Exception e) { tip("无法读取名片"); }
    }
    private void add() {
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(1);
        form.setPadding(dp(20),0,dp(20),0);
        EditText name=new EditText(this),key=new EditText(this);
        name.setHint("备注名");
        key.setHint("粘贴 MJC1. 名片或公钥");
        form.addView(name);
        form.addView(key);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("添加联系人").setView(form)
            .setNegativeButton("取消",null).setPositiveButton("核对安全码",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            try {
                String alias=name.getText().toString().trim();
                String peer=Mail.card(Mail.parse(key.getText().toString().trim()));
                new AlertDialog.Builder(this).setTitle("核对 "+alias+" 的安全码").setMessage(Mail.fingerprint(peer))
                    .setNegativeButton("返回",null).setPositiveButton("保存",(d,i)->{
                        try { identity.save(alias,peer); showSelected(); dialog.dismiss(); }
                        catch(Exception error) { name.setError("请输入未重复的备注，最多 20 字"); }
                    }).show();
            } catch(Exception e) { key.setError("请检查对方名片"); }
        });
    }
    private void submit() {
        String text=draft.getText().toString();
        try {
            if (writing) {
                String peer=identity.selected();
                if (peer.isEmpty()) { select(); return; }
                new AlertDialog.Builder(this).setTitle("加密给 "+identity.name(peer)).setMessage(Mail.fingerprint(peer))
                    .setNegativeButton("取消",null).setPositiveButton("加密",(d,i)->{
                        try { copy(identity.mail.send(text,peer)); draft.setText(""); }
                        catch(Exception error) { tip("请检查正文和收件人，最多 2986 字节"); }
                    }).show();
            } else {
                String[] result=identity.mail.read(text.trim());
                String sender=identity.name(result[0]);
                new AlertDialog.Builder(this).setTitle(sender.isEmpty()?"未保存的发件人":sender)
                    .setMessage(Mail.fingerprint(result[0])+"\n\n"+result[1]).setPositiveButton("关闭",null).show();
            }
        } catch(Exception error) { tip("请检查密文是否完整且发给本机"); }
    }
    private void spacing() {
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(12),dp(20),0);
        TextView label=new TextView(this);
        box.addView(label);
        SeekBar slider=new SeekBar(this);
        slider.setMax(64);
        box.addView(slider,-1,dp(48));
        TextView sample=new TextView(this);
        sample.setText("123      中          空格          回车");
        sample.setGravity(Gravity.CENTER);
        sample.setTextColor(0xff902148);
        sample.setBackgroundColor(0xffffdce4);
        box.addView(sample,-1,dp(44));
        View space=new View(this);
        box.addView(space,-1,0);
        View bar=new View(this);
        bar.setBackgroundColor(0xff888888);
        box.addView(bar,new LinearLayout.LayoutParams(dp(112),dp(4)) {{ gravity=Gravity.CENTER_HORIZONTAL; }});
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
            public void onProgressChanged(SeekBar s,int value,boolean user) {
                label.setText("自动适配导航栏 · 额外留白 "+value+" dp");
                space.getLayoutParams().height=dp(value+6);
                space.requestLayout();
            }
        });
        slider.setProgress(1);
        slider.setProgress(prefs.getInt("bottom",0));
        new AlertDialog.Builder(this).setTitle("键盘底部留白预览").setView(box)
            .setPositiveButton("保存",(d,i)->prefs.edit().putInt("bottom",slider.getProgress()).apply())
            .setNeutralButton("恢复默认",(d,i)->prefs.edit().remove("bottom").apply())
            .setNegativeButton("取消",null).show();
    }
    private void settings() {
        String[] themes={"默认（蓝色 / 浅粉）","黑色","白色","灰色"};
        String[] options={"拼音方案 · "+Pinyin.layouts[prefs.getInt("layout",0)],"模糊音 · 平翘舌、鼻音、n/l、f/h",
            "智能拼写 · 简拼混输与纠错","通讯录姓名联想","普通输入记忆","清空输入记忆","离线下一词联想 · "+(prefs.getBoolean("predict",true)?"开":"关"),"键盘底部留白 · 自动 + "+prefs.getInt("bottom",0)+" dp","键盘颜色 · "+themes[prefs.getInt("theme",0)]};
        String[] keys={"","fuzzy","smart","names","learn",""};
        for(int i=1;i<=4;i++) options[i]+=(i==3?NameHints.enabled(this):prefs.getBoolean(keys[i],i==2))?"  ✓":"  关";
        new AlertDialog.Builder(this).setTitle("键盘设置").setItems(options,(d,i)->{
            if (i==0) {
                new AlertDialog.Builder(this).setTitle("拼音方案").setSingleChoiceItems(Pinyin.layouts,prefs.getInt("layout",0),(popup,n)->{
                    prefs.edit().putInt("layout",n).apply();
                    popup.dismiss();
                    prepare();
                }).show();
            } else if (i==8) {
                new AlertDialog.Builder(this).setTitle("键盘颜色").setSingleChoiceItems(themes,prefs.getInt("theme",0),(popup,n)->{
                    prefs.edit().putInt("theme",n).apply();
                    popup.dismiss();
                }).show();
            } else if (i==7) spacing();
            else if (i==6) prefs.edit().putBoolean("predict",!prefs.getBoolean("predict",true)).apply();
            else if (i==5) {
                new AlertDialog.Builder(this).setMessage("清空本机学到的词语和使用次数？").setNegativeButton("取消",null)
                    .setPositiveButton("清空",(a,b)->{ getSharedPreferences("learned",0).edit().clear().apply(); tip("已清空"); }).show();
            } else if (i==3 && !NameHints.enabled(this)) {
                new AlertDialog.Builder(this).setTitle("在候选栏提示姓名").setMessage("允许后仅在内存中匹配通讯录显示姓名，如 zs → 张三。不会上传或添加密笺联系人。")
                    .setNegativeButton("取消",null).setPositiveButton("继续",(a,b)->requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS},20)).show();
            } else if (i==4 && !prefs.getBoolean("learn",false)) {
                new AlertDialog.Builder(this).setTitle("开启普通输入记忆？").setMessage("在本机保存普通模式选过的中文短词和次数。密信和密码框不学习。关闭后可单独清空。")
                    .setNegativeButton("取消",null).setPositiveButton("开启",(a,b)->prefs.edit().putBoolean("learn",true).apply()).show();
            } else {
                prefs.edit().putBoolean(keys[i],!prefs.getBoolean(keys[i],i==2)).apply();
                if (i<=2) prepare();
                else tip("已关闭");
            }
        }).setNegativeButton("完成",null).show();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if (code==20) {
            boolean granted=results.length>0 && results[0]==0;
            prefs.edit().putBoolean("names",granted).apply();
            tip(granted?"已开启姓名联想":"未开启姓名联想");
        }
    }
}
