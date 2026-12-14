package com.strenthphone.phone;

import com.strenthphone.render.PhoneScreenCanvas;
import net.minecraft.client.MinecraftClient;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class WallpaperStore {
    public record Wallpaper(BufferedImage image, int[] pixels) {
        private Wallpaper(BufferedImage image) {
            this(image, ((DataBufferInt) image.getRaster().getDataBuffer()).getData());
        }
    }

    private static final int WIDTH = PhoneScreenCanvas.WIDTH;
    private static final int HEIGHT = PhoneScreenCanvas.HEIGHT;
    private final Path file;
    private final AtomicBoolean importing = new AtomicBoolean();
    private Wallpaper custom;
    private int revision;

    public WallpaperStore(Path file) {
        this.file = file;
        if (Files.isRegularFile(file)) {
            try {
                custom = new Wallpaper(readWallpaper(file));
            } catch (IOException | RuntimeException ignored) {
            }
        }
    }

    public Wallpaper custom() {
        return custom;
    }

    public int revision() {
        return revision;
    }

    public boolean isImporting() {
        return importing.get();
    }

    public void importPhoto(MinecraftClient client, Supplier<Path> pick, Consumer<Boolean> finished) {
        if (!importing.compareAndSet(false, true)) {
            return;
        }
        Thread.ofPlatform().daemon().name("strenthphone-wallpaper").start(() -> {
            Wallpaper imported = null;
            boolean cancelled = false;
            try {
                Path source = pick.get();
                if (source != null) {
                    BufferedImage image = readWallpaper(source);
                    save(image);
                    imported = new Wallpaper(image);
                } else {
                    cancelled = true;
                }
            } catch (IOException | RuntimeException | LinkageError ignored) {
            }
            Wallpaper result = imported;
            boolean didCancel = cancelled;
            client.execute(() -> {
                importing.set(false);
                if (result != null) {
                    custom = result;
                    revision++;
                }
                if (!didCancel) {
                    finished.accept(result != null);
                }
            });
        });
    }

    static BufferedImage readWallpaper(Path source) throws IOException {
        if (!Files.isRegularFile(source) || Files.size(source) > 64L * 1024 * 1024) {
            throw new IOException("Invalid image file");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(source.toFile())) {
            if (input == null) {
                throw new IOException("Could not read image");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Unknown image format");
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("png") && !format.equalsIgnoreCase("jpeg")) {
                    throw new IOException("Expected PNG or JPEG");
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 32_768 || height > 32_768 || (long) width * height > 100_000_000) {
                    throw new IOException("Image is too large");
                }
                int cropWidth = Math.max(1, Math.min(width, height * WIDTH / HEIGHT));
                int cropHeight = Math.max(1, Math.min(height, width * HEIGHT / WIDTH));
                ImageReadParam read = reader.getDefaultReadParam();
                read.setSourceRegion(new Rectangle((width - cropWidth) / 2, (height - cropHeight) / 2, cropWidth, cropHeight));
                int step = Math.max(1, Math.min(cropWidth / WIDTH, cropHeight / HEIGHT));
                read.setSourceSubsampling(step, step, 0, 0);
                BufferedImage cropped = reader.read(0, read);
                BufferedImage out = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = out.createGraphics();
                try {
                    g.setColor(new Color(0x18, 0x18, 0x1C));
                    g.fillRect(0, 0, WIDTH, HEIGHT);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.drawImage(cropped, 0, 0, WIDTH, HEIGHT, null);
                } finally {
                    g.dispose();
                }
                return out;
            } finally {
                reader.dispose();
            }
        }
    }

    private void save(BufferedImage image) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "wallpaper-", ".png");
        try {
            if (!ImageIO.write(image, "png", temp.toFile())) {
                throw new IOException("Could not save wallpaper");
            }
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
