package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.CameraAppState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;

public final class TripodPreviewOverlay {
    public static final Identifier HUD_TEXTURE_ID = Identifier.of(StrenthphoneClient.MOD_ID, "dynamic/tripod_hud");
    public static final Identifier LIVE_FEED_TEXTURE_ID = Identifier.of(StrenthphoneClient.MOD_ID, "dynamic/tripod_live");

    private static final int CANVAS_W = 360;
    private static final int CANVAS_H = 420;
    private static final int FEED_W = 320;
    private static final int FEED_H = 310;

    private final BufferedImage hudBuffer;
    private final int[] hudPixels;
    private LinearDynamicTexture hudTexture;
    private LinearDynamicTexture feedTexture;
    private boolean registered = false;
    private boolean liveFeedReady = false;
    private int lastUploadedFeedVersion = -1;

    private final Font fontSemibold17;
    private final Font fontMedium14;
    private final Font fontBold72;

    private float appearAnim = 0.0f;
    private long lastFrameNanos = 0L;

    public TripodPreviewOverlay() {
        this.hudBuffer = new BufferedImage(CANVAS_W, CANVAS_H, BufferedImage.TYPE_INT_ARGB);
        this.hudPixels = ((DataBufferInt) this.hudBuffer.getRaster().getDataBuffer()).getData();
        Font base = loadFont("/assets/strenthphone/font/proxima.ttf");
        this.fontMedium14 = base.deriveFont(Font.PLAIN, 14.5f);
        this.fontSemibold17 = base.deriveFont(Font.BOLD, 17.0f);
        this.fontBold72 = base.deriveFont(Font.BOLD, 72.0f);
    }

    public boolean hasLiveFeed() {
        return registered && liveFeedReady;
    }

    public void ensureRegistered(MinecraftClient client) {
        if (registered || client == null || client.getTextureManager() == null) {
            return;
        }
        this.hudTexture = new LinearDynamicTexture("strenthphone_tripod_hud", CANVAS_W, CANVAS_H);
        this.feedTexture = new LinearDynamicTexture("strenthphone_tripod_live", FEED_W, FEED_H);
        client.getTextureManager().registerTexture(HUD_TEXTURE_ID, this.hudTexture);
        client.getTextureManager().registerTexture(LIVE_FEED_TEXTURE_ID, this.feedTexture);
        this.registered = true;
    }

