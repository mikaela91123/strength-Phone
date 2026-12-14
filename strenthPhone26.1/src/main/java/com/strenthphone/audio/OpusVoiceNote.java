package com.strenthphone.audio;

import com.jcraft.jogg.Packet;
import com.jcraft.jogg.Page;
import com.jcraft.jogg.StreamState;
import com.jcraft.jogg.SyncState;
import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

import static com.strenthphone.audio.Microphone.FRAME_BYTES;
import static com.strenthphone.audio.Microphone.FRAME_SAMPLES;
import static com.strenthphone.audio.Microphone.SAMPLE_RATE;

final class OpusVoiceNote {
    private static final byte[] HEAD = "OpusHead".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] TAGS = "OpusTags".getBytes(StandardCharsets.US_ASCII);
    private static final int MAX_SAMPLES = SAMPLE_RATE * 60;

    static byte[] encode(byte[] pcm) throws IOException, OpusException {
        int samples = pcm.length / 2;
        if (samples == 0 || samples > MAX_SAMPLES) {
            throw new IOException("Invalid recording length");
        }
        OpusEncoder encoder = new OpusEncoder(SAMPLE_RATE, 1, OpusApplication.OPUS_APPLICATION_AUDIO);
        encoder.setBitrate(48000);
        encoder.setUseVBR(true);
        int skip = encoder.getLookahead();
        StreamState stream = new StreamState();
        stream.init(ThreadLocalRandom.current().nextInt());
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] header = ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN).put(HEAD).put((byte) 1)
                .put((byte) 1).putShort((short) skip).putInt(SAMPLE_RATE).putShort((short) 0).put((byte) 0).array();
        writePacket(stream, output, header, header.length, 0, false, true);
        byte[] tags = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).put(TAGS).putInt(0).putInt(0).array();
        writePacket(stream, output, tags, tags.length, 0, false, true);
        byte[] frame = new byte[FRAME_BYTES];
        byte[] compressed = new byte[240];
        int end = samples + skip;
        for (int start = 0; start < end; start += FRAME_SAMPLES) {
            int bytes = Math.clamp(pcm.length - start * 2, 0, FRAME_BYTES);
            if (bytes > 0) {
                System.arraycopy(pcm, start * 2, frame, 0, bytes);
            }
            Arrays.fill(frame, bytes, frame.length, (byte) 0);
            int size = encoder.encode(frame, 0, FRAME_SAMPLES, compressed, 0, compressed.length);
            int granule = Math.min(end, start + FRAME_SAMPLES);
            writePacket(stream, output, compressed, size, granule, granule == end, false);
        }
        return output.toByteArray();
    }

    private static void writePacket(StreamState stream, ByteArrayOutputStream out, byte[] data,
                                    int size, long granule, boolean last, boolean flush) {
        Packet packet = new Packet();
        packet.packet_base = data;
        packet.bytes = size;
        packet.granulepos = granule;
        packet.e_o_s = last ? 1 : 0;
        stream.packetin(packet);
        Page page = new Page();
        while ((flush || last ? stream.flush(page) : stream.pageout(page)) > 0) {
            out.write(page.header_base, page.header, page.header_len);
            out.write(page.body_base, page.body, page.body_len);
        }
    }

    static byte[] decode(byte[] data) throws IOException, OpusException {
        if (data.length > 760_000) {
            throw new IOException("Recording too large");
        }
        SyncState sync = new SyncState();
        int offset = sync.buffer(data.length);
        System.arraycopy(data, 0, sync.data, offset, data.length);
        sync.wrote(data.length);
        StreamState stream = new StreamState();
        OpusDecoder decoder = new OpusDecoder(SAMPLE_RATE, 1);
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        byte[] frame = new byte[FRAME_BYTES];
        Page page = new Page();
        Packet packet = new Packet();
        int index = 0;
        int skip = 0;
        while (sync.pageout(page) == 1) {
            if (index == 0) {
                if (page.bos() == 0) {
                    break;
                }
                stream.init(page.serialno());
            }
            if (stream.pagein(page) < 0) {
                break;
            }
            int result;
            while ((result = stream.packetout(packet)) == 1) {
                if (index == 0) {
                    if (packet.bytes != 19 || !startsWith(packet, HEAD)) {
                        throw new IOException("Invalid Opus header");
                    }
                    ByteBuffer head = ByteBuffer.wrap(packet.packet_base, packet.packet + 8, 11).order(ByteOrder.LITTLE_ENDIAN);
                    if (head.get() != 1 || head.get() != 1 || packet.packet_base[packet.packet + 18] != 0) {
                        throw new IOException("Unsupported Opus format");
                    }
                    skip = Short.toUnsignedInt(head.getShort());
                } else if (index == 1) {
                    if (!startsWith(packet, TAGS)) {
                        throw new IOException("Missing Opus tags");
                    }
                } else {
                    if (packet.bytes == 0 || packet.bytes > 1275 || pcm.size() / 2 >= MAX_SAMPLES + skip) {
                        throw new IOException("Invalid Opus recording");
                    }
                    int samples = decoder.decode(packet.packet_base, packet.packet, packet.bytes, frame, 0, FRAME_SAMPLES, false);
                    pcm.write(frame, 0, samples * 2);
                }
                index++;
            }
            if (result < 0) {
                break;
            }
            if (page.eos() != 0) {
                long end = page.granulepos();
                if (index < 3 || end <= skip || end > pcm.size() / 2 || end - skip > MAX_SAMPLES) {
                    break;
                }
                return Arrays.copyOfRange(pcm.toByteArray(), skip * 2, (int) end * 2);
            }
        }
        throw new IOException("Incomplete Opus recording");
    }

    private static boolean startsWith(Packet packet, byte[] prefix) {
        return packet.bytes >= prefix.length && Arrays.equals(prefix, 0, prefix.length,
                packet.packet_base, packet.packet, packet.packet + prefix.length);
    }
}
