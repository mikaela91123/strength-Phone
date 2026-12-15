package com.strenthphone.audio;

import com.strenthphone.StrenthphoneClient;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

public final class VideoAudioPlayer {
    private static final int MAX_PCM_BYTES = Microphone.SAMPLE_RATE * 60 * 2;

    public static final class Recorder {
        private final ByteArrayOutputStream pcm = new ByteArrayOutputStream(Microphone.SAMPLE_RATE * 2);
        private final AtomicBoolean stopped = new AtomicBoolean(false);
        private volatile AudioInputStream micStream;
        private final Thread thread;

        private Recorder() {
            this.thread = Thread.ofVirtual().name("strenthphone-video-mic").start(this::captureLoop);
        }

        public static Recorder start() {
            return new Recorder();
        }

        private void captureLoop() {
            byte[] chunk = new byte[Microphone.FRAME_BYTES];
            try (AudioInputStream mic = Microphone.open()) {
                this.micStream = mic;
                if (stopped.get()) {
                    return;
                }
                while (!stopped.get() && pcm.size() < MAX_PCM_BYTES) {
                    int maxRead = Math.min(chunk.length, MAX_PCM_BYTES - pcm.size());
                    int read = mic.read(chunk, 0, maxRead);
                    if (read < 0) {
                        break;
                    }
                    if (read == 0) {
                        continue;
                    }
                    float gain = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getMicGain() : 1.0f;
                    Microphone.applyGain(chunk, read, gain);
                    synchronized (pcm) {
                        pcm.write(chunk, 0, read);
                    }
                }
            } catch (Exception ignored) {
            } finally {
                this.micStream = null;
            }
        }

