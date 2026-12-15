package com.strenthphone.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Locale;
import java.util.Optional;

public final class CompassAppRenderer {
    public static final int COPY_X = 148;
    public static final int COPY_Y = 744;
    public static final int COPY_W = 216;
    public static final int COPY_H = 44;

    private static final Color IOS_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color IOS_GREEN = new Color(0x30, 0xD1, 0x58);
    private static final Color TEXT_MUTED = new Color(0x8E, 0x8E, 0x93);
    private static final Color CARD_DARK = new Color(0x16, 0x16, 0x1B);

    private static final String[] CARDINALS = new String[] {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private final Font fontBold14;
    private final Font fontReg16;
    private final Font fontBold16;
    private final Font fontReg18;
    private final Font fontBold22;
    private final Font fontBold24;
    private final Font fontReg56;
    private final BufferedImage iconCopyWhite;

    public CompassAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold14 = boldBase.deriveFont(14.0f);
        this.fontReg16 = regularBase.deriveFont(16.0f);
        this.fontBold16 = boldBase.deriveFont(16.5f);
        this.fontReg18 = regularBase.deriveFont(18.5f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold24 = boldBase.deriveFont(24.0f);
        this.fontReg56 = regularBase.deriveFont(56.0f);
        this.iconCopyWhite = tinted(loadIcon("copy_doc"), 18, 18, Color.WHITE);
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            boolean copiedFlash,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, false);

        MinecraftClient mc = MinecraftClient.getInstance();
        float bearing = 0.0f;
        float pitch = 0.0f;
        int bx = 0;
        int by = 64;
        int bz = 0;
        String dimension = "Overworld";
        String biomeName = "Unknown";

        if (mc.player != null) {
            bearing = ((mc.player.getYaw() + 180.0f) % 360.0f + 360.0f) % 360.0f;
            pitch = mc.player.getPitch();
            BlockPos pos = mc.player.getBlockPos();
            bx = pos.getX();
            by = pos.getY();
            bz = pos.getZ();
            if (mc.world != null) {
                String dimPath = mc.world.getRegistryKey().getValue().getPath();
                dimension = formatSlug(dimPath);
                Optional<RegistryKey<Biome>> bKey = mc.world.getBiome(pos).getKey();
                if (bKey.isPresent()) {
                    biomeName = formatSlug(bKey.get().getValue().getPath());
                }
            }
        }

        int cx = w / 2;
        int cy = 286;
        int outerR = 166;
        int tickOuter = 136;

        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(cx, cy - outerR - 14, cx, cy - tickOuter + 14);

        double baseRad = Math.toRadians(-bearing);

        for (int deg = 0; deg < 360; deg += 5) {
            double ang = baseRad + Math.toRadians(deg) - Math.PI * 0.5;
            double ca = Math.cos(ang);
            double sa = Math.sin(ang);
            boolean major = (deg % 30 == 0);
            boolean cardinal = (deg % 90 == 0);
            int inner = cardinal ? (tickOuter - 20) : (major ? (tickOuter - 16) : (tickOuter - 9));
            g.setStroke(new BasicStroke(cardinal ? 2.6f : (major ? 2.0f : 1.1f)));
            g.setColor(cardinal ? Color.WHITE : (major ? new Color(0xC8, 0xC8, 0xCE) : new Color(0x52, 0x52, 0x58)));
            g.drawLine(
                    (int) Math.round(cx + ca * inner),
                    (int) Math.round(cy + sa * inner),
                    (int) Math.round(cx + ca * tickOuter),
                    (int) Math.round(cy + sa * tickOuter)
            );

            if (major) {
                int labelR = outerR - 10;
                float lx = (float) (cx + ca * labelR);
                float ly = (float) (cy + sa * labelR) + 5.0f;
                drawCenteredText(g, String.valueOf(deg), fontBold14, lx, ly, new Color(0xB4, 0xB4, 0xBC));
            }
        }

        double northAng = baseRad - Math.PI * 0.5;
        int triTipX = (int) Math.round(cx + Math.cos(northAng) * (tickOuter + 2));
        int triTipY = (int) Math.round(cy + Math.sin(northAng) * (tickOuter + 2));
        double perpX = -Math.sin(northAng);
        double perpY = Math.cos(northAng);
        int baseX = (int) Math.round(cx + Math.cos(northAng) * (tickOuter + 15));
        int baseY = (int) Math.round(cy + Math.sin(northAng) * (tickOuter + 15));
        Polygon northTri = new Polygon(
                new int[] {triTipX, (int) Math.round(baseX + perpX * 7), (int) Math.round(baseX - perpX * 7)},
                new int[] {triTipY, (int) Math.round(baseY + perpY * 7), (int) Math.round(baseY - perpY * 7)},
                3
        );
        g.setColor(IOS_RED);
        g.fillPolygon(northTri);

        String[] cardNames = new String[] {"N", "E", "S", "W"};
        for (int i = 0; i < 4; i++) {
            double ang = baseRad + Math.toRadians(i * 90) - Math.PI * 0.5;
            float rx = (float) (cx + Math.cos(ang) * 94.0);
            float ry = (float) (cy + Math.sin(ang) * 94.0) + 9.0f;
            drawCenteredText(g, cardNames[i], fontBold24, rx, ry, i == 0 ? IOS_RED : Color.WHITE);
        }

        g.setColor(new Color(0x28, 0x28, 0x2E));
        g.fill(new Ellipse2D.Float(cx - 56, cy - 56, 112, 112));

        float levelOffY = MathHelper.clamp(pitch / 90.0f, -1.0f, 1.0f) * 26.0f;
        boolean level = Math.abs(pitch) < 4.5f;
        g.setColor(level ? new Color(0x30, 0xD1, 0x58, 90) : new Color(255, 255, 255, 34));
        g.fill(new Ellipse2D.Float(cx - 18, cy + levelOffY - 18, 36, 36));
        g.setColor(level ? IOS_GREEN : new Color(0x90, 0x90, 0x98));
        g.setStroke(new BasicStroke(1.8f));
        g.drawLine(cx - 24, cy, cx + 24, cy);
        g.drawLine(cx, cy - 24, cx, cy + 24);

        int degInt = Math.round(bearing) % 360;
        String dir = CARDINALS[((int) Math.floor((bearing + 22.5f) / 45.0f)) & 7];
        drawCenteredText(g, degInt + "\u00B0 " + dir, fontReg56, cx, 536.0f, Color.WHITE);

        g.setColor(CARD_DARK);
        g.fill(new RoundRectangle2D.Float(24, 566, w - 48, 158, 22, 22));
        drawCenteredText(g, String.format(Locale.ENGLISH, "X: %d   Y: %d   Z: %d", bx, by, bz), fontBold22, cx, 610.0f, Color.WHITE);
        drawCenteredText(g, dimension + " · " + biomeName, fontReg18, cx, 650.0f, new Color(0xC0, 0xC4, 0xCE));
        drawCenteredText(g, by + " m Elevation", fontReg16, cx, 690.0f, TEXT_MUTED);

        boolean copyHover = mx >= COPY_X && mx <= COPY_X + COPY_W && my >= COPY_Y && my <= COPY_Y + COPY_H;
        g.setColor(copiedFlash ? new Color(0x16, 0x45, 0x24) : (copyHover ? new Color(0x28, 0x28, 0x30) : CARD_DARK));
        g.fill(new RoundRectangle2D.Float(COPY_X, COPY_Y, COPY_W, COPY_H, COPY_H, COPY_H));
        if (copiedFlash) {
            drawCenteredText(g, "Coords Copied!", fontBold16, cx, COPY_Y + 28.0f, IOS_GREEN);
        } else {
            if (iconCopyWhite != null) {
                g.drawImage(iconCopyWhite, COPY_X + 34, COPY_Y + 13, null);
            }
            drawLeftText(g, "Copy Coords", fontBold16, COPY_X + 62, COPY_Y + 28.0f, Color.WHITE);
        }

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(255, 255, 255, homeBarHover ? 255 : 196));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 26, barW, barH, barH, barH));
    }

    public static String currentCoordsString() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return "X: 0 Y: 64 Z: 0";
        }
        return String.format(Locale.ENGLISH, "X: %d Y: %d Z: %d", mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
    }

    private static String formatSlug(String slug) {
        if (slug == null || slug.isEmpty()) {
            return "Unknown";
        }
        String[] parts = slug.replace("the_", "").split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    private static void drawCenteredText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, cx - fm.stringWidth(text) * 0.5f, baselineY);
    }

    private static void drawLeftText(Graphics2D g, String text, Font font, float x, float baselineY, Color color) {
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, x, baselineY);
    }

    private static BufferedImage loadIcon(String name) {
        try (InputStream is = CompassAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
            if (is != null) {
                return ImageIO.read(is);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static BufferedImage tinted(BufferedImage src, int w, int h, Color tint) {
        if (src == null) {
            return null;
        }
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, 0, 0, w, h, null);
        g.setComposite(java.awt.AlphaComposite.SrcIn);
        g.setColor(tint);
        g.fillRect(0, 0, w, h);
        g.dispose();
        return dst;
    }
}
