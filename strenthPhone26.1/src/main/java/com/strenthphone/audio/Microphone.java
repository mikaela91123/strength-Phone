package com.strenthphone.audio;

import com.strenthphone.StrenthphoneClient;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class Microphone {
    static final int SAMPLE_RATE = 48000;
    static final int FRAME_SAMPLES = SAMPLE_RATE / 50;
    static final int FRAME_BYTES = FRAME_SAMPLES * 2;
    static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
    private static final List<AudioFormat> INPUT_FORMATS = List.of(FORMAT,
            new AudioFormat(44100, 16, 1, true, false), new AudioFormat(16000, 16, 1, true, false));
    private static volatile Thread monitor;
    private static volatile AudioInputStream monitorLine;
    private static volatile SourceDataLine monitorSpeaker;
    public static volatile boolean listenEnabled = false;
    public static volatile int level;
    public static volatile String status = "";

    private Microphone() {
    }

    public static List<String> devices() {
        List<String> devices = new ArrayList<>();
        devices.add("");
        for (Mixer.Info info : AudioSystem.getMixerInfo()) {
            Mixer mixer = AudioSystem.getMixer(info);
            if (INPUT_FORMATS.stream().anyMatch(format -> mixer.isLineSupported(new DataLine.Info(TargetDataLine.class, format)))
                    && !devices.contains(info.getName())) {
                devices.add(info.getName());
            }
        }
        return devices;
    }

    public static AudioInputStream open() throws LineUnavailableException {
        String name = StrenthphoneClient.config().microphone();
        Mixer selected = null;
        if (!name.isEmpty()) {
            for (Mixer.Info info : AudioSystem.getMixerInfo()) {
                if (info.getName().equals(name) && AudioSystem.getMixer(info).getTargetLineInfo().length > 0) {
                    selected = AudioSystem.getMixer(info);
                    break;
                }
            }
            if (selected == null) {
                throw new LineUnavailableException("Selected microphone unavailable");
            }
        }
        for (AudioFormat format : INPUT_FORMATS) {
            DataLine.Info input = new DataLine.Info(TargetDataLine.class, format);
            TargetDataLine line = null;
            try {
                line = (TargetDataLine) (selected == null ? AudioSystem.getLine(input) : selected.getLine(input));
                line.open(format, (int) format.getSampleRate() / 10 * 2);
                AudioInputStream raw = new AudioInputStream(line);
                AudioInputStream pcm = format == FORMAT ? raw : AudioSystem.getAudioInputStream(FORMAT, raw);
                line.start();
                return pcm;
            } catch (IllegalArgumentException | LineUnavailableException e) {
                if (line != null) {
                    line.close();
                }
            }
        }
        throw new LineUnavailableException("Microphone unavailable");
    }

    public static int peak(byte[] pcm, int length) {
        int peak = 0;
        for (int i = 1; i < length; i += 2) {
            int sample = (short) ((pcm[i] << 8) | (pcm[i - 1] & 255));
            peak = Math.max(peak, Math.abs(sample));
        }
        return Math.min(100, peak * 100 / 16384);
    }

    public static void applyGain(byte[] pcm, int length, float gain) {
        if (Math.abs(gain - 1.0f) < 0.01f) {
            return;
        }
        for (int i = 0; i + 1 < length; i += 2) {
            int sample = (short) ((pcm[i + 1] << 8) | (pcm[i] & 0xFF));
            float scaled = (sample / 32768.0f) * gain;
            if (scaled > 0.85f) {
                scaled = 0.85f + 0.15f * (float) Math.tanh((scaled - 0.85f) / 0.15f);
            } else if (scaled < -0.85f) {
                scaled = -0.85f + 0.15f * (float) Math.tanh((scaled + 0.85f) / 0.15f);
            }
            int out = Math.max(-32768, Math.min(32767, Math.round(scaled * 32767.0f)));
            pcm[i] = (byte) (out & 0xFF);
            pcm[i + 1] = (byte) ((out >> 8) & 0xFF);
        }
    }

    public static synchronized void setListenEnabled(boolean enabled) {
        listenEnabled = enabled;
        if (!enabled) {
            closeMonitorSpeaker();
        }
    }

    private static synchronized SourceDataLine ensureMonitorSpeaker() throws LineUnavailableException {
        SourceDataLine existing = monitorSpeaker;
        if (existing != null && existing.isOpen()) {
            return existing;
        }
        for (int rate : new int[]{SAMPLE_RATE, 16000}) {
            AudioFormat format = new AudioFormat(rate, 16, 1, true, false);
            SourceDataLine line = null;
            try {
                line = AudioSystem.getSourceDataLine(format);
                line.open(format, (rate / 50) * 2 * 4);
                line.start();
                monitorSpeaker = line;
                return line;
            } catch (IllegalArgumentException | LineUnavailableException e) {
                if (line != null) {
                    line.close();
                }
            }
        }
        throw new LineUnavailableException("Speaker unavailable");
    }

    private static synchronized void closeMonitorSpeaker() {
        SourceDataLine speaker = monitorSpeaker;
        monitorSpeaker = null;
        if (speaker != null) {
            try {
                speaker.stop();
                speaker.flush();
                speaker.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static void writeSpeakerFrame(SourceDataLine speaker, byte[] pcm, int length) {
        if (speaker == null || !speaker.isOpen()) {
            return;
        }
        if ((int) speaker.getFormat().getSampleRate() == SAMPLE_RATE) {
            speaker.write(pcm, 0, length);
            return;
        }
        byte[] down = new byte[(length / 6) * 2];
        int j = 0;
        for (int i = 0; i + 5 < length && j + 1 < down.length; i += 6) {
            down[j++] = pcm[i];
            down[j++] = pcm[i + 1];
        }
        if (j > 0) {
            speaker.write(down, 0, j);
        }
    }

    public static synchronized void monitor(boolean enabled) {
        if (!enabled) {
            listenEnabled = false;
            closeMonitorSpeaker();
            if (monitor == null) {
                return;
            }
            monitor = null;
            if (monitorLine != null) {
                try {
                    monitorLine.close();
                } catch (IOException ignored) {
                }
                monitorLine = null;
            }
            level = 0;
            status = "";
        } else if (monitor == null) {
            monitor = Thread.ofVirtual().unstarted(() -> {
                try (AudioInputStream line = open()) {
                    synchronized (Microphone.class) {
                        if (monitor != Thread.currentThread()) {
                            return;
                        }
                        monitorLine = line;
                    }
                    byte[] pcm = new byte[FRAME_BYTES];
                    while (monitor == Thread.currentThread()) {
                        int read = line.read(pcm, 0, pcm.length);
                        if (read <= 0) {
                            break;
                        }
                        float gain = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getMicGain() : 1.0f;
                        applyGain(pcm, read, gain);
                        level = peak(pcm, read);
                        if (listenEnabled) {
                            try {
                                SourceDataLine speaker = ensureMonitorSpeaker();
                                writeSpeakerFrame(speaker, pcm, read);
                            } catch (Exception ex) {
                                listenEnabled = false;
                                status = "Speaker unavailable";
                            }
                        } else if (monitorSpeaker != null) {
                            closeMonitorSpeaker();
                        }
                    }
                } catch (Exception e) {
                    if (monitor == Thread.currentThread()) {
                        status = "Microphone unavailable";
                    }
                } finally {
                    closeMonitorSpeaker();
                }
            });
            monitor.start();
        }
    }
}
