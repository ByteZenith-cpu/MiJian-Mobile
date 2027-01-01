package fun.mijian.ime;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;

import fun.mijian.ime.voice.ModelManifest;
import fun.mijian.ime.voice.ModelStore;
import fun.mijian.ime.voice.VoiceCodes;

/**
 * Local-only model management. Uses the same ACTION_OPEN_DOCUMENT pattern as DictionaryActivity.
 * No downloader, no storage permission, no persisted URI grant. Import, delete and recognition
 * share the process-wide ModelStore guard.
 */
public final class VoiceModelActivity extends Activity {
    private static final int PICK = 41;

    private ModelStore store;
    private TextView status;
    private volatile boolean cancelled;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private void tip(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private TextView label(String text, int size, int color) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setPadding(dp(4), dp(8), dp(4), dp(8));
        return v;
    }

    private TextView action(LinearLayout row, String title, Runnable task) {
        TextView v = label(title, 16, 0xff214db3);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(46));
        v.setBackgroundColor(0xffe1eafe);
        v.setOnClickListener(x -> task.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(v, lp);
        return v;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        store = ModelStore.shared(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xfff5f7fc);
        page.setOnApplyWindowInsetsListener((v, i) -> {
            v.setPadding(dp(16) + i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop() + dp(6),
                    dp(16) + i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
            return i;
        });
        setContentView(page);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("‹ 返回", 16, 0xff2451ba);
        back.setOnClickListener(v -> finish());
        header.addView(back);
        TextView title = label("离线语音模型", 22, 0xff182642);
        title.setTypeface(null, 1);
        header.addView(title);
        page.addView(header);

        status = label("", 15, 0xff284a9d);
        page.addView(status, -1, -2);
        page.addView(label("支持小号中文流式模型（约 26 MiB）和大号中文流式模型（约 155 MiB）。",
                14, 0xff182642));
        page.addView(label("引擎：sherpa-onnx " + ModelManifest.ENGINE_VERSION
                + " · ARM64 · CPU · 本地流式", 13, 0xff526281));
        page.addView(label("ZIP 只能含 " + ModelManifest.FILE_MODEL + "、" + ModelManifest.FILE_TOKENS
                + "、" + ModelManifest.FILE_ID + "，无子目录，上限 "
                + (ModelManifest.MAX_ARCHIVE / 1024 / 1024) + " MiB。"
                + "按模型 ID 对应的 APK 内置 SHA-256 校验，飞行模式可导入。", 14, 0xff526281));
        page.addView(label("导入会替换当前模型；取消、校验失败或空间不足时保留上一个可用模型。", 13, 0xff526281));

        LinearLayout tools = new LinearLayout(this);
        page.addView(tools, -1, -2);
        action(tools, "导入本地 ZIP", () -> pick());
        action(tools, "删除模型", () -> remove());
        refresh();
    }

    private void refresh() {
        ModelStore.ModelFiles files = store.ready();
        status.setText(files == null
                ? "安装状态：未安装（键盘可正常使用，长按空格会提示导入）"
                : "安装状态：" + (files.id.equals(ModelManifest.SMALL_ID) ? "小号模型" : "大号模型")
                        + " · " + store.statusShort());
    }

    private void pick() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        try { startActivityForResult(intent, PICK); }
        catch (android.content.ActivityNotFoundException missing) { tip("系统未提供文件选择器"); }
    }

    private void remove() {
        if (!store.tryAcquire()) { tip("语音或导入正在进行，请稍后再试"); return; }
        boolean ok;
        try { ok = store.deleteModel(); }
        finally { store.release(); }
        refresh();
        tip(ok ? "模型已删除，键盘仍可手动输入" : "删除失败，请稍后再试");
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (!store.tryAcquire()) { tip("语音或导入正在进行，请稍后再试"); return; }
        new Thread(() -> {
            int code;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new java.io.IOException("no stream");
                code = store.install(in, () -> cancelled || isFinishing() || isDestroyed());
            } catch (Exception failed) {
                code = VoiceCodes.STORAGE_FAILED;
            } finally {
                store.release();
            }
            int resultCode = code;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refresh();
                tip(resultCode == VoiceCodes.OK ? "模型已安装，回到键盘长按空格说话"
                        : message(resultCode));
            });
        }, "mijian-voice-import").start();
    }

    private String message(int code) {
        switch (code) {
            case VoiceCodes.MODEL_INVALID: return "模型包校验失败，旧模型已保留";
            case VoiceCodes.CANCELLED: return "导入已取消，旧模型已保留";
            case VoiceCodes.STORAGE_FAILED: return "空间不足或读取失败，旧模型已保留";
            case VoiceCodes.BUSY: return "有操作正在进行，请稍后再试";
            default: return "导入失败，旧模型已保留";
        }
    }

    @Override protected void onDestroy() {
        cancelled = true;
        super.onDestroy();
    }
}
