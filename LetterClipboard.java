package fun.mijian.ime;

import android.content.*;
import android.os.PersistableBundle;

final class LetterClipboard {
    static void copy(Context c,String body) {
        ClipData data=ClipData.newPlainText("密笺正文",body);
        PersistableBundle flags=new PersistableBundle();
        flags.putBoolean("android.content.extra.IS_SENSITIVE",true);
        data.getDescription().setExtras(flags);
        c.getSystemService(ClipboardManager.class).setPrimaryClip(data);
    }
    static String token(ClipboardManager manager) {
        ClipData clip=manager.getPrimaryClip();
        if (clip==null || clip.getItemCount()==0) return null;
        CharSequence value=clip.getItemAt(0).getText();
        if (value==null || value.length()>4128) return null;
        String text=value.toString().trim();
        return text.startsWith("MJA1.") && text.length()<=4096 ? text : null;
    }
}
