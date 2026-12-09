package ir.personal.shecan;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import ir.personal.shecan.core.Endpoint;

/** The credential is encrypted at rest using an app-private Android Keystore AES key.
 * Background use is allowed after the first post-boot unlock, without prompting each time. */
final class Vault {
    private static final String ALIAS="personal_shecan_url_v1";
    private Vault() {}
    private static SecretKey key(boolean create) throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey)ks.getKey(ALIAS,null);
        if (!create) throw new IllegalStateException("Credential key unavailable");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).setUserAuthenticationRequired(false).build());
        return g.generateKey();
    }
    static synchronized void save(Context c, String raw) throws Exception {
        String url=Endpoint.normalize(raw);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] ciphertext=cipher.doFinal(url.getBytes(StandardCharsets.UTF_8));
        String stored=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"
                +Base64.encodeToString(ciphertext,Base64.NO_WRAP);
        if (!Store.prefs(c).edit().putString("encrypted_url_v1",stored).commit())
            throw new IllegalStateException("Could not save credential");
    }
    static synchronized String load(Context c) throws Exception {
        String stored=Store.prefs(c).getString("encrypted_url_v1",null);
        if (stored==null || stored.length()>16384) throw new IllegalStateException("Credential missing");
        String[] parts=stored.split(":",-1);
        if(parts.length!=2) throw new IllegalStateException("Credential malformed");
        byte[] iv=Base64.decode(parts[0],Base64.NO_WRAP);
        if(iv.length!=12) throw new IllegalStateException("Credential malformed");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,iv));
        byte[] clear=cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP));
        try { return Endpoint.normalize(new String(clear,StandardCharsets.UTF_8)); }
        finally { java.util.Arrays.fill(clear,(byte)0); }
    }
    static synchronized void clear(Context c) throws Exception {
        if (!Store.prefs(c).edit().remove("encrypted_url_v1").remove("last_success_wall").commit())
            throw new IllegalStateException("Could not clear credential");
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null); ks.deleteEntry(ALIAS);
        // Request cooldown intentionally survives credential removal.
    }
}
