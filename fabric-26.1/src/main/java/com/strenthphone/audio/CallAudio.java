package com.strenthphone.audio;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.compat.SvcSpeakerBridge;
import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusBandwidth;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;

public final class CallAudio implements AutoCloseable {
    public interface Sender {
        void send(byte[] frame) throws Exception;
    }

    private final Sender sender;
    private final CallJitterBuffer queue = new CallJitterBuffer();
    private volatile boolean closed;
    private volatile boolean peerFullband;
    public volatile boolean muted;
    public volatile boolean speaker = true;
    public volatile String inputError = "";
    public volatile String outputError = "";
    private volatile AudioInputStream input;
    private volatile SourceDataLine output;

    public CallAudio(Sender sender) {
        this.sender = sender;
    }

    public void start() {
        SvcSpeakerBridge.updateSpeaker(this, speaker);
        Thread.ofPlatform().daemon(true).priority(Thread.NORM_PRIORITY + 2).name("strenthphone-call-input").start(this::capture);
        Thread.ofPlatform().daemon(true).priority(Thread.NORM_PRIORITY + 2).name("strenthphone-call-output").start(this::play);
    }

    public void setSpeaker(boolean enabled) {
        this.speaker = enabled;
        if (!closed) {
            SvcSpeakerBridge.updateSpeaker(this, enabled);
        }
    }

    public void releaseSpeakerBridge() {
        SvcSpeakerBridge.release(this);
    }

    public boolean acceptsFullband() {
        SourceDataLine line = output;
        return line != null && line.getFormat().getSampleRate() == Microphone.SAMPLE_RATE;
    }

    public void setPeerFullband(boolean enabled) {
        peerFullband = enabled;
    }

    public void receive(ByteBuffer bytes) {
        if (closed || bytes.remaining() < 5 || bytes.remaining() > 404) {
            return;
        }
        int sequence = bytes.getInt();
        byte[] opus = new byte[bytes.remaining()];
        bytes.get(opus);
        queue.offer(sequence, opus, System.nanoTime());
    }

    private void capture() {
        int sequence = 0;
        byte[] pcm = new byte[Microphone.FRAME_BYTES];
        byte[] compressed = new byte[400];
        while (!closed) {
            if (muted) {
                pause(30);
                continue;
            }
            String device = StrenthphoneClient.config().microphone();
            try (AudioInputStream line = Microphone.open()) {
                input = line;
                OpusEncoder codec = new OpusEncoder(Microphone.SAMPLE_RATE, 1, OpusApplication.OPUS_APPLICATION_VOIP);
                codec.setBitrate(32000);
                codec.setUseVBR(true);
                codec.setUseInbandFEC(true);
                codec.setPacketLossPercent(5);
                codec.setUseDTX(true);
                inputError = "";
                int filled = 0;
                while (!closed && !muted && device.equals(StrenthphoneClient.config().microphone())) {
                    int n = line.read(pcm, filled, pcm.length - filled);
                    if (n < 0) {
                        throw new IOException("Microphone closed");
                    }
                    filled += n;
                    if (filled < pcm.length || closed || muted) {
                        continue;
                    }
                    filled = 0;
                    float gain = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getMicGain() : 1.0f;
                    Microphone.applyGain(pcm, pcm.length, gain);
                    Microphone.level = Microphone.peak(pcm, pcm.length);
                    OpusBandwidth bandwidth = peerFullband ? OpusBandwidth.OPUS_BANDWIDTH_FULLBAND : OpusBandwidth.OPUS_BANDWIDTH_WIDEBAND;
                    if (codec.getMaxBandwidth() != bandwidth) {
                        codec.setMaxBandwidth(bandwidth);
                    }
                    int len = codec.encode(pcm, 0, Microphone.FRAME_SAMPLES, compressed, 0, compressed.length);
                    if (len > 0) {
                        sender.send(ByteBuffer.allocate(5 + len).put((byte) 1).putInt(sequence++)
                            .put(compressed, 0, len).array());
                    }
                }
            } catch (Exception e) {
                inputError = "Microphone unavailable";
                pause(1000);
            } finally {
                input = null;
                Microphone.level = 0;
            }
        }
    }

    private void play() {
        while (!closed) {
            try (SourceDataLine line = openSpeaker()) {
                output = line;
                line.start();
                outputError = "";
                int rate = (int) line.getFormat().getSampleRate();
                int frameSamples = rate / 50;
                OpusDecoder codec = new OpusDecoder(rate, 1);
                byte[] pcm = new byte[frameSamples * 2];
                boolean playing = false;
                while (!closed) {
                    CallJitterBuffer.Frame frame = queue.poll(System.nanoTime());
                    if (frame == null) {
                        if (playing) {
                            codec.resetState();
                        }
                        playing = false;
                        Arrays.fill(pcm, (byte) 0);
                    } else {
                        playing = true;
                        byte[] packet = frame.packet();
                        try {
                            codec.decode(packet, 0, packet == null ? 0 : packet.length, pcm, 0, frameSamples, frame.recoverPrevious());
                        } catch (OpusException e) {
                            codec.decode(null, 0, 0, pcm, 0, frameSamples, false);
                        }
                    }
                    if (playing && speaker) {
                        SvcSpeakerBridge.pushRemoteAudio(pcm, pcm.length, rate);
                    }
                    float callVol = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getCallVolume() : 1.0f;
                    if (!speaker) {
                        callVol *= 0.5f;
                    }
                    if (Math.abs(callVol - 1.0f) > 0.01f) {
                        Microphone.applyGain(pcm, pcm.length, callVol);
                    }
                    int offset = 0;
                    while (offset < pcm.length && !closed) {
                        offset += line.write(pcm, offset, pcm.length - offset);
                    }
                }
            } catch (Exception e) {
                outputError = "Audio output unavailable";
                pause(1000);
            } finally {
                output = null;
            }
        }
    }

    static SourceDataLine openSpeaker() throws LineUnavailableException {
        for (int rate : new int[]{Microphone.SAMPLE_RATE, 16000}) {
            AudioFormat format = new AudioFormat(rate, 16, 1, true, false);
            SourceDataLine line = null;
            try {
                line = AudioSystem.getSourceDataLine(format);
                line.open(format, rate / 50 * 2 * 5);
                return line;
            } catch (IllegalArgumentException | LineUnavailableException e) {
                if (line != null) {
                    line.close();
                }
            }
        }
        throw new LineUnavailableException("Speaker unavailable");
    }

    private static void pause(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        closed = true;
        SvcSpeakerBridge.release(this);
        AudioInputStream mic = input;
        SourceDataLine speakers = output;
        if (mic != null) {
            try {
                mic.close();
            } catch (IOException ignored) {
            }
        }
        if (speakers != null) {
            speakers.close();
        }
    }
}
