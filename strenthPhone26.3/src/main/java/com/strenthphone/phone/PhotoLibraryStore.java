package com.strenthphone.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.VideoAudioPlayer;
import net.fabricmc.loader.api.FabricLoader;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class PhotoLibraryStore {
    public record PhotoEntry(Path path, String fileName, long modifiedMillis, boolean video, int durationMs) {
        public String formattedTimestamp() {
            LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(modifiedMillis), ZoneId.systemDefault());
            LocalDate today = LocalDate.now();
            String time = dt.format(TIME_LABEL_FMT);
            if (dt.toLocalDate().equals(today)) {
                return "Today · " + time;
            }
            if (dt.toLocalDate().equals(today.minusDays(1))) {
                return "Yesterday · " + time;
            }
            return dt.format(DATE_LABEL_FMT) + " · " + time;
        }

        public String formattedDuration() {
            int totalSec = Math.max(0, (durationMs + 500) / 1000);
            int mins = totalSec / 60;
            int secs = totalSec % 60;
            return String.format(Locale.ENGLISH, "%d:%02d", mins, secs);
        }
    }

    private record VideoFrameRef(long fileOffset, int length, int timestampMs) {}

    private static final class QueuedVideoFrame {
        final int timestampMs;
        final int width;
        final int height;
        final int[] pixels;

        QueuedVideoFrame(int timestampMs, int width, int height, int[] pixels) {
            this.timestampMs = timestampMs;
            this.width = width;
            this.height = height;
            this.pixels = pixels;
        }
    }

    public final class ActiveVideoRecorder {
        private final Path targetPath;
        private final String fileName;
        private final ArrayBlockingQueue<QueuedVideoFrame> queue = new ArrayBlockingQueue<>(3);
        private final AtomicBoolean closed = new AtomicBoolean(false);
        private final VideoAudioPlayer.Recorder audioRecorder;
        private BufferedImage firstFrameThumbSrc;
        private int lastTimestampMs = 0;

        ActiveVideoRecorder(Path targetPath, String fileName) {
            this.targetPath = targetPath;
            this.fileName = fileName;
            this.audioRecorder = VideoAudioPlayer.Recorder.start();
            Thread.ofVirtual().name("strenthphone-video-rec").start(this::runWriter);
        }

        public boolean offerFrame(int timestampMs, int width, int height, int[] rgbPixels) {
            if (closed.get() || queue.remainingCapacity() == 0) {
                return false;
            }
            int[] copy = new int[rgbPixels.length];
            System.arraycopy(rgbPixels, 0, copy, 0, rgbPixels.length);
            return queue.offer(new QueuedVideoFrame(timestampMs, width, height, copy));
        }

        public void finish() {
            closed.set(true);
            audioRecorder.stopCapture();
        }

        private void runWriter() {
            int framesWritten = 0;
            try {
                Files.createDirectories(PHOTOS_DIR);
                try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(targetPath)))) {
                    out.write(VIDEO_MAGIC);
                    out.writeInt(0);
                    BufferedImage scratch = null;
                    ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
                    try {
                        ImageWriteParam param = writer.getDefaultWriteParam();
                        if (param.canWriteCompressed()) {
                            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                            param.setCompressionQuality(0.85f);
                        }
                        while (!closed.get() || !queue.isEmpty()) {
                            QueuedVideoFrame frame = queue.poll();
                            if (frame == null) {
                                Thread.sleep(10);
                                continue;
                            }
                            if (scratch == null || scratch.getWidth() != frame.width || scratch.getHeight() != frame.height) {
                                scratch = new BufferedImage(frame.width, frame.height, BufferedImage.TYPE_INT_RGB);
                            }
                            scratch.setRGB(0, 0, frame.width, frame.height, frame.pixels, 0, frame.width);
                            if (firstFrameThumbSrc == null) {
                                firstFrameThumbSrc = new BufferedImage(frame.width, frame.height, BufferedImage.TYPE_INT_RGB);
                                firstFrameThumbSrc.setRGB(0, 0, frame.width, frame.height, frame.pixels, 0, frame.width);
                            }
                            ByteArrayOutputStream jpegBytes = new ByteArrayOutputStream(28_672);
                            try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(jpegBytes)) {
                                writer.setOutput(stream);
                                writer.write(null, new IIOImage(scratch, null, null), param);
                                stream.flush();
                            } finally {
                                writer.setOutput(null);
                            }
                            byte[] encoded = jpegBytes.toByteArray();
                            out.writeInt(frame.timestampMs);
                            out.writeInt(encoded.length);
                            out.write(encoded);
                            lastTimestampMs = Math.max(lastTimestampMs, frame.timestampMs);
                            framesWritten++;
                        }
                    } finally {
                        writer.dispose();
                    }
                }
            } catch (Exception ignored) {
            }

            if (framesWritten <= 0) {
                audioRecorder.cancel();
                try {
                    Files.deleteIfExists(targetPath);
                } catch (IOException ignored) {
                }
                return;
            }

            audioRecorder.stopAndSave(VideoAudioPlayer.audioPathFor(targetPath));

            int totalDurationMs = Math.max(400, lastTimestampMs);
            try (RandomAccessFile raf = new RandomAccessFile(targetPath.toFile(), "rw")) {
                raf.seek(4);
                raf.writeInt(totalDurationMs);
            } catch (IOException ignored) {
            }

            if (firstFrameThumbSrc != null) {
                BufferedImage thumb = makeRoundedThumb(firstFrameThumbSrc, 60);
                BufferedImage gridThumb = makeSquareImage(firstFrameThumbSrc, 168);
                latestThumbnail = thumb;
                gridThumbs.put(fileName, gridThumb);
            }
            media.add(0, new PhotoEntry(targetPath, fileName, System.currentTimeMillis(), true, totalDurationMs));
            version.incrementAndGet();
        }
    }

    private static final byte[] VIDEO_MAGIC = "SPV1".getBytes(StandardCharsets.US_ASCII);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type STRING_SET_TYPE = new TypeToken<Set<String>>() {}.getType();
    private static final DateTimeFormatter FILE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private static final DateTimeFormatter TIME_LABEL_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_LABEL_FMT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
    private static final Path PHOTOS_DIR = FabricLoader.getInstance().getGameDir().resolve("strenthphone").resolve("photos");
    private static final Path FAVORITES_PATH = PHOTOS_DIR.resolve("favorites.json");

    private final List<PhotoEntry> media = new CopyOnWriteArrayList<>();
    private final Set<String> favorites = ConcurrentHashMap.newKeySet();
    private final Map<String, BufferedImage> gridThumbs = new ConcurrentHashMap<>();
    private final Set<String> loadingThumbs = ConcurrentHashMap.newKeySet();
    private final AtomicInteger version = new AtomicInteger(0);
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "strenthphone-photo-io");
        t.setDaemon(true);
        return t;
    });
    private final ExecutorService videoDecodeExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "strenthphone-video-play");
        t.setDaemon(true);
        return t;
    });

    private volatile BufferedImage latestThumbnail = null;
    private volatile String fullViewFile = null;
    private volatile BufferedImage fullViewImage = null;
    private volatile String loadedVideoFile = null;
    private volatile List<VideoFrameRef> loadedVideoIndex = null;
    private volatile int activeVideoFrameIndex = -1;
    private volatile int requestedVideoFrameIndex = -1;
    private volatile BufferedImage activeVideoFrame = null;
    private final AtomicBoolean videoDecodeInFlight = new AtomicBoolean(false);

    public PhotoLibraryStore() {
        ioExecutor.submit(this::scanExisting);
    }

    public int version() {
        return version.get();
    }

    public List<PhotoEntry> photos() {
        List<PhotoEntry> list = new ArrayList<>();
        for (PhotoEntry e : media) {
            if (!e.video()) {
                list.add(e);
            }
        }
        return list;
    }

    public List<PhotoEntry> allMedia() {
        return media;
    }

    public PhotoEntry findByName(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return null;
        }
        for (PhotoEntry e : media) {
            if (fileName.equals(e.fileName())) {
                return e;
            }
        }
        return null;
    }

    public List<PhotoEntry> filteredPhotos(boolean favoritesOnly) {
        return filteredMedia(favoritesOnly);
    }

    public List<PhotoEntry> filteredMedia(boolean favoritesOnly) {
        if (!favoritesOnly) {
            return media;
        }
        List<PhotoEntry> list = new ArrayList<>();
        for (PhotoEntry e : media) {
            if (favorites.contains(e.fileName())) {
                list.add(e);
            }
        }
        return list;
    }

    public boolean isFavorite(String fileName) {
        return fileName != null && favorites.contains(fileName);
    }

    public void toggleFavorite(String fileName) {
        if (fileName == null) {
            return;
        }
        if (!favorites.remove(fileName)) {
            favorites.add(fileName);
        }
        version.incrementAndGet();
        ioExecutor.submit(this::saveFavorites);
    }

    public BufferedImage latestThumbnail() {
        return latestThumbnail;
    }

    public ActiveVideoRecorder startVideoRecording() {
        String name = "video_" + LocalDateTime.now().format(FILE_FMT) + ".spv";
        return new ActiveVideoRecorder(PHOTOS_DIR.resolve(name), name);
    }

    public BufferedImage getGridThumbnail(PhotoEntry entry) {
        BufferedImage cached = gridThumbs.get(entry.fileName());
        if (cached != null) {
            return cached;
        }
        if (loadingThumbs.add(entry.fileName())) {
            ioExecutor.submit(() -> {
                try {
                    BufferedImage raw = entry.video() ? readFirstVideoFrame(entry.path()) : ImageIO.read(entry.path().toFile());
                    if (raw != null) {
                        gridThumbs.put(entry.fileName(), makeSquareImage(raw, 168));
                        version.incrementAndGet();
                    }
                } catch (IOException ignored) {
                } finally {
                    loadingThumbs.remove(entry.fileName());
                }
            });
        }
        return null;
    }

    public BufferedImage getFullPreview(PhotoEntry entry) {
        if (entry == null) {
            return null;
        }
        if (entry.video()) {
            return getVideoPlaybackFrame(entry, 0);
        }
        if (entry.fileName().equals(fullViewFile) && fullViewImage != null) {
            return fullViewImage;
        }
        if (!entry.fileName().equals(fullViewFile)) {
            fullViewFile = entry.fileName();
            fullViewImage = null;
            ioExecutor.submit(() -> {
                try {
                    BufferedImage raw = ImageIO.read(entry.path().toFile());
                    if (raw != null && entry.fileName().equals(fullViewFile)) {
                        fullViewImage = fitImage(raw, 512, 560);
                        version.incrementAndGet();
                    }
                } catch (IOException ignored) {
                }
            });
        }
        return gridThumbs.get(entry.fileName());
    }

    public BufferedImage getVideoPlaybackFrame(PhotoEntry entry, int positionMs) {
        if (entry == null || !entry.video()) {
            return getFullPreview(entry);
        }
        if (!entry.fileName().equals(loadedVideoFile)) {
            loadedVideoFile = entry.fileName();
            loadedVideoIndex = null;
            activeVideoFrame = null;
            activeVideoFrameIndex = -1;
            requestedVideoFrameIndex = -1;
            videoDecodeExecutor.submit(() -> indexVideo(entry));
            return gridThumbs.get(entry.fileName());
        }
        List<VideoFrameRef> frames = loadedVideoIndex;
        if (frames == null || frames.isEmpty()) {
            return gridThumbs.get(entry.fileName());
        }
        int targetIdx = findFrameIndexAt(frames, positionMs);
        requestedVideoFrameIndex = targetIdx;
        if (targetIdx != activeVideoFrameIndex && videoDecodeInFlight.compareAndSet(false, true)) {
            videoDecodeExecutor.submit(() -> decodeRequestedVideoFrame(entry, frames));
        }
        BufferedImage frame = activeVideoFrame;
        return frame != null ? frame : gridThumbs.get(entry.fileName());
    }

    private void indexVideo(PhotoEntry entry) {
        List<VideoFrameRef> index = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(entry.path())))) {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (!java.util.Arrays.equals(magic, VIDEO_MAGIC)) {
                return;
            }
            in.readInt();
            long offset = 8L;
            while (true) {
                int ts;
                try {
                    ts = in.readInt();
                } catch (EOFException eof) {
                    break;
                }
                int len = in.readInt();
                if (len <= 0 || len > 2_000_000) {
                    break;
                }
                long dataOffset = offset + 8L;
                long skipped = 0L;
                while (skipped < len) {
                    long s = in.skip(len - skipped);
                    if (s <= 0) {
                        break;
                    }
                    skipped += s;
                }
                if (skipped < len) {
                    break;
                }
                index.add(new VideoFrameRef(dataOffset, len, ts));
                offset = dataOffset + len;
            }
        } catch (IOException ignored) {
        }
        if (entry.fileName().equals(loadedVideoFile)) {
            loadedVideoIndex = index;
            requestedVideoFrameIndex = 0;
            if (!index.isEmpty() && videoDecodeInFlight.compareAndSet(false, true)) {
                decodeRequestedVideoFrame(entry, index);
            }
        }
    }

    private void decodeRequestedVideoFrame(PhotoEntry entry, List<VideoFrameRef> frames) {
        try {
            while (entry.fileName().equals(loadedVideoFile)) {
                int idx = requestedVideoFrameIndex;
                if (idx < 0 || idx >= frames.size() || idx == activeVideoFrameIndex) {
                    break;
                }
                VideoFrameRef ref = frames.get(idx);
                byte[] jpeg = new byte[ref.length()];
                try (RandomAccessFile raf = new RandomAccessFile(entry.path().toFile(), "r")) {
                    raf.seek(ref.fileOffset());
                    raf.readFully(jpeg);
                }
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(jpeg));
                if (img != null && entry.fileName().equals(loadedVideoFile)) {
                    activeVideoFrame = img;
                    activeVideoFrameIndex = idx;
                    version.incrementAndGet();
                } else {
                    break;
                }
            }
        } catch (IOException ignored) {
        } finally {
            videoDecodeInFlight.set(false);
        }
    }

    private static int findFrameIndexAt(List<VideoFrameRef> frames, int positionMs) {
        int lo = 0;
        int hi = frames.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (frames.get(mid).timestampMs() <= positionMs) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    public void savePhotoAsync(BufferedImage captured) {
        if (captured == null) {
            return;
        }
        BufferedImage thumb = makeRoundedThumb(captured, 60);
        BufferedImage gridThumb = makeSquareImage(captured, 168);
        latestThumbnail = thumb;
        version.incrementAndGet();

        ioExecutor.submit(() -> {
            try {
                Files.createDirectories(PHOTOS_DIR);
                String name = "photo_" + LocalDateTime.now().format(FILE_FMT) + ".png";
                Path dst = PHOTOS_DIR.resolve(name);
                ImageIO.write(captured, "png", dst.toFile());
                gridThumbs.put(name, gridThumb);
                media.add(0, new PhotoEntry(dst, name, System.currentTimeMillis(), false, 0));
                version.incrementAndGet();
            } catch (IOException ignored) {
            }
        });
    }

    public void saveReceivedPhotoAsync(byte[] imageBytes, String suggestedName, Consumer<String> onSaved) {
        if (imageBytes == null || imageBytes.length == 0) {
            return;
        }
        ioExecutor.submit(() -> {
            try {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(imageBytes));
                if (img == null) {
                    return;
                }
                Files.createDirectories(PHOTOS_DIR);
                String safeBase = suggestedName != null && !suggestedName.isBlank()
                        ? suggestedName.replaceAll("[^A-Za-z0-9_.-]", "_")
                        : "recv_" + LocalDateTime.now().format(FILE_FMT) + ".png";
                if (!safeBase.toLowerCase(Locale.ENGLISH).endsWith(".png")) {
                    safeBase = safeBase + ".png";
                }
                Path dst = PHOTOS_DIR.resolve(safeBase);
                if (Files.exists(dst)) {
                    safeBase = "recv_" + LocalDateTime.now().format(FILE_FMT) + ".png";
                    dst = PHOTOS_DIR.resolve(safeBase);
                }
                ImageIO.write(img, "png", dst.toFile());
                BufferedImage gridThumb = makeSquareImage(img, 168);
                BufferedImage thumb = makeRoundedThumb(img, 60);
                gridThumbs.put(safeBase, gridThumb);
                latestThumbnail = thumb;
                media.add(0, new PhotoEntry(dst, safeBase, System.currentTimeMillis(), false, 0));
                version.incrementAndGet();
                if (onSaved != null) {
                    onSaved.accept(safeBase);
                }
            } catch (IOException ignored) {
            }
        });
    }

    public void deletePhoto(PhotoEntry entry) {
        if (entry == null) {
            return;
        }
        media.removeIf(p -> p.fileName().equals(entry.fileName()));
        favorites.remove(entry.fileName());
        gridThumbs.remove(entry.fileName());
        if (entry.fileName().equals(fullViewFile)) {
            fullViewFile = null;
            fullViewImage = null;
        }
        if (entry.fileName().equals(loadedVideoFile)) {
            loadedVideoFile = null;
            loadedVideoIndex = null;
            activeVideoFrame = null;
            activeVideoFrameIndex = -1;
        }
        version.incrementAndGet();
        if (entry.video() && StrenthphoneClient.videoAudio() != null) {
            StrenthphoneClient.videoAudio().clearCacheFor(entry.path());
        }
        ioExecutor.submit(() -> {
            try {
                Files.deleteIfExists(entry.path());
                if (entry.video()) {
                    Path audioPath = VideoAudioPlayer.audioPathFor(entry.path());
                    if (audioPath != null) {
                        Files.deleteIfExists(audioPath);
                    }
                }
            } catch (IOException ignored) {
            }
            saveFavorites();
            reloadLatestThumb();
            version.incrementAndGet();
        });
    }

    public void deletePhotosByName(Collection<String> names) {
        if (names == null || names.isEmpty()) {
            return;
        }
        List<Path> toDelete = new ArrayList<>();
        for (PhotoEntry e : media) {
            if (names.contains(e.fileName())) {
                toDelete.add(e.path());
            }
        }
        media.removeIf(p -> names.contains(p.fileName()));
        favorites.removeAll(names);
        for (String n : names) {
            gridThumbs.remove(n);
            if (n.equals(fullViewFile)) {
                fullViewFile = null;
                fullViewImage = null;
            }
            if (n.equals(loadedVideoFile)) {
                loadedVideoFile = null;
                loadedVideoIndex = null;
                activeVideoFrame = null;
                activeVideoFrameIndex = -1;
            }
        }
        version.incrementAndGet();
        ioExecutor.submit(() -> {
            for (Path p : toDelete) {
                try {
                    if (StrenthphoneClient.videoAudio() != null) {
                        StrenthphoneClient.videoAudio().clearCacheFor(p);
                    }
                    Files.deleteIfExists(p);
                    Path audioPath = VideoAudioPlayer.audioPathFor(p);
                    if (audioPath != null) {
                        Files.deleteIfExists(audioPath);
                    }
                } catch (IOException ignored) {
                }
            }
            saveFavorites();
            reloadLatestThumb();
            version.incrementAndGet();
        });
    }

    private void scanExisting() {
        loadFavorites();
        if (!Files.exists(PHOTOS_DIR)) {
            return;
        }
        List<PhotoEntry> found = new ArrayList<>();
        try (Stream<Path> stream = Files.list(PHOTOS_DIR)) {
            stream.forEach(p -> {
                String name = p.getFileName().toString();
                String lower = name.toLowerCase(Locale.ENGLISH);
                try {
                    if (lower.endsWith(".png")) {
                        found.add(new PhotoEntry(p, name, Files.getLastModifiedTime(p).toMillis(), false, 0));
                    } else if (lower.endsWith(".spv")) {
                        int dur = readVideoDurationMs(p);
                        if (dur > 0) {
                            found.add(new PhotoEntry(p, name, Files.getLastModifiedTime(p).toMillis(), true, dur));
                        }
                    }
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
        found.sort(Comparator.comparingLong(PhotoEntry::modifiedMillis).reversed());
        media.clear();
        media.addAll(found);
        reloadLatestThumb();
        version.incrementAndGet();
    }

    private static int readVideoDurationMs(Path p) {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(p))) {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (!java.util.Arrays.equals(magic, VIDEO_MAGIC)) {
                return -1;
            }
            int dur = in.readInt();
            return Math.max(400, dur);
        } catch (IOException e) {
            return -1;
        }
    }

    private static BufferedImage readFirstVideoFrame(Path p) {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(p))) {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (!java.util.Arrays.equals(magic, VIDEO_MAGIC)) {
                return null;
            }
            in.readInt();
            in.readInt();
            int len = in.readInt();
            if (len <= 0 || len > 2_000_000) {
                return null;
            }
            byte[] jpeg = new byte[len];
            in.readFully(jpeg);
            return ImageIO.read(new ByteArrayInputStream(jpeg));
        } catch (IOException e) {
            return null;
        }
    }

    private void loadFavorites() {
        if (!Files.exists(FAVORITES_PATH)) {
            return;
        }
        try {
            Set<String> loaded = GSON.fromJson(Files.readString(FAVORITES_PATH), STRING_SET_TYPE);
            if (loaded != null) {
                favorites.clear();
                favorites.addAll(loaded);
            }
        } catch (Exception ignored) {
        }
    }

    private void saveFavorites() {
        try {
            Files.createDirectories(PHOTOS_DIR);
            Files.writeString(FAVORITES_PATH, GSON.toJson(favorites));
        } catch (IOException ignored) {
        }
    }

    private void reloadLatestThumb() {
        if (media.isEmpty()) {
            latestThumbnail = null;
            return;
        }
        try {
            PhotoEntry first = media.get(0);
            BufferedImage img = first.video() ? readFirstVideoFrame(first.path()) : ImageIO.read(first.path().toFile());
            if (img != null) {
                latestThumbnail = makeRoundedThumb(img, 60);
            }
        } catch (IOException ignored) {
        }
    }

    private static BufferedImage makeSquareImage(BufferedImage src, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int sw = src.getWidth();
        int sh = src.getHeight();
        int side = Math.min(sw, sh);
        int sx = (sw - side) / 2;
        int sy = (sh - side) / 2;
        g.drawImage(src, 0, 0, size, size, sx, sy, sx + side, sy + side, null);
        g.dispose();
        return out;
    }

    private static BufferedImage fitImage(BufferedImage src, int maxW, int maxH) {
        float scale = Math.min((float) maxW / src.getWidth(), (float) maxH / src.getHeight());
        int w = Math.max(1, Math.round(src.getWidth() * scale));
        int h = Math.max(1, Math.round(src.getHeight() * scale));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private static BufferedImage makeRoundedThumb(BufferedImage src, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setClip(new RoundRectangle2D.Float(0, 0, size, size, 14, 14));
        int sw = src.getWidth();
        int sh = src.getHeight();
        int side = Math.min(sw, sh);
        int sx = (sw - side) / 2;
        int sy = (sh - side) / 2;
        g.drawImage(src, 0, 0, size, size, sx, sy, sx + side, sy + side, null);
        g.dispose();
        return out;
    }
}
