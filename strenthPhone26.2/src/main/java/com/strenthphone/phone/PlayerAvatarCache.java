package com.strenthphone.phone;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class PlayerAvatarCache {
    public static final int AVATAR_SIZE = 58;
    public static final int CALL_AVATAR_SIZE = 128;

    private static final Color[] FALLBACK_PALETTE = new Color[] {
            new Color(0x5A, 0x7D, 0x9A),
            new Color(0x6E, 0x8B, 0x74),
            new Color(0x8E, 0x6C, 0x88),
            new Color(0x9E, 0x7B, 0x56),
            new Color(0x52, 0x82, 0x8F),
            new Color(0x7B, 0x74, 0x9B)
    };

    private final Map<String, BufferedImage> rawSkins = new ConcurrentHashMap<>();
    private final Map<String, BufferedImage> fullSkins = new ConcurrentHashMap<>();
    private final Map<String, BufferedImage> smallAvatars = new ConcurrentHashMap<>();
    private final Map<String, BufferedImage> largeAvatars = new ConcurrentHashMap<>();
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();
    private final Set<String> skinInFlight = ConcurrentHashMap.newKeySet();
    private final AtomicInteger version = new AtomicInteger(0);
    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "strenthphone-avatar");
        t.setDaemon(true);
        return t;
    });

    public int version() {
        return version.get();
    }

    public BufferedImage getSmallAvatar(String username) {
        String key = normalizeKey(username);
        BufferedImage cached = smallAvatars.get(key);
        if (cached != null) {
            return cached;
        }
        requestFetch(username, key);
        BufferedImage fallback = createFallbackCircle(username, AVATAR_SIZE);
        smallAvatars.put(key, fallback);
        return fallback;
    }

    public BufferedImage getLargeAvatar(String username) {
        String key = normalizeKey(username);
        BufferedImage cached = largeAvatars.get(key);
        if (cached != null) {
            return cached;
        }
        BufferedImage raw = rawSkins.get(key);
        if (raw != null) {
            BufferedImage big = renderCircularHead(raw, CALL_AVATAR_SIZE);
            largeAvatars.put(key, big);
            return big;
        }
        requestFetch(username, key);
        BufferedImage fallback = createFallbackCircle(username, CALL_AVATAR_SIZE);
        largeAvatars.put(key, fallback);
        return fallback;
    }

    public BufferedImage getFullSkin(String username) {
        String key = normalizeKey(username);
        if (key.isEmpty()) {
            return null;
        }
        BufferedImage cached = fullSkins.get(key);
        if (cached != null) {
            return cached;
        }
        requestFullSkinFetch(username, key);
        return null;
    }

    private void requestFullSkinFetch(String username, String key) {
        if (key.isEmpty() || !skinInFlight.add(key)) {
            return;
        }
        executor.submit(() -> {
            try {
                String encoded = URLEncoder.encode(username.trim(), StandardCharsets.UTF_8);
                BufferedImage loaded = fetchImageUrl("https://mc-heads.net/skin/" + encoded);
                if (loaded == null) {
                    loaded = fetchImageUrl("https://minotar.net/skin/" + encoded);
                }
                if (loaded != null && loaded.getWidth() >= 64 && loaded.getHeight() >= 32) {
                    fullSkins.put(key, loaded);
                    version.incrementAndGet();
                }
            } catch (Exception ignored) {
            }
        });
    }

    private static BufferedImage fetchImageUrl(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setRequestProperty("User-Agent", "StrenthphoneMod/0.1");
            if (conn.getResponseCode() == 200) {
                try (InputStream is = conn.getInputStream()) {
                    return ImageIO.read(is);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
        return null;
    }

    private void requestFetch(String username, String key) {
        if (key.isEmpty() || !inFlight.add(key)) {
            return;
        }
        executor.submit(() -> {
            try {
                String encoded = URLEncoder.encode(username.trim(), StandardCharsets.UTF_8);
                URI uri = URI.create("https://mc-heads.net/avatar/" + encoded + "/128");
                HttpURLConnection conn = (HttpURLConnection) uri.toURL().openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                conn.setRequestProperty("User-Agent", "StrenthphoneMod/0.1");
                if (conn.getResponseCode() == 200) {
                    try (InputStream is = conn.getInputStream()) {
                        BufferedImage loaded = ImageIO.read(is);
                        if (loaded != null) {
                            rawSkins.put(key, loaded);
                            smallAvatars.put(key, renderCircularHead(loaded, AVATAR_SIZE));
                            largeAvatars.put(key, renderCircularHead(loaded, CALL_AVATAR_SIZE));
                            version.incrementAndGet();
                        }
                    }
                }
                conn.disconnect();
            } catch (Exception ignored) {
            }
        });
    }

    private static BufferedImage renderCircularHead(BufferedImage src, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setClip(new Ellipse2D.Float(0, 0, size, size));
        g.drawImage(src, 0, 0, size, size, null);
        g.setClip(null);
        g.setColor(new Color(0, 0, 0, 26));
        g.draw(new Ellipse2D.Float(0.5f, 0.5f, size - 1.0f, size - 1.0f));
        g.dispose();
        return out;
    }

    private static BufferedImage createFallbackCircle(String username, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int idx = Math.abs(username.hashCode()) % FALLBACK_PALETTE.length;
        g.setColor(FALLBACK_PALETTE[idx]);
        g.fill(new Ellipse2D.Float(0, 0, size, size));
        String initials = extractInitials(username);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.round(size * 0.40f)));
        FontMetrics fm = g.getFontMetrics();
        int tx = (size - fm.stringWidth(initials)) / 2;
        int ty = (size - fm.getHeight()) / 2 + fm.getAscent();
        g.setColor(Color.WHITE);
        g.drawString(initials, tx, ty);
        g.dispose();
        return out;
    }

    private static String extractInitials(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            return "?";
        }
        if (trimmed.length() == 1) {
            return trimmed.toUpperCase(Locale.ENGLISH);
        }
        return trimmed.substring(0, 2).toUpperCase(Locale.ENGLISH);
    }

    private static String normalizeKey(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ENGLISH);
    }
}
