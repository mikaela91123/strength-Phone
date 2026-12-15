package com.strenthphone.net;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

public final class CryptoBox {
    public record EncryptedEnvelope(String ephemPub, String nonce, String ciphertext) {}

    public record EncryptedPhoto(byte[] encryptedBytes, String photoKeyB64, String photoNonceB64) {}

    private static final SecureRandom RNG = new SecureRandom();
    private static final byte[] MSG_INFO = "strenthphone-msg-v1".getBytes(StandardCharsets.UTF_8);

    private CryptoBox() {
    }

    public static KeyPair generateEd25519() throws Exception {
        return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    public static KeyPair generateX25519() throws Exception {
        return KeyPairGenerator.getInstance("X25519").generateKeyPair();
    }

    public static PrivateKey decodeEd25519Private(String b64) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(b64);
        return KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(bytes));
    }

    public static PublicKey decodeEd25519Public(String b64) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(b64);
        return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(bytes));
    }

    public static PrivateKey decodeX25519Private(String b64) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(b64);
        return KeyFactory.getInstance("X25519").generatePrivate(new PKCS8EncodedKeySpec(bytes));
    }

    public static PublicKey decodeX25519Public(String b64) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(b64);
        return KeyFactory.getInstance("X25519").generatePublic(new X509EncodedKeySpec(bytes));
    }

    public static String signEd25519(PrivateKey priv, String message) throws Exception {
        Signature sig = Signature.getInstance("Ed25519");
        sig.initSign(priv);
        sig.update(message.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(sig.sign());
    }

    public static EncryptedEnvelope encryptMessage(
            String fromUuid,
            String toUuid,
            String recipientX25519PubB64,
            String plaintextJson
    ) throws Exception {
        KeyPair ephem = generateX25519();
        PublicKey recipientPub = decodeX25519Public(recipientX25519PubB64);
        byte[] shared = deriveX25519Shared(ephem.getPrivate(), recipientPub);
        byte[] aesKey = hkdfSha256(shared, MSG_INFO);

        byte[] nonce = new byte[12];
        RNG.nextBytes(nonce);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD((fromUuid + ":" + toUuid).getBytes(StandardCharsets.UTF_8));
        byte[] ct = cipher.doFinal(plaintextJson.getBytes(StandardCharsets.UTF_8));

        Arrays.fill(shared, (byte) 0);
        Arrays.fill(aesKey, (byte) 0);

        return new EncryptedEnvelope(
                Base64.getEncoder().encodeToString(ephem.getPublic().getEncoded()),
                Base64.getEncoder().encodeToString(nonce),
                Base64.getEncoder().encodeToString(ct)
        );
    }

    public static String decryptMessage(
            PrivateKey ownX25519Priv,
            String fromUuid,
            String toUuid,
            String ephemPubB64,
            String nonceB64,
            String ciphertextB64
    ) throws Exception {
        PublicKey ephemPub = decodeX25519Public(ephemPubB64);
        byte[] shared = deriveX25519Shared(ownX25519Priv, ephemPub);
        byte[] aesKey = hkdfSha256(shared, MSG_INFO);

        byte[] nonce = Base64.getDecoder().decode(nonceB64);
        byte[] ct = Base64.getDecoder().decode(ciphertextB64);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD((fromUuid + ":" + toUuid).getBytes(StandardCharsets.UTF_8));
        byte[] pt = cipher.doFinal(ct);

        Arrays.fill(shared, (byte) 0);
        Arrays.fill(aesKey, (byte) 0);
        return new String(pt, StandardCharsets.UTF_8);
    }

    public static EncryptedPhoto encryptPhoto(byte[] plainBytes) throws Exception {
        byte[] key = new byte[32];
        byte[] nonce = new byte[12];
        RNG.nextBytes(key);
        RNG.nextBytes(nonce);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        byte[] ct = cipher.doFinal(plainBytes);

        String keyB64 = Base64.getEncoder().encodeToString(key);
        String nonceB64 = Base64.getEncoder().encodeToString(nonce);
        Arrays.fill(key, (byte) 0);
        return new EncryptedPhoto(ct, keyB64, nonceB64);
    }

    public static byte[] decryptPhoto(byte[] encryptedBytes, String keyB64, String nonceB64) throws Exception {
        byte[] key = Base64.getDecoder().decode(keyB64);
        byte[] nonce = Base64.getDecoder().decode(nonceB64);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            return cipher.doFinal(encryptedBytes);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    static byte[] deriveX25519Shared(PrivateKey priv, PublicKey pub) throws Exception {
        KeyAgreement ka = KeyAgreement.getInstance("X25519");
        ka.init(priv);
        ka.doPhase(pub, true);
        return ka.generateSecret();
    }

    static byte[] hkdfSha256(byte[] ikm, byte[] info) throws Exception {
        Mac extract = Mac.getInstance("HmacSHA256");
        extract.init(new SecretKeySpec(new byte[32], "HmacSHA256"));
        byte[] prk = extract.doFinal(ikm);

        Mac expand = Mac.getInstance("HmacSHA256");
        expand.init(new SecretKeySpec(prk, "HmacSHA256"));
        expand.update(info);
        expand.update((byte) 1);
        byte[] okm = expand.doFinal();
        Arrays.fill(prk, (byte) 0);
        return okm;
    }
}
