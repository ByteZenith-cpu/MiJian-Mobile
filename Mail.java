package fun.mijian.ime;

import java.security.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.hpke.HPKE;
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters;

final class Mail {
    private static final byte[] INFO = "MJA1.".getBytes(UTF_8);
    private static final byte[] EMPTY = new byte[0];
    private final AsymmetricCipherKeyPair pair;
    private final byte[] raw;

    Mail(byte[] secret) {
        X25519PrivateKeyParameters key = new X25519PrivateKeyParameters(secret,0);
        pair = new AsymmetricCipherKeyPair(key.generatePublicKey(), key);
        raw = key.generatePublicKey().getEncoded();
    }
    private static HPKE engine() {
        return new HPKE(HPKE.mode_auth,HPKE.kem_X25519_SHA256,HPKE.kdf_HKDF_SHA256,HPKE.aead_CHACHA20_POLY1305);
    }
    static byte[] hash(byte[] data) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(data);
    }
    static String card(byte[] key) throws Exception {
        byte[] packet = Arrays.copyOf(key,36);
        System.arraycopy(hash(key),0,packet,32,4);
        return "MJC1."+Base64.getEncoder().encodeToString(packet);
    }
    String mine() throws Exception { return card(raw); }
    static byte[] parse(String text) throws Exception {
        boolean full = text.startsWith("MJC1.");
        byte[] data = Base64.getDecoder().decode(full ? text.substring(5) : text);
        byte[] key = Arrays.copyOf(data,32);
        if (full ? !card(key).equals(text) : data.length != 32) throw new GeneralSecurityException();
        return key;
    }
    static String fingerprint(String text) throws Exception {
        byte[] digest = hash(parse(text));
        StringBuilder result = new StringBuilder();
        for (int i=0;i<16;i+=2) result.append(String.format("%02X%02X ",digest[i],digest[i+1]));
        return result.toString().trim();
    }
    String send(String text,String recipient) throws Exception {
        byte[] body = text.getBytes(UTF_8);
        if (text.trim().isEmpty() || body.length>2986) throw new IllegalArgumentException();
        HPKE hpke = engine();
        byte[][] result = hpke.seal(hpke.deserializePublicKey(parse(recipient)), INFO, EMPTY, body, null,null,pair);
        byte[] packet = Arrays.copyOf(raw,64+result[0].length);
        System.arraycopy(result[1],0,packet,32,32);
        System.arraycopy(result[0],0,packet,64,result[0].length);
        return "MJA1."+Base64.getEncoder().encodeToString(packet);
    }
    String[] read(String text) throws Exception {
        if (!text.startsWith("MJA1.") || text.length()>4096) throw new GeneralSecurityException();
        byte[] packet = Base64.getDecoder().decode(text.substring(5));
        if (packet.length<81) throw new GeneralSecurityException();
        byte[] sender = Arrays.copyOf(packet,32);
        HPKE hpke = engine();
        byte[] body = hpke.open(Arrays.copyOfRange(packet,32,64),pair,INFO,EMPTY,
            Arrays.copyOfRange(packet,64,packet.length),null,null,hpke.deserializePublicKey(sender));
        return new String[]{card(sender),new String(body,UTF_8)};
    }
}
