package com.strenthphone.net;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicLong;

final class CallPackets {
    private static final ThreadLocal<Cipher> GCM_CIPHER = ThreadLocal.withInitial(() -> {
        try {
            return Cipher.getInstance("AES/GCM/NoPadding");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    });

    private final SecretKeySpec sendKey;
    private final SecretKeySpec receiveKey;
    private final AtomicLong sequence = new AtomicLong();
    private final long[] seen = new long[512];
    private final Object replayLock = new Object();
    private long highest;

    CallPackets(byte[] sendKey, byte[] receiveKey) {
        this.sendKey = new SecretKeySpec(sendKey, "AES");
        this.receiveKey = new SecretKeySpec(receiveKey, "AES");
    }

    byte[] seal(byte[] plain) throws Exception {
        long seq = sequence.incrementAndGet();
        Cipher cipher = initCipher(Cipher.ENCRYPT_MODE, sendKey, seq);
        byte[] encrypted = cipher.doFinal(plain);
        return ByteBuffer.allocate(8 + encrypted.length).putLong(seq).put(encrypted).array();
    }

    byte[] open(byte[] packet) throws Exception {
        if (packet.length < 25 || packet.length > 1400) {
            return null;
        }
        long seq = ByteBuffer.wrap(packet).getLong();
        synchronized (replayLock) {
            if (seq <= 0 || seq <= highest - seen.length) {
                return null;
            }
            int index = (int) (seq % seen.length);
            if (seen[index] == seq) {
                return null;
            }
        }
        Cipher cipher = initCipher(Cipher.DECRYPT_MODE, receiveKey, seq);
        byte[] plain = cipher.doFinal(packet, 8, packet.length - 8);
        synchronized (replayLock) {
            int index = (int) (seq % seen.length);
            if (seen[index] == seq) {
                return null;
            }
            seen[index] = seq;
            if (seq > highest) {
                highest = seq;
            }
        }
        return plain;
    }

    private static Cipher initCipher(int mode, SecretKeySpec key, long seq) throws Exception {
        Cipher cipher = GCM_CIPHER.get();
        byte[] iv = new byte[12];
        iv[3] = 1;
        for (int i = 0; i < 8; i++) {
            iv[4 + i] = (byte) (seq >>> (56 - i * 8));
        }
        cipher.init(mode, key, new GCMParameterSpec(128, iv));
        return cipher;
    }
}
