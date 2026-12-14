package com.strenthphone.render;

import com.google.gson.Gson;
import com.strenthphone.StrenthphoneClient;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class TwemojiRegistry {
    public enum Category {
        RECENTS("Recents", "1f552"),
        SMILEYS("Smileys", "1f600"),
        PEOPLE("People", "1f44b"),
        ANIMALS("Nature", "1f43e"),
        FOOD("Food", "1f355"),
        ACTIVITIES("Games", "2694"),
        TRAVEL("Places", "2708"),
        OBJECTS("Objects", "1f48e"),
        SYMBOLS("Symbols", "2764"),
        FLAGS("Flags", "1f3f3");

        private final String title;
        private final String iconSlug;

        Category(String title, String iconSlug) {
            this.title = title;
            this.iconSlug = iconSlug;
        }

        public String title() {
            return title;
        }

        public String iconSlug() {
            return iconSlug;
        }
    }

    public record EmojiEntry(String slug, Category category, String chars, String name) {}

    public record Segment(boolean isEmoji, String value, float width) {}

    private static final class CatalogJson {
        List<String> allFiles;
        List<CatalogItemJson> catalog;
    }

    private static final class CatalogItemJson {
        String s;
        String g;
        String c;
        String n;
    }

    private static final String[] DEFAULT_RECENTS = new String[] {
            "😂", "❤️", "🔥", "😭", "👍", "💀", "👀", "🙏", "🎉", "💎", "⚔️", "💯",
            "😎", "🤝", "😤", "🥹", "✨", "⚡", "👑", "🛡️", "🏹", "😂", "🫡", "🫶"
    };

    private static final TwemojiRegistry INSTANCE = new TwemojiRegistry();

    private final Set<String> availableSlugs = new HashSet<>();
    private final List<EmojiEntry> allEntries = new ArrayList<>();
    private final Map<Category, List<EmojiEntry>> byCategory = new EnumMap<>(Category.class);
    private final Map<String, EmojiEntry> byChars = new ConcurrentHashMap<>();
    private final Map<String, BufferedImage> rawCache = new ConcurrentHashMap<>();
    private final Map<String, BufferedImage> scaledCache = new ConcurrentHashMap<>();

    private TwemojiRegistry() {
        for (Category cat : Category.values()) {
            byCategory.put(cat, new ArrayList<>());
        }
        loadCatalog();
    }

    public static TwemojiRegistry get() {
        return INSTANCE;
    }

    private void loadCatalog() {
        try (InputStream is = TwemojiRegistry.class.getResourceAsStream("/assets/strenthphone/emoji_catalog.json")) {
            if (is == null) {
                return;
            }
            CatalogJson parsed = new Gson().fromJson(new InputStreamReader(is, StandardCharsets.UTF_8), CatalogJson.class);
            if (parsed == null) {
                return;
            }
            if (parsed.allFiles != null) {
                availableSlugs.addAll(parsed.allFiles);
            }
            if (parsed.catalog != null) {
                for (CatalogItemJson item : parsed.catalog) {
                    if (item == null || item.s == null || item.c == null) {
                        continue;
                    }
                    Category cat;
                    try {
                        cat = Category.valueOf(item.g);
                    } catch (Exception ignored) {
                        cat = Category.SYMBOLS;
                    }
                    EmojiEntry entry = new EmojiEntry(item.s, cat, item.c, item.n == null ? "" : item.n);
                    allEntries.add(entry);
                    byCategory.get(cat).add(entry);
                    byChars.putIfAbsent(item.c, entry);
                }
            }
        } catch (Exception e) {
            StrenthphoneClient.LOGGER.warn("Failed to load Twemoji catalog", e);
        }
    }

    public List<EmojiEntry> entriesFor(Category category, String query, List<String> recentChars) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ENGLISH);
        if (!q.isEmpty()) {
            List<EmojiEntry> out = new ArrayList<>();
            for (EmojiEntry e : allEntries) {
                if (e.name().toLowerCase(Locale.ENGLISH).contains(q) || e.chars().equals(q)) {
                    out.add(e);
                    if (out.size() >= 180) {
                        break;
                    }
                }
            }
            return out;
        }
        if (category == Category.RECENTS) {
            List<EmojiEntry> recents = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            if (recentChars != null) {
                for (String rc : recentChars) {
                    EmojiEntry e = resolveByChar(rc);
                    if (e != null && seen.add(e.slug())) {
                        recents.add(e);
                    }
                }
            }
            for (String def : DEFAULT_RECENTS) {
                EmojiEntry e = resolveByChar(def);
                if (e != null && seen.add(e.slug())) {
                    recents.add(e);
                }
            }
            return recents;
        }
        return byCategory.getOrDefault(category, List.of());
    }

    private EmojiEntry resolveByChar(String chars) {
        if (chars == null || chars.isEmpty()) {
            return null;
        }
        EmojiEntry direct = byChars.get(chars);
        if (direct != null) {
            return direct;
        }
        String slug = matchSlugAt(chars, 0, new int[1]);
        if (slug != null) {
            return new EmojiEntry(slug, Category.RECENTS, chars, slug);
        }
        return null;
    }

    public BufferedImage getEmojiImage(String slug, int size) {
        if (slug == null || slug.isEmpty()) {
            return null;
        }
        String key = size + ":" + slug;
        BufferedImage cached = scaledCache.get(key);
        if (cached != null) {
            return cached;
        }
        BufferedImage raw = rawCache.computeIfAbsent(slug, s -> {
            try (InputStream is = TwemojiRegistry.class.getResourceAsStream("/assets/strenthphone/textures/emoji/" + s + ".png")) {
                if (is != null) {
                    return ImageIO.read(is);
                }
            } catch (Exception ignored) {
            }
            return null;
        });
        if (raw == null) {
            return null;
        }
        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(raw, 0, 0, size, size, null);
        g.dispose();
        if (scaledCache.size() > 900) {
            scaledCache.clear();
        }
        scaledCache.put(key, scaled);
        return scaled;
    }

    public int countStandaloneEmojis(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int count = 0;
        int i = 0;
        int[] endIdx = new int[1];
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            if (Character.isWhitespace(cp)) {
                i += Character.charCount(cp);
                continue;
            }
            String slug = matchSlugAt(text, i, endIdx);
            if (slug == null) {
                return 0;
            }
            count++;
            i = endIdx[0];
            if (count > 3) {
                return 0;
            }
        }
        return count;
    }

    public List<String> extractStandaloneSlugs(String text) {
        List<String> list = new ArrayList<>();
        int i = 0;
        int[] endIdx = new int[1];
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            if (Character.isWhitespace(cp)) {
                i += Character.charCount(cp);
                continue;
            }
            String slug = matchSlugAt(text, i, endIdx);
            if (slug != null) {
                list.add(slug);
                i = endIdx[0];
            } else {
                i += Character.charCount(cp);
            }
        }
        return list;
    }

    public List<Segment> tokenize(String text, FontMetrics fm, float emojiSize) {
        List<Segment> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return out;
        }
        StringBuilder textBuf = new StringBuilder();
        int i = 0;
        int[] endIdx = new int[1];
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            String slug = mightBeEmojiStart(text, i, cp) ? matchSlugAt(text, i, endIdx) : null;
            if (slug != null) {
                if (!textBuf.isEmpty()) {
                    String s = textBuf.toString();
                    out.add(new Segment(false, s, fm.stringWidth(s)));
                    textBuf.setLength(0);
                }
                out.add(new Segment(true, slug, emojiSize));
                i = endIdx[0];
            } else {
                textBuf.appendCodePoint(cp);
                i += Character.charCount(cp);
            }
        }
        if (!textBuf.isEmpty()) {
            String s = textBuf.toString();
            out.add(new Segment(false, s, fm.stringWidth(s)));
        }
        return out;
    }

    public float measureWidth(String text, FontMetrics fm, float emojiSize) {
        float w = 0.0f;
        for (Segment seg : tokenize(text, fm, emojiSize)) {
            w += seg.width();
        }
        return w;
    }

    public List<List<Segment>> wrapRichText(String text, FontMetrics fm, float maxW, float emojiSize) {
        List<List<Segment>> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add(List.of());
            return lines;
        }
        List<Segment> tokens = tokenizeAtoms(text, fm, emojiSize);
        List<Segment> current = new ArrayList<>();
        float curW = 0.0f;

        for (Segment tok : tokens) {
            if (tok.isEmoji()) {
                if (!current.isEmpty() && curW + tok.width() > maxW) {
                    lines.add(current);
                    current = new ArrayList<>();
                    curW = 0.0f;
                }
                current.add(tok);
                curW += tok.width() + 1.5f;
                continue;
            }
            String s = tok.value();
            if (" ".equals(s)) {
                if (!current.isEmpty()) {
                    float sw = fm.stringWidth(" ");
                    if (curW + sw <= maxW) {
                        current.add(new Segment(false, " ", sw));
                        curW += sw;
                    } else {
                        lines.add(current);
                        current = new ArrayList<>();
                        curW = 0.0f;
                    }
                }
                continue;
            }
            float w = tok.width();
            if (w > maxW) {
                if (!current.isEmpty()) {
                    lines.add(current);
                    current = new ArrayList<>();
                    curW = 0.0f;
                }
                StringBuilder chunk = new StringBuilder();
                for (int k = 0; k < s.length(); k++) {
                    String cand = chunk.toString() + s.charAt(k);
                    float cw = fm.stringWidth(cand);
                    if (!chunk.isEmpty() && cw > maxW) {
                        float fw = fm.stringWidth(chunk.toString());
                        lines.add(List.of(new Segment(false, chunk.toString(), fw)));
                        chunk.setLength(0);
                    }
                    chunk.append(s.charAt(k));
                }
                if (!chunk.isEmpty()) {
                    String rem = chunk.toString();
                    float rw = fm.stringWidth(rem);
                    current.add(new Segment(false, rem, rw));
                    curW = rw;
                }
                continue;
            }
            if (!current.isEmpty() && curW + w > maxW) {
                trimTrailingSpace(current);
                lines.add(current);
                current = new ArrayList<>();
                curW = 0.0f;
            }
            current.add(tok);
            curW += w;
        }
        if (!current.isEmpty() || lines.isEmpty()) {
            trimTrailingSpace(current);
            lines.add(current);
        }
        return lines;
    }

    private List<Segment> tokenizeAtoms(String text, FontMetrics fm, float emojiSize) {
        List<Segment> raw = tokenize(text, fm, emojiSize);
        List<Segment> atoms = new ArrayList<>();
        for (Segment seg : raw) {
            if (seg.isEmoji()) {
                atoms.add(seg);
                continue;
            }
            String str = seg.value();
            int i = 0;
            while (i < str.length()) {
                if (str.charAt(i) == ' ') {
                    atoms.add(new Segment(false, " ", fm.stringWidth(" ")));
                    i++;
                    while (i < str.length() && str.charAt(i) == ' ') {
                        i++;
                    }
                } else {
                    int start = i;
                    while (i < str.length() && str.charAt(i) != ' ') {
                        i++;
                    }
                    String word = str.substring(start, i);
                    atoms.add(new Segment(false, word, fm.stringWidth(word)));
                }
            }
        }
        return atoms;
    }

    private static void trimTrailingSpace(List<Segment> line) {
        if (!line.isEmpty()) {
            Segment last = line.get(line.size() - 1);
            if (!last.isEmoji() && " ".equals(last.value())) {
                line.remove(line.size() - 1);
            }
        }
    }

    public void drawRichLine(Graphics2D g, List<Segment> line, Font font, float x, float baselineY, Color textColor, float emojiSize) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int ePx = Math.round(emojiSize);
        float drawX = x;
        float eTop = baselineY - fm.getAscent() * 0.86f;
        for (Segment seg : line) {
            if (seg.isEmoji()) {
                BufferedImage img = getEmojiImage(seg.value(), ePx);
                if (img != null) {
                    g.drawImage(img, Math.round(drawX), Math.round(eTop), ePx, ePx, null);
                }
                drawX += seg.width() + 1.5f;
            } else {
                g.setColor(textColor);
                g.drawString(seg.value(), drawX, baselineY);
                drawX += seg.width();
            }
        }
    }

    public void drawEllipsizedRichText(Graphics2D g, String text, Font font, float x, float baselineY, float maxW, Color color, float emojiSize) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        List<Segment> tokens = tokenize(text, fm, emojiSize);
        float ellW = fm.stringWidth("...");
        float curX = x;
        int ePx = Math.round(emojiSize);
        float eTop = baselineY - fm.getAscent() * 0.86f;

        for (Segment seg : tokens) {
            if (seg.isEmoji()) {
                if (curX + seg.width() - x > maxW - ellW) {
                    g.setColor(color);
                    g.drawString("...", curX, baselineY);
                    return;
                }
                BufferedImage img = getEmojiImage(seg.value(), ePx);
                if (img != null) {
                    g.drawImage(img, Math.round(curX), Math.round(eTop), ePx, ePx, null);
                }
                curX += seg.width() + 2.0f;
            } else {
                String s = seg.value();
                if (curX + seg.width() - x <= maxW) {
                    g.setColor(color);
                    g.drawString(s, curX, baselineY);
                    curX += seg.width();
                } else {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < s.length(); i++) {
                        String cand = sb.toString() + s.charAt(i) + "...";
                        if (curX + fm.stringWidth(cand) - x > maxW) {
                            break;
                        }
                        sb.append(s.charAt(i));
                    }
                    g.setColor(color);
                    g.drawString(sb + "...", curX, baselineY);
                    return;
                }
            }
        }
    }

    private static boolean mightBeEmojiStart(String text, int idx, int cp) {
        if (cp >= 0x80) {
            return true;
        }
        int nextIdx = idx + Character.charCount(cp);
        if (nextIdx < text.length()) {
            int next = text.codePointAt(nextIdx);
            return next == 0xFE0F || next == 0x20E3;
        }
        return false;
    }

    private String matchSlugAt(String text, int startIdx, int[] outEndIdx) {
        int[] cps = new int[12];
        int[] ends = new int[12];
        int count = 0;
        int pos = startIdx;
        while (pos < text.length() && count < 12) {
            int cp = text.codePointAt(pos);
            cps[count] = cp;
            pos += Character.charCount(cp);
            ends[count] = pos;
            count++;
        }

        for (int len = count; len >= 1; len--) {
            String fullSlug = buildSlug(cps, len, false);
            if (availableSlugs.contains(fullSlug)) {
                outEndIdx[0] = ends[len - 1];
                return fullSlug;
            }
            String stripped = buildSlug(cps, len, true);
            if (!stripped.equals(fullSlug) && availableSlugs.contains(stripped)) {
                outEndIdx[0] = ends[len - 1];
                return stripped;
            }
        }
        return null;
    }

    private static String buildSlug(int[] cps, int len, boolean stripFe0f) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) {
            if (stripFe0f && cps[i] == 0xFE0F) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append('-');
            }
            sb.append(Integer.toHexString(cps[i]));
        }
        return sb.toString();
    }
}
