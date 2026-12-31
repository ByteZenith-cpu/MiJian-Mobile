package fun.mijian.ime;

import android.app.*;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class DictionaryActivity extends Activity {
    private CustomWords words;
    private EditText search;
    private TextView count;
    private ArrayAdapter<String> adapter;
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private void tip(String msg) { Toast.makeText(this,msg,Toast.LENGTH_LONG).show(); }
    private TextView label(String title,int size,int color) {
        TextView v=new TextView(this);
        v.setText(title); v.setTextSize(size); v.setTextColor(color);
        v.setPadding(dp(5),dp(10),dp(5),dp(10));
        return v;
    }
    private void action(LinearLayout row,String title,Runnable task,boolean primary) {
        TextView v=label(title,16,primary ? -1 : 0xff214db3);
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(primary ? 0xff305fce : 0xffe1eafe);
        bg.setCornerRadius(dp(12));
        v.setBackground(bg);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(46));
        v.setOnClickListener(x->task.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(dp(3),0,dp(3),0);
        row.addView(v,lp);
    }
    private EditText field(String hint) {
        EditText v=new EditText(this);
        v.setHint(hint); v.setSingleLine();
        v.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        return v;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        words=CustomWords.parse(getSharedPreferences("custom_words",0).getString("tsv",""));
        LinearLayout page=new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xfff5f7fc);
        page.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(16)+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop()+dp(6),
                    dp(16)+i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        setContentView(page);
        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back=label("‹ 返回",16,0xff2451ba);
        back.setOnClickListener(v->finish());
        header.addView(back);
        TextView title=label("自定义词库",22,0xff182642);
        title.setTypeface(null,1);
        header.addView(title);
        page.addView(header);
        search=field("搜索编码或词条");
        page.addView(search,-1,-2);
        LinearLayout tools=new LinearLayout(this);
        page.addView(tools,-1,-2);
        action(tools,"＋ 添加",()->edit(null),true);
        action(tools,"导入",()->pick(null),false);
        action(tools,"导出",()->{
            if (words.size()==0) { tip("词库为空"); return; }
            new AlertDialog.Builder(this).setTitle("导出明文词库，请妥善保管")
                .setItems(new String[]{"UTF-8 TSV","UTF-8 TXT"},(d,i)->pick(i==0?"tsv":"txt")).show();
        },false);
        page.addView(label("每行一个编码和词条，用空格或制表符分隔。\n例如  zxy  张小艺    ·    点词条编辑或删除",14,0xff526281));
        count=label("",14,0xff284a9d);
        page.addView(count);
        ListView list=new ListView(this);
        list.setBackgroundColor(-1);
        adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_2,android.R.id.text1) {
            @Override public View getView(int i,View old,ViewGroup parent) {
                View row=super.getView(i,old,parent);
                String[] fields=getItem(i).split("\t",2);
                ((TextView)row.findViewById(android.R.id.text1)).setText(fields[1]);
                ((TextView)row.findViewById(android.R.id.text2)).setText(fields[0]);
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p,v,i,id)->edit(adapter.getItem(i)));
        page.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int b,int c) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) {}
            public void afterTextChanged(Editable e) { refresh(); }
        });
        refresh();
    }
    private void refresh() {
        List<String> matches=words.search(search.getText().toString());
        adapter.clear(); adapter.addAll(matches);
        count.setText("显示 "+matches.size()+" 条    /    共 "+words.size()+" 条");
    }
    private void save(CustomWords next) {
        getSharedPreferences("custom_words",0).edit().putString("tsv",next.text()).apply();
        words=next;
        refresh();
    }
    private void edit(String old) {
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20),dp(8),dp(20),0);
        EditText code=field("编码，例如 zxy"), word=field("词条，例如 张小艺");
        code.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        code.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        form.addView(code); form.addView(word);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setView(form).setNegativeButton("取消",null)
            .setTitle(old==null?"添加词条":"编辑词条").setPositiveButton("保存",null);
        if (old!=null) {
            String[] fields=old.split("\t",2);
            code.setText(fields[0]); word.setText(fields[1]);
            builder.setNeutralButton("删除",(d,i)->new AlertDialog.Builder(this).setMessage("删除这个词条？")
                .setNegativeButton("取消",null).setPositiveButton("删除",(a,b)->save(words.change(old,null))).show());
        }
        AlertDialog dialog=builder.create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                save(words.change(old,CustomWords.entry(code.getText().toString(),word.getText().toString())));
                search.setText("");
                dialog.dismiss();
            } catch (IllegalArgumentException invalid) { tip(invalid.getMessage()); }
        });
    }
    private void pick(String extension) {
        boolean importing=extension==null;
        Intent intent=new Intent(importing?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(importing?"*/*":extension.equals("tsv")?"text/tab-separated-values":"text/plain");
        if (!importing) intent.putExtra(Intent.EXTRA_TITLE,"密笺词库."+extension);
        try { startActivityForResult(intent,importing?1:2); }
        catch(ActivityNotFoundException missing) { tip("系统未提供文件选择器"); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri uri=data.getData();
        CustomWords snapshot=words;
        new Thread(()->{
            try {
                if (request==1) {
                    CustomWords incoming;
                    try (InputStream in=getContentResolver().openInputStream(uri)) {
                        incoming=CustomWords.read(in);
                    }
                    runOnUiThread(()->{
                        if (isFinishing() || isDestroyed()) return;
                        try {
                            CustomWords merged=words.merge(incoming);
                            int added=merged.size()-words.size();
                            save(merged);
                            search.setText("");
                            tip("新增 "+added+" 条，重复项已合并");
                        } catch (IllegalArgumentException invalid) { tip(invalid.getMessage()); }
                    });
                } else if (request==2) {
                    try (OutputStream out=getContentResolver().openOutputStream(uri,"wt")) {
                        out.write(snapshot.text().getBytes(StandardCharsets.UTF_8));
                    }
                    runOnUiThread(()->tip("已导出 "+snapshot.size()+" 条"));
                }
            } catch (IllegalArgumentException invalid) {
                runOnUiThread(()->tip("请检查词库格式、编码和条数"));
            } catch (Exception error) {
                runOnUiThread(()->tip(request==1?"导入失败，请选择 UTF-8 TXT 或 TSV 文件":"导出失败，请检查文件权限"));
            }
        }).start();
    }
}
