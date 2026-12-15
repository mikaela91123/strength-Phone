package com.strenthphone.compat;

import java.util.Arrays;

public final class SvcSpeakerBridge {
    public static final int SVC_SAMPLE_RATE = 48000;
    public static final int FRAME_SAMPLES = 960;
    private static final int RING_CAPACITY = FRAME_SAMPLES * 10;
    private static final int MAX_LATENCY_SAMPLES = FRAME_SAMPLES * 4;
    private static final float SPEAKER_GAIN = 0.75f;

    private static final Object LOCK = new Object();
    private static final short[] RING = new short[RING_CAPACITY];
    private static int readPos = 0;
    private static int writePos = 0;
    private static int available = 0;

    private static volatile boolean svcConnected = false;
    private static volatile boolean speakerEnabled = false;
    private static volatile Object activeOwner = null;

    private SvcSpeakerBridge() {
    }

    public static void setSvcConnected(boolean connected) {
        svcConnected = connected;
        if (!connected) {
            clear();
        }
    }

    public static boolean isSvcActive() {
        return svcConnected;
    }

    public static boolean isSpeakerEnabled() {
        return speakerEnabled;
    }

    public static void setSpeakerEnabled(boolean enabled) {
        boolean wasEnabled = speakerEnabled;
        speakerEnabled = enabled;
        if (!enabled && wasEnabled) {
            clear();
        }
    }

    public static void updateSpeaker(Object owner, boolean enabled) {
        activeOwner = owner;
        setSpeakerEnabled(enabled);
    }

    public static void release(Object owner) {
        if (owner == null || activeOwner == owner) {
            activeOwner = null;
            speakerEnabled = false;
            clear();
        }
    }

    public static void pushRemoteAudio(short[] pcm, int sampleRate) {
        if (!svcConnected || !speakerEnabled || pcm == null || pcm.length == 0 || sampleRate <= 0) {
            return;
        }
        int srcLen = pcm.length;
        boolean nonZero = false;
        for (int i = 0; i < srcLen; i++) {
            if (pcm[i] != 0) {
                nonZero = true;
                break;
            }
        }
        if (!nonZero) {
            return;
        }
        short[] prepared = prepareFromShorts(pcm, srcLen, sampleRate);
        writeSamples(prepared, prepared.length);
    }

    public static void pushRemoteAudio(byte[] pcm16le, int length, int sampleRate) {
        if (!svcConnected || !speakerEnabled || pcm16le == null || length < 2 || sampleRate <= 0) {
            return;
        }
        int usableBytes = Math.min(length, pcm16le.length);
        int srcLen = usableBytes / 2;
        if (srcLen <= 0) {
            return;
        }
        short[] decoded = new short[srcLen];
        boolean nonZero = false;
        for (int i = 0; i < srcLen; i++) {
            int lo = pcm16le[i * 2] & 0xFF;
            int hi = pcm16le[i * 2 + 1];
            short sample = (short) ((hi << 8) | lo);
            decoded[i] = sample;
            if (sample != 0) {
                nonZero = true;
            }
        }
        if (!nonZero) {
            return;
        }
        short[] prepared = prepareFromShorts(decoded, srcLen, sampleRate);
        writeSamples(prepared, prepared.length);
    }

    public static void pushRemoteMixedAudio(int[] mixedSamples, int length, int sampleRate) {
        if (!svcConnected || !speakerEnabled || mixedSamples == null || length <= 0 || sampleRate <= 0) {
            return;
        }
        int srcLen = Math.min(length, mixedSamples.length);
        boolean nonZero = false;
        for (int i = 0; i < srcLen; i++) {
            if (mixedSamples[i] != 0) {
                nonZero = true;
                break;
            }
        }
        if (!nonZero) {
            return;
        }
        short[] prepared = prepareFromInts(mixedSamples, srcLen, sampleRate);
        writeSamples(prepared, prepared.length);
    }

    public static short[] pollFrame960() {
        if (!svcConnected || !speakerEnabled) {
            return null;
        }
        synchronized (LOCK) {
            if (!svcConnected || !speakerEnabled || available <= 0) {
                return null;
            }
            int toRead = Math.min(FRAME_SAMPLES, available);
            short[] out = new short[FRAME_SAMPLES];
            int first = Math.min(toRead, RING_CAPACITY - readPos);
            System.arraycopy(RING, readPos, out, 0, first);
            int remaining = toRead - first;
            if (remaining > 0) {
                System.arraycopy(RING, 0, out, first, remaining);
            }
            readPos = (readPos + toRead) % RING_CAPACITY;
            available -= toRead;
            return out;
        }
    }

