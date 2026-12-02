package com.tnbank.mobile.core.security;

import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;

/**
 * Owns a non-exportable P-256 signing key whose private-key use requires a
 * fresh Class 3 biometric authentication. No face image or biometric template
 * is ever exposed to the application or sent to TNBANK.
 */
public final class BiometricKeyManager {
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "tnbank_transfer_biometric_v1";

    public static final class Credential {
        private final String keyId;
        private final String publicKey;

        Credential(String keyId, String publicKey) {
            this.keyId = keyId;
            this.publicKey = publicKey;
        }

        public String getKeyId() { return keyId; }
        public String getPublicKey() { return publicKey; }
    }

    public Credential ensureCredential() throws Exception {
        KeyStore store = KeyStore.getInstance(ANDROID_KEYSTORE);
        store.load(null);
        if (!store.containsAlias(KEY_ALIAS)) generateKeyPair();
        java.security.cert.Certificate certificate = store.getCertificate(KEY_ALIAS);
        if (certificate == null) {
            store.deleteEntry(KEY_ALIAS);
            generateKeyPair();
            certificate = store.getCertificate(KEY_ALIAS);
        }
        byte[] encoded = certificate.getPublicKey().getEncoded();
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(encoded);
        return new Credential(toHex(digest), Base64.encodeToString(encoded, Base64.NO_WRAP));
    }

    public Signature createSignature() throws Exception {
        KeyStore store = KeyStore.getInstance(ANDROID_KEYSTORE);
        store.load(null);
        PrivateKey privateKey = (PrivateKey) store.getKey(KEY_ALIAS, null);
        if (privateKey == null) throw new IllegalStateException("Biometric key is unavailable");
        Signature signature = Signature.getInstance("SHA256withECDSA");
        try {
            signature.initSign(privateKey);
        } catch (KeyPermanentlyInvalidatedException invalidated) {
            // Enrollment changed after this key was created. Delete it so the
            // next explicit attempt creates and registers a fresh credential.
            store.deleteEntry(KEY_ALIAS);
            throw invalidated;
        }
        return signature;
    }

    public String sign(Signature signature, String message) throws Exception {
        signature.update(message.getBytes(StandardCharsets.UTF_8));
        byte[] raw = derToP1363(signature.sign(), 32);
        return Base64.encodeToString(raw, Base64.NO_WRAP);
    }

    private void generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE);
        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(
                KEY_ALIAS, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        } else {
            // A validity duration of -1 requires biometric authentication for every use.
            builder.setUserAuthenticationValidityDurationSeconds(-1);
        }
        generator.initialize(builder.build());
        generator.generateKeyPair();
    }

    private static byte[] derToP1363(byte[] der, int componentSize) {
        if (der.length < 8 || der[0] != 0x30) throw new IllegalArgumentException("Invalid ECDSA signature");
        int[] cursor = {1};
        readLength(der, cursor);
        if (der[cursor[0]++] != 0x02) throw new IllegalArgumentException("Invalid ECDSA R value");
        int rLength = readLength(der, cursor);
        int rOffset = cursor[0]; cursor[0] += rLength;
        if (der[cursor[0]++] != 0x02) throw new IllegalArgumentException("Invalid ECDSA S value");
        int sLength = readLength(der, cursor);
        int sOffset = cursor[0];
        byte[] raw = new byte[componentSize * 2];
        copyInteger(der, rOffset, rLength, raw, 0, componentSize);
        copyInteger(der, sOffset, sLength, raw, componentSize, componentSize);
        return raw;
    }

    private static int readLength(byte[] data, int[] cursor) {
        int value = data[cursor[0]++] & 0xff;
        if ((value & 0x80) == 0) return value;
        int bytes = value & 0x7f;
        if (bytes < 1 || bytes > 2) throw new IllegalArgumentException("Invalid DER length");
        int length = 0;
        while (bytes-- > 0) length = (length << 8) | (data[cursor[0]++] & 0xff);
        return length;
    }

    private static void copyInteger(byte[] source, int offset, int length,
                                    byte[] target, int targetOffset, int size) {
        while (length > 1 && source[offset] == 0) { offset++; length--; }
        if (length > size) throw new IllegalArgumentException("ECDSA component is too large");
        System.arraycopy(source, offset, target, targetOffset + size - length, length);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder value = new StringBuilder(bytes.length * 2);
        for (byte item : bytes) value.append(String.format(java.util.Locale.US, "%02x", item & 0xff));
        return value.toString();
    }
}
