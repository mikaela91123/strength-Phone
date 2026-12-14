package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.LibraryAppState;
import com.strenthphone.phone.PhotoLibraryStore;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

public final class LibraryAppRenderer {
    public static final int SELECT_X = 398;
    public static final int SELECT_Y = 66;
    public static final int SELECT_W = 90;
    public static final int SELECT_H = 44;

    public static final int SEG_X = 24;
    public static final int SEG_Y = 132;
    public static final int SEG_W = 464;
    public static final int SEG_H = 38;

    public static final int GRID_TOP = 184;
    public static final int TILE_SIZE = 168;
    public static final int TILE_GAP = 4;

    public static final int BACK_X = 22;
    public static final int BACK_Y = 64;
    public static final int BACK_SIZE = 44;

    public static final int SCRUB_X = 24;
    public static final int SCRUB_Y = 648;
    public static final int SCRUB_W = 464;
    public static final int SCRUB_H = 36;
    public static final int SCRUB_TRACK_X = 82;
    public static final int SCRUB_TRACK_W = 304;

    public static final int VIEW_BAR_Y = 746;
    public static final int VIEW_BAR_H = 70;
    public static final int SHARE_CX = 112;
    public static final int FAV_CX = 256;
    public static final int DEL_CX = 400;

    private static final Color IOS_BLUE = new Color(0x00, 0x7A, 0xFF);
    private static final Color IOS_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x8E, 0x8E, 0x93);
    private static final Color SEG_BG = new Color(0xEE, 0xEE, 0xF3);

    private final Font fontBold13;
    private final Font fontBold15;
    private final Font fontReg16;
    private final Font fontBold18;
    private final Font fontBold20;
    private final Font fontBold22;
    private final Font fontBold32;

    private final BufferedImage iconBackDark;
    private final BufferedImage iconNextDark;
    private final BufferedImage iconShareBlue;
    private final BufferedImage iconHeartBlue;
    private final BufferedImage iconHeartRed;
    private final BufferedImage iconHeartWhiteSmall;
    private final BufferedImage iconTrashRed;
    private final BufferedImage iconCheckBlue;
    private final BufferedImage iconPhotoStackGrey;

    public LibraryAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold13 = boldBase.deriveFont(13.0f);
        this.fontBold15 = boldBase.deriveFont(15.0f);
        this.fontReg16 = regularBase.deriveFont(16.5f);
        this.fontBold18 = boldBase.deriveFont(18.0f);
        this.fontBold20 = boldBase.deriveFont(20.0f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold32 = boldBase.deriveFont(32.0f);

        this.iconBackDark = tinted(loadIcon("chevron_left"), 20, 20, TEXT_PRIMARY);
        this.iconNextDark = tinted(loadIcon("chevron_right"), 20, 20, TEXT_PRIMARY);
        this.iconShareBlue = tinted(loadIcon("share_up"), 26, 26, IOS_BLUE);
        this.iconHeartBlue = tinted(loadIcon("heart"), 26, 26, IOS_BLUE);
        this.iconHeartRed = tinted(loadIcon("heart_fill"), 26, 26, IOS_RED);
        this.iconHeartWhiteSmall = tinted(loadIcon("heart_fill"), 18, 18, Color.WHITE);
        this.iconTrashRed = tinted(loadIcon("trash"), 26, 26, IOS_RED);
        this.iconCheckBlue = tinted(loadIcon("checkmark_circle"), 28, 28, IOS_BLUE);
        this.iconPhotoStackGrey = tinted(loadIcon("photo_stack"), 64, 64, new Color(0xC2, 0xC4, 0xCC));
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            LibraryAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        PhotoLibraryStore store = StrenthphoneClient.photos();
        List<PhotoLibraryStore.PhotoEntry> list = store.filteredMedia(state.favoritesOnly);
        if (state.isViewingPhoto()) {
            if (list.isEmpty()) {
                state.closeViewer();
            } else {
                int idx = Math.max(0, Math.min(list.size() - 1, state.viewerIndex));
                state.viewerIndex = idx;
                renderPhotoViewer(g, mx, my, state, store, list, idx, draggingHomeBar, statusBarDrawer);
                return;
            }
        }
        renderGrid(g, mx, my, state, store, list, draggingHomeBar, statusBarDrawer);
    }

    private void renderGrid(
            Graphics2D g,
            float mx,
            float my,
            LibraryAppState state,
            PhotoLibraryStore store,
            List<PhotoLibraryStore.PhotoEntry> list,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        drawLeftText(g, "Library", fontBold32, 24, 98.0f, TEXT_PRIMARY);
        String sub = list.size() == 1
                ? "1 Item · Stored Locally"
                : list.size() + " Items · Stored Locally";
        drawLeftText(g, sub, fontReg16, 24, 121.0f, TEXT_SECONDARY);

        if (!list.isEmpty()) {
            boolean selHover = mx >= SELECT_X && mx <= SELECT_X + SELECT_W && my >= SELECT_Y && my <= SELECT_Y + SELECT_H;
            g.setColor(new Color(0, 0, 0, 12));
            g.fill(new RoundRectangle2D.Float(SELECT_X, SELECT_Y + 2, SELECT_W, SELECT_H, SELECT_H, SELECT_H));
            g.setColor(selHover ? new Color(0xEB, 0xEC, 0xF2) : new Color(0xF6, 0xF6, 0xFA));
            g.fill(new RoundRectangle2D.Float(SELECT_X, SELECT_Y, SELECT_W, SELECT_H, SELECT_H, SELECT_H));
            drawCenteredText(g, state.selectMode ? "Cancel" : "Select", fontBold18, SELECT_X + SELECT_W * 0.5f, SELECT_Y + 28.0f, state.selectMode ? IOS_BLUE : TEXT_PRIMARY);
        }

        g.setColor(SEG_BG);
        g.fill(new RoundRectangle2D.Float(SEG_X, SEG_Y, SEG_W, SEG_H, 12, 12));
        int halfW = (SEG_W - 6) / 2;
        int activeX = state.favoritesOnly ? (SEG_X + 3 + halfW) : (SEG_X + 3);
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(activeX, SEG_Y + 3, halfW, SEG_H - 6, 10, 10));
        drawCenteredText(g, "All Media", fontBold15, SEG_X + 3 + halfW * 0.5f, SEG_Y + 24.0f, state.favoritesOnly ? TEXT_SECONDARY : TEXT_PRIMARY);
        drawCenteredText(g, "Favorites", fontBold15, SEG_X + 3 + halfW + halfW * 0.5f, SEG_Y + 24.0f, state.favoritesOnly ? TEXT_PRIMARY : TEXT_SECONDARY);

        if (list.isEmpty()) {
            if (iconPhotoStackGrey != null) {
                g.drawImage(iconPhotoStackGrey, (w - 64) / 2, 336, null);
            }
            drawCenteredText(g, state.favoritesOnly ? "No Favorite Items" : "No Photos or Videos Yet", fontBold22, w * 0.5f, 444.0f, TEXT_PRIMARY);
            drawCenteredText(g, state.favoritesOnly ? "Tap the heart on any item to save it here" : "Take photos or record videos with Camera", fontReg16, w * 0.5f, 476.0f, TEXT_SECONDARY);

            if (!state.favoritesOnly) {
                int bx = (w - 210) / 2;
                int by = 514;
                boolean btnHover = mx >= bx && mx <= bx + 210 && my >= by && my <= by + 48;
                g.setColor(btnHover ? new Color(0x00, 0x64, 0xD6) : IOS_BLUE);
                g.fill(new RoundRectangle2D.Float(bx, by, 210, 48, 24, 24));
                drawCenteredText(g, "Open Camera", fontBold18, w * 0.5f, by + 30.0f, Color.WHITE);
            }
            drawLightHomeBar(g, mx, my, draggingHomeBar);
            return;
        }

        int clipBottom = state.selectMode ? (VIEW_BAR_Y - 10) : (h - 36);
        Shape oldClip = g.getClip();
        g.setClip(0, GRID_TOP, w, clipBottom - GRID_TOP);

        for (int i = 0; i < list.size(); i++) {
            int col = i % 3;
            int row = i / 3;
            int tx = col * (TILE_SIZE + TILE_GAP);
            int ty = Math.round(GRID_TOP + row * (TILE_SIZE + TILE_GAP) - state.scrollOffset);
            if (ty + TILE_SIZE < GRID_TOP || ty > clipBottom) {
                continue;
            }
            PhotoLibraryStore.PhotoEntry entry = list.get(i);
            BufferedImage thumb = store.getGridThumbnail(entry);
            if (thumb != null) {
                g.drawImage(thumb, tx, ty, TILE_SIZE, TILE_SIZE, null);
            } else {
                g.setColor(new Color(0xEC, 0xEE, 0xF4));
                g.fillRect(tx, ty, TILE_SIZE, TILE_SIZE);
            }

            if (entry.video()) {
                String dur = entry.formattedDuration();
                int badgeW = 54;
                int badgeH = 22;
                int bx = tx + TILE_SIZE - badgeW - 6;
                int by = ty + TILE_SIZE - badgeH - 6;
                g.setColor(new Color(0, 0, 0, 155));
                g.fill(new RoundRectangle2D.Float(bx, by, badgeW, badgeH, 11, 11));
                drawPlayTriangle(g, bx + 11, by + badgeH * 0.5f, 5.0f, Color.WHITE);
                drawLeftText(g, dur, fontBold13, bx + 20, by + 16.0f, Color.WHITE);
            }

            if (store.isFavorite(entry.fileName()) && iconHeartWhiteSmall != null) {
                g.setColor(new Color(0, 0, 0, 95));
                g.fill(new Ellipse2D.Float(tx + 8, ty + TILE_SIZE - 30, 24, 24));
                g.drawImage(iconHeartWhiteSmall, tx + 11, ty + TILE_SIZE - 27, null);
            }

            if (state.selectMode) {
                boolean selected = state.selectedFiles.contains(entry.fileName());
                if (selected) {
                    g.setColor(new Color(0x00, 0x7A, 0xFF, 58));
                    g.fillRect(tx, ty, TILE_SIZE, TILE_SIZE);
                    g.setColor(Color.WHITE);
                    g.fill(new Ellipse2D.Float(tx + TILE_SIZE - 35, ty + 8, 28, 28));
                    if (iconCheckBlue != null) {
                        g.drawImage(iconCheckBlue, tx + TILE_SIZE - 35, ty + 8, null);
                    }
                } else {
                    g.setColor(new Color(0, 0, 0, 75));
                    g.fill(new Ellipse2D.Float(tx + TILE_SIZE - 35, ty + 8, 26, 26));
                    g.setColor(Color.WHITE);
                    g.setStroke(new BasicStroke(2.0f));
                    g.draw(new Ellipse2D.Float(tx + TILE_SIZE - 35, ty + 8, 26, 26));
                }
            }
        }
        g.setClip(oldClip);

        if (state.selectMode) {
            g.setColor(new Color(0, 0, 0, 20));
            g.fill(new RoundRectangle2D.Float(24, VIEW_BAR_Y + 4, w - 48, VIEW_BAR_H, VIEW_BAR_H, VIEW_BAR_H));
            g.setColor(new Color(248, 249, 253, 242));
            g.fill(new RoundRectangle2D.Float(24, VIEW_BAR_Y, w - 48, VIEW_BAR_H, VIEW_BAR_H, VIEW_BAR_H));
            g.setColor(new Color(0, 0, 0, 22));
            g.setStroke(new BasicStroke(1.0f));
            g.draw(new RoundRectangle2D.Float(24, VIEW_BAR_Y, w - 48, VIEW_BAR_H, VIEW_BAR_H, VIEW_BAR_H));

            int count = state.selectedFiles.size();
            String selLabel = count == 0 ? "Select Items" : (count + " Selected");
            drawLeftText(g, selLabel, fontBold20, 52, VIEW_BAR_Y + 42.0f, TEXT_PRIMARY);

            boolean canDel = count > 0;
            boolean delHover = canDel && distSq(mx, my, w - 66, VIEW_BAR_Y + VIEW_BAR_H * 0.5f) <= 28 * 28;
            g.setColor(canDel ? (delHover ? new Color(0xFF, 0xDF, 0xDE) : new Color(0xFF, 0xEE, 0xEE)) : new Color(0xF0, 0xF0, 0xF5));
            g.fill(new Ellipse2D.Float(w - 92, VIEW_BAR_Y + 11, 48, 48));
            if (iconTrashRed != null) {
                g.drawImage(iconTrashRed, w - 81, VIEW_BAR_Y + 22, null);
            }
        }

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderPhotoViewer(
            Graphics2D g,
            float mx,
            float my,
            LibraryAppState state,
            PhotoLibraryStore store,
            List<PhotoLibraryStore.PhotoEntry> list,
            int idx,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhotoLibraryStore.PhotoEntry entry = list.get(idx);

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        boolean backHover = distSq(mx, my, BACK_X + BACK_SIZE * 0.5f, BACK_Y + BACK_SIZE * 0.5f) <= 24 * 24;
        g.setColor(new Color(0, 0, 0, 14));
        g.fill(new Ellipse2D.Float(BACK_X, BACK_Y + 2, BACK_SIZE, BACK_SIZE));
        g.setColor(backHover ? new Color(0xEB, 0xEC, 0xF2) : new Color(0xF6, 0xF6, 0xFA));
        g.fill(new Ellipse2D.Float(BACK_X, BACK_Y, BACK_SIZE, BACK_SIZE));
        if (iconBackDark != null) {
            g.drawImage(iconBackDark, BACK_X + (BACK_SIZE - 20) / 2 - 1, BACK_Y + (BACK_SIZE - 20) / 2, null);
        }

        drawCenteredText(g, entry.formattedTimestamp(), fontBold18, w * 0.5f, 92.0f, TEXT_PRIMARY);
        drawRightText(g, (idx + 1) + " / " + list.size(), fontBold15, w - 24, 92.0f, TEXT_SECONDARY);

        int areaY = 132;
        int areaH = 566;
        g.setColor(new Color(0xF5, 0xF6, 0xFA));
        g.fillRect(0, areaY, w, areaH);

        BufferedImage img = entry.video()
                ? store.getVideoPlaybackFrame(entry, state.videoPositionMs)
                : store.getFullPreview(entry);
        if (img != null) {
            Object oldHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int iw = img.getWidth();
            int ih = img.getHeight();
            float scale = Math.min((float) w / iw, (float) areaH / ih);
            int dw = Math.round(iw * scale);
            int dh = Math.round(ih * scale);
            int dx = (w - dw) / 2;
            int dy = areaY + (areaH - dh) / 2;
            g.drawImage(img, dx, dy, dw, dh, null);
            if (oldHint != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldHint);
            }
        }

        if (entry.video()) {
            if (!state.videoPlaying) {
                float pcx = w * 0.5f;
                float pcy = areaY + areaH * 0.5f - 18.0f;
                g.setColor(new Color(0, 0, 0, 145));
                g.fill(new Ellipse2D.Float(pcx - 36, pcy - 36, 72, 72));
                drawPlayTriangle(g, pcx + 3, pcy, 15.0f, Color.WHITE);
            }

            g.setColor(new Color(18, 20, 28, 200));
            g.fill(new RoundRectangle2D.Float(SCRUB_X, SCRUB_Y, SCRUB_W, SCRUB_H, 18, 18));

            int btnCx = SCRUB_X + 28;
            int btnCy = SCRUB_Y + SCRUB_H / 2;
            if (state.videoPlaying) {
                g.setColor(Color.WHITE);
                g.fillRect(btnCx - 5, btnCy - 7, 4, 14);
                g.fillRect(btnCx + 2, btnCy - 7, 4, 14);
            } else {
                drawPlayTriangle(g, btnCx + 1, btnCy, 7.0f, Color.WHITE);
            }

            int durMs = Math.max(1, entry.durationMs());
            float progress = Math.max(0.0f, Math.min(1.0f, state.videoPositionMs / (float) durMs));
            int trackY = SCRUB_Y + SCRUB_H / 2 - 2;
            g.setColor(new Color(255, 255, 255, 65));
            g.fill(new RoundRectangle2D.Float(SCRUB_TRACK_X, trackY, SCRUB_TRACK_W, 4, 4, 4));
            int fillW = Math.max(4, Math.round(SCRUB_TRACK_W * progress));
            g.setColor(IOS_BLUE);
            g.fill(new RoundRectangle2D.Float(SCRUB_TRACK_X, trackY, fillW, 4, 4, 4));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Float(SCRUB_TRACK_X + fillW - 6, trackY - 4, 12, 12));

            String timeStr = formatMs(state.videoPositionMs) + " / " + entry.formattedDuration();
            drawRightText(g, timeStr, fontBold13, SCRUB_X + SCRUB_W - 14, SCRUB_Y + 23.0f, Color.WHITE);
        }

        int navCy = areaY + areaH / 2;
        if (idx > 0) {
            boolean prevHover = distSq(mx, my, 36, navCy) <= 26 * 26;
            g.setColor(new Color(255, 255, 255, prevHover ? 235 : 185));
            g.fill(new Ellipse2D.Float(14, navCy - 22, 44, 44));
            if (iconBackDark != null) {
                g.drawImage(iconBackDark, 25, navCy - 10, null);
            }
        }
        if (idx + 1 < list.size()) {
            boolean nextHover = distSq(mx, my, w - 36, navCy) <= 26 * 26;
            g.setColor(new Color(255, 255, 255, nextHover ? 235 : 185));
            g.fill(new Ellipse2D.Float(w - 58, navCy - 22, 44, 44));
            if (iconNextDark != null) {
                g.drawImage(iconNextDark, w - 45, navCy - 10, null);
            }
        }

        if (state.hasActiveToast()) {
            int tw = 310;
            int tx = (w - tw) / 2;
            int ty = 696;
            g.setColor(new Color(20, 24, 34, 215));
            g.fill(new RoundRectangle2D.Float(tx, ty, tw, 36, 18, 18));
            drawCenteredText(g, state.toastMessage, fontBold15, w * 0.5f, ty + 23.0f, Color.WHITE);
        }

        g.setColor(new Color(0, 0, 0, 20));
        g.fill(new RoundRectangle2D.Float(28, VIEW_BAR_Y + 4, w - 56, VIEW_BAR_H, VIEW_BAR_H, VIEW_BAR_H));
        g.setColor(new Color(248, 249, 253, 240));
        g.fill(new RoundRectangle2D.Float(28, VIEW_BAR_Y, w - 56, VIEW_BAR_H, VIEW_BAR_H, VIEW_BAR_H));
        g.setColor(new Color(0, 0, 0, 20));
        g.setStroke(new BasicStroke(1.0f));
        g.draw(new RoundRectangle2D.Float(28, VIEW_BAR_Y, w - 56, VIEW_BAR_H, VIEW_BAR_H, VIEW_BAR_H));

        int barCy = VIEW_BAR_Y + VIEW_BAR_H / 2;
        boolean fav = store.isFavorite(entry.fileName());
        drawViewerAction(g, mx, my, SHARE_CX, barCy, iconShareBlue, false);
        drawViewerAction(g, mx, my, FAV_CX, barCy, fav ? iconHeartRed : iconHeartBlue, fav);
        drawViewerAction(g, mx, my, DEL_CX, barCy, iconTrashRed, false);

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private static String formatMs(int ms) {
        int totalSec = Math.max(0, ms / 1000);
        return String.format(Locale.ENGLISH, "%d:%02d", totalSec / 60, totalSec % 60);
    }

    private static void drawPlayTriangle(Graphics2D g, float cx, float cy, float r, Color color) {
        g.setColor(color);
        Polygon tri = new Polygon();
        tri.addPoint(Math.round(cx - r * 0.55f), Math.round(cy - r * 0.85f));
        tri.addPoint(Math.round(cx - r * 0.55f), Math.round(cy + r * 0.85f));
        tri.addPoint(Math.round(cx + r * 0.95f), Math.round(cy));
        g.fillPolygon(tri);
    }

    private static void drawViewerAction(Graphics2D g, float mx, float my, int cx, int cy, BufferedImage icon, boolean highlightRed) {
        boolean hover = distSq(mx, my, cx, cy) <= 28 * 28;
        if (hover || highlightRed) {
            g.setColor(highlightRed ? new Color(0xFF, 0xEA, 0xEA) : new Color(0xE8, 0xF1, 0xFF));
            g.fill(new Ellipse2D.Float(cx - 26, cy - 26, 52, 52));
        }
        if (icon != null) {
            g.drawImage(icon, cx - 13, cy - 13, null);
        }
    }

    private static void drawLightHomeBar(Graphics2D g, float mx, float my, boolean draggingHomeBar) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        boolean hover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = hover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(0x1C, 0x1C, 0x1E, hover ? 235 : 170));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 26, barW, barH, barH, barH));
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

    private static void drawRightText(Graphics2D g, String text, Font font, float rightX, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, rightX - fm.stringWidth(text), baselineY);
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static BufferedImage loadIcon(String name) {
        try (InputStream is = LibraryAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
