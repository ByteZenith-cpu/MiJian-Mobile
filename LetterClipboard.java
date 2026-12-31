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
    private final long stamp;
    private final String raw;
    private final boolean single;
    private final int count;
    final String text;

    private LetterClipboard(ClipData clip) {
        count=clip==null ? 0 : clip.getItemCount();
        stamp=count==0 ? -1 : clip.getDescription().getTimestamp();
        CharSequence value=count==0 ? null : clip.getItemAt(0).getText();
        single=count==1 && clip.getItemAt(0).getUri()==null && clip.getItemAt(0).getIntent()==null;
        raw=value==null ? null : value.toString();
        text=count==0 ? "" : raw==null ? "非文本" : raw.trim();
    }
    static LetterClipboard snapshot(ClipboardManager manager) {
        return new LetterClipboard(manager.getPrimaryClip());
    }
    private static long seenStamp=-1;
    private static byte[] seenDigest;
    private byte[] digest() throws java.security.NoSuchAlgorithmException {
        return java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    boolean seen() throws java.security.NoSuchAlgorithmException {
        return stamp==seenStamp && java.util.Arrays.equals(seenDigest,digest());
    }
    void processed(ClipboardManager manager,boolean automatic) throws java.security.NoSuchAlgorithmException {
        seenDigest=digest();
        seenStamp=stamp;
        if (!automatic || !single) return;
        try {
            LetterClipboard now=snapshot(manager);
            if (!now.single || !LetterCheck.same(stamp,raw,now.stamp,now.raw,now.count)) return;
            ClipDescription latest=manager.getPrimaryClipDescription();
            if (latest!=null && latest.getTimestamp()==stamp) manager.clearPrimaryClip();
        } catch (RuntimeException denied) {
            // Keep the successful read even if the system refuses clipboard access.
        }
    }
}