    public void render(DrawContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        CameraAppState cam = StrenthphoneClient.cameraState();
        if (mc == null || cam == null) {
            return;
        }
        boolean placed = cam.isTripodPlaced();
        if (placed) {
            ensureRegistered(mc);
            uploadLiveFeedIfNeeded(cam);
        } else {
            liveFeedReady = false;
            lastUploadedFeedVersion = -1;
        }

        boolean showPreview = placed && cam.isTripodPreviewOpen();
        long nowNanos = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.016f : MathHelper.clamp((nowNanos - lastFrameNanos) / 1_000_000_000.0f, 0.001f, 0.08f);
        lastFrameNanos = nowNanos;

        float target = showPreview ? 1.0f : 0.0f;
        float speed = showPreview ? 4.8f : 6.4f;
        if (appearAnim < target) {
            appearAnim = Math.min(target, appearAnim + dt * speed);
        } else if (appearAnim > target) {
            appearAnim = Math.max(target, appearAnim - dt * speed);
        }

        if (appearAnim <= 0.004f || hudTexture == null) {
            return;
        }

        float eased = showPreview ? easeOutBack(appearAnim) : easeOutCubic(appearAnim);
        paintHud(cam, eased);
        uploadHud();

        int sw = context.getScaledWindowWidth();
        int drawW = Math.min(156, Math.max(118, Math.round(sw * 0.25f)));
        int drawH = Math.round(drawW * ((float) CANVAS_H / CANVAS_W));
        int drawX = sw - drawW - 10;
        int drawY = 10;

        context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                HUD_TEXTURE_ID,
                drawX,
                drawY,
                0.0f,
                0.0f,
                drawW,
                drawH,
                drawW,
                drawH
        );
    }

    private void uploadLiveFeedIfNeeded(CameraAppState cam) {
        if (feedTexture == null) {
            return;
        }
        int ver = cam.previewVersion();
        BufferedImage frame = cam.previewFrame();
        if (frame == null || ver == lastUploadedFeedVersion) {
            return;
        }
        NativeImage img = feedTexture.getImage();
        if (img == null) {
            return;
        }
        int fw = frame.getWidth();
        int fh = frame.getHeight();
        int[] src = ((DataBufferInt) frame.getRaster().getDataBuffer()).getData();
        if (fw == FEED_W && fh == FEED_H) {
            for (int y = 0; y < FEED_H; y++) {
                int row = y * FEED_W;
                for (int x = 0; x < FEED_W; x++) {
                    img.setColorArgb(x, y, 0xFF000000 | (src[row + x] & 0xFFFFFF));
                }
            }
            feedTexture.upload();
            lastUploadedFeedVersion = ver;
            liveFeedReady = true;
        }
    }

    private void paintHud(CameraAppState cam, float eased) {
        Arrays.fill(hudPixels, 0);
        Graphics2D g = hudBuffer.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        float alpha = MathHelper.clamp(appearAnim * 1.25f, 0.0f, 1.0f);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

        float cardW = 328.0f;
        float cardH = 388.0f;
        float slideX = (1.0f - MathHelper.clamp(eased, 0.0f, 1.06f)) * 72.0f;
        float scale = MathHelper.lerp(MathHelper.clamp(eased, 0.0f, 1.04f), 0.88f, 1.0f);

        float rightAnchor = CANVAS_W - 14.0f;
        float topAnchor = 14.0f;
        float drawW = cardW * scale;
        float drawH = cardH * scale;
        float x = rightAnchor - drawW + slideX;
        float y = topAnchor;
        float arc = 38.0f * scale;

        g.setColor(new Color(0, 0, 0, 28));
        g.fill(new RoundRectangle2D.Float(x - 4, y + 8, drawW + 8, drawH + 8, arc + 6, arc + 6));
        g.setColor(new Color(0, 0, 0, 52));
        g.fill(new RoundRectangle2D.Float(x - 1, y + 3, drawW + 2, drawH + 3, arc + 2, arc + 2));

        Shape cardShape = new RoundRectangle2D.Float(x, y, drawW, drawH, arc, arc);
        g.setColor(new Color(0x0E, 0x10, 0x14, 240));
        g.fill(cardShape);

        Shape oldClip = g.getClip();
        g.setClip(cardShape);

        BufferedImage frame = cam.previewFrame();
        if (frame != null) {
            g.drawImage(frame, Math.round(x), Math.round(y), Math.round(drawW), Math.round(drawH), null);
        }

        if (cam.shutterFlashAlpha > 0.02f) {
            int fa = MathHelper.clamp(Math.round(cam.shutterFlashAlpha * 220.0f), 0, 220);
            g.setColor(new Color(255, 255, 255, fa));
            g.fill(cardShape);
        }

        java.awt.Paint oldPaint = g.getPaint();
        g.setPaint(new GradientPaint(0, y, new Color(0, 0, 0, 118), 0, y + 66.0f, new Color(0, 0, 0, 0)));
        g.fillRect(Math.round(x), Math.round(y), Math.round(drawW), 68);
        g.setPaint(new GradientPaint(0, y + drawH - 68.0f, new Color(0, 0, 0, 0), 0, y + drawH, new Color(0, 0, 0, 165)));
        g.fillRect(Math.round(x), Math.round(y + drawH - 70.0f), Math.round(drawW), 72);
        g.setPaint(oldPaint);

        int countdown = cam.countdownSecondsLeft();
        if (countdown > 0) {
            float cx = x + drawW * 0.5f;
            float cy = y + drawH * 0.5f;
            g.setColor(new Color(0, 0, 0, 108));
            g.fill(new Ellipse2D.Float(cx - 48, cy - 48, 96, 96));
            drawCentered(g, String.valueOf(countdown), fontBold72, cx, cy + 24.0f, Color.WHITE);
        }

        String title = "Preview";
        g.setFont(fontSemibold17);
        int titleW = g.getFontMetrics().stringWidth(title);
        float pillX = x + 16.0f;
        float pillY = y + 16.0f;
        float pillW = titleW + 28.0f;
        float pillH = 32.0f;
        Shape pillShape = new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, pillH, pillH);
        g.setColor(new Color(0x1C, 0x1C, 0x1E, 168));
        g.fill(pillShape);
        g.setColor(new Color(255, 255, 255, 62));
        g.setStroke(new BasicStroke(1.0f));
        g.draw(pillShape);
        drawCentered(g, title, fontSemibold17, pillX + pillW * 0.5f, pillY + 21.5f, Color.WHITE);

        drawBottomControlsCapsule(g, cam, x, y, drawW, drawH);

        g.setClip(oldClip);
        g.setColor(new Color(255, 255, 255, 76));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(cardShape);

        g.dispose();
    }

    private void drawBottomControlsCapsule(
            Graphics2D g,
            CameraAppState cam,
            float x,
            float y,
            float drawW,
            float drawH
    ) {
        String keySnap = keyLabel(StrenthphoneClient.tripodShutterKey(), "H");
        String keyPrev = keyLabel(StrenthphoneClient.tripodPreviewKey(), "V");
        String keyPick = keyLabel(StrenthphoneClient.openPhoneKey(), "P");

        String s1 = cam.isTripodForFaceTime()
                ? null
                : (keySnap + (cam.videoMode ? (cam.isRecordingVideo() ? " Stop" : " Rec") : " Snap"));
        String s2 = keyPrev + " Hide";
        String s3 = keyPick + " Pick Up";

        String[] items = s1 != null ? new String[] {s1, s2, s3} : new String[] {s2, s3};
        g.setFont(fontMedium14);
        FontMetrics fm = g.getFontMetrics();

        float capH = 30.0f;
        float padX = 16.0f;
        float gap = 20.0f;
        float contentW = 0.0f;
        for (String item : items) {
            contentW += fm.stringWidth(item);
        }
        contentW += gap * (items.length - 1);
        float capW = Math.min(drawW - 24.0f, contentW + padX * 2.0f);
        float capX = x + (drawW - capW) * 0.5f;
        float capY = y + drawH - capH - 14.0f;

        Shape capShape = new RoundRectangle2D.Float(capX, capY, capW, capH, capH, capH);
        g.setColor(new Color(0x1C, 0x1C, 0x1E, 174));
        g.fill(capShape);
        g.setColor(new Color(255, 255, 255, 56));
        g.setStroke(new BasicStroke(1.0f));
        g.draw(capShape);

        float curX = capX + (capW - contentW) * 0.5f;
        float baseY = capY + 20.0f;
        for (int i = 0; i < items.length; i++) {
            String item = items[i];
            g.setColor(new Color(245, 246, 250, 238));
            g.drawString(item, curX, baseY);
            curX += fm.stringWidth(item);
            if (i + 1 < items.length) {
                float divX = curX + gap * 0.5f;
                g.setColor(new Color(255, 255, 255, 58));
                g.fillRect(Math.round(divX), Math.round(capY + 8.0f), 1, Math.round(capH - 16.0f));
                curX += gap;
            }
        }
    }

    private void uploadHud() {
        NativeImage img = hudTexture.getImage();
        if (img == null) {
            return;
        }
        int[] src = hudPixels;
        for (int y = 0; y < CANVAS_H; y++) {
            int row = y * CANVAS_W;
            for (int x = 0; x < CANVAS_W; x++) {
                img.setColorArgb(x, y, src[row + x]);
            }
        }
        hudTexture.upload();
    }

    private static String keyLabel(KeyBinding key, String fallback) {
        if (key == null) {
            return fallback;
        }
        String s = key.getBoundKeyLocalizedText().getString();
        return (s == null || s.isBlank()) ? fallback : s.toUpperCase(Locale.ENGLISH);
    }

    private static void drawCentered(Graphics2D g, String text, Font font, float cx, float y, Color col) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(col);
        g.drawString(text, cx - fm.stringWidth(text) * 0.5f, y);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - MathHelper.clamp(t, 0.0f, 1.0f);
        return 1.0f - inv * inv * inv;
    }

    private static float easeOutBack(float t) {
        float c1 = 1.25f;
        float c3 = c1 + 1.0f;
        float x = MathHelper.clamp(t, 0.0f, 1.0f) - 1.0f;
        return 1.0f + c3 * x * x * x + c1 * x * x;
    }

    private static Font loadFont(String resource) {
        try (InputStream is = TripodPreviewOverlay.class.getResourceAsStream(resource)) {
            if (is != null) {
                return Font.createFont(Font.TRUETYPE_FONT, is);
            }
        } catch (Exception ignored) {
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 18);
    }
}
