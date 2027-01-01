package fun.mijian.ime;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Toast;

/**
 * Explicitly launched, non-exported permission Activity for the IME.
 * It never starts recording: after the system dialog the user must return to the keyboard
 * and tap the voice entry again. No result is forwarded to the input method.
 */
public final class VoicePermissionActivity extends Activity {
    private static final int REQUEST = 31;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "麦克风已授权，请回到键盘再次点击语音", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        try {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQUEST);
        } catch (RuntimeException restricted) {
            Toast.makeText(this, "系统未允许申请麦克风，请手动输入", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        boolean granted = results != null && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED;
        if (granted) {
            Toast.makeText(this, "已授权，请回到键盘再次点击语音开始", Toast.LENGTH_LONG).show();
        } else {
            boolean permanent = !shouldShowRequestPermissionRationale(
                    android.Manifest.permission.RECORD_AUDIO);
            Toast.makeText(this, permanent
                    ? "麦克风权限被拒绝，请在系统设置中开启；手动输入仍可用"
                    : "未获得麦克风权限，可继续手动输入", Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
