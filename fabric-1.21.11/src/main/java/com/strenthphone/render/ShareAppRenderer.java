package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.PhoneDataStore;
import com.strenthphone.phone.PhotoLibraryStore;
import com.strenthphone.phone.PlayerAvatarCache;
import com.strenthphone.phone.ShareAppState;
import net.minecraft.client.MinecraftClient;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

public final class ShareAppRenderer {
    public static final int SEG_X = 24;
    public static final int SEG_Y = 122;
    public static final int SEG_W = 464;
    public static final int SEG_H = 40;

    public static final int LIST_TOP = 382;
    public static final int ROW_HEIGHT = 82;

    public static final int PICKER_BACK_X = 22;
    public static final int PICKER_BACK_Y = 64;
    public static final int PICKER_GRID_TOP = 148;
    public static final int PICKER_TILE = 168;
    public static final int PICKER_GAP = 4;

    private static final Color IOS_BLUE = new Color(0x00, 0x7A, 0xFF);
    private static final Color IOS_GREEN = new Color(0x34, 0xC7, 0x59);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x8E, 0x8E, 0x93);
    private static final Color DIVIDER = new Color(0xE5, 0xE5, 0xEA);
    private static final Color SEG_BG = new Color(0xEE, 0xEE, 0xF3);

    private final Font fontBold14;
    private final Font fontBold15;
    private final Font fontReg16;
    private final Font fontBold18;
    private final Font fontBold20;
    private final Font fontBold24;
    private final Font fontBold32;

    private final BufferedImage iconRadioBlue;
    private final BufferedImage iconRadioGrey;
    private final BufferedImage iconBackDark;
    private final BufferedImage iconPhotoStackGrey;

    public ShareAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold14 = boldBase.deriveFont(14.0f);
        this.fontBold15 = boldBase.deriveFont(15.0f);
        this.fontReg16 = regularBase.deriveFont(16.5f);
        this.fontBold18 = boldBase.deriveFont(18.0f);
        this.fontBold20 = boldBase.deriveFont(20.5f);
        this.fontBold24 = boldBase.deriveFont(24.0f);
        this.fontBold32 = boldBase.deriveFont(32.0f);

        BufferedImage rawRadio = loadIcon("radiowaves");
        this.iconRadioBlue = tinted(rawRadio, 44, 44, IOS_BLUE);
        this.iconRadioGrey = tinted(rawRadio, 44, 44, TEXT_SECONDARY);
        this.iconBackDark = tinted(loadIcon("chevron_left"), 20, 20, TEXT_PRIMARY);
        this.iconPhotoStackGrey = tinted(loadIcon("photo_stack"), 60, 60, new Color(0xC2, 0xC4, 0xCC));
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            ShareAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        if (state.isPickingPhoto()) {
            renderPhotoPicker(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            return;
        }
        renderRadarView(g, mx, my, state, animTime, draggingHomeBar, statusBarDrawer);
    }

    private void renderRadarView(
            Graphics2D g,
            float mx,
            float my,
            ShareAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        MinecraftClient mc = MinecraftClient.getInstance();
        PhoneDataStore store = StrenthphoneClient.phoneData();

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        drawLeftText(g, "Share", fontBold32, 24, 102.0f, TEXT_PRIMARY);

        g.setColor(SEG_BG);
        g.fill(new RoundRectangle2D.Float(SEG_X, SEG_Y, SEG_W, SEG_H, 12, 12));
        float slotW = (SEG_W - 6.0f) / 2.0f;
        int activeIdx = state.visibility.ordinal();
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(SEG_X + 3.0f + activeIdx * slotW, SEG_Y + 3, slotW, SEG_H - 6, 10, 10));
        String[] visLabels = new String[] {"Off", "Friends Only"};
        for (int i = 0; i < 2; i++) {
            float cx = SEG_X + 3.0f + i * slotW + slotW * 0.5f;
            drawCenteredText(g, visLabels[i], fontBold14, cx, SEG_Y + 25.0f, i == activeIdx ? TEXT_PRIMARY : TEXT_SECONDARY);
        }

        int radarCx = w / 2;
        int radarCy = 266;
        boolean active = state.visibility != ShareAppState.Visibility.OFF;
        if (active) {
            for (int ring = 0; ring < 3; ring++) {
                float phase = ((animTime * 0.45f) + ring * 0.333f) % 1.0f;
                float r = 42.0f + phase * 62.0f;
                int a = Math.max(0, Math.min(90, Math.round((1.0f - phase) * 85.0f)));
                g.setColor(new Color(0x00, 0x7A, 0xFF, a));
                g.setStroke(new BasicStroke(2.2f));
                g.draw(new Ellipse2D.Float(radarCx - r, radarCy - r, r * 2.0f, r * 2.0f));
            }
        }
        g.setColor(active ? new Color(0xE8, 0xF2, 0xFF) : new Color(0xF2, 0xF2, 0xF7));
        g.fill(new Ellipse2D.Float(radarCx - 44, radarCy - 44, 88, 88));
        BufferedImage rIcon = active ? iconRadioBlue : iconRadioGrey;
        if (rIcon != null) {
            g.drawImage(rIcon, radarCx - 22, radarCy - 22, null);
        }

        List<ShareAppState.NearbyPlayer> nearby = state.scanNearbyPlayers(mc, store);
        String statusLine;
        if (!active) {
            statusLine = "DropShare is Off";
        } else if (nearby.isEmpty()) {
            statusLine = "Waiting for friends in Share";
        } else {
            statusLine = nearby.size() + (nearby.size() == 1 ? " friend ready" : " friends ready");
        }
        drawCenteredText(g, statusLine, fontReg16, radarCx, 356.0f, TEXT_SECONDARY);

        g.setColor(DIVIDER);
        g.fillRect(24, LIST_TOP - 8, w - 48, 1);

        Shape oldClip = g.getClip();
        g.setClip(0, LIST_TOP, w, h - LIST_TOP - 38);

        if (nearby.isEmpty()) {
            if (!active) {
                drawCenteredText(g, "Turn on Friends Only", fontBold18, radarCx, LIST_TOP + 110.0f, TEXT_PRIMARY);
                drawCenteredText(g, "to share photos with mutual friends", fontReg16, radarCx, LIST_TOP + 142.0f, TEXT_SECONDARY);
            } else {
                drawCenteredText(g, "No Friends in Share", fontBold18, radarCx, LIST_TOP + 110.0f, TEXT_PRIMARY);
                drawCenteredText(g, "Friends only appear when you both", fontReg16, radarCx, LIST_TOP + 142.0f, TEXT_SECONDARY);
                drawCenteredText(g, "open the Share app at the same time", fontReg16, radarCx, LIST_TOP + 168.0f, TEXT_SECONDARY);
            }
        } else {
            PlayerAvatarCache avatars = StrenthphoneClient.avatars();
            for (int i = 0; i < nearby.size(); i++) {
                ShareAppState.NearbyPlayer p = nearby.get(i);
                int rowY = Math.round(LIST_TOP + i * ROW_HEIGHT - state.scrollOffset);
                if (rowY + ROW_HEIGHT < LIST_TOP || rowY > h) {
                    continue;
                }
                BufferedImage head = avatars.getSmallAvatar(p.username());
                if (head != null) {
                    g.drawImage(head, 24, rowY + (ROW_HEIGHT - 54) / 2, 54, 54, null);
                }
                drawLeftText(g, p.username(), fontBold20, 92, rowY + 36.0f, TEXT_PRIMARY);
                drawLeftText(g, "Ready in Share · Friend", fontReg16, 92, rowY + 60.0f, IOS_GREEN);

                int btnW = 126;
                int btnH = 38;
                int btnX = w - 24 - btnW;
                int btnY = rowY + (ROW_HEIGHT - btnH) / 2;
                boolean btnHover = mx >= btnX && mx <= btnX + btnW && my >= btnY && my <= btnY + btnH;

                if (p.mutualFriend()) {
                    g.setColor(btnHover ? new Color(0x00, 0x64, 0xD6) : IOS_BLUE);
                    g.fill(new RoundRectangle2D.Float(btnX, btnY, btnW, btnH, 19, 19));
                    drawCenteredText(g, "Send Photo", fontBold15, btnX + btnW * 0.5f, btnY + 24.0f, Color.WHITE);
                } else if (p.requestPending()) {
                    g.setColor(SEG_BG);
                    g.fill(new RoundRectangle2D.Float(btnX, btnY, btnW, btnH, 19, 19));
                    drawCenteredText(g, "Pending", fontBold15, btnX + btnW * 0.5f, btnY + 24.0f, TEXT_SECONDARY);
                } else {
                    g.setColor(btnHover ? new Color(0xD8, 0xE8, 0xFF) : new Color(0xE8, 0xF2, 0xFF));
                    g.fill(new RoundRectangle2D.Float(btnX, btnY, btnW, btnH, 19, 19));
                    drawCenteredText(g, "Add Friend", fontBold15, btnX + btnW * 0.5f, btnY + 24.0f, IOS_BLUE);
                }

                if (i + 1 < nearby.size()) {
                    g.setColor(DIVIDER);
                    g.fillRect(92, rowY + ROW_HEIGHT - 1, w - 116, 1);
                }
            }
        }
        g.setClip(oldClip);

        if (state.hasActiveToast()) {
            int tw = 340;
            int tx = (w - tw) / 2;
            int ty = 786;
            g.setColor(new Color(20, 24, 34, 224));
            g.fill(new RoundRectangle2D.Float(tx, ty, tw, 38, 19, 19));
            drawCenteredText(g, state.toastMessage, fontBold15, w * 0.5f, ty + 24.0f, Color.WHITE);
        }

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderPhotoPicker(
            Graphics2D g,
            float mx,
            float my,
            ShareAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        boolean backHover = distSq(mx, my, PICKER_BACK_X + 22, PICKER_BACK_Y + 22) <= 24 * 24;
        g.setColor(backHover ? new Color(0xEB, 0xEC, 0xF2) : new Color(0xF6, 0xF6, 0xFA));
        g.fill(new Ellipse2D.Float(PICKER_BACK_X, PICKER_BACK_Y, 44, 44));
        if (iconBackDark != null) {
            g.drawImage(iconBackDark, PICKER_BACK_X + 11, PICKER_BACK_Y + 12, null);
        }

        drawCenteredText(g, "Send to " + state.photoPickerTarget, fontBold24, w * 0.5f, 94.0f, TEXT_PRIMARY);
        drawCenteredText(g, "Tap any in-game photo to share", fontReg16, w * 0.5f, 128.0f, TEXT_SECONDARY);

        PhotoLibraryStore store = StrenthphoneClient.photos();
        List<PhotoLibraryStore.PhotoEntry> photos = store.photos();

        if (photos.isEmpty()) {
            if (iconPhotoStackGrey != null) {
                g.drawImage(iconPhotoStackGrey, (w - 60) / 2, 340, null);
            }
            drawCenteredText(g, "No Photos in Library", fontBold20, w * 0.5f, 440.0f, TEXT_PRIMARY);
            drawCenteredText(g, "Take a photo with Camera first", fontReg16, w * 0.5f, 472.0f, TEXT_SECONDARY);
            drawLightHomeBar(g, mx, my, draggingHomeBar);
            return;
        }

        Shape oldClip = g.getClip();
        g.setClip(0, PICKER_GRID_TOP, w, h - PICKER_GRID_TOP - 36);
        for (int i = 0; i < photos.size(); i++) {
            int col = i % 3;
            int row = i / 3;
            int tx = col * (PICKER_TILE + PICKER_GAP);
            int ty = Math.round(PICKER_GRID_TOP + row * (PICKER_TILE + PICKER_GAP) - state.pickerScrollOffset);
            if (ty + PICKER_TILE < PICKER_GRID_TOP || ty > h - 36) {
                continue;
            }
            BufferedImage thumb = store.getGridThumbnail(photos.get(i));
            if (thumb != null) {
                g.drawImage(thumb, tx, ty, PICKER_TILE, PICKER_TILE, null);
            } else {
                g.setColor(new Color(0xEC, 0xEE, 0xF4));
                g.fillRect(tx, ty, PICKER_TILE, PICKER_TILE);
            }
            boolean hover = mx >= tx && mx < tx + PICKER_TILE && my >= Math.max(PICKER_GRID_TOP, ty) && my < Math.min(h - 36, ty + PICKER_TILE);
            if (hover) {
                g.setColor(new Color(0x00, 0x7A, 0xFF, 60));
                g.fillRect(tx, ty, PICKER_TILE, PICKER_TILE);
            }
        }
        g.setClip(oldClip);
        drawLightHomeBar(g, mx, my, draggingHomeBar);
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

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static BufferedImage loadIcon(String name) {
        try (InputStream is = ShareAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
