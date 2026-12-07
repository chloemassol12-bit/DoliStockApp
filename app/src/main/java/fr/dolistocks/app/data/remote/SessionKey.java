package fr.dolistocks.app.data.remote;

import android.content.Context;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Gère la clé de session Dolibarr. Avant Android 6, elle est conservée en
 * mémoire uniquement.
 */
public final class SessionKey {
    private static final String ALIAS = "dolistock.api";
    private static String legacySession;
    private SessionKey() {}

    private static KeyStore store() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        return store;
    }

    /**
     * Conserve la clé de session, chiffrée à partir d’Android 6.
     *
     * @param context contexte de l’application
     * @param token clé délivrée par Dolibarr
     * @throws Exception si le chiffrement ou le stockage échoue
     */
    static void save(Context context, String token) throws Exception {
        if (Build.VERSION.SDK_INT < 23) { legacySession = token; return; }
        KeyStore store = store();
        if (!store.containsAlias(ALIAS)) {
            KeyGenerator generator = KeyGenerator.getInstance("AES",
                    "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties
                    .PURPOSE_DECRYPT)
                    .setBlockModes("GCM").setEncryptionPaddings("NoPadding")
                            .build());
            generator.generateKey();
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, store.getKey(ALIAS, null));
        String value = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)
                + "."
                + Base64.encodeToString(cipher.doFinal(token
                        .getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        if (!context.getSharedPreferences("credentials", 0).edit().putString(
                "value", value).commit())
            throw new IOException("Échec du stockage de session");
    }

    /**
     * Récupère la clé de session courante.
     *
     * @param context contexte de l’application
     * @return clé à utiliser pour les requêtes authentifiées
     * @throws Exception si la session doit être renouvelée ou si le
     *     déchiffrement échoue
     */
    static String read(Context context) throws Exception {
        if (Build.VERSION.SDK_INT < 23 && legacySession != null)
                return legacySession;
        String[] parts = context.getSharedPreferences("credentials",
                0).getString("value", "").split("\\.");
        if (parts.length != 2) throw new IOException("Reconnexion requise");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, store().getKey(ALIAS, null),
                new GCMParameterSpec(128, Base64.decode(parts[0], 0)));
        return new String(cipher.doFinal(Base64.decode(parts[1], 0)),
                StandardCharsets.UTF_8);
    }

    /**
     * Efface la session locale et tente de supprimer sa clé de chiffrement.
     *
     * @param context contexte de l’application
     */
    public static void clear(Context context) {
        legacySession = null;
        context.getSharedPreferences("credentials", 0).edit().clear().apply();
        try { store().deleteEntry(ALIAS); } catch (Exception failure) {
            Log.w("DoliStock", "Clé de session indisponible");
        }
    }
}
