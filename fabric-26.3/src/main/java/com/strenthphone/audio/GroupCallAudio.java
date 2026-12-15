package com.strenthphone.audio;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.compat.SvcSpeakerBridge;
import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusBandwidth;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.SourceDataLine;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class GroupCallAudio implements AutoCloseable {
    public interface Sender {
        void send(byte[] frame) throws Exception;
    }

    private static final class PeerTrack {
        final CallJitterBuffer queue = new CallJitterBuffer();
        OpusDecoder decoder;
        int decoderRate;
        boolean playing;
        volatile int speakingLevel;
    }

    private final Sender sender;
    private final Map<String, PeerTrack> tracks = new ConcurrentHashMap<>();
    private volatile boolean closed;
    public volatile boolean muted;
    public volatile boolean speaker = true;
    public volatile String inputError = "";
    public volatile String outputError = "";
    private volatile AudioInputStream input;
    private volatile SourceDataLine output;

    public GroupCallAudio(Sender sender) {
        this.sender = sender;
    }

    public void start() {
        SvcSpeakerBridge.updateSpeaker(this, speaker);
        Thread.ofPlatform().daemon(true).priority(Thread.NORM_PRIORITY + 2).name("strenthphone-gcall-in").start(this::capture);
        Thread.ofPlatform().daemon(true).priority(Thread.NORM_PRIORITY + 2).name("strenthphone-gcall-out").start(this::play);
    }

    public void setSpeaker(boolean enabled) {
        this.speaker = enabled;
        if (!closed) {
            SvcSpeakerBridge.updateSpeaker(this, enabled);
        }
    }

    public boolean acceptsFullband() {
        SourceDataLine line = output;
        return line != null && line.getFormat().getSampleRate() == Microphone.SAMPLE_RATE;
    }

    public void addPeer(String uuid) {
        if (uuid != null && !uuid.isEmpty()) {
            tracks.computeIfAbsent(uuid, k -> new PeerTrack());
        }
    }

    public void removePeer(String uuid) {
        if (uuid != null) {
            tracks.remove(uuid);
        }
    }

    public void receive(String peerUuid, ByteBuffer bytes) {
        if (closed || peerUuid == null || bytes.remaining() < 5 || bytes.remaining() > 404) {
            return;
        }
        int sequence = bytes.getInt();
        byte[] opus = new byte[bytes.remaining()];
        bytes.get(opus);
        PeerTrack track = tracks.computeIfAbsent(peerUuid, k -> new PeerTrack());
        track.queue.offer(sequence, opus, System.nanoTime());
    }

    public int speakingLevel(String peerUuid) {
        PeerTrack track = peerUuid == null ? null : tracks.get(peerUuid);
        return track == null ? 0 : track.speakingLevel;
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
                codec.setBitrate(28000);
                codec.setUseVBR(true);
                codec.setUseInbandFEC(true);
                codec.setPacketLossPercent(5);
                codec.setUseDTX(true);
                codec.setMaxBandwidth(OpusBandwidth.OPUS_BANDWIDTH_WIDEBAND);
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
            try (SourceDataLine line = CallAudio.openSpeaker()) {
                output = line;
                line.start();
                outputError = "";
                int rate = (int) line.getFormat().getSampleRate();
                int frameSamples = rate / 50;
                byte[] peerPcm = new byte[frameSamples * 2];
                int[] mix = new int[frameSamples];
                byte[] outPcm = new byte[frameSamples * 2];
                while (!closed) {
                    Arrays.fill(mix, 0);
                    boolean anyPlaying = false;
                    long now = System.nanoTime();
                    for (PeerTrack track : tracks.values()) {
                        CallJitterBuffer.Frame frame = track.queue.poll(now);
                        if (frame == null) {
                            if (track.playing && track.decoder != null) {
                                track.decoder.resetState();
                            }
                            track.playing = false;
                            track.speakingLevel = Math.max(0, track.speakingLevel - 14);
                            continue;
                        }
                        if (track.decoder == null || track.decoderRate != rate) {
                            track.decoder = new OpusDecoder(rate, 1);
                            track.decoderRate = rate;
                        }
                        track.playing = true;
                        anyPlaying = true;
                        byte[] packet = frame.packet();
                        try {
                            track.decoder.decode(packet, 0, packet == null ? 0 : packet.length, peerPcm, 0, frameSamples, frame.recoverPrevious());
                        } catch (OpusException e) {
                            try {
                                track.decoder.decode(null, 0, 0, peerPcm, 0, frameSamples, false);
                            } catch (OpusException ignored) {
                                Arrays.fill(peerPcm, (byte) 0);
                            }
                        }
                        int peak = 0;
                        for (int s = 0; s < frameSamples; s++) {
                            int lo = peerPcm[s * 2] & 0xFF;
                            int hi = peerPcm[s * 2 + 1];
                            int sample = (hi << 8) | lo;
                            mix[s] += sample;
                            int abs = sample < 0 ? -sample : sample;
                            if (abs > peak) {
                                peak = abs;
                            }
                        }
                        int level = Math.min(100, (peak * 100) / 14000);
                        track.speakingLevel = Math.max(level, Math.max(0, track.speakingLevel - 8));
                    }

                    if (anyPlaying && speaker) {
                        SvcSpeakerBridge.pushRemoteMixedAudio(mix, frameSamples, rate);
                    }

                    float callVol = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getCallVolume() : 1.0f;
                    if (!speaker) {
                        callVol *= 0.5f;
                    }
                    for (int s = 0; s < frameSamples; s++) {
                        float scaled = mix[s] * callVol;
                        int clamped;
                        if (scaled > 32767.0f || scaled < -32768.0f) {
                            clamped = (int) Math.round(Math.tanh(scaled / 32768.0) * 32767.0);
                        } else {
                            clamped = Math.round(scaled);
                        }
                        outPcm[s * 2] = (byte) (clamped & 0xFF);
                        outPcm[s * 2 + 1] = (byte) ((clamped >> 8) & 0xFF);
                    }
                    int offset = 0;
                    while (offset < outPcm.length && !closed) {
                        offset += line.write(outPcm, offset, outPcm.length - offset);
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
        tracks.clear();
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