    public static void clear() {
        synchronized (LOCK) {
            readPos = 0;
            writePos = 0;
            available = 0;
            Arrays.fill(RING, (short) 0);
        }
    }

    private static short[] prepareFromShorts(short[] src, int srcLen, int sampleRate) {
        if (sampleRate == SVC_SAMPLE_RATE) {
            short[] out = new short[srcLen];
            for (int i = 0; i < srcLen; i++) {
                out[i] = scaleAndSoftClamp(src[i]);
            }
            return out;
        }
        int outLen = Math.max(1, (int) Math.round((double) srcLen * SVC_SAMPLE_RATE / sampleRate));
        short[] out = new short[outLen];
        double step = (double) sampleRate / SVC_SAMPLE_RATE;
        int lastIdx = srcLen - 1;
        for (int i = 0; i < outLen; i++) {
            double pos = i * step;
            int idx = (int) pos;
            int sample;
            if (idx >= lastIdx) {
                sample = src[lastIdx];
            } else {
                double frac = pos - idx;
                sample = (int) Math.round(src[idx] + (src[idx + 1] - src[idx]) * frac);
            }
            out[i] = scaleAndSoftClamp(sample);
        }
        return out;
    }

    private static short[] prepareFromInts(int[] src, int srcLen, int sampleRate) {
        if (sampleRate == SVC_SAMPLE_RATE) {
            short[] out = new short[srcLen];
            for (int i = 0; i < srcLen; i++) {
                out[i] = scaleAndSoftClamp(src[i]);
            }
            return out;
        }
        int outLen = Math.max(1, (int) Math.round((double) srcLen * SVC_SAMPLE_RATE / sampleRate));
        short[] out = new short[outLen];
        double step = (double) sampleRate / SVC_SAMPLE_RATE;
        int lastIdx = srcLen - 1;
        for (int i = 0; i < outLen; i++) {
            double pos = i * step;
            int idx = (int) pos;
            int sample;
            if (idx >= lastIdx) {
                sample = src[lastIdx];
            } else {
                double frac = pos - idx;
                sample = (int) Math.round(src[idx] + (src[idx + 1] - src[idx]) * frac);
            }
            out[i] = scaleAndSoftClamp(sample);
        }
        return out;
    }

    private static short scaleAndSoftClamp(int sample) {
        float scaled = (sample / 32768.0f) * SPEAKER_GAIN;
        if (scaled > 0.85f) {
            scaled = 0.85f + 0.15f * (float) Math.tanh((scaled - 0.85f) / 0.15f);
        } else if (scaled < -0.85f) {
            scaled = -0.85f + 0.15f * (float) Math.tanh((scaled + 0.85f) / 0.15f);
        }
        int clamped = Math.round(scaled * 32767.0f);
        if (clamped > 32767) {
            return 32767;
        }
        if (clamped < -32768) {
            return -32768;
        }
        return (short) clamped;
    }

    private static void writeSamples(short[] samples, int count) {
        if (count <= 0) {
            return;
        }
        synchronized (LOCK) {
            if (!svcConnected || !speakerEnabled) {
                return;
            }
            if (count >= RING_CAPACITY) {
                int start = count - RING_CAPACITY;
                System.arraycopy(samples, start, RING, 0, RING_CAPACITY);
                readPos = 0;
                writePos = 0;
                available = RING_CAPACITY;
                return;
            }
            int overflow = (available + count) - RING_CAPACITY;
            if (overflow > 0) {
                int drop = Math.min(available, Math.max(overflow, (available + count) - MAX_LATENCY_SAMPLES));
                readPos = (readPos + drop) % RING_CAPACITY;
                available -= drop;
            }
            int first = Math.min(count, RING_CAPACITY - writePos);
            System.arraycopy(samples, 0, RING, writePos, first);
            int remaining = count - first;
            if (remaining > 0) {
                System.arraycopy(samples, first, RING, 0, remaining);
            }
            writePos = (writePos + count) % RING_CAPACITY;
            available += count;
        }
    }
}
