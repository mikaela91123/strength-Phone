package com.strenthphone.net;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.BitSet;

final class CallVideo {
    static final int CHUNK = 1120;
    private static final int MAX_FRAME_BYTES = 160_000;
    private static final int SLOTS = 4;

    private static final ThreadLocal<ImageWriter> WRITER = ThreadLocal.withInitial(() ->
            ImageIO.getImageWritersByFormatName("jpeg").next());
    private static final ThreadLocal<ImageReader> READER = ThreadLocal.withInitial(() ->
            ImageIO.getImageReadersByFormatName("jpeg").next());

    private static final class FrameSlot {
        long id = -1;
        int size;
        int chunkSize = CHUNK;
        int parts;
        int receivedBytes;
        byte[] data;
        final BitSet received = new BitSet();
        long updatedNanos;

        void reset(long frameId, int totalSize, int initialChunkSize) {
            this.id = frameId;
            this.size = totalSize;
            this.chunkSize = Math.max(256, initialChunkSize);
            this.parts = (totalSize + this.chunkSize - 1) / this.chunkSize;
            this.receivedBytes = 0;
            if (this.data == null || this.data.length != totalSize) {
                this.data = new byte[totalSize];
            }
            this.received.clear();
            this.updatedNanos = System.nanoTime();
        }

        void clear() {
            this.id = -1;
            this.size = 0;
            this.parts = 0;
            this.receivedBytes = 0;
            this.received.clear();
        }
    }

    private final FrameSlot[] slots = new FrameSlot[SLOTS];
    private long latestCompletedId = -1;
    private long highestSeenId = -1;

    CallVideo() {
        for (int i = 0; i < SLOTS; i++) {
            slots[i] = new FrameSlot();
        }
    }

    static byte[] encode(BufferedImage image) throws IOException {
        BufferedImage rgb = image;
        if (image.getType() != BufferedImage.TYPE_INT_RGB) {
            rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            try {
                g.drawImage(image, 0, 0, null);
            } finally {
                g.dispose();
            }
        }
        byte[] jpeg = writeJpeg(rgb, 0.80f);
        if (jpeg.length > 28_000) {
            byte[] smaller = writeJpeg(rgb, 0.66f);
            if (smaller.length < jpeg.length) {
                return smaller;
            }
        }
        return jpeg;
    }

    static byte[] encodeScaled(BufferedImage image, int maxW, int maxH, float quality) throws IOException {
        int srcW = image.getWidth();
        int srcH = image.getHeight();
        float scale = Math.min(1.0f, Math.min((float) maxW / Math.max(1, srcW), (float) maxH / Math.max(1, srcH)));
        int dstW = Math.max(2, Math.round(srcW * scale));
        int dstH = Math.max(2, Math.round(srcH * scale));
        BufferedImage rgb = new BufferedImage(dstW, dstH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, 0, 0, dstW, dstH, null);
        } finally {
            g.dispose();
        }
        byte[] jpeg = writeJpeg(rgb, quality);
        if (jpeg.length > 16_000 && quality > 0.50f) {
            byte[] smaller = writeJpeg(rgb, Math.max(0.48f, quality - 0.16f));
            if (smaller.length < jpeg.length) {
                return smaller;
            }
        }
        return jpeg;
    }

    private static byte[] writeJpeg(BufferedImage rgb, float quality) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(20_480);
        ImageWriter writer = WRITER.get();
        ImageWriteParam param = writer.getDefaultWriteParam();
        if (param.canWriteCompressed()) {
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
        }
        try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(rgb, null, null), param);
            stream.flush();
        } finally {
            writer.setOutput(null);
        }
        return bytes.toByteArray();
    }

    static BufferedImage decode(byte[] jpeg) throws IOException {
        ImageReader reader = READER.get();
        try (MemoryCacheImageInputStream stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(jpeg))) {
            reader.setInput(stream, true, true);
            int w = reader.getWidth(0);
            int h = reader.getHeight(0);
            if (w < 1 || h < 1 || w > 640 || h > 720) {
                return null;
            }
            ImageReadParam param = reader.getDefaultReadParam();
            return reader.read(0, param);
        } finally {
            reader.setInput(null);
        }
    }

    static byte[] fragment(long id, byte[] jpeg, int offset) {
        int size = Math.min(CHUNK, jpeg.length - offset);
        return ByteBuffer.allocate(17 + size).put((byte) 2).putLong(id).putInt(jpeg.length).putInt(offset)
                .put(jpeg, offset, size).array();
    }

    synchronized byte[] accept(ByteBuffer b) {
        if (b.remaining() < 17) {
            return null;
        }
        long id = b.getLong();
        int size = b.getInt();
        int offset = b.getInt();
        int len = b.remaining();
        if (id <= latestCompletedId || id < highestSeenId - SLOTS
                || size < 1 || size > MAX_FRAME_BYTES
                || offset < 0 || offset >= size || len <= 0 || offset + len > size) {
            return null;
        }
        if (id > highestSeenId) {
            highestSeenId = id;
        }

        FrameSlot slot = findOrAllocSlot(id, size, offset, len);
        if (slot == null || slot.size != size) {
            return null;
        }
        int chunkIdx = offset / slot.chunkSize;
        if (offset % slot.chunkSize != 0 || chunkIdx >= slot.parts) {
            return null;
        }
        if (!slot.received.get(chunkIdx)) {
            b.get(slot.data, offset, len);
            slot.received.set(chunkIdx);
            slot.receivedBytes += len;
        }
        slot.updatedNanos = System.nanoTime();

        if (slot.receivedBytes < size && slot.received.cardinality() < slot.parts) {
            return null;
        }
        latestCompletedId = id;
        byte[] complete = new byte[size];
        System.arraycopy(slot.data, 0, complete, 0, size);
        for (FrameSlot s : slots) {
            if (s.id <= id) {
                s.clear();
            }
        }
        return complete;
    }

    private FrameSlot findOrAllocSlot(long id, int size, int offset, int len) {
        FrameSlot empty = null;
        FrameSlot oldest = slots[0];
        for (FrameSlot s : slots) {
            if (s.id == id) {
                return s;
            }
            if (s.id < 0 && empty == null) {
                empty = s;
            }
            if (s.id >= 0 && (oldest.id < 0 || s.id < oldest.id)) {
                oldest = s;
            }
        }
        FrameSlot target = empty != null ? empty : oldest;
        if (target.id >= id) {
            return null;
        }
        int inferredChunk = inferChunkSize(size, offset, len);
        target.reset(id, size, inferredChunk);
        return target;
    }

    private static int inferChunkSize(int size, int offset, int len) {
        if (offset == 0) {
            return offset + len == size ? Math.max(CHUNK, len) : len;
        }
        if (offset % CHUNK == 0 && len <= CHUNK) {
            return CHUNK;
        }
        if (offset % 1000 == 0 && len <= 1000) {
            return 1000;
        }
        return offset + len < size ? len : CHUNK;
    }
}
