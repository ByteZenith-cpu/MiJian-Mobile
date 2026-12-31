package fun.mijian.ime;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import android.view.inputmethod.InputMethodManager;
import android.content.Intent;
import android.provider.Settings;
import android.content.ClipboardManager;
import android.content.ClipData;

public class Demo extends Activity {
    private LinearLayout body;
    private void label(String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(0xff172447);
        body.addView(view);
    }
    private void action(String name, Runnable click) {
        Button button = new Button(this);
        button.setText(name);
        button.setOnClickListener(v -> click.run());
        body.addView(button);
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int gap = (int)(24*getResources().getDisplayMetrics().density);
        body.setPadding(gap,gap*3,gap,gap*2);
        scroll.addView(body);
        setContentView(scroll);
        label("密笺输入法",30);
        label("离线全拼   /   1.0.0\n",15);
        label("默认密信模式 · 先交换名片，再选联系人写信。切到普通模式会直接输入明文。\n",16);
        try {
            Identity identity = new Identity(this);
            String card = identity.mail.mine();
            label("我的安全码  "+Mail.fingerprint(card),14);
            action("复制我的名片 · 可公开发送", () ->
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("MJC1",card)));
            EditText name = new EditText(this);
            name.setHint("联系人备注");
            body.addView(name);
            EditText source = new EditText(this);
            source.setHint("粘贴对方 MJC1. 名片或公钥");
            body.addView(source);
            action("添加联系人", () -> {
                try {
                    String peer = Mail.card(Mail.parse(source.getText().toString().trim()));
                    String alias = name.getText().toString().trim();
                    new android.app.AlertDialog.Builder(this).setTitle("核对 "+alias+" 的安全码")
                        .setMessage(Mail.fingerprint(peer)).setNegativeButton("取消",null)
                        .setPositiveButton("保存并选中",(dialog,which) -> {
                            try {
                                identity.save(alias,peer);
                                source.setText("");
                                name.setText("");
                                Toast.makeText(this,"已选中 "+alias,Toast.LENGTH_SHORT).show();
                            } catch (Exception e) {
                                Toast.makeText(this,"请输入未重复的备注，最多 20 字",Toast.LENGTH_SHORT).show();
                            }
                        }).show();
                } catch (Exception e) { Toast.makeText(this,"请检查对方名片",Toast.LENGTH_SHORT).show(); }
            });
            label("本机密钥仅保存在此设备，卸载或清除数据后将无法再读旧信。",13);
        } catch (Exception e) { label("本机密钥无法打开",16); return; }
        action("启用密笺输入法", () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        action("切换输入法", () -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        EditText edit = new EditText(this);
        edit.setHint("试打区 · 输入正文或粘贴密文");
        edit.setMinLines(2);
        edit.setSaveEnabled(false);
        body.addView(edit);
        label("下方按钮使用当前系统输入法。写私信建议在密笺键盘内完成。",13);
        action("加密试打区内容并复制", () -> {
            try {
                Identity local = new Identity(this);
                String peer = local.selected();
                if (peer.isEmpty()) {
                    Toast.makeText(this,"请先添加联系人",Toast.LENGTH_SHORT).show();
                    return;
                }
                String text = edit.getText().toString();
                new android.app.AlertDialog.Builder(this).setTitle("加密给 "+local.name(peer))
                    .setMessage(Mail.fingerprint(peer)).setNegativeButton("取消",null)
                    .setPositiveButton("加密",(dialog,which) -> {
                        try {
                            String token = local.mail.send(text,peer);
                            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("MJA1",token));
                            edit.setText(token);
                            Toast.makeText(this,"密文已复制",Toast.LENGTH_SHORT).show();
                        } catch (Exception e) { Toast.makeText(this,"检查正文和收件人，最多 2986 字节",Toast.LENGTH_SHORT).show(); }
                    }).show();
            } catch (Exception e) { Toast.makeText(this,"无法打开密钥",Toast.LENGTH_SHORT).show(); }
        });
        action("解密试打区私信", () -> {
            try {
                Identity local = new Identity(this);
                String[] result = local.mail.read(edit.getText().toString().trim());
                String alias = local.name(result[0]);
                new android.app.AlertDialog.Builder(this).setTitle(alias.isEmpty() ? "未保存的发件人" : alias)
                    .setMessage(Mail.fingerprint(result[0])+"\n\n"+result[1]).setPositiveButton("关闭",null).show();
            } catch (Exception e) { Toast.makeText(this,"请粘贴发给本机的完整私信",Toast.LENGTH_SHORT).show(); }
        });
        TextView status = new TextView(this);
        status.setText("首次准备离线词库，请稍候…");
        body.addView(status);
        Pinyin.prepare(this, ok -> {
            if (isDestroyed()) return;
            status.setText(ok ? "离线词库已就绪" : "词库加载失败");
        });
        label("打字时点「密信 ▾」可切换普通输入。复制对方密文后，在键盘上点「读信」。切换输入框会清空草稿。",14);
    }
}
