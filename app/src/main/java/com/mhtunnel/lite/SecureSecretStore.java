package com.mhtunnel.lite;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypted storage for tunnel secrets.
 *
 * Only ciphertext and the random GCM IV are stored in SharedPreferences.
 * The AES key is generated and retained by Android Keystore.
 */
public final class SecureSecretStore {
    private static final String PREFS_NAME = "mh_tunnel_secure_secrets_v1";
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String KEY_ALIAS_PREFIX = "MHTunnelSecret_";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int IV_LENGTH_BYTES = 12;

    private SecureSecretStore() {
    }

    /**
     * Encrypts and saves a secret. The logical alias is an identifier such as
     * "profile_123_ssh_password", not the secret itself.
     */
    public static synchronized void putSecret(
            Context context, String logicalAlias, String secret)
            throws GeneralSecurityException, IOException {
        requireContext(context);
        requireAlias(logicalAlias);
        if (secret == null) {
            throw new IllegalArgumentException("Secret cannot be null.");
        }

        SecretKey key = getOrCreateSecretKey(toKeyAlias(logicalAlias));
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key);

        byte[] iv = cipher.getIV();
        if (iv == null || iv.length != IV_LENGTH_BYTES) {
            throw new GeneralSecurityException("Unexpected AES-GCM IV.");
        }

        byte[] encrypted = cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8));
        String storedValue = Base64.encodeToString(iv, Base64.NO_WRAP)
                + ":"
                + Base64.encodeToString(encrypted, Base64.NO_WRAP);

        preferences(context).edit().putString(logicalAlias, storedValue).apply();
    }

    /**
     * Returns the decrypted secret, or null when no value exists.
     */
    public static synchronized String getSecret(
            Context context, String logicalAlias)
            throws GeneralSecurityException, IOException {
        requireContext(context);
        requireAlias(logicalAlias);

        String storedValue = preferences(context).getString(logicalAlias, null);
        if (storedValue == null) {
            return null;
        }

        int separator = storedValue.indexOf(':');
        if (separator <= 0 || separator == storedValue.length() - 1) {
            throw new GeneralSecurityException("Stored secret data is invalid.");
        }

        final byte[] iv;
        final byte[] encrypted;
        try {
            iv = Base64.decode(storedValue.substring(0, separator), Base64.NO_WRAP);
            encrypted = Base64.decode(storedValue.substring(separator + 1), Base64.NO_WRAP);
        } catch (IllegalArgumentException exception) {
            throw new GeneralSecurityException("Stored secret data is invalid.", exception);
        }

        if (iv.length != IV_LENGTH_BYTES || encrypted.length < 16) {
            throw new GeneralSecurityException("Stored secret data is incomplete.");
        }

        KeyStore keyStore = loadKeyStore();
        String keyAlias = toKeyAlias(logicalAlias);
        if (!keyStore.containsAlias(keyAlias)) {
            throw new GeneralSecurityException("Encryption key is missing.");
        }

        Key key = keyStore.getKey(keyAlias, null);
        if (!(key instanceof SecretKey)) {
            throw new GeneralSecurityException("Encryption key is unavailable.");
        }

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, (SecretKey) key,
                new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] plain = cipher.doFinal(encrypted);
        return new String(plain, StandardCharsets.UTF_8);
    }

    /**
     * Deletes both the encrypted value and its Android Keystore key.
     */
    public static synchronized void deleteSecret(
            Context context, String logicalAlias)
            throws GeneralSecurityException, IOException {
        requireContext(context);
        requireAlias(logicalAlias);

        preferences(context).edit().remove(logicalAlias).apply();

        KeyStore keyStore = loadKeyStore();
        String keyAlias = toKeyAlias(logicalAlias);
        if (keyStore.containsAlias(keyAlias)) {
            keyStore.deleteEntry(keyAlias);
        }
    }

    public static synchronized boolean containsSecret(
            Context context, String logicalAlias) {
        requireContext(context);
        requireAlias(logicalAlias);
        return preferences(context).contains(logicalAlias);
    }

    private static SecretKey getOrCreateSecretKey(String keyAlias)
            throws GeneralSecurityException, IOException {
        KeyStore keyStore = loadKeyStore();
        if (keyStore.containsAlias(keyAlias)) {
            Key existing = keyStore.getKey(keyAlias, null);
            if (existing instanceof SecretKey) {
                return (SecretKey) existing;
            }
            throw new GeneralSecurityException("Existing Keystore entry is invalid.");
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }

    private static KeyStore loadKeyStore()
            throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER);
        keyStore.load(null);
        return keyStore;
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(
                PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static String toKeyAlias(String logicalAlias)
            throws GeneralSecurityException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(logicalAlias.getBytes(StandardCharsets.UTF_8));
            return KEY_ALIAS_PREFIX + Base64.encodeToString(
                    digest, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        } catch (NoSuchAlgorithmException exception) {
            throw new GeneralSecurityException("SHA-256 is unavailable.", exception);
        }
    }

    private static void requireContext(Context context) {
        if (context == null || context.getApplicationContext() == null) {
            throw new IllegalArgumentException("A valid Context is required.");
        }
    }

    private static void requireAlias(String logicalAlias) {
        if (logicalAlias == null || logicalAlias.trim().isEmpty()) {
            throw new IllegalArgumentException("Secret alias cannot be empty.");
        }
    }
}
