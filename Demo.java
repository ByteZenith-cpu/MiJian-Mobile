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
    private String replyCard;
    private Button writeTab;
    private Runnable refreshSettings;
    private final String[] incoming={""};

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
        writeTab=write;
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
        if (refreshSettings!=null) refreshSettings.run();
    }
    private void showSelected() {
        String name=identity.name(replyCard==null ? identity.selected() : replyCard);
        if (name.isEmpty() && replyCard!=null) name="未保存的发件人";
        recipient.setText("收件人    "+(name.isEmpty()?"选择联系人":name)+"  ▾");
    }
    private void select() {
        java.util.List<String> cards=identity.contacts();
        if (cards.isEmpty()) { add(); return; }
        String[] names=new String[cards.size()];
        for(int i=0;i<names.length;i++) names[i]=identity.name(cards.get(i));
        new AlertDialog.Builder(this).setTitle("选择收件人").setItems(names,(d,i)->{
            replyCard=null;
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
                        try { identity.save(alias,peer); replyCard=null; showSelected(); dialog.dismiss(); }
                        catch(Exception error) { name.setError("请输入未重复的备注，最多 20 字"); }
                    }).show();
            } catch(Exception e) { key.setError("请检查对方名片"); }
        });
    }
    private void submit() {
        String text=draft.getText().toString();
        try {
            if (writing) {
                String peer=replyCard==null ? identity.selected() : replyCard;
                if (peer.isEmpty()) { select(); return; }
                new AlertDialog.Builder(this).setTitle("加密给 "+(identity.name(peer).isEmpty()?"未保存的发件人":identity.name(peer))).setMessage(Mail.fingerprint(peer))
                    .setNegativeButton("取消",null).setPositiveButton("加密",(d,i)->{
                        try { copy(identity.mail.send(text,peer)); draft.setText(""); replyCard=null; showSelected(); }
                        catch(Exception error) { tip("请检查正文和收件人，最多 2986 字节"); }
                    }).show();
            } else {
                String error=LetterCheck.error(text.trim());
                if (error!=null) { tip(error); return; }
                String[] result=identity.mail.read(text.trim());
                String sender=identity.name(result[0]);
                String label=sender.isEmpty()?"未保存":sender;
                ScrollView scroll=new ScrollView(this);
                TextView letter=new TextView(this);
                letter.setTextSize(17);
                letter.setLineSpacing(dp(5),1);
                letter.setPadding(dp(22),dp(12),dp(22),dp(18));
                letter.setTextColor(ink);
                letter.setBackgroundColor(surface);
                letter.setSaveEnabled(false);
                letter.setText(Mail.fingerprint(result[0])+"\n\n"+result[1]);
                scroll.addView(letter);
                AlertDialog reader=new AlertDialog.Builder(this).setTitle(label).setView(scroll)
                    .setNegativeButton("关闭",null).setNeutralButton("复制",null)
                    .setPositiveButton("回复 "+label,null).create();
                reader.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
                reader.show();
                reader.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(v->{
                    try { LetterClipboard.copy(this,result[1]); tip("已复制正文"); }
                    catch(RuntimeException e) { tip("无法复制正文"); }
                });
                reader.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
                    if (!incoming[0].isEmpty()) { tip("请先处理写信页的草稿"); return; }
                    replyCard=result[0];
                    showSelected();
                    reader.dismiss();
                    writeTab.performClick();
                    draft.requestFocus();
                });
            }
        } catch(Exception error) { tip(LetterCheck.FAILED); }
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
    private LinearLayout section(LinearLayout page,String title) {
        gap(page,12);
        text(page,title,14,blue).setTypeface(null,1);
        LinearLayout box=group(page,false,6);
        box.setBackground(shape(surface,18));
        return box;
    }
    private LinearLayout option(LinearLayout box,String name,String detail) {
        LinearLayout row=group(box,true,8);
        row.setMinimumHeight(dp(54));
        row.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x224b79dd),shape(0,12),null));
        LinearLayout labels=group(row,false,0);
        labels.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        text(labels,name,16,ink).setPadding(dp(4),0,dp(4),0);
        if (detail!=null) text(labels,detail,12,muted).setPadding(dp(4),dp(3),dp(4),0);
        return row;
    }
    private void toggle(LinearLayout box,String title,String info,String key,boolean initial,java.util.List<Runnable> sync) {
        LinearLayout row=option(box,title,info);
        Switch control=new Switch(this);
        control.setClickable(false);
        control.setFocusable(false);
        control.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        control.setThumbTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{0xff366adb,0xff919bad}));
        row.addView(control);
        sync.add(()->{
            boolean on=key.equals("names") ? NameHints.enabled(this) : prefs.getBoolean(key,initial);
            control.setChecked(on);
            row.setContentDescription(title+(on?"，已开启":"，已关闭"));
        });
        row.setOnClickListener(v->{
            boolean on=!control.isChecked();
            if (on && key.equals("names")) {
                new AlertDialog.Builder(this).setTitle("在候选栏提示姓名").setMessage("仅在内存中匹配通讯录姓名，不上传或添加密笺联系人。")
                    .setNegativeButton("取消",null).setPositiveButton("继续",(a,b)->requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS},20)).show();
            } else if (on && key.equals("learn")) {
                new AlertDialog.Builder(this).setTitle("开启普通输入记忆？").setMessage("在本机明文保存普通模式选过的中文短词和次数。密信和密码框不学习。")
                    .setNegativeButton("取消",null).setPositiveButton("开启",(a,b)->prefs.edit().putBoolean(key,true).apply()).show();
            } else {
                prefs.edit().putBoolean(key,on).apply();
                if (key.equals("fuzzy") || key.equals("smart")) prepare();
            }
        });
    }
    private TextView linkRow(LinearLayout box,String name,Runnable task) {
        LinearLayout row=option(box,name,null);
        TextView value=text(row,"",14,blue);
        value.setGravity(Gravity.END);
        row.setOnClickListener(v->task.run());
        return value;
    }
    private void settings() {
        Dialog dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(shape(surface==-1 ? 0xfff2f5fb : 0xff111318,24));
        LinearLayout header=group(root,true,14);
        text(header,"键盘设置",21,ink).setTypeface(null,1);
        TextView done=new TextView(this);
        done.setText("完成");
        done.setTextSize(16);
        done.setTextColor(blue);
        done.setGravity(Gravity.CENTER);
        done.setOnClickListener(v->dialog.dismiss());
        header.addView(done,dp(64),dp(44));
        ScrollView scroll=new ScrollView(this);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout page=new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(14),0,dp(14),dp(28));
        scroll.addView(page);
        java.util.List<Runnable> sync=new java.util.ArrayList<>();
        LinearLayout look=section(page,"外观与布局");
        LinearLayout colors=group(look,true,4);
        String[] names={"默认","黑色","白色","灰色"};
        int[] shades={0xffe0eaff,0xff1b1d22,0xffffffff,0xffc9cbd0};
        for (int i=0;i<4;i++) {
            int n=i;
            TextView swatch=text(colors,names[i],14,i==1 ? -1 : 0xff17243b);
            swatch.setGravity(Gravity.CENTER);
            swatch.setMinHeight(dp(60));
            ((LinearLayout.LayoutParams)swatch.getLayoutParams()).setMargins(dp(3),0,dp(3),0);
            swatch.setOnClickListener(v->prefs.edit().putInt("theme",n).apply());
            sync.add(()->{
                boolean active=prefs.getInt("theme",0)==n;
                GradientDrawable tile=shape(shades[n],13);
                tile.setStroke(dp(active?2:1),active?0xff477df2:0x446f83ac);
                swatch.setBackground(tile);
                swatch.setText((active?"✓ ":"")+names[n]);
            });
        }
        TextView bottom=linkRow(look,"底部留白",this::spacing);
        sync.add(()->bottom.setText("自动 + "+prefs.getInt("bottom",0)+" dp  ›"));
        LinearLayout input=section(page,"拼音与候选");
        TextView layout=linkRow(input,"拼音方案",()->new AlertDialog.Builder(this).setTitle("拼音方案")
            .setSingleChoiceItems(Pinyin.layouts,prefs.getInt("layout",0),(popup,n)->{
                prefs.edit().putInt("layout",n).apply(); popup.dismiss(); prepare();
            }).show());
        sync.add(()->layout.setText(Pinyin.layouts[prefs.getInt("layout",0)]+"  ›"));
        linkRow(input,"自定义词库",()->startActivity(new Intent(this,DictionaryActivity.class))).setText("管理  ›");
        toggle(input,"智能拼写","简拼混输、补全与纠错","smart",true,sync);
        toggle(input,"模糊音","平翘舌、鼻音、n/l、f/h","fuzzy",false,sync);
        toggle(input,"下一词联想","本地提供中英文建议","predict",true,sync);
        LinearLayout privacy=section(page,"读信与隐私");
        toggle(privacy,"自动读信","键盘展开时检查剪贴板，在本机解密并显示发给你的密信","autoRead",true,sync);
        toggle(privacy,"通讯录姓名联想","仅在内存中匹配姓名","names",false,sync);
        toggle(privacy,"普通输入记忆","密信模式和密码框不学习","learn",false,sync);
        linkRow(privacy,"清空输入记忆",()->new AlertDialog.Builder(this).setMessage("清空本机学到的词语和使用次数？")
            .setNegativeButton("取消",null).setPositiveButton("清空",(a,b)->{
                getSharedPreferences("learned",0).edit().clear().apply(); tip("已清空");
            }).show()).setText("›");
        LinearLayout offline=section(page,"离线语音");
        text(offline,"APK 不含模型权重。导入本地 ZIP 并授权麦克风后，在键盘长按空格说话、松手转文字、上滑取消；全程不联网。",12,muted);
        TextView modelStatus=linkRow(offline,"语音模型管理",()->startActivity(new Intent(this,VoiceModelActivity.class)));
        sync.add(()->modelStatus.setText(fun.mijian.ime.voice.ModelStore.shared(this).statusShort()+"  ›"));
        TextView micStatus=linkRow(offline,"麦克风权限",()->startActivity(new Intent(this,VoicePermissionActivity.class)));
        sync.add(()->micStatus.setText((checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                ==android.content.pm.PackageManager.PERMISSION_GRANTED ? "已授权" : "未授权，点此开启")+"  ›"));
        SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->sync.forEach(Runnable::run);
        sync.forEach(Runnable::run);
        refreshSettings=()->sync.forEach(Runnable::run);
        prefs.registerOnSharedPreferenceChangeListener(listener);
        dialog.setOnDismissListener(d->{ prefs.unregisterOnSharedPreferenceChangeListener(listener); refreshSettings=null; });
        dialog.setContentView(root);
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setGravity(Gravity.BOTTOM);
        w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        w.setLayout(Math.min(dp(540),getResources().getDisplayMetrics().widthPixels),
                (int)(getResources().getDisplayMetrics().heightPixels*0.87f));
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
