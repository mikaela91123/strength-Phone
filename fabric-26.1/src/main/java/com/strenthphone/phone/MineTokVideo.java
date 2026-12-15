package com.strenthphone.phone;

import com.strenthphone.audio.VideoAudioPlayer;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class MineTokVideo {
    public static final byte[] MTK_MAGIC = "MTK1".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] SPV_MAGIC = "SPV1".getBytes(StandardCharsets.US_ASCII);
    public static final int MAX_DURATION_MS = 15_000;
    public static final int MAX_UPLOAD_BYTES = 3_450_000;
    private static final int TARGET_MAX_W = 240;
    private static final int TARGET_MAX_H = 380;
    private static final int MIN_FRAME_STEP_MS = 82;

    public record EncodedVideo(byte[] bytes, int durationMs, int frameCount) {}

    public record FrameRef(long fileOffset, int length, int timestampMs) {}

    public record VideoIndex(int durationMs, List<FrameRef> frames, boolean hasAudio) {}

    public static EncodedVideo encodeFromSpv(Path spvPath) throws IOException {
        if (spvPath == null || !Files.exists(spvPath)) {
            throw new IOException("Video file not found");
        }
        List<int[]> rawTimestamps = new ArrayList<>();
        List<byte[]> rawJpegs = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(spvPath)))) {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (!Arrays.equals(magic, SPV_MAGIC)) {
                throw new IOException("Unsupported video format");
            }
            in.readInt();
            int lastKeptTs = -MIN_FRAME_STEP_MS;
            while (true) {
                int ts;
                int len;
                try {
                    ts = in.readInt();
                    len = in.readInt();
                } catch (EOFException eof) {
                    break;
                }
                if (len <= 0 || len > 3_000_000) {
                    break;
                }
                byte[] jpeg = new byte[len];
                in.readFully(jpeg);
                if (ts > MAX_DURATION_MS) {
                    break;
                }
                if (rawJpegs.isEmpty() || ts - lastKeptTs >= MIN_FRAME_STEP_MS) {
                    rawTimestamps.add(new int[]{Math.max(0, ts)});
                    rawJpegs.add(jpeg);
                    lastKeptTs = ts;
                }
            }
        }
        if (rawJpegs.isEmpty()) {
            throw new IOException("Video has no frames");
        }

        byte[] audioBytes = new byte[0];
        Path audioPath = VideoAudioPlayer.audioPathFor(spvPath);
        if (audioPath != null && Files.exists(audioPath)) {
            byte[] read = Files.readAllBytes(audioPath);
            if (read.length > 0 && read.length <= 260_000) {
                audioBytes = read;
            }
        }

        int durationMs = Math.max(400, Math.min(MAX_DURATION_MS, rawTimestamps.get(rawTimestamps.size() - 1)[0] + MIN_FRAME_STEP_MS));
        float[] qualities = new float[]{0.64f, 0.52f, 0.42f};
        for (float q : qualities) {
            byte[] packed = packFrames(rawTimestamps, rawJpegs, audioBytes, durationMs, q);
            if (packed.length <= MAX_UPLOAD_BYTES) {
                return new EncodedVideo(packed, durationMs, rawJpegs.size());
            }
        }
        throw new IOException("Video is too large (max 3.5 MB)");
    }

    private static byte[] packFrames(
            List<int[]> timestamps,
            List<byte[]> rawJpegs,
            byte[] audioBytes,
            int durationMs,
            float quality
    ) throws IOException {
        List<byte[]> encoded = new ArrayList<>(rawJpegs.size());
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(quality);
            }
            for (byte[] raw : rawJpegs) {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(raw));
                if (img == null) {
                    continue;
                }
                BufferedImage scaled = scalePortrait(img);
                ByteArrayOutputStream out = new ByteArrayOutputStream(16_384);
                try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
                    writer.setOutput(stream);
                    writer.write(null, new IIOImage(scaled, null, null), param);
                    stream.flush();
                } finally {
                    writer.setOutput(null);
                }
                encoded.add(out.toByteArray());
            }
        } finally {
            writer.dispose();
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream(Math.max(65_536, encoded.size() * 12_000 + audioBytes.length));
        try (DataOutputStream dos = new DataOutputStream(bos)) {
            dos.write(MTK_MAGIC);
            dos.writeInt(durationMs);
            dos.writeInt(encoded.size());
            dos.writeInt(audioBytes.length);
            if (audioBytes.length > 0) {
                dos.write(audioBytes);
            }
            int count = Math.min(encoded.size(), timestamps.size());
            for (int i = 0; i < count; i++) {
                byte[] frame = encoded.get(i);
                dos.writeInt(timestamps.get(i)[0]);
                dos.writeInt(frame.length);
                dos.write(frame);
            }
        }
        return bos.toByteArray();
    }

    private static BufferedImage scalePortrait(BufferedImage src) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        float scale = Math.min(1.0f, Math.min((float) TARGET_MAX_W / Math.max(1, sw), (float) TARGET_MAX_H / Math.max(1, sh)));
        int dw = Math.max(2, Math.round(sw * scale));
        int dh = Math.max(2, Math.round(sh * scale));
        BufferedImage dst = new BufferedImage(dw, dh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = dst.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(src, 0, 0, dw, dh, null);
        } finally {
            g.dispose();
        }
        return dst;
    }

    public static VideoIndex readIndexAndExtractAudio(Path mtkPath) {
        if (mtkPath == null || !Files.exists(mtkPath)) {
            return null;
        }
        try (RandomAccessFile raf = new RandomAccessFile(mtkPath.toFile(), "r")) {
            long fileLen = raf.length();
            if (fileLen < 16) {
                return null;
            }
            byte[] magic = new byte[4];
            raf.readFully(magic);
            if (!Arrays.equals(magic, MTK_MAGIC)) {
                return null;
            }
            int durationMs = Math.max(400, raf.readInt());
            int frameCount = raf.readInt();
            int audioLen = raf.readInt();
            if (frameCount <= 0 || frameCount > 600 || audioLen < 0 || audioLen > 400_000) {
                return null;
            }
            boolean hasAudio = false;
            if (audioLen > 0) {
                Path audioOut = VideoAudioPlayer.audioPathFor(mtkPath);
                if (audioOut != null && !Files.exists(audioOut)) {
                    byte[] audio = new byte[audioLen];
                    raf.readFully(audio);
                    Files.write(audioOut, audio);
                } else {
                    raf.skipBytes(audioLen);
                }
                hasAudio = true;
            }
            List<FrameRef> refs = new ArrayList<>(frameCount);
            for (int i = 0; i < frameCount; i++) {
                if (raf.getFilePointer() + 8 > fileLen) {
                    break;
                }
                int ts = raf.readInt();
                int len = raf.readInt();
                long offset = raf.getFilePointer();
                if (len <= 0 || len > 2_000_000 || offset + len > fileLen) {
                    break;
                }
                refs.add(new FrameRef(offset, len, ts));
                raf.seek(offset + len);
            }
            if (refs.isEmpty()) {
                return null;
            }
            return new VideoIndex(durationMs, refs, hasAudio);
        } catch (Exception e) {
            return null;
        }
    }

    public static BufferedImage readFrame(Path mtkPath, FrameRef ref) {
        if (mtkPath == null || ref == null || !Files.exists(mtkPath)) {
            return null;
        }
        try (RandomAccessFile raf = new RandomAccessFile(mtkPath.toFile(), "r")) {
            raf.seek(ref.fileOffset());
            byte[] jpeg = new byte[ref.length()];
            raf.readFully(jpeg);
            return ImageIO.read(new ByteArrayInputStream(jpeg));
        } catch (Exception e) {
            return null;
        }
    }

    public static BufferedImage readFirstFrame(Path mtkPath) {
        VideoIndex idx = readIndexAndExtractAudio(mtkPath);
        if (idx == null || idx.frames().isEmpty()) {
            return null;
        }
        return readFrame(mtkPath, idx.frames().get(0));
    }
}
