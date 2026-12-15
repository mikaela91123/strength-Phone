package com.strenthphone.phone;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class SubwaySoundEngine {
    private static final int MAX_CONCURRENT_CLIPS = 5;

    private static final class Sample {
        final AudioFormat format;
        final byte[] pcm;

        Sample(AudioFormat format, byte[] pcm) {
            this.format = format;
            this.pcm = pcm;
        }
    }

    private static final Map<String, Sample> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Long> LAST_PLAY_MS = new ConcurrentHashMap<>();
    private static final AtomicInteger ACTIVE_CLIPS = new AtomicInteger(0);
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SubwaySound");
        t.setDaemon(true);
        return t;
    });

    private SubwaySoundEngine() {
    }

    public static void playCoin() {
        playWithCooldown("coin", -12.0f, 75L);
    }

    public static void playJump() {
        playWithCooldown("jump", -12.0f, 80L);
    }

    public static void playHit() {
        playWithCooldown("hit", -10.5f, 120L);
    }

    public static void playWhistle() {
        playWithCooldown("whistle", -14.0f, 300L);
    }

    public static void playPowerUp() {
        playWithCooldown("powerup", -11.0f, 100L);
    }

    private static void playWithCooldown(String name, float gainDb, long cooldownMs) {
        long now = System.currentTimeMillis();
        Long prev = LAST_PLAY_MS.get(name);
        if (prev != null && now - prev < cooldownMs) {
            return;
        }
        LAST_PLAY_MS.put(name, now);
        play(name, gainDb);
    }

    private static void play(String name, float gainDb) {
        if (ACTIVE_CLIPS.get() >= MAX_CONCURRENT_CLIPS) {
            return;
        }
        EXEC.execute(() -> {
            if (ACTIVE_CLIPS.incrementAndGet() > MAX_CONCURRENT_CLIPS) {
                ACTIVE_CLIPS.decrementAndGet();
                return;
            }
            AtomicBoolean released = new AtomicBoolean(false);
            Runnable release = () -> {
                if (released.compareAndSet(false, true)) {
                    ACTIVE_CLIPS.decrementAndGet();
                }
            };
            Clip clip = null;
            try {
                Sample sample = load(name);
                if (sample == null) {
                    release.run();
                    return;
                }
                clip = AudioSystem.getClip();
                Clip activeClip = clip;
                activeClip.addLineListener(ev -> {
                    if (ev.getType() == LineEvent.Type.STOP || ev.getType() == LineEvent.Type.CLOSE) {
                        release.run();
                        if (activeClip.isOpen()) {
                            activeClip.close();
                        }
                    }
                });
                activeClip.open(sample.format, sample.pcm, 0, sample.pcm.length);
                if (activeClip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    FloatControl ctrl = (FloatControl) activeClip.getControl(FloatControl.Type.MASTER_GAIN);
                    float clamped = Math.max(ctrl.getMinimum(), Math.min(ctrl.getMaximum(), gainDb));
                    ctrl.setValue(clamped);
                }
                activeClip.start();
            } catch (Throwable ignored) {
                if (clip != null && clip.isOpen()) {
                    try {
                        clip.close();
                    } catch (Throwable ignoredClose) {
                    }
                }
                release.run();
            }
        });
    }

    private static Sample load(String name) {
        Sample existing = CACHE.get(name);
        if (existing != null) {
            return existing;
        }
        String path = "/assets/strenthphone/sounds/subway/" + name + ".wav";
        try (InputStream raw = SubwaySoundEngine.class.getResourceAsStream(path)) {
            if (raw == null) {
                return null;
            }
            byte[] all = raw.readAllBytes();
            try (AudioInputStream src = AudioSystem.getAudioInputStream(new BufferedInputStream(new ByteArrayInputStream(all)))) {
                AudioFormat base = src.getFormat();
                AudioFormat pcmFmt = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    base.getSampleRate(),
                    16,
                    base.getChannels(),
                    base.getChannels() * 2,
                    base.getSampleRate(),
                    false
                );
                boolean needsConvert = base.getEncoding() != AudioFormat.Encoding.PCM_SIGNED || base.getSampleSizeInBits() != 16 || base.isBigEndian();
                if (needsConvert) {
                    try (AudioInputStream converted = AudioSystem.getAudioInputStream(pcmFmt, src)) {
                        byte[] pcm = converted.readAllBytes();
                        Sample s = new Sample(pcmFmt, pcm);
                        CACHE.put(name, s);
                        return s;
                    }
                }
                byte[] pcm = src.readAllBytes();
                Sample s = new Sample(base, pcm);
                CACHE.put(name, s);
                return s;
            }
        } catch (Throwable ignored) {
            return null;
        }
    }
}
