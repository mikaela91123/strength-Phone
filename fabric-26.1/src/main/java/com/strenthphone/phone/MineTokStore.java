package com.strenthphone.phone;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.VideoAudioPlayer;
import net.fabricmc.loader.api.FabricLoader;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

public final class MineTokStore {
    private static final Path CACHE_DIR = FabricLoader.getInstance().getConfigDir().resolve("strenthphone_minetok_cache");
    private static final long MAX_CACHE_BYTES = 52_428_800L;

    private final ExecutorService decodeExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "strenthphone-mtk-play");
        t.setDaemon(true);
        return t;
    });
    private final Set<String> downloadingIds = ConcurrentHashMap.newKeySet();
    private final Map<String, MineTokVideo.VideoIndex> indexCache = new ConcurrentHashMap<>();
    private final Map<String, BufferedImage> thumbCache = new ConcurrentHashMap<>();
    private final Set<String> thumbLoading = ConcurrentHashMap.newKeySet();

    private volatile String activeVideoId = null;
    private volatile int activeFrameIdx = -1;
    private volatile int requestedFrameIdx = -1;
    private volatile BufferedImage activeFrame = null;
    private volatile int frameVersion = 0;
    private final AtomicBoolean decodeInFlight = new AtomicBoolean(false);

    public Path cachedPath(String videoId) {
        if (videoId == null || videoId.isEmpty()) {
            return null;
        }
        String safe = videoId.replaceAll("[^a-zA-Z0-9_-]", "");
        return CACHE_DIR.resolve(safe + ".mtk");
    }

    public boolean isCached(String videoId) {
        Path p = cachedPath(videoId);
        return p != null && Files.exists(p);
    }

    public boolean isDownloading(String videoId) {
        return videoId != null && downloadingIds.contains(videoId);
    }

    public int frameVersion() {
        return frameVersion;
    }

    public void ensureCached(String videoId, String videoKey) {
        if (videoId == null || videoId.isEmpty() || videoKey == null || videoKey.isEmpty()) {
            return;
        }
        Path target = cachedPath(videoId);
        if (target == null || Files.exists(target)) {
            return;
        }
        if (!downloadingIds.add(videoId)) {
            return;
        }
        if (StrenthphoneClient.relay() == null) {
            downloadingIds.remove(videoId);
            return;
        }
        StrenthphoneClient.relay().downloadMineTokVideoAsync(videoKey, bytes -> {
            try {
                if (bytes != null && bytes.length >= 16) {
                    Files.createDirectories(CACHE_DIR);
                    Files.write(target, bytes);
                    MineTokVideo.VideoIndex idx = MineTokVideo.readIndexAndExtractAudio(target);
                    if (idx != null) {
                        indexCache.put(videoId, idx);
                    }
                    trimCacheIfNeeded();
                    frameVersion++;
                }
            } catch (IOException ignored) {
            } finally {
                downloadingIds.remove(videoId);
            }
        });
    }

    public void saveLocallyToCache(String videoId, byte[] bytes) {
        if (videoId == null || bytes == null || bytes.length < 16) {
            return;
        }
        Path target = cachedPath(videoId);
        if (target == null) {
            return;
        }
        try {
            Files.createDirectories(CACHE_DIR);
            Files.write(target, bytes);
            MineTokVideo.VideoIndex idx = MineTokVideo.readIndexAndExtractAudio(target);
            if (idx != null) {
                indexCache.put(videoId, idx);
            }
            trimCacheIfNeeded();
            frameVersion++;
        } catch (IOException ignored) {
        }
    }

    public void removeCached(String videoId) {
        if (videoId == null) {
            return;
        }
        indexCache.remove(videoId);
        thumbCache.remove(videoId);
        Path p = cachedPath(videoId);
        if (p != null) {
            try {
                Files.deleteIfExists(p);
                Path audio = VideoAudioPlayer.audioPathFor(p);
                if (audio != null) {
                    Files.deleteIfExists(audio);
                }
            } catch (IOException ignored) {
            }
        }
    }

    public BufferedImage getGridThumbnail(String videoId, String videoKey) {
        if (videoId == null || videoId.isEmpty()) {
            return null;
        }
        BufferedImage cached = thumbCache.get(videoId);
        if (cached != null) {
            return cached;
        }
        Path p = cachedPath(videoId);
        if (p == null || !Files.exists(p)) {
            ensureCached(videoId, videoKey);
            return null;
        }
        if (thumbLoading.add(videoId)) {
            decodeExecutor.execute(() -> {
                try {
                    BufferedImage raw = MineTokVideo.readFirstFrame(p);
                    if (raw != null) {
                        BufferedImage sq = cropCenter(raw, 164, 210);
                        thumbCache.put(videoId, sq);
                        frameVersion++;
                    }
                } finally {
                    thumbLoading.remove(videoId);
                }
            });
        }
        return null;
    }

    public BufferedImage getFrameAt(String videoId, String videoKey, int positionMs) {
        if (videoId == null || videoId.isEmpty()) {
            return null;
        }
        Path p = cachedPath(videoId);
        if (p == null || !Files.exists(p)) {
            ensureCached(videoId, videoKey);
            if (!videoId.equals(activeVideoId)) {
                activeVideoId = videoId;
                activeFrame = null;
                activeFrameIdx = -1;
                requestedFrameIdx = -1;
            }
            return null;
        }
        MineTokVideo.VideoIndex idx = indexCache.computeIfAbsent(videoId, k -> MineTokVideo.readIndexAndExtractAudio(p));
        if (idx == null || idx.frames().isEmpty()) {
            return null;
        }
        if (!videoId.equals(activeVideoId)) {
            activeVideoId = videoId;
            activeFrame = null;
            activeFrameIdx = -1;
            requestedFrameIdx = -1;
        }
        List<MineTokVideo.FrameRef> frames = idx.frames();
        int targetIdx = 0;
        for (int i = frames.size() - 1; i >= 0; i--) {
            if (frames.get(i).timestampMs() <= positionMs) {
                targetIdx = i;
                break;
            }
        }
        if (targetIdx != activeFrameIdx && targetIdx != requestedFrameIdx) {
            requestedFrameIdx = targetIdx;
            scheduleDecode(videoId, p, frames, targetIdx);
        }
        return activeFrame;
    }

    public int durationMs(String videoId, int fallbackMs) {
        MineTokVideo.VideoIndex idx = videoId == null ? null : indexCache.get(videoId);
        return idx != null ? idx.durationMs() : Math.max(400, fallbackMs);
    }

    private void scheduleDecode(String videoId, Path path, List<MineTokVideo.FrameRef> frames, int idx) {
        if (!decodeInFlight.compareAndSet(false, true)) {
            return;
        }
        decodeExecutor.execute(() -> {
            try {
                int current = idx;
                while (true) {
                    if (!videoId.equals(activeVideoId) || current < 0 || current >= frames.size()) {
                        break;
                    }
                    BufferedImage decoded = MineTokVideo.readFrame(path, frames.get(current));
                    if (decoded != null && videoId.equals(activeVideoId)) {
                        activeFrame = decoded;
                        activeFrameIdx = current;
                        frameVersion++;
                    }
                    int next = requestedFrameIdx;
                    if (next == current || !videoId.equals(activeVideoId)) {
                        break;
                    }
                    current = next;
                }
            } finally {
                decodeInFlight.set(false);
            }
        });
    }

    private static BufferedImage cropCenter(BufferedImage src, int targetW, int targetH) {
        BufferedImage dst = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = dst.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            float scale = Math.max(targetW / (float) Math.max(1, src.getWidth()), targetH / (float) Math.max(1, src.getHeight()));
            int rw = Math.round(src.getWidth() * scale);
            int rh = Math.round(src.getHeight() * scale);
            g.drawImage(src, (targetW - rw) / 2, (targetH - rh) / 2, rw, rh, null);
        } finally {
            g.dispose();
        }
        return dst;
    }

    private static void trimCacheIfNeeded() {
        try {
            if (!Files.exists(CACHE_DIR)) {
                return;
            }
            List<Path> files;
            try (Stream<Path> s = Files.list(CACHE_DIR)) {
                files = s.filter(p -> p.getFileName().toString().endsWith(".mtk"))
                        .sorted(Comparator.comparingLong(p -> {
                            try {
                                return Files.getLastModifiedTime(p).toMillis();
                            } catch (IOException e) {
                                return 0L;
                            }
                        }))
                        .toList();
            }
            long total = 0L;
            for (Path f : files) {
                total += Files.size(f);
            }
            for (Path f : files) {
                if (total <= MAX_CACHE_BYTES) {
                    break;
                }
                long sz = Files.size(f);
                Files.deleteIfExists(f);
                Path audio = VideoAudioPlayer.audioPathFor(f);
                if (audio != null) {
                    Files.deleteIfExists(audio);
                }
                total -= sz;
            }
        } catch (IOException ignored) {
        }
    }
}
