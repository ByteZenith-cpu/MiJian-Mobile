package fun.mijian.ime;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Explicitly launched, non-exported permission Activity for the IME.
 * It never starts recording: after the system dialog the user must return to the keyboard
 * and long-press space again. No result is forwarded to the input method.
 */
public final class VoicePermissionActivity extends Activity {
    private static final int REQUEST = 31;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private void showGuide(String message, boolean settingsButton) {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xfff6f8ff);
        page.setPadding(dp(22), dp(28), dp(22), dp(22));
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextSize(15);
        text.setTextColor(0xff182642);
        text.setLineSpacing(dp(4), 1);
        page.addView(text);
        if (settingsButton) {
            TextView open = new TextView(this);
            open.setText("打开密笺系统设置");
            open.setTextSize(16);
            open.setTextColor(0xff3158bf);
            open.setPadding(dp(12), dp(14), dp(12), dp(14));
            open.setBackgroundColor(0xffd5e0f4);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(22);
            open.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName())));
                } catch (RuntimeException ignored) {
                    Toast.makeText(this, "无法打开系统设置，请手动找到密笺输入法", Toast.LENGTH_LONG).show();
                }
                finish();
            });
            page.addView(open, lp);
        }
        TextView back = new TextView(this);
        back.setText("返回密笺");
        back.setTextSize(15);
        back.setTextColor(0xff526281);
        back.setPadding(dp(12), dp(14), dp(12), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        back.setOnClickListener(v -> finish());
        page.addView(back, lp);
        setContentView(page);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            showGuide("麦克风已授权。请回到键盘，长按空格开始说话，松手转文字，上滑取消。", false);
            return;
        }
        try {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQUEST);
        } catch (RuntimeException restricted) {
            showGuide("系统未允许弹出麦克风授权。请打开密笺系统设置手动开启麦克风权限，再回到键盘长按空格说话。", true);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        boolean granted = results != null && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED;
        if (granted) {
            showGuide("已授权麦克风。请回到键盘，长按空格开始说话，松手转文字，上滑取消。", false);
        } else {
            boolean permanent = !shouldShowRequestPermissionRationale(
                    android.Manifest.permission.RECORD_AUDIO);
            showGuide(permanent
                    ? "麦克风权限已被拒绝。请在密笺系统设置中开启「麦克风」，然后回到键盘再次长按空格说话；手动输入仍可用。"
                    : "未获得麦克风权限。可在密笺系统设置中授权，然后回到键盘再次长按空格说话；手动输入仍可用。", true);
        }
    }
}
