package com.strenthphone.audio;

import com.strenthphone.StrenthphoneClient;
import io.github.jaredmdobson.concentus.OpusException;
import net.fabricmc.loader.api.FabricLoader;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class VoiceAudioEngine {
    private static final int LEGACY_RATE = 16000;
    public static final int SAMPLE_RATE = Microphone.SAMPLE_RATE;
    public static final long MAX_DURATION_MS = 60_000L;
    public static final int WAVEFORM_BARS = 36;

    public record CompletedVoice(String peerUsername, String fileName, Path filePath, long durationMs, int[] waveform) {}

    private static final int[] STEP_TABLE = {
            7, 8, 9, 10, 11, 12, 13, 14, 16, 17,
            19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
            50, 55, 60, 66, 73, 80, 88, 97, 107, 118,
            130, 143, 157, 173, 190, 209, 230, 253, 279, 307,
            337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
            876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
            2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358,
            5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
            15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767
    };

    private static final int[] INDEX_TABLE = {
            -1, -1, -1, -1, 2, 4, 6, 8,
            -1, -1, -1, -1, 2, 4, 6, 8
    };

    private static final AudioFormat LEGACY_FORMAT = new AudioFormat(LEGACY_RATE, 16, 1, true, false);
    private static final DateTimeFormatter FILE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private static final Path VOICE_DIR = FabricLoader.getInstance().getGameDir().resolve("strenthphone").resolve("voice");
    private static final int HEADER_MAGIC = 0x31565053;

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "strenthphone-voice-io");
        t.setDaemon(true);
        return t;
    });

    private final Object recLock = new Object();
    private static final class Recording {
        final String peer;
        final AudioInputStream mic;
        final long started = System.nanoTime();
        boolean save;

        Recording(String peer, AudioInputStream mic) {
            this.peer = peer;
            this.mic = mic;
        }
    }

    private volatile Recording recording;
    private volatile String lastError;
    private final ConcurrentLinkedQueue<CompletedVoice> completed = new ConcurrentLinkedQueue<>();
    private final int[] livePeaks = new int[28];
    private int livePeakCursor;

    private final Object playLock = new Object();
    private volatile String playingMessageId = null;
    private volatile long playingStartMs = 0L;
    private volatile long playingDurationMs = 0L;
    private SourceDataLine activeSpeakerLine;
    private AtomicBoolean playRunning;

    public Path voiceDir() {
        return VOICE_DIR;
    }

    public boolean isRecording() {
        return recording != null;
    }

    public boolean isRecordingFor(String peer) {
        Recording current = recording;
        return current != null && current.peer.equalsIgnoreCase(peer);
    }

    public String recordingPeer() {
        Recording current = recording;
        return current == null ? null : current.peer;
    }

    public String lastError() {
        return lastError;
    }

    public void clearError() {
        lastError = null;
    }

    public long recordingElapsedMs() {
        Recording current = recording;
        return current == null ? 0 : Math.min(MAX_DURATION_MS, (System.nanoTime() - current.started) / 1_000_000);
    }

    public int[] snapshotLivePeaks() {
        int[] out = new int[livePeaks.length];
        synchronized (recLock) {
            int cur = livePeakCursor;
            for (int i = 0; i < out.length; i++) {
                out[i] = livePeaks[(cur + i) % livePeaks.length];
            }
        }
        return out;
    }

    public CompletedVoice pollCompleted() {
        return completed.poll();
    }

    public boolean startRecording(String peer) {
        if (peer == null || peer.isBlank()) {
            return false;
        }
        stopPlayback();
        cancelRecording();
        lastError = null;
        try {
            Recording session = new Recording(peer, Microphone.open());
            synchronized (recLock) {
                Arrays.fill(livePeaks, 10);
                livePeakCursor = 0;
                recording = session;
            }
            Thread.ofVirtual().name("strenthphone-mic").start(() -> captureLoop(session));
            return true;
        } catch (Exception e) {
            lastError = "Mic unavailable";
            return false;
        }
    }

    private void captureLoop(Recording session) {
        byte[] chunk = new byte[Microphone.FRAME_BYTES];
        int maxBytes = (int) (MAX_DURATION_MS * SAMPLE_RATE / 1000) * 2;
        ByteArrayOutputStream pcm = new ByteArrayOutputStream(SAMPLE_RATE * 2);
        boolean hitLimit = false;
        try (AudioInputStream mic = session.mic) {
            while (recording == session && !hitLimit) {
                int read = mic.read(chunk, 0, Math.min(chunk.length, maxBytes - pcm.size()));
                if (read < 0) {
                    break;
                }
                if (read == 0) {
                    continue;
                }
                float gain = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getMicGain() : 1.0f;
                Microphone.applyGain(chunk, read, gain);
                pcm.write(chunk, 0, read);
                synchronized (recLock) {
                    if (recording == session) {
                        livePeaks[livePeakCursor] = computeChunkLevel(chunk, read);
                        livePeakCursor = (livePeakCursor + 1) % livePeaks.length;
                    }
                }
                hitLimit = pcm.size() == maxBytes || (System.nanoTime() - session.started) / 1_000_000 >= MAX_DURATION_MS;
            }
        } catch (IOException | RuntimeException ignored) {
        }
        synchronized (recLock) {
            if (recording == session) {
                recording = null;
                session.save = hitLimit;
                if (!hitLimit) {
                    lastError = "Recording interrupted";
                }
            }
            if (!session.save) {
                return;
            }
        }
        ioExecutor.submit(() -> {
            CompletedVoice voice = finalizePcmToDisk(session.peer, pcm.toByteArray());
            if (voice != null) {
                completed.add(voice);
            }
        });
    }

    public void stopAndSave() {
        finishRecording(true);
    }

    public void cancelRecording() {
        finishRecording(false);
    }

    private void finishRecording(boolean save) {
        Recording session;
        synchronized (recLock) {
            session = recording;
            if (session == null) {
                return;
            }
            session.save = save;
            recording = null;
        }
        try {
            session.mic.close();
        } catch (IOException ignored) {
        }
    }

    private CompletedVoice finalizePcmToDisk(String peer, byte[] pcmBytes) {
        if (pcmBytes == null || pcmBytes.length < SAMPLE_RATE / 2) {
            return null;
        }
        int sampleCount = Math.min(SAMPLE_RATE * 60, pcmBytes.length / 2);
        long durationMs = Math.min(MAX_DURATION_MS, Math.max(500L, (sampleCount * 1000L) / SAMPLE_RATE));
        int[] waveform = buildWaveform(pcmBytes, sampleCount, WAVEFORM_BARS);

        try {
            byte[] encoded = OpusVoiceNote.encode(pcmBytes);
            Files.createDirectories(VOICE_DIR);
            String fileName = "voice_" + LocalDateTime.now().format(FILE_FMT) + "_" + UUID.randomUUID().toString().substring(0, 6) + ".opus";
            Path dst = VOICE_DIR.resolve(fileName);
            Files.write(dst, encoded);
            return new CompletedVoice(peer, fileName, dst, durationMs, waveform);
        } catch (IOException | OpusException e) {
            lastError = "Failed to save recording";
            return null;
        }
    }

    public void saveReceivedVoiceAsync(byte[] encodedBytes, String suggestedName, Consumer<String> onSaved) {
        if (encodedBytes == null || encodedBytes.length < 16 || encodedBytes.length > 760_000) {
            return;
        }
        ioExecutor.submit(() -> {
            try {
                Files.createDirectories(VOICE_DIR);
                String cleanBase = suggestedName == null ? "" : suggestedName.replaceAll("[^A-Za-z0-9._-]", "_");
                if (!cleanBase.endsWith(".spv") && !cleanBase.endsWith(".opus")) {
                    cleanBase = "voice_" + UUID.randomUUID().toString().substring(0, 8) + ".spv";
                }
                String finalName = "recv_" + LocalDateTime.now().format(FILE_FMT) + "_" + cleanBase;
                Path dst = VOICE_DIR.resolve(finalName);
                Files.write(dst, encodedBytes);
                if (onSaved != null) {
                    onSaved.accept(finalName);
                }
            } catch (IOException ignored) {
            }
        });
    }

    public boolean isPlaying(String messageId) {
        return messageId != null && messageId.equals(playingMessageId);
    }

    public boolean isAnyPlaying() {
        return playingMessageId != null;
    }

    public float playbackProgress(String messageId) {
        if (!isPlaying(messageId) || playingDurationMs <= 0L) {
            return 0.0f;
        }
        long elapsed = playbackElapsedMs(messageId);
        return Math.min(1.0f, Math.max(0.0f, (float) elapsed / (float) playingDurationMs));
    }

    public long playbackElapsedMs(String messageId) {
        if (!isPlaying(messageId)) {
            return 0L;
        }
        long start = playingStartMs;
        return start == 0 ? 0 : Math.min(playingDurationMs, Math.max(0L, System.currentTimeMillis() - start));
    }

    public void togglePlay(String messageId, String fileName, long fallbackDurationMs) {
        if (messageId == null || fileName == null || fileName.isEmpty()) {
            return;
        }
        if (messageId.equals(playingMessageId)) {
            stopPlayback();
            return;
        }
        stopPlayback();
        AtomicBoolean running = new AtomicBoolean(true);
        synchronized (playLock) {
            playRunning = running;
            playingDurationMs = fallbackDurationMs;
            playingStartMs = 0;
            playingMessageId = messageId;
        }
        Thread.ofVirtual().name("strenthphone-voice-play").start(() -> playbackLoop(VOICE_DIR.resolve(fileName), running));
    }

    private void playbackLoop(Path path, AtomicBoolean running) {
        try {
            if (Files.size(path) > 760_000 || !running.get()) {
                return;
            }
            byte[] encoded = Files.readAllBytes(path);
            boolean legacy = encoded.length >= 4 && ByteBuffer.wrap(encoded).order(ByteOrder.LITTLE_ENDIAN).getInt() == HEADER_MAGIC;
            AudioFormat format = legacy ? LEGACY_FORMAT : Microphone.FORMAT;
            byte[] pcm = legacy ? decodeAdpcm(encoded) : OpusVoiceNote.decode(encoded);
            if (pcm == null || pcm.length < 2 || !running.get()) {
                return;
            }
            try (SourceDataLine speaker = CallAudio.openSpeaker();
                 AudioInputStream raw = new AudioInputStream(new ByteArrayInputStream(pcm), format, pcm.length / 2);
                 AudioInputStream source = AudioSystem.getAudioInputStream(speaker.getFormat(), raw)) {
                synchronized (playLock) {
                    if (!running.get()) {
                        return;
                    }
                    activeSpeakerLine = speaker;
                    playingDurationMs = Math.max(500, pcm.length * 500L / (int) format.getSampleRate());
                    playingStartMs = System.currentTimeMillis();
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
            }
        } catch (Exception e) {
            if (running.get()) {
                lastError = "Voice playback failed";
            }
        } finally {
            synchronized (playLock) {
                if (playRunning == running) {
                    playingMessageId = null;
                    activeSpeakerLine = null;
                    playRunning = null;
                }
            }
        }
    }

    public void stopPlayback() {
        SourceDataLine speaker;
        synchronized (playLock) {
            if (playRunning != null) {
                playRunning.set(false);
            }
            playRunning = null;
            playingMessageId = null;
            speaker = activeSpeakerLine;
            activeSpeakerLine = null;
        }
        if (speaker != null) {
            speaker.stop();
            speaker.flush();
            speaker.close();
        }
    }

    private static int computeChunkLevel(byte[] pcm, int len) {
        long sumSq = 0L;
        int samples = len / 2;
        if (samples <= 0) {
            return 10;
        }
        for (int i = 0; i + 1 < len; i += 2) {
            short s = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            sumSq += (long) s * (long) s;
        }
        double rms = Math.sqrt((double) sumSq / samples);
        int normalized = (int) Math.round(Math.min(100.0, (rms / 9000.0) * 100.0));
        return Math.max(10, normalized);
    }

    private static int[] buildWaveform(byte[] pcm, int sampleCount, int bars) {
        int[] peaks = new int[bars];
        int step = Math.max(1, sampleCount / bars);
        int globalMax = 1;
        int[] raw = new int[bars];
        for (int b = 0; b < bars; b++) {
            int s0 = b * step;
            int s1 = (b + 1 == bars) ? sampleCount : Math.min(sampleCount, s0 + step);
            int maxAbs = 0;
            for (int s = s0; s < s1; s++) {
                int idx = s * 2;
                if (idx + 1 >= pcm.length) {
                    break;
                }
                int v = Math.abs((short) ((pcm[idx] & 0xFF) | (pcm[idx + 1] << 8)));
                if (v > maxAbs) {
                    maxAbs = v;
                }
            }
            raw[b] = maxAbs;
            if (maxAbs > globalMax) {
                globalMax = maxAbs;
            }
        }
        float scale = globalMax > 1400 ? (100.0f / globalMax) : (100.0f / 1400.0f);
        for (int b = 0; b < bars; b++) {
            int val = Math.round(raw[b] * scale);
            peaks[b] = Math.max(14, Math.min(100, val));
        }
        return peaks;
    }

    private static byte[] decodeAdpcm(byte[] encoded) {
        if (encoded == null || encoded.length < 12) {
            return null;
        }
        ByteBuffer in = ByteBuffer.wrap(encoded).order(ByteOrder.LITTLE_ENDIAN);
        int magic = in.getInt();
        if (magic != HEADER_MAGIC) {
            return null;
        }
        in.getInt();
        int sampleCount = in.getInt();
        int maxPossible = Math.min(LEGACY_RATE * 60, (encoded.length - 12) * 2);
        if (sampleCount <= 0 || sampleCount > maxPossible) {
            sampleCount = maxPossible;
        }

        byte[] pcm = new byte[sampleCount * 2];
        int predictor = 0;
        int stepIndex = 0;

        for (int i = 0; i < sampleCount; i++) {
            int b = encoded[12 + (i >> 1)] & 0xFF;
            int code = (i & 1) == 0 ? (b & 0x0F) : ((b >> 4) & 0x0F);
            int step = STEP_TABLE[stepIndex];
            int delta = step >> 3;
            if ((code & 4) != 0) {
                delta += step;
            }
            if ((code & 2) != 0) {
                delta += step >> 1;
            }
            if ((code & 1) != 0) {
                delta += step >> 2;
            }
            if ((code & 8) != 0) {
                predictor -= delta;
            } else {
                predictor += delta;
            }
            if (predictor > 32767) {
                predictor = 32767;
            } else if (predictor < -32768) {
                predictor = -32768;
            }
            stepIndex += INDEX_TABLE[code];
            if (stepIndex < 0) {
                stepIndex = 0;
            } else if (stepIndex > 88) {
                stepIndex = 88;
            }
            int pi = i * 2;
            pcm[pi] = (byte) (predictor & 0xFF);
            pcm[pi + 1] = (byte) ((predictor >> 8) & 0xFF);
        }
        return pcm;
    }

    public static String formatDuration(long ms) {
        long totalSec = Math.max(0L, (ms + 500L) / 1000L);
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        return mins + ":" + (secs < 10 ? "0" + secs : String.valueOf(secs));
    }
}
