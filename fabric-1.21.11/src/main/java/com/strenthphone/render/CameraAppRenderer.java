package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.config.PhoneConfig;
import com.strenthphone.phone.CameraAppState;
import net.minecraft.util.math.MathHelper;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Locale;

public final class CameraAppRenderer {
    public static final int TOP_CY = 82;
    public static final int FLASH_CX = 48;
    public static final int REACH_CX = 126;
    public static final int GRID_CX = 256;
    public static final int PREVIEW_CX = 352;
    public static final int TRIPOD_CX = 408;
    public static final int TIMER_CX = 464;

    public static final int REACH_PANEL_X = 0;
    public static final int REACH_PANEL_Y = 114;
    public static final int REACH_PANEL_W = 512;
    public static final int REACH_PANEL_H = 86;
    public static final int REACH_SLIDER_X = 60;
    public static final int REACH_SLIDER_W = 392;
    public static final int REACH_SLIDER_CY = 166;

    public static final int VIEW_Y = 114;
    public static final int VIEW_H = 496;
    public static final int ZOOM_CY = 572;
    public static final int[] ZOOM_XS = new int[] {196, 256, 316};

    public static final int MODE_Y = 648;
    public static final int PHOTO_MODE_CX = 204;
    public static final int VIDEO_MODE_CX = 314;

    public static final int SHUTTER_CY = 744;
    public static final int THUMB_CX = 82;
    public static final int SHUTTER_CX = 256;
    public static final int FLIP_CX = 430;

    private static final Color IOS_YELLOW = new Color(0xFF, 0xD6, 0x0A);
    private static final Color IOS_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color TEXT_MUTED = new Color(0x98, 0x98, 0x9F);

    private final Font fontBold12;
    private final Font fontBold14;
    private final Font fontBold16;
    private final Font fontBold84;

    private final BufferedImage iconBoltYellow;
    private final BufferedImage iconBoltSlashWhite;
    private final BufferedImage iconSliderWhite;
    private final BufferedImage iconSliderYellow;
    private final BufferedImage iconGridYellow;
    private final BufferedImage iconGridWhite;
    private final BufferedImage iconTripodYellow;
    private final BufferedImage iconTripodWhite;
    private final BufferedImage iconPreviewYellow;
    private final BufferedImage iconPreviewSlashWhite;
    private final BufferedImage iconTimerYellow;
    private final BufferedImage iconTimerWhite;
    private final BufferedImage iconFlipWhite;
    private final BufferedImage iconFlipYellow;

    public CameraAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold12 = boldBase.deriveFont(12.0f);
        this.fontBold14 = boldBase.deriveFont(14.0f);
        this.fontBold16 = boldBase.deriveFont(16.0f);
        this.fontBold84 = boldBase.deriveFont(84.0f);