        public void stopAndSave(Path audioOutPath) {
            closeMic();
            try {
                thread.join(1500L);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            byte[] raw;
            synchronized (pcm) {
                raw = pcm.toByteArray();
            }
            if (audioOutPath == null || raw.length < Microphone.FRAME_BYTES) {
                return;
            }
            try {
                byte[] opus = OpusVoiceNote.encode(raw);
                Files.createDirectories(audioOutPath.getParent());
                Files.write(audioOutPath, opus);
            } catch (Exception ignored) {
            }
        }

        public void stopCapture() {
            closeMic();
        }

        public void cancel() {
            closeMic();
        }

        private void closeMic() {
            stopped.set(true);
            AudioInputStream mic = this.micStream;
            if (mic != null) {
                try {
                    mic.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private final Object playLock = new Object();
    private volatile Path loadedAudioPath = null;
    private volatile byte[] decodedPcm = null;
    private volatile boolean active = false;
    private volatile long playStartWallMs = 0L;
    private volatile int playStartPosMs = 0;
    private volatile long playbackEndWallMs = 0L;
    private AtomicBoolean playRunning = null;
    private SourceDataLine activeSpeaker = null;

    public static Path audioPathFor(Path videoPath) {
        if (videoPath == null) {
            return null;
        }
        return videoPath.resolveSibling(videoPath.getFileName().toString() + ".opus");
    }

    public void sync(Path videoPath, boolean playing, int positionMs) {
        if (videoPath == null || !playing) {
            stop();
            return;
        }
        Path audioPath = audioPathFor(videoPath);
        if (!audioPath.equals(loadedAudioPath)) {
            stop();
            loadedAudioPath = audioPath;
            decodedPcm = null;
            if (Files.exists(audioPath)) {
                Path target = audioPath;
                Thread.ofVirtual().name("strenthphone-video-audio-load").start(() -> {
                    try {
                        if (Files.size(target) > 760_000L) {
                            return;
                        }
                        byte[] encoded = Files.readAllBytes(target);
                        byte[] pcm = OpusVoiceNote.decode(encoded);
                        if (pcm != null && pcm.length >= 4 && target.equals(loadedAudioPath)) {
                            decodedPcm = pcm;
                        }
                    } catch (Exception ignored) {
                    }
                });
            }
            return;
        }
        byte[] pcm = decodedPcm;
        if (pcm == null || pcm.length < 4) {
            return;
        }
        int audioDurationMs = (int) ((pcm.length / 2L) * 1000L / Microphone.SAMPLE_RATE);
        if (positionMs >= audioDurationMs) {
            if (active) {
                stop();
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (!active) {
            if (now - playbackEndWallMs > 180L || positionMs < 350) {
                startFrom(pcm, positionMs);
            }
            return;
        }
        long expectedPosMs = playStartPosMs + Math.max(0L, now - playStartWallMs);
        if (Math.abs(positionMs - expectedPosMs) > 320L) {
            startFrom(pcm, positionMs);
        }
    }

    public void seek(int positionMs) {
        byte[] pcm = decodedPcm;
        if (!active || pcm == null || pcm.length < 4) {
            return;
        }
        startFrom(pcm, positionMs);
    }

    public void clearCacheFor(Path videoPath) {
        if (videoPath == null) {
            return;
        }
        Path audioPath = audioPathFor(videoPath);
        if (audioPath.equals(loadedAudioPath)) {
            stop();
            loadedAudioPath = null;
            decodedPcm = null;
        }
    }

    public void stop() {
        if (!active && activeSpeaker == null && playRunning == null) {
            return;
        }
        AtomicBoolean prevRun;
        SourceDataLine prevSpeaker;
        synchronized (playLock) {
            prevRun = playRunning;
            playRunning = null;
            prevSpeaker = activeSpeaker;
            activeSpeaker = null;
            active = false;
        }
        if (prevRun != null) {
            prevRun.set(false);
        }
        if (prevSpeaker != null) {
            try {
                prevSpeaker.stop();
                prevSpeaker.flush();
                prevSpeaker.close();
            } catch (Exception ignored) {
            }
        }
    }

    private void startFrom(byte[] pcm, int positionMs) {
        stop();
        int clampedMs = Math.max(0, positionMs);
        int byteOffset = (int) Math.min(pcm.length - 2L, ((long) clampedMs * Microphone.SAMPLE_RATE / 1000L) * 2L);
        byteOffset &= ~1;
        int remaining = pcm.length - byteOffset;
        if (remaining < 4) {
            return;
        }
        AtomicBoolean running = new AtomicBoolean(true);
        synchronized (playLock) {
            playRunning = running;
            playStartPosMs = clampedMs;
            playStartWallMs = System.currentTimeMillis();
            active = true;
        }
        int startByte = byteOffset;
        Thread.ofVirtual().name("strenthphone-video-audio-play").start(() -> playbackLoop(pcm, startByte, remaining, running));
    }

    private void playbackLoop(byte[] pcm, int startByte, int remaining, AtomicBoolean running) {
        try (SourceDataLine speaker = CallAudio.openSpeaker();
             AudioInputStream raw = new AudioInputStream(new ByteArrayInputStream(pcm, startByte, remaining), Microphone.FORMAT, remaining / 2);
             AudioInputStream source = AudioSystem.getAudioInputStream(speaker.getFormat(), raw)) {
            synchronized (playLock) {
                if (!running.get()) {
                    return;
                }
                activeSpeaker = speaker;
                playStartWallMs = System.currentTimeMillis();
                speaker.start();
            }
            byte[] chunk = new byte[Microphone.FRAME_BYTES];
            int read;
            while (running.get() && (read = source.read(chunk)) >= 0) {
                int offset = 0;
                while (running.get() && offset < read) {
                    offset += speaker.write(chunk, offset, read - offset);
                }
            }
            if (running.get()) {
                speaker.drain();
            }
        } catch (Exception ignored) {
        } finally {
            synchronized (playLock) {
                if (playRunning == running) {
                    playRunning = null;
                    activeSpeaker = null;
                    active = false;
                    playbackEndWallMs = System.currentTimeMillis();
                }
            }
        }
    }
}
