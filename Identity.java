package fun.mijian.ime;

import android.content.*;
import android.security.keystore.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class Identity {
    private static final String ALIAS = "mijian.identity";
    private final SharedPreferences state;
    final Mail mail;
    Identity(Context context) throws Exception {
        state = context.getSharedPreferences("identity",0);
        KeyStore keys = KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        String stored = state.getString("secret",null);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        byte[] secret;
        if (stored == null) {
            KeyGenerator generator = KeyGenerator.getInstance("AES","AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").setKeySize(256).build());
            cipher.init(Cipher.ENCRYPT_MODE,generator.generateKey());
            secret = new byte[32];
            new SecureRandom().nextBytes(secret);
            String wrapped = Base64.getEncoder().encodeToString(cipher.doFinal(secret));
            String iv = Base64.getEncoder().encodeToString(cipher.getIV());
            if (!state.edit().putString("secret",wrapped).putString("iv",iv).commit()) throw new GeneralSecurityException();
        } else {
            byte[] iv = Base64.getDecoder().decode(state.getString("iv",""));
            cipher.init(Cipher.DECRYPT_MODE,keys.getKey(ALIAS,null),new GCMParameterSpec(128,iv));
            secret = cipher.doFinal(Base64.getDecoder().decode(stored));
        }
        mail = new Mail(secret);
        Arrays.fill(secret,(byte)0);
    }
    String selected() { return state.getString("selected",""); }
    String name(String card) { return state.getString("friend."+card,""); }
    void select(String card) { state.edit().putString("selected",card).apply(); }
    List<String> contacts() {
        List<String> result = new ArrayList<>();
        for (String key : state.getAll().keySet()) if (key.startsWith("friend.")) result.add(key.substring(7));
        Collections.sort(result,Comparator.comparing(this::name));
        return result;
    }
    void save(String name, String card) throws Exception {
        if (name.isEmpty() || name.length()>20) throw new IllegalArgumentException();
        for (String other:contacts())
            if (!other.equals(card) && name(other).equals(name)) throw new IllegalArgumentException();
        state.edit().putString("friend."+card,name).putString("selected",card).apply();
    }
}