        this.iconBoltYellow = tinted(loadIcon("bolt_fill"), 22, 22, IOS_YELLOW);
        this.iconBoltSlashWhite = tinted(loadIcon("bolt_slash_fill"), 22, 22, Color.WHITE);
        this.iconSliderWhite = tinted(loadIcon("slider_horizontal"), 22, 22, Color.WHITE);
        this.iconSliderYellow = tinted(loadIcon("slider_horizontal"), 22, 22, IOS_YELLOW);
        this.iconGridYellow = tinted(loadIcon("grid"), 22, 22, IOS_YELLOW);
        this.iconGridWhite = tinted(loadIcon("grid"), 22, 22, Color.WHITE);
        this.iconTripodYellow = tinted(loadIcon("tripod_place"), 20, 20, IOS_YELLOW);
        this.iconTripodWhite = tinted(loadIcon("tripod_place"), 20, 20, Color.WHITE);
        this.iconPreviewYellow = tinted(loadIcon("eye_fill"), 20, 20, IOS_YELLOW);
        this.iconPreviewSlashWhite = tinted(loadIcon("eye_slash_fill"), 20, 20, Color.WHITE);
        this.iconTimerYellow = tinted(loadIcon("timer"), 22, 22, IOS_YELLOW);
        this.iconTimerWhite = tinted(loadIcon("timer"), 22, 22, Color.WHITE);
        this.iconFlipWhite = tinted(loadIcon("camera_rotate_fill"), 28, 28, Color.WHITE);
        this.iconFlipYellow = tinted(loadIcon("camera_rotate_fill"), 28, 28, IOS_YELLOW);
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            CameraAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, false);

        boolean recording = state.isRecordingVideo();
        float reach = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getSelfieDistance() : 1.0f;
        boolean reachActive = state.reachSliderOpen || reach > 1.01f;
        drawTopToggle(g, mx, my, FLASH_CX, state.flashOn, state.flashOn ? iconBoltYellow : iconBoltSlashWhite, null);
        drawTopToggle(g, mx, my, REACH_CX, reachActive, reachActive ? iconSliderYellow : iconSliderWhite, null);
        if (recording) {
            int recSec = state.recordingElapsedSeconds();
            String recText = String.format(Locale.ENGLISH, "REC  %02d:%02d", recSec / 60, recSec % 60);
            int pillW = 128;
            int pillX = (w - pillW) / 2;
            int pillY = TOP_CY - 15;
            g.setColor(IOS_RED);
            g.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, 30, 15, 15));
            drawCenteredText(g, recText, fontBold14, w * 0.5f, TOP_CY + 5.0f, Color.WHITE);
        } else {
            drawTopToggle(g, mx, my, GRID_CX, state.gridOn, state.gridOn ? iconGridYellow : iconGridWhite, null);
        }
        boolean previewOn = StrenthphoneClient.config() != null && StrenthphoneClient.config().isTripodPreview();
        drawTopToggle(g, mx, my, PREVIEW_CX, previewOn, previewOn ? iconPreviewYellow : iconPreviewSlashWhite, null);
        drawTopToggle(g, mx, my, TRIPOD_CX, state.isTripodPlaced(), state.isTripodPlaced() ? iconTripodYellow : iconTripodWhite, null);
        if (!state.videoMode) {
            drawTopToggle(g, mx, my, TIMER_CX, state.timer3s, state.timer3s ? iconTimerYellow : iconTimerWhite, state.timer3s ? "3s" : null);
        }

        g.setColor(new Color(0x0E, 0x10, 0x15));
        g.fillRect(0, VIEW_Y, w, VIEW_H);

        BufferedImage frame = state.previewFrame();
        if (frame != null) {
            Object oldHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(frame, 0, VIEW_Y, w, VIEW_H, null);
            if (oldHint != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldHint);
            }
        }

        if (state.gridOn) {
            g.setColor(new Color(255, 255, 255, 72));
            g.setStroke(new BasicStroke(1.0f));
            int thirdW = w / 3;
            int thirdH = VIEW_H / 3;
            g.drawLine(thirdW, VIEW_Y, thirdW, VIEW_Y + VIEW_H);
            g.drawLine(thirdW * 2, VIEW_Y, thirdW * 2, VIEW_Y + VIEW_H);
            g.drawLine(0, VIEW_Y + thirdH, w, VIEW_Y + thirdH);
            g.drawLine(0, VIEW_Y + thirdH * 2, w, VIEW_Y + thirdH * 2);
        }

        if (state.reachSliderOpen) {
            drawSelfieReachDrawer(g, mx, my, reach, state.draggingReachSlider);
        }

        int pillW = 196;
        int pillH = 44;
        int pillX = (w - pillW) / 2;
        int pillY = ZOOM_CY - pillH / 2;
        g.setColor(new Color(0, 0, 0, 138));
        g.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, pillH, pillH));
        for (int i = 0; i < 3; i++) {
            int zx = ZOOM_XS[i];
            boolean active = state.zoomIndex == i;
            boolean hover = distSq(mx, my, zx, ZOOM_CY) <= 22 * 22;
            if (active || hover) {
                g.setColor(active ? new Color(255, 255, 255, 42) : new Color(255, 255, 255, 22));
                g.fill(new Ellipse2D.Float(zx - 19, ZOOM_CY - 19, 38, 38));
            }
            drawCenteredText(g, CameraAppState.ZOOM_LABELS[i], fontBold14, zx, ZOOM_CY + 5.0f, active ? IOS_YELLOW : Color.WHITE);
        }

        int countdown = state.countdownSecondsLeft();
        if (countdown > 0) {
            g.setColor(new Color(0, 0, 0, 90));
            g.fill(new Ellipse2D.Float(w * 0.5f - 66, VIEW_Y + VIEW_H * 0.5f - 66, 132, 132));
            drawCenteredText(g, String.valueOf(countdown), fontBold84, w * 0.5f, VIEW_Y + VIEW_H * 0.5f + 28.0f, Color.WHITE);
        }

        if (state.shutterFlashAlpha > 0.01f) {
            int flashA = MathHelper.clamp(Math.round(state.shutterFlashAlpha * 235.0f), 0, 235);
            g.setColor(new Color(255, 255, 255, flashA));
            g.fillRect(0, VIEW_Y, w, VIEW_H);
        }

        boolean photoActive = !state.videoMode;
        drawCenteredText(g, "PHOTO", fontBold16, PHOTO_MODE_CX, MODE_Y, photoActive ? IOS_YELLOW : TEXT_MUTED);
        drawCenteredText(g, "VIDEO", fontBold16, VIDEO_MODE_CX, MODE_Y, !photoActive ? IOS_YELLOW : TEXT_MUTED);

        int thumbSize = 60;
        int thumbX = THUMB_CX - thumbSize / 2;
        int thumbY = SHUTTER_CY - thumbSize / 2;
        boolean thumbHover = mx >= thumbX - 4 && mx <= thumbX + thumbSize + 4 && my >= thumbY - 4 && my <= thumbY + thumbSize + 4;
        BufferedImage thumb = StrenthphoneClient.photos().latestThumbnail();
        if (thumb != null) {
            g.drawImage(thumb, thumbX, thumbY, thumbSize, thumbSize, null);
        } else {
            g.setColor(new Color(0x1C, 0x1C, 0x20));
            g.fill(new RoundRectangle2D.Float(thumbX, thumbY, thumbSize, thumbSize, 14, 14));
        }
        g.setColor(new Color(255, 255, 255, thumbHover ? 220 : 90));
        g.setStroke(new BasicStroke(thumbHover ? 2.0f : 1.4f));
        g.draw(new RoundRectangle2D.Float(thumbX, thumbY, thumbSize, thumbSize, 14, 14));

        boolean shutterHover = distSq(mx, my, SHUTTER_CX, SHUTTER_CY) <= 44 * 44;
        int outerR = 42;
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(4.2f));
        g.draw(new Ellipse2D.Float(SHUTTER_CX - outerR, SHUTTER_CY - outerR, outerR * 2, outerR * 2));
        float innerScale = 1.0f - state.shutterPressAnim * 0.14f - (shutterHover ? 0.03f : 0.0f);
        if (state.videoMode) {
            g.setColor(IOS_RED);
            if (recording) {
                float sq = 30.0f * innerScale;
                g.fill(new RoundRectangle2D.Float(SHUTTER_CX - sq * 0.5f, SHUTTER_CY - sq * 0.5f, sq, sq, 7.0f, 7.0f));
            } else {
                float innerR = 34.0f * innerScale;
                g.fill(new Ellipse2D.Float(SHUTTER_CX - innerR, SHUTTER_CY - innerR, innerR * 2.0f, innerR * 2.0f));
            }
        } else {
            float innerR = 34.0f * innerScale;
            g.setColor(state.isCountingDown() ? IOS_YELLOW : Color.WHITE);
            g.fill(new Ellipse2D.Float(SHUTTER_CX - innerR, SHUTTER_CY - innerR, innerR * 2.0f, innerR * 2.0f));
        }

        boolean flipHover = distSq(mx, my, FLIP_CX, SHUTTER_CY) <= 32 * 32;
        g.setColor(state.selfieMode
                ? new Color(0x3C, 0x33, 0x0A)
                : (flipHover ? new Color(0x36, 0x36, 0x3C) : new Color(0x22, 0x22, 0x26)));
        g.fill(new Ellipse2D.Float(FLIP_CX - 29, SHUTTER_CY - 29, 58, 58));
        BufferedImage flipIc = state.selfieMode && iconFlipYellow != null ? iconFlipYellow : iconFlipWhite;
        if (flipIc != null) {
            g.drawImage(flipIc, FLIP_CX - 14, SHUTTER_CY - 14, null);
        }

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(255, 255, 255, homeBarHover ? 255 : 196));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 26, barW, barH, barH, barH));
    }

    private void drawSelfieReachDrawer(Graphics2D g, float mx, float my, float reach, boolean dragging) {
        int w = PhoneScreenCanvas.WIDTH;
        java.awt.Paint oldPaint = g.getPaint();
        g.setPaint(new GradientPaint(0, VIEW_Y, new Color(0, 0, 0, 182), 0, VIEW_Y + 98, new Color(0, 0, 0, 0)));
        g.fillRect(0, VIEW_Y, w, 98);
        g.setPaint(oldPaint);

        boolean modified = reach > PhoneConfig.MIN_SELFIE_DISTANCE + 0.01f;
        String valueLabel = String.format(Locale.ENGLISH, "%.1fx", reach);
        drawCenteredText(g, valueLabel, fontBold16, w * 0.5f, VIEW_Y + 26.0f + 1.0f, new Color(0, 0, 0, 145));
        drawCenteredText(g, valueLabel, fontBold16, w * 0.5f, VIEW_Y + 26.0f, modified ? IOS_YELLOW : Color.WHITE);

        float span = PhoneConfig.MAX_SELFIE_DISTANCE - PhoneConfig.MIN_SELFIE_DISTANCE;
        float t = Math.max(0.0f, Math.min(1.0f, (reach - PhoneConfig.MIN_SELFIE_DISTANCE) / span));
        float thumbX = REACH_SLIDER_X + t * REACH_SLIDER_W;

        int tickCount = 40;
        for (int i = 0; i <= tickCount; i++) {
            float tx = REACH_SLIDER_X + (REACH_SLIDER_W * i) / (float) tickCount;
            boolean major = (i % 10) == 0;
            boolean medium = (i % 5) == 0;
            float halfH = major ? 9.0f : (medium ? 6.5f : 4.2f);
            float distFromNeedle = Math.abs(tx - thumbX);
            if (distFromNeedle < 4.5f) {
                continue;
            }
            float edge = (float) i / (float) tickCount;
            float edgeFade = Math.min(1.0f, Math.min(edge * 7.0f + 0.35f, (1.0f - edge) * 7.0f + 0.35f));
            boolean activeTick = modified && tx <= thumbX;
            int alpha = Math.round((major ? 225 : (medium ? 175 : 115)) * edgeFade);
            Color tickColor = activeTick ? new Color(0xFF, 0xD6, 0x0A, Math.min(245, alpha + 20)) : new Color(255, 255, 255, alpha);
            g.setColor(tickColor);
            g.setStroke(new BasicStroke(major ? 1.8f : 1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(Math.round(tx), Math.round(REACH_SLIDER_CY - halfH), Math.round(tx), Math.round(REACH_SLIDER_CY + halfH));

            if (major) {
                float stepVal = PhoneConfig.MIN_SELFIE_DISTANCE + (span * i) / (float) tickCount;
                String lbl = String.format(Locale.ENGLISH, "%.1f", stepVal);
                boolean nearMajor = Math.abs(reach - stepVal) < 0.06f;
                drawCenteredText(g, lbl, fontBold12, tx, REACH_SLIDER_CY + 22.0f + 0.8f, new Color(0, 0, 0, 120));
                drawCenteredText(g, lbl, fontBold12, tx, REACH_SLIDER_CY + 22.0f, nearMajor && modified ? IOS_YELLOW : new Color(255, 255, 255, 165));
            }
        }

        if (modified) {
            g.setColor(new Color(255, 255, 255, 195));
            g.fill(new Ellipse2D.Float(REACH_SLIDER_X - 2.0f, REACH_SLIDER_CY - 15.0f, 4.0f, 4.0f));
        }

        float needleW = dragging ? 3.4f : 2.8f;
        float needleH = 24.0f;
        g.setColor(new Color(0, 0, 0, 120));
        g.fill(new RoundRectangle2D.Float(thumbX - needleW * 0.5f - 0.8f, REACH_SLIDER_CY - needleH * 0.5f + 1.0f, needleW + 1.6f, needleH, needleW + 1.6f, needleW + 1.6f));
        g.setColor(IOS_YELLOW);
        g.fill(new RoundRectangle2D.Float(thumbX - needleW * 0.5f, REACH_SLIDER_CY - needleH * 0.5f, needleW, needleH, needleW, needleW));
        g.fill(new Ellipse2D.Float(thumbX - 2.25f, REACH_SLIDER_CY - 17.5f, 4.5f, 4.5f));
    }

    private void drawTopToggle(Graphics2D g, float mx, float my, int cx, boolean active, BufferedImage icon, String badge) {
        boolean hover = distSq(mx, my, cx, TOP_CY) <= 21 * 21;
        g.setColor(active
                ? new Color(0x3C, 0x33, 0x0A)
                : (hover ? new Color(0x2A, 0x2A, 0x30) : new Color(0x18, 0x18, 0x1C)));
        g.fill(new Ellipse2D.Float(cx - 19, TOP_CY - 19, 38, 38));
        if (icon != null) {
            int iw = icon.getWidth();
            int ih = icon.getHeight();
            g.drawImage(icon, cx - iw / 2, TOP_CY - ih / 2, null);
        }
        if (badge != null) {
            drawCenteredText(g, badge, fontBold12, cx, TOP_CY + 29.0f, IOS_YELLOW);
        }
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

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static BufferedImage loadIcon(String name) {
        try (InputStream is = CameraAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
