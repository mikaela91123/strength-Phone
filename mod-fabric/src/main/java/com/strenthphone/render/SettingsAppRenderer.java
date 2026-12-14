package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.Microphone;
import com.strenthphone.config.PhoneConfig;
import com.strenthphone.phone.PlayerAvatarCache;
import com.strenthphone.phone.PhotoLibraryStore;
import com.strenthphone.phone.SettingsAppState;
import com.strenthphone.phone.WallpaperStore;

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
import java.util.function.IntFunction;

public final class SettingsAppRenderer {
    public static final int CARD_X = 20;
    public static final int CARD_W = 472;

    public static final int PROFILE_Y = 128;
    public static final int PROFILE_H = 92;

    public static final int MAIN_GROUP_Y = 242;
    public static final int MAIN_ROW_H = 62;
    public static final int SWITCH_X = 422;
    public static final int SWITCH_W = 54;
    public static final int SWITCH_H = 32;

    public static final int BACK_X = 12;
    public static final int BACK_Y = 60;
    public static final int BACK_W = 136;
    public static final int BACK_H = 44;

    public static final int GEN_FONT_CARD_Y = 152;
    public static final int GEN_FONT_ROW_H = 60;
    public static final int GEN_WP_CARD_Y = 336;
    public static final int GEN_WP_ROW_H = 64;
    public static final int GEN_PERS_CARD_H = 204;
    public static final int GEN_COLOR_CY = 486;
    public static final int GEN_COLOR_R = 19;
    public static final int GEN_CAM_CARD_Y = 582;
    public static final int GEN_CAM_ROW_H = 62;

    public static final int WP_CARD_W = 208;
    public static final int WP_CARD_H = 290;
    public static final int WP_GAP_X = 24;
    public static final int WP_GAP_Y = 22;
    public static final int WP_START_X = 36;
    public static final int WP_START_Y = 136;
    public static final int WP_ACTION_Y = 762;
    public static final int WP_ACTION_H = 60;
    public static final int WP_CUSTOM_X = 268;
    public static final int WP_SOURCE_Y = 600;
    public static final int WP_SOURCE_W = 230;
    public static final int WP_SOURCE_ROW_H = 58;
    public static final int GALLERY_TOP = 130;
    public static final int GALLERY_BOTTOM = 818;
    private static final int GALLERY_X = 22;
    private static final int GALLERY_COLUMNS = 3;
    private static final int GALLERY_TILE = 150;
    private static final int GALLERY_STEP = GALLERY_TILE + 9;

    public static final int SLIDER_CARD_Y = 164;
    public static final int SLIDER_CARD_H = 84;
    public static final int SLIDER_X = 78;
    public static final int SLIDER_W = 356;
    public static final int SLIDER_CY = 206;

    public static final int MIC_GAIN_CARD_Y = 432;
    public static final int MIC_GAIN_CARD_H = 84;
    public static final int MIC_GAIN_SLIDER_CY = 474;
    public static final int MIC_LISTEN_CARD_Y = 548;
    public static final int MIC_LISTEN_ROW_H = 62;
    public static final int CALL_VOL_CARD_Y = 692;
    public static final int CALL_VOL_CARD_H = 84;
    public static final int CALL_VOL_SLIDER_CY = 734;

    public static final int NOTIF_TOGGLE_CARD_Y = 152;
    public static final int NOTIF_TOGGLE_ROW_H = 62;
    public static final int NOTIF_SIZE_CARD_Y = 278;
    public static final int NOTIF_SIZE_CARD_H = 84;
    public static final int NOTIF_SIZE_SLIDER_CY = 320;

    private static final Color IOS_GROUP_BG = new Color(0xF2, 0xF2, 0xF7);
    private static final Color IOS_BLUE = new Color(0x00, 0x7A, 0xFF);
    private static final Color IOS_ORANGE = new Color(0xFF, 0x95, 0x00);
    private static final Color IOS_GREEN = new Color(0x34, 0xC7, 0x59);
    private static final Color IOS_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color IOS_INDIGO = new Color(0x58, 0x56, 0xD6);
    private static final Color IOS_GRAY = new Color(0x8E, 0x8E, 0x93);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x6E, 0x6E, 0x73);
    private static final Color DIVIDER = new Color(0xE5, 0xE5, 0xEA);

    private final Font fontBold13;
    private final Font fontReg15;
    private final Font fontReg18;
    private final Font fontBold18;
    private final Font fontBold20;
    private final Font fontBold22;
    private final Font fontBold32;

    private final BufferedImage iconMic = tinted(loadIcon("mic_device"), 20, 20, Color.WHITE);
    private final BufferedImage iconAirplaneWhite;
    private final BufferedImage iconGearWhite;
    private final BufferedImage iconSunMaxWhite;
    private final BufferedImage iconTextFormatWhite;
    private final BufferedImage iconWallpaperWhite;
    private final BufferedImage iconCaseColorWhite;
    private final BufferedImage iconSunMinGrey;
    private final BufferedImage iconSunMaxGrey;
    private final BufferedImage iconBackBlue;
    private final BufferedImage iconChevronRight;
    private final BufferedImage iconCheckBlue;
    private final BufferedImage iconPlusWhite;
    private final BufferedImage iconHandSlashWhite;
    private final BufferedImage iconEyeWhite;
    private final BufferedImage iconEyeSlashWhite;
    private final BufferedImage iconMicGrey;
    private final BufferedImage iconSpeakerGrey;
    private final BufferedImage iconSpeakerWhite;
    private final BufferedImage iconBellWhite;
    private final BufferedImage iconBellSlashWhite;
    private final BufferedImage iconBellSmallGrey;
    private final BufferedImage iconBellLargeGrey;

    public SettingsAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold13 = boldBase.deriveFont(13.0f);
        this.fontReg15 = regularBase.deriveFont(15.0f);
        this.fontReg18 = regularBase.deriveFont(18.0f);
        this.fontBold18 = boldBase.deriveFont(18.0f);
        this.fontBold20 = boldBase.deriveFont(20.0f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold32 = boldBase.deriveFont(32.0f);

        this.iconAirplaneWhite = tinted(loadIcon("airplane"), 20, 20, Color.WHITE);
        this.iconGearWhite = tinted(loadIcon("gear_fill"), 20, 20, Color.WHITE);
        BufferedImage rawSunMax = loadIcon("sun_max");
        this.iconSunMaxWhite = tinted(rawSunMax, 20, 20, Color.WHITE);
        this.iconSunMaxGrey = tinted(rawSunMax, 24, 24, IOS_GRAY);
        this.iconSunMinGrey = tinted(loadIcon("sun_min"), 20, 20, IOS_GRAY);
        this.iconTextFormatWhite = tinted(loadIcon("textformat"), 20, 20, Color.WHITE);
        this.iconWallpaperWhite = tinted(loadIcon("wallpaper_icon"), 20, 20, Color.WHITE);
        this.iconCaseColorWhite = tinted(loadIcon("case_color"), 20, 20, Color.WHITE);
        this.iconBackBlue = tinted(loadIcon("chevron_left"), 20, 20, IOS_BLUE);
        this.iconChevronRight = tinted(loadIcon("chevron_right"), 15, 15, new Color(0xC7, 0xC7, 0xCC));
        this.iconCheckBlue = tinted(loadIcon("checkmark_circle"), 22, 22, IOS_BLUE);
        this.iconPlusWhite = tinted(loadIcon("plus"), 28, 28, Color.WHITE);
        this.iconHandSlashWhite = tinted(loadIcon("hand_raised_slash"), 20, 20, Color.WHITE);
        this.iconEyeWhite = tinted(loadIcon("eye_fill"), 20, 20, Color.WHITE);
        this.iconEyeSlashWhite = tinted(loadIcon("eye_slash_fill"), 20, 20, Color.WHITE);
        this.iconMicGrey = tinted(loadIcon("mic_fill"), 18, 18, IOS_GRAY);
        BufferedImage rawSpeaker = loadIcon("speaker_fill");
        this.iconSpeakerGrey = tinted(rawSpeaker, 20, 20, IOS_GRAY);
        this.iconSpeakerWhite = tinted(rawSpeaker, 20, 20, Color.WHITE);
        BufferedImage rawBell = loadIcon("bell_fill");
        this.iconBellWhite = tinted(rawBell, 20, 20, Color.WHITE);
        this.iconBellSmallGrey = tinted(rawBell, 15, 15, IOS_GRAY);
        this.iconBellLargeGrey = tinted(rawBell, 23, 23, IOS_GRAY);
        this.iconBellSlashWhite = tinted(loadIcon("bell_slash_fill"), 20, 20, Color.WHITE);
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            SettingsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            IntFunction<BufferedImage> wallpaperThumbProvider,
            WallpaperStore wallpapers
    ) {
        switch (state.page) {
            case GENERAL -> renderGeneralPage(g, mx, my, draggingHomeBar, statusBarDrawer, wallpapers.custom() != null);
            case WALLPAPER -> renderWallpaperPage(g, mx, my, state, draggingHomeBar, statusBarDrawer, wallpaperThumbProvider, wallpapers);
            case WALLPAPER_GALLERY -> renderWallpaperGallery(g, mx, my, state, draggingHomeBar, statusBarDrawer, wallpapers.isImporting());
            case MIC -> renderMicPage(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            case DISPLAY -> renderDisplayPage(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            case NOTIFICATIONS -> renderNotificationsPage(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            default -> renderMainPage(g, mx, my, draggingHomeBar, statusBarDrawer);
        }
    }

    private void renderMainPage(
            Graphics2D g,
            float mx,
            float my,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneConfig cfg = StrenthphoneClient.config();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        String playerName = ContactsAppRenderer.localPlayerName();

        g.setColor(IOS_GROUP_BG);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        drawLeftText(g, "Settings", fontBold32, 24.0f, 108.0f, TEXT_PRIMARY);

        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, PROFILE_Y, CARD_W, PROFILE_H, 18, 18));
        BufferedImage head = avatars.getSmallAvatar(playerName);
        if (head != null) {
            g.drawImage(head, CARD_X + 16, PROFILE_Y + 14, 64, 64, null);
        } else {
            g.setColor(new Color(0xE0, 0xE2, 0xEA));
            g.fill(new Ellipse2D.Float(CARD_X + 16, PROFILE_Y + 14, 64, 64));
        }
        drawLeftText(g, playerName, fontBold22, CARD_X + 96.0f, PROFILE_Y + 42.0f, TEXT_PRIMARY);
        boolean relayOnline = StrenthphoneClient.relay().isConnected();
        String subStatus = relayOnline ? "Online · E2EE Connected" : StrenthphoneClient.relay().connectionStatus();
        g.setColor(relayOnline ? IOS_GREEN : IOS_ORANGE);
        g.fill(new Ellipse2D.Float(CARD_X + 96.0f, PROFILE_Y + 56.0f, 9.0f, 9.0f));
        drawLeftText(g, subStatus, fontReg15, CARD_X + 111.0f, PROFILE_Y + 66.0f, TEXT_SECONDARY);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, CARD_X + CARD_W - 28, PROFILE_Y + 38, null);
        }

        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, MAIN_GROUP_Y, CARD_W, MAIN_ROW_H * 5, 18, 18));

        int r0 = MAIN_GROUP_Y;
        drawIconTile(g, CARD_X + 16, r0 + 15, IOS_ORANGE, iconAirplaneWhite);
        drawLeftText(g, "Airplane Mode", fontReg18, CARD_X + 64.0f, r0 + 37.0f, TEXT_PRIMARY);
        drawToggleSwitch(g, SWITCH_X, r0 + 15, cfg.isAirplaneMode());

        g.setColor(DIVIDER);
        g.fillRect(CARD_X + 64, r0 + MAIN_ROW_H - 1, CARD_W - 80, 1);

        int r1 = MAIN_GROUP_Y + MAIN_ROW_H;
        boolean genHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= r1 && my < r1 + MAIN_ROW_H;
        if (genHover) {
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, r1, CARD_W, MAIN_ROW_H);
        }
        drawIconTile(g, CARD_X + 16, r1 + 15, IOS_GRAY, iconGearWhite);
        drawLeftText(g, "General", fontReg18, CARD_X + 64.0f, r1 + 37.0f, TEXT_PRIMARY);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, CARD_X + CARD_W - 28, r1 + 23, null);
        }

        g.setColor(DIVIDER);
        g.fillRect(CARD_X + 64, r1 + MAIN_ROW_H - 1, CARD_W - 80, 1);

        int r2 = MAIN_GROUP_Y + MAIN_ROW_H * 2;
        boolean dispHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= r2 && my < r2 + MAIN_ROW_H;
        if (dispHover) {
            Shape oldClip = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, MAIN_GROUP_Y, CARD_W, MAIN_ROW_H * 5, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, r2, CARD_W, MAIN_ROW_H);
            g.setClip(oldClip);
        }
        drawIconTile(g, CARD_X + 16, r2 + 15, IOS_BLUE, iconSunMaxWhite);
        drawLeftText(g, "Display & Brightness", fontReg18, CARD_X + 64.0f, r2 + 37.0f, TEXT_PRIMARY);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, CARD_X + CARD_W - 28, r2 + 23, null);
        }

        int micY = MAIN_GROUP_Y + MAIN_ROW_H * 3;
        g.setColor(DIVIDER);
        g.fillRect(CARD_X + 64, micY - 1, CARD_W - 80, 1);
        boolean micHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= micY && my < micY + MAIN_ROW_H;
        if (micHover) {
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, micY, CARD_W, MAIN_ROW_H);
        }
        drawIconTile(g, CARD_X + 16, micY + 15, IOS_INDIGO, iconMic);
        drawLeftText(g, "Mic", fontReg18, CARD_X + 64, micY + 37, TEXT_PRIMARY);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, CARD_X + CARD_W - 28, micY + 23, null);
        }

        int notifY = MAIN_GROUP_Y + MAIN_ROW_H * 4;
        g.setColor(DIVIDER);
        g.fillRect(CARD_X + 64, notifY - 1, CARD_W - 80, 1);
        boolean notifHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= notifY && my < notifY + MAIN_ROW_H;
        if (notifHover) {
            Shape oldClip = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, MAIN_GROUP_Y, CARD_W, MAIN_ROW_H * 5, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, notifY, CARD_W, MAIN_ROW_H);
            g.setClip(oldClip);
        }
        drawIconTile(g, CARD_X + 16, notifY + 15, IOS_GREEN, iconBellWhite);
        drawLeftText(g, "Notifications", fontReg18, CARD_X + 64.0f, notifY + 37.0f, TEXT_PRIMARY);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, CARD_X + CARD_W - 28, notifY + 23, null);
        }
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderGeneralPage(
            Graphics2D g,
            float mx,
            float my,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            boolean hasCustomWallpaper
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneConfig cfg = StrenthphoneClient.config();

        g.setColor(IOS_GROUP_BG);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);
        drawSubHeader(g, mx, my, "Settings", "General");

        drawLeftText(g, "SYSTEM FONT", fontBold13, CARD_X + 14.0f, 140.0f, TEXT_SECONDARY);
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, GEN_FONT_CARD_Y, CARD_W, GEN_FONT_ROW_H * 2, 18, 18));

        boolean mcFont = cfg.isMinecraftFont();
        int f0 = GEN_FONT_CARD_Y;
        boolean f0Hover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= f0 && my < f0 + GEN_FONT_ROW_H;
        if (f0Hover) {
            Shape c = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, GEN_FONT_CARD_Y, CARD_W, GEN_FONT_ROW_H * 2, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, f0, CARD_W, GEN_FONT_ROW_H);
            g.setClip(c);
        }
        drawIconTile(g, CARD_X + 16, f0 + 14, IOS_INDIGO, iconTextFormatWhite);
        drawLeftText(g, "Default", fontReg18, CARD_X + 64.0f, f0 + 36.0f, TEXT_PRIMARY);
        if (!mcFont && iconCheckBlue != null) {
            g.drawImage(iconCheckBlue, CARD_X + CARD_W - 38, f0 + 19, null);
        }

        g.setColor(DIVIDER);
        g.fillRect(CARD_X + 64, f0 + GEN_FONT_ROW_H - 1, CARD_W - 80, 1);

        int f1 = GEN_FONT_CARD_Y + GEN_FONT_ROW_H;
        boolean f1Hover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= f1 && my < f1 + GEN_FONT_ROW_H;
        if (f1Hover) {
            Shape c = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, GEN_FONT_CARD_Y, CARD_W, GEN_FONT_ROW_H * 2, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, f1, CARD_W, GEN_FONT_ROW_H);
            g.setClip(c);
        }
        drawIconTile(g, CARD_X + 16, f1 + 14, IOS_INDIGO, iconTextFormatWhite);
        drawLeftText(g, "Minecraft Font", fontReg18, CARD_X + 64.0f, f1 + 36.0f, TEXT_PRIMARY);
        if (mcFont && iconCheckBlue != null) {
            g.drawImage(iconCheckBlue, CARD_X + CARD_W - 38, f1 + 19, null);
        }

        drawLeftText(g, "Changes font across the entire phone", fontReg15, CARD_X + 14.0f, 296.0f, TEXT_SECONDARY);

        drawLeftText(g, "PERSONALIZATION", fontBold13, CARD_X + 14.0f, 326.0f, TEXT_SECONDARY);
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, GEN_WP_CARD_Y, CARD_W, GEN_PERS_CARD_H, 18, 18));

        boolean wpHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= GEN_WP_CARD_Y && my < GEN_WP_CARD_Y + GEN_WP_ROW_H;
        if (wpHover) {
            Shape c = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, GEN_WP_CARD_Y, CARD_W, GEN_PERS_CARD_H, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, GEN_WP_CARD_Y, CARD_W, GEN_WP_ROW_H);
            g.setClip(c);
        }
        drawIconTile(g, CARD_X + 16, GEN_WP_CARD_Y + 16, IOS_BLUE, iconWallpaperWhite);
        drawLeftText(g, "Wallpaper", fontReg18, CARD_X + 64.0f, GEN_WP_CARD_Y + 38.0f, TEXT_PRIMARY);

        String wpName = cfg.isCustomWallpaperSelected() && hasCustomWallpaper
                ? "Custom Photo" : PhoneConfig.WALLPAPER_PRESETS[cfg.getWallpaperIndex()].name();
        g.setFont(fontReg15);
        int nw = g.getFontMetrics().stringWidth(wpName);
        g.setColor(TEXT_SECONDARY);
        g.drawString(wpName, CARD_X + CARD_W - 36 - nw, GEN_WP_CARD_Y + 38.0f);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, CARD_X + CARD_W - 28, GEN_WP_CARD_Y + 24, null);
        }

        g.setColor(DIVIDER);
        g.fillRect(CARD_X + 64, GEN_WP_CARD_Y + GEN_WP_ROW_H - 1, CARD_W - 80, 1);

        int colorHeaderY = GEN_WP_CARD_Y + GEN_WP_ROW_H;
        drawIconTile(g, CARD_X + 16, colorHeaderY + 12, new Color(0xAF, 0x52, 0xDE), iconCaseColorWhite);
        drawLeftText(g, "Phone Color", fontReg18, CARD_X + 64.0f, colorHeaderY + 34.0f, TEXT_PRIMARY);
        String colorName = cfg.getCaseColorName();
        g.setFont(fontReg15);
        int cw = g.getFontMetrics().stringWidth(colorName);
        g.setColor(TEXT_SECONDARY);
        g.drawString(colorName, CARD_X + CARD_W - 20 - cw, colorHeaderY + 34.0f);

        PhoneConfig.CasePreset[] casePresets = PhoneConfig.CASE_PRESETS;
        for (int i = 0; i < casePresets.length; i++) {
            float cx = caseSwatchCenterX(i);
            float cy = GEN_COLOR_CY;
            boolean selected = cfg.getCaseColor() == casePresets[i].rgb();
            boolean hover = distSq(mx, my, cx, cy) <= (GEN_COLOR_R + 7) * (GEN_COLOR_R + 7);
            if (selected || hover) {
                g.setColor(selected ? IOS_BLUE : new Color(0x00, 0x7A, 0xFF, 110));
                g.setStroke(new BasicStroke(2.6f));
                g.draw(new Ellipse2D.Float(cx - GEN_COLOR_R - 4.5f, cy - GEN_COLOR_R - 4.5f, (GEN_COLOR_R + 4.5f) * 2, (GEN_COLOR_R + 4.5f) * 2));
                g.setStroke(new BasicStroke(1.0f));
            }
            g.setColor(new Color(casePresets[i].rgb()));
            g.fill(new Ellipse2D.Float(cx - GEN_COLOR_R, cy - GEN_COLOR_R, GEN_COLOR_R * 2, GEN_COLOR_R * 2));
            g.setColor(new Color(0x00, 0x00, 0x00, 42));
            g.draw(new Ellipse2D.Float(cx - GEN_COLOR_R, cy - GEN_COLOR_R, GEN_COLOR_R * 2, GEN_COLOR_R * 2));
            drawCenteredText(g, casePresets[i].name(), fontBold13, cx, cy + GEN_COLOR_R + 20.0f, selected ? IOS_BLUE : TEXT_SECONDARY);
        }

        drawLeftText(g, "CAMERA", fontBold13, CARD_X + 14.0f, 570.0f, TEXT_SECONDARY);
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, GEN_CAM_CARD_Y, CARD_W, GEN_CAM_ROW_H * 3, 18, 18));
        boolean camHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= GEN_CAM_CARD_Y && my < GEN_CAM_CARD_Y + GEN_CAM_ROW_H;
        if (camHover) {
            Shape c = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, GEN_CAM_CARD_Y, CARD_W, GEN_CAM_ROW_H * 3, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, GEN_CAM_CARD_Y, CARD_W, GEN_CAM_ROW_H);
            g.setClip(c);
        }
        drawIconTile(g, CARD_X + 16, GEN_CAM_CARD_Y + 15, IOS_GRAY, iconHandSlashWhite);
        drawLeftText(g, "Show Used Item in Selfie", fontReg18, CARD_X + 64.0f, GEN_CAM_CARD_Y + 37.0f, TEXT_PRIMARY);
        drawToggleSwitch(g, SWITCH_X, GEN_CAM_CARD_Y + 15, cfg.isShowUsingItemInSelfie());

        int camR1 = GEN_CAM_CARD_Y + GEN_CAM_ROW_H;
        g.setColor(DIVIDER);
        g.fillRect(CARD_X + 64, camR1 - 1, CARD_W - 80, 1);
        boolean prevHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= camR1 && my < camR1 + GEN_CAM_ROW_H;
        if (prevHover) {
            Shape c = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, GEN_CAM_CARD_Y, CARD_W, GEN_CAM_ROW_H * 3, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, camR1, CARD_W, GEN_CAM_ROW_H);
            g.setClip(c);
        }
        boolean tripodPrev = cfg.isTripodPreview();
        drawIconTile(g, CARD_X + 16, camR1 + 15, tripodPrev ? IOS_BLUE : IOS_GRAY, tripodPrev ? iconEyeWhite : iconEyeSlashWhite);
        drawLeftText(g, "Tripod Live Preview", fontReg18, CARD_X + 64.0f, camR1 + 37.0f, TEXT_PRIMARY);
        drawToggleSwitch(g, SWITCH_X, camR1 + 15, tripodPrev);

        int camR2 = GEN_CAM_CARD_Y + GEN_CAM_ROW_H * 2;
        g.setColor(DIVIDER);
        g.fillRect(CARD_X + 64, camR2 - 1, CARD_W - 80, 1);
        boolean qualHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= camR2 && my < camR2 + GEN_CAM_ROW_H;
        if (qualHover) {
            Shape c = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, GEN_CAM_CARD_Y, CARD_W, GEN_CAM_ROW_H * 3, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, camR2, CARD_W, GEN_CAM_ROW_H);
            g.setClip(c);
        }
        drawIconTile(g, CARD_X + 16, camR2 + 15, IOS_GREEN, iconGearWhite);
        drawLeftText(g, "Camera Performance", fontReg18, CARD_X + 64.0f, camR2 + 37.0f, TEXT_PRIMARY);
        String qualLabel = cfg.getCameraQualityLabel();
        g.setFont(fontReg15);
        int qw = g.getFontMetrics().stringWidth(qualLabel);
        g.setColor(IOS_BLUE);
        g.drawString(qualLabel, CARD_X + CARD_W - 36 - qw, camR2 + 37.0f);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, CARD_X + CARD_W - 28, camR2 + 23, null);
        }
        drawLeftText(g, "Lower camera performance boosts FPS during calls", fontReg15, CARD_X + 14.0f, GEN_CAM_CARD_Y + GEN_CAM_ROW_H * 3 + 22.0f, TEXT_SECONDARY);

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderWallpaperPage(
            Graphics2D g,
            float mx,
            float my,
            SettingsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            IntFunction<BufferedImage> wallpaperThumbProvider,
            WallpaperStore wallpapers
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneConfig cfg = StrenthphoneClient.config();

        g.setColor(IOS_GROUP_BG);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);
        drawSubHeader(g, mx, my, "General", "Wallpaper");

        WallpaperStore.Wallpaper custom = wallpapers.custom();
        boolean customSelected = cfg.isCustomWallpaperSelected() && custom != null;
        boolean importing = wallpapers.isImporting();
        PhoneConfig.WallpaperPreset[] presets = PhoneConfig.WALLPAPER_PRESETS;
        for (int i = 0; i < presets.length; i++) {
            int col = i % 2;
            int row = i / 2;
            int x = WP_START_X + col * (WP_CARD_W + WP_GAP_X);
            int y = WP_START_Y + row * (WP_CARD_H + WP_GAP_Y);
            boolean selected = !customSelected && cfg.getWallpaperIndex() == i;
            boolean hover = mx >= x && mx <= x + WP_CARD_W && my >= y && my <= y + WP_CARD_H;

            if (selected || hover) {
                g.setColor(selected ? IOS_BLUE : new Color(0x00, 0x7A, 0xFF, 90));
                g.fill(new RoundRectangle2D.Float(x - 4, y - 4, WP_CARD_W + 8, WP_CARD_H + 8, 22, 22));
            }

            Shape clip = g.getClip();
            g.setClip(new RoundRectangle2D.Float(x, y, WP_CARD_W, WP_CARD_H, 18, 18));
            BufferedImage thumb = wallpaperThumbProvider != null ? wallpaperThumbProvider.apply(i) : null;
            if (thumb != null) {
                g.drawImage(thumb, x, y, WP_CARD_W, WP_CARD_H - 36, null);
            } else {
                g.setColor(new Color(0x20, 0x28, 0x38));
                g.fillRect(x, y, WP_CARD_W, WP_CARD_H - 36);
            }
            g.setColor(Color.WHITE);
            g.fillRect(x, y + WP_CARD_H - 36, WP_CARD_W, 36);
            drawCenteredText(g, presets[i].name(), fontBold18, x + WP_CARD_W * 0.5f, y + WP_CARD_H - 12.0f, selected ? IOS_BLUE : TEXT_PRIMARY);
            g.setClip(clip);

            if (selected && iconCheckBlue != null) {
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(x + WP_CARD_W - 34, y + 10, 24, 24));
                g.drawImage(iconCheckBlue, x + WP_CARD_W - 33, y + 11, null);
            }
        }

        boolean addHover = !importing && distSq(mx, my, WP_START_X + WP_ACTION_H / 2f, WP_ACTION_Y + WP_ACTION_H / 2f)
                <= WP_ACTION_H * WP_ACTION_H / 4f;
        g.setColor(importing ? IOS_GRAY : addHover ? IOS_BLUE.brighter() : IOS_BLUE);
        g.fillOval(WP_START_X, WP_ACTION_Y, WP_ACTION_H, WP_ACTION_H);
        if (iconPlusWhite != null) {
            g.drawImage(iconPlusWhite, WP_START_X + 16, WP_ACTION_Y + 16, null);
        }
        if (custom != null) {
            boolean hover = mx >= WP_CUSTOM_X && mx < WP_CUSTOM_X + WP_CARD_W && my >= WP_ACTION_Y && my < WP_ACTION_Y + WP_ACTION_H;
            g.setColor(customSelected ? IOS_BLUE : hover ? new Color(0xE8, 0xF1, 0xFF) : Color.WHITE);
            g.fillRoundRect(WP_CUSTOM_X, WP_ACTION_Y, WP_CARD_W, WP_ACTION_H, 18, 18);
            g.drawImage(custom.image(), WP_CUSTOM_X + 10, WP_ACTION_Y + 6, 28, 48, null);
            drawLeftText(g, "Custom Photo", fontBold18, WP_CUSTOM_X + 49, WP_ACTION_Y + 36, customSelected ? Color.WHITE : TEXT_PRIMARY);
        }
        drawWallpaperFeedback(g, state, importing);
        if (state.wallpaperSources) {
            g.setColor(new Color(0, 0, 0, 70));
            g.fillRect(0, 0, w, h);
            g.setColor(Color.WHITE);
            g.fillRoundRect(WP_START_X, WP_SOURCE_Y, WP_SOURCE_W, WP_SOURCE_ROW_H * 2, 20, 20);
            g.setColor(DIVIDER);
            g.fillRect(WP_START_X + 14, WP_SOURCE_Y + WP_SOURCE_ROW_H, WP_SOURCE_W - 28, 1);
            drawLeftText(g, "From Gallery", fontReg18, WP_START_X + 20, WP_SOURCE_Y + 36, IOS_BLUE);
            drawLeftText(g, "From PC", fontReg18, WP_START_X + 20, WP_SOURCE_Y + WP_SOURCE_ROW_H + 36, IOS_BLUE);
        }
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    public static int maxWallpaperGalleryScroll(int count) {
        int rows = (count + GALLERY_COLUMNS - 1) / GALLERY_COLUMNS;
        return Math.max(0, rows * GALLERY_STEP - (GALLERY_BOTTOM - GALLERY_TOP));
    }

    public static int wallpaperGalleryIndex(float mx, float my, float scroll, int count) {
        if (mx < GALLERY_X || my < GALLERY_TOP || my >= GALLERY_BOTTOM) {
            return -1;
        }
        int x = (int) (mx - GALLERY_X);
        int y = (int) (my - GALLERY_TOP) + Math.round(Math.min(scroll, maxWallpaperGalleryScroll(count)));
        int col = x / GALLERY_STEP;
        int index = y / GALLERY_STEP * GALLERY_COLUMNS + col;
        return col < GALLERY_COLUMNS && x % GALLERY_STEP < GALLERY_TILE && y % GALLERY_STEP < GALLERY_TILE && index < count
                ? index : -1;
    }

    private void renderWallpaperGallery(Graphics2D g, float mx, float my, SettingsAppState state, boolean dragging,
                                        PhoneAppRenderer.StatusBarDrawer bar, boolean importing) {
        int w = PhoneScreenCanvas.WIDTH;
        g.setColor(IOS_GROUP_BG);
        g.fillRect(0, 0, w, PhoneScreenCanvas.HEIGHT);
        bar.draw(g, true, true);
        drawSubHeader(g, mx, my, "Wallpaper", "Gallery");
        PhotoLibraryStore gallery = StrenthphoneClient.photos();
        PhotoLibraryStore.PhotoEntry[] photos = gallery.photos().toArray(PhotoLibraryStore.PhotoEntry[]::new);
        if (photos.length == 0) {
            drawCenteredText(g, "No photos in your gallery yet.", fontReg18, w / 2f, 416, TEXT_SECONDARY);
        }
        int scroll = Math.round(Math.min(state.wallpaperGalleryScroll, maxWallpaperGalleryScroll(photos.length)));
        int hover = wallpaperGalleryIndex(mx, my, scroll, photos.length);
        Shape clip = g.getClip();
        g.clipRect(0, GALLERY_TOP, w, GALLERY_BOTTOM - GALLERY_TOP);
        for (int i = scroll / GALLERY_STEP * GALLERY_COLUMNS; i < photos.length; i++) {
            int x = GALLERY_X + i % GALLERY_COLUMNS * GALLERY_STEP;
            int y = GALLERY_TOP + i / GALLERY_COLUMNS * GALLERY_STEP - scroll;
            if (y >= GALLERY_BOTTOM) {
                break;
            }
            BufferedImage image = gallery.getGridThumbnail(photos[i]);
            if (image == null) {
                g.setColor(DIVIDER);
                g.fillRect(x, y, GALLERY_TILE, GALLERY_TILE);
            } else {
                g.drawImage(image, x, y, GALLERY_TILE, GALLERY_TILE, null);
            }
            if (i == hover && !importing) {
                g.setColor(IOS_BLUE);
                g.setStroke(new BasicStroke(3));
                g.drawRect(x + 2, y + 2, GALLERY_TILE - 4, GALLERY_TILE - 4);
                g.setStroke(new BasicStroke(1));
            }
        }
        g.setClip(clip);
        drawWallpaperFeedback(g, state, importing);
        drawLightHomeBar(g, mx, my, dragging);
    }

    private void drawWallpaperFeedback(Graphics2D g, SettingsAppState state, boolean importing) {
        if (importing || !state.wallpaperFeedback.isEmpty()) {
            drawCenteredText(g, importing ? "Getting your photo ready..." : state.wallpaperFeedback, fontReg15,
                    PhoneScreenCanvas.WIDTH / 2f, 839, TEXT_SECONDARY);
        }
    }

    private void renderMicPage(Graphics2D g, float mx, float my, SettingsAppState state, boolean dragging, PhoneAppRenderer.StatusBarDrawer bar) {
        g.setColor(IOS_GROUP_BG);
        g.fillRect(0, 0, PhoneScreenCanvas.WIDTH, PhoneScreenCanvas.HEIGHT);
        bar.draw(g, true, true);
        drawSubHeader(g, mx, my, "Settings", "Mic");
        drawLeftText(g, "INPUT DEVICE", fontBold13, CARD_X + 14, 146, TEXT_SECONDARY);
        g.setColor(Color.WHITE);
        g.fillRoundRect(CARD_X, 160, CARD_W, 72, 18, 18);
        String device = StrenthphoneClient.config().microphone();
        Shape clip = g.getClip();
        g.clipRect(CARD_X + 12, 160, CARD_W - 58, 72);
        drawLeftText(g, device.isEmpty() ? "System Default" : device, fontReg18, CARD_X + 18, 203, TEXT_PRIMARY);
        g.setClip(clip);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, CARD_X + CARD_W - 28, 188, null);
        }
        drawLeftText(g, "Tap to switch input device", fontReg15, CARD_X + 14, 260, TEXT_SECONDARY);
        drawLeftText(g, "INPUT LEVEL", fontBold13, CARD_X + 14, 314, TEXT_SECONDARY);
        g.setColor(Color.WHITE);
        g.fillRoundRect(CARD_X, 332, CARD_W, 20, 12, 12);
        g.setColor(IOS_GREEN);
        g.fillRoundRect(CARD_X, 332, CARD_W * Microphone.level / 100, 20, 12, 12);
        drawLeftText(g, Microphone.status, fontReg15, CARD_X + 14, 387, TEXT_SECONDARY);

        PhoneConfig cfg = StrenthphoneClient.config();
        float gain = cfg != null ? cfg.getMicGain() : 1.0f;
        int gainPct = Math.round(gain * 100.0f);
        String gainText = gainPct + "%";
        drawLeftText(g, "MIC GAIN", fontBold13, CARD_X + 14, 418, TEXT_SECONDARY);
        g.setFont(fontBold13);
        int gw = g.getFontMetrics().stringWidth(gainText);
        g.setColor(Math.abs(gain - 1.0f) > 0.02f ? IOS_BLUE : TEXT_SECONDARY);
        g.drawString(gainText, CARD_X + CARD_W - 14 - gw, 418);

        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, MIC_GAIN_CARD_Y, CARD_W, MIC_GAIN_CARD_H, 18, 18));
        if (iconMicGrey != null) {
            g.drawImage(iconMicGrey, CARD_X + 22, MIC_GAIN_SLIDER_CY - 9, null);
        }
        if (iconSpeakerGrey != null) {
            g.drawImage(iconSpeakerGrey, CARD_X + CARD_W - 40, MIC_GAIN_SLIDER_CY - 10, null);
        }

        float gainSpan = PhoneConfig.MAX_MIC_GAIN - PhoneConfig.MIN_MIC_GAIN;
        float gainNorm = Math.max(0.0f, Math.min(1.0f, (gain - PhoneConfig.MIN_MIC_GAIN) / gainSpan));
        float defaultNorm = (1.0f - PhoneConfig.MIN_MIC_GAIN) / gainSpan;
        g.setColor(new Color(0xE5, 0xE5, 0xEA));
        g.fill(new RoundRectangle2D.Float(SLIDER_X, MIC_GAIN_SLIDER_CY - 4, SLIDER_W, 8, 8, 8));
        float fillW = Math.max(8.0f, gainNorm * SLIDER_W);
        g.setColor(IOS_BLUE);
        g.fill(new RoundRectangle2D.Float(SLIDER_X, MIC_GAIN_SLIDER_CY - 4, fillW, 8, 8, 8));

        float notchX = SLIDER_X + defaultNorm * SLIDER_W;
        g.setColor(new Color(0xC7, 0xC7, 0xCC));
        g.fillRect(Math.round(notchX) - 1, MIC_GAIN_SLIDER_CY - 9, 2, 18);

        float thumbCx = SLIDER_X + gainNorm * SLIDER_W;
        boolean thumbHover = state.draggingMicGain || distSq(mx, my, thumbCx, MIC_GAIN_SLIDER_CY) <= 22 * 22;
        int thumbR = thumbHover ? 16 : 14;
        g.setColor(new Color(0, 0, 0, 38));
        g.fill(new Ellipse2D.Float(thumbCx - thumbR - 1, MIC_GAIN_SLIDER_CY - thumbR + 1, (thumbR + 1) * 2, (thumbR + 1) * 2));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(thumbCx - thumbR, MIC_GAIN_SLIDER_CY - thumbR, thumbR * 2, thumbR * 2));

        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, MIC_LISTEN_CARD_Y, CARD_W, MIC_LISTEN_ROW_H, 18, 18));
        boolean listenHover = mx >= CARD_X && mx <= CARD_X + CARD_W && my >= MIC_LISTEN_CARD_Y && my < MIC_LISTEN_CARD_Y + MIC_LISTEN_ROW_H;
        if (listenHover) {
            Shape lc = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, MIC_LISTEN_CARD_Y, CARD_W, MIC_LISTEN_ROW_H, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, MIC_LISTEN_CARD_Y, CARD_W, MIC_LISTEN_ROW_H);
            g.setClip(lc);
        }
        drawIconTile(g, CARD_X + 16, MIC_LISTEN_CARD_Y + 15, Microphone.listenEnabled ? IOS_GREEN : IOS_BLUE, iconSpeakerWhite);
        drawLeftText(g, "Listen", fontReg18, CARD_X + 64.0f, MIC_LISTEN_CARD_Y + 37.0f, TEXT_PRIMARY);
        drawToggleSwitch(g, SWITCH_X, MIC_LISTEN_CARD_Y + 15, Microphone.listenEnabled);
        drawLeftText(g, "Hear your mic live while adjusting gain", fontReg15, CARD_X + 14.0f, MIC_LISTEN_CARD_Y + MIC_LISTEN_ROW_H + 22.0f, TEXT_SECONDARY);

        float callVol = cfg != null ? cfg.getCallVolume() : 1.0f;
        int volPct = Math.round(callVol * 100.0f);
        String volText = volPct + "%";
        drawLeftText(g, "CALL VOLUME", fontBold13, CARD_X + 14, CALL_VOL_CARD_Y - 14, TEXT_SECONDARY);
        g.setFont(fontBold13);
        int vw = g.getFontMetrics().stringWidth(volText);
        g.setColor(Math.abs(callVol - 1.0f) > 0.02f ? IOS_BLUE : TEXT_SECONDARY);
        g.drawString(volText, CARD_X + CARD_W - 14 - vw, CALL_VOL_CARD_Y - 14);

        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, CALL_VOL_CARD_Y, CARD_W, CALL_VOL_CARD_H, 18, 18));
        if (iconSpeakerGrey != null) {
            g.drawImage(iconSpeakerGrey, CARD_X + 20, CALL_VOL_SLIDER_CY - 8, 16, 16, null);
            g.drawImage(iconSpeakerGrey, CARD_X + CARD_W - 42, CALL_VOL_SLIDER_CY - 11, 22, 22, null);
        }

        float volSpan = PhoneConfig.MAX_CALL_VOLUME - PhoneConfig.MIN_CALL_VOLUME;
        float volNorm = Math.max(0.0f, Math.min(1.0f, (callVol - PhoneConfig.MIN_CALL_VOLUME) / volSpan));
        float volDefNorm = (1.0f - PhoneConfig.MIN_CALL_VOLUME) / volSpan;
        g.setColor(new Color(0xE5, 0xE5, 0xEA));
        g.fill(new RoundRectangle2D.Float(SLIDER_X, CALL_VOL_SLIDER_CY - 4, SLIDER_W, 8, 8, 8));
        float volFillW = Math.max(8.0f, volNorm * SLIDER_W);
        g.setColor(IOS_BLUE);
        g.fill(new RoundRectangle2D.Float(SLIDER_X, CALL_VOL_SLIDER_CY - 4, volFillW, 8, 8, 8));

        float volNotchX = SLIDER_X + volDefNorm * SLIDER_W;
        g.setColor(new Color(0xC7, 0xC7, 0xCC));
        g.fillRect(Math.round(volNotchX) - 1, CALL_VOL_SLIDER_CY - 9, 2, 18);

        float volThumbCx = SLIDER_X + volNorm * SLIDER_W;
        boolean volHover = state.draggingCallVolume || distSq(mx, my, volThumbCx, CALL_VOL_SLIDER_CY) <= 22 * 22;
        int volThumbR = volHover ? 16 : 14;
        g.setColor(new Color(0, 0, 0, 38));
        g.fill(new Ellipse2D.Float(volThumbCx - volThumbR - 1, CALL_VOL_SLIDER_CY - volThumbR + 1, (volThumbR + 1) * 2, (volThumbR + 1) * 2));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(volThumbCx - volThumbR, CALL_VOL_SLIDER_CY - volThumbR, volThumbR * 2, volThumbR * 2));
        drawLeftText(g, "Boost or lower incoming voice and FaceTime volume", fontReg15, CARD_X + 14.0f, CALL_VOL_CARD_Y + CALL_VOL_CARD_H + 22.0f, TEXT_SECONDARY);

        drawLightHomeBar(g, mx, my, dragging);
    }

    private void renderDisplayPage(
            Graphics2D g,
            float mx,
            float my,
            SettingsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneConfig cfg = StrenthphoneClient.config();

        g.setColor(IOS_GROUP_BG);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);
        drawSubHeader(g, mx, my, "Settings", "Display & Brightness");

        drawLeftText(g, "BRIGHTNESS", fontBold13, CARD_X + 14.0f, 152.0f, TEXT_SECONDARY);
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, SLIDER_CARD_Y, CARD_W, SLIDER_CARD_H, 18, 18));

        if (iconSunMinGrey != null) {
            g.drawImage(iconSunMinGrey, CARD_X + 20, SLIDER_CY - 10, null);
        }
        if (iconSunMaxGrey != null) {
            g.drawImage(iconSunMaxGrey, CARD_X + CARD_W - 42, SLIDER_CY - 12, null);
        }

        float norm = Math.max(0.0f, Math.min(1.0f, (cfg.getBrightness() - 0.25f) / 0.75f));
        g.setColor(new Color(0xE5, 0xE5, 0xEA));
        g.fill(new RoundRectangle2D.Float(SLIDER_X, SLIDER_CY - 4, SLIDER_W, 8, 8, 8));
        float fillW = Math.max(8.0f, norm * SLIDER_W);
        g.setColor(IOS_BLUE);
        g.fill(new RoundRectangle2D.Float(SLIDER_X, SLIDER_CY - 4, fillW, 8, 8, 8));

        float thumbCx = SLIDER_X + norm * SLIDER_W;
        boolean thumbHover = state.draggingBrightness || distSq(mx, my, thumbCx, SLIDER_CY) <= 22 * 22;
        int thumbR = thumbHover ? 16 : 14;
        g.setColor(new Color(0, 0, 0, 38));
        g.fill(new Ellipse2D.Float(thumbCx - thumbR - 1, SLIDER_CY - thumbR + 1, (thumbR + 1) * 2, (thumbR + 1) * 2));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(thumbCx - thumbR, SLIDER_CY - thumbR, thumbR * 2, thumbR * 2));

        int pct = Math.round(cfg.getBrightness() * 100.0f);
        drawLeftText(g, "Brightness: " + pct + "%", fontReg15, CARD_X + 14.0f, 276.0f, TEXT_SECONDARY);

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderNotificationsPage(
            Graphics2D g,
            float mx,
            float my,
            SettingsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneConfig cfg = StrenthphoneClient.config();
        boolean enabled = cfg == null || cfg.isNotificationsEnabled();
        float scale = cfg != null ? cfg.getNotificationScale() : 1.0f;

        g.setColor(IOS_GROUP_BG);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);
        drawSubHeader(g, mx, my, "Settings", "Notifications");

        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, NOTIF_TOGGLE_CARD_Y, CARD_W, NOTIF_TOGGLE_ROW_H, 18, 18));
        boolean toggleHover = mx >= CARD_X && mx <= CARD_X + CARD_W
                && my >= NOTIF_TOGGLE_CARD_Y && my < NOTIF_TOGGLE_CARD_Y + NOTIF_TOGGLE_ROW_H;
        if (toggleHover) {
            Shape c = g.getClip();
            g.setClip(new RoundRectangle2D.Float(CARD_X, NOTIF_TOGGLE_CARD_Y, CARD_W, NOTIF_TOGGLE_ROW_H, 18, 18));
            g.setColor(new Color(0xF6, 0xF7, 0xFA));
            g.fillRect(CARD_X, NOTIF_TOGGLE_CARD_Y, CARD_W, NOTIF_TOGGLE_ROW_H);
            g.setClip(c);
        }
        drawIconTile(g, CARD_X + 16, NOTIF_TOGGLE_CARD_Y + 15, enabled ? IOS_GREEN : IOS_GRAY, enabled ? iconBellWhite : iconBellSlashWhite);
        drawLeftText(g, "Allow Notifications", fontReg18, CARD_X + 64.0f, NOTIF_TOGGLE_CARD_Y + 37.0f, TEXT_PRIMARY);
        drawToggleSwitch(g, SWITCH_X, NOTIF_TOGGLE_CARD_Y + 15, enabled);
        drawLeftText(g, "Turn off to silence all phone notifications", fontReg15, CARD_X + 14.0f, 236.0f, TEXT_SECONDARY);

        int scalePct = Math.round(scale * 100.0f);
        String pctText = scalePct + "%";
        drawLeftText(g, "POPUP SIZE", fontBold13, CARD_X + 14.0f, 264.0f, TEXT_SECONDARY);
        g.setFont(fontBold13);
        int pw = g.getFontMetrics().stringWidth(pctText);
        g.setColor(Math.abs(scale - 1.0f) > 0.02f ? IOS_BLUE : TEXT_SECONDARY);
        g.drawString(pctText, CARD_X + CARD_W - 14 - pw, 264.0f);

        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(CARD_X, NOTIF_SIZE_CARD_Y, CARD_W, NOTIF_SIZE_CARD_H, 18, 18));
        if (iconBellSmallGrey != null) {
            g.drawImage(iconBellSmallGrey, CARD_X + 24, NOTIF_SIZE_SLIDER_CY - 8, null);
        }
        if (iconBellLargeGrey != null) {
            g.drawImage(iconBellLargeGrey, CARD_X + CARD_W - 42, NOTIF_SIZE_SLIDER_CY - 12, null);
        }

        float span = PhoneConfig.MAX_NOTIFICATION_SCALE - PhoneConfig.MIN_NOTIFICATION_SCALE;
        float norm = Math.max(0.0f, Math.min(1.0f, (scale - PhoneConfig.MIN_NOTIFICATION_SCALE) / span));
        float defaultNorm = (1.0f - PhoneConfig.MIN_NOTIFICATION_SCALE) / span;
        g.setColor(new Color(0xE5, 0xE5, 0xEA));
        g.fill(new RoundRectangle2D.Float(SLIDER_X, NOTIF_SIZE_SLIDER_CY - 4, SLIDER_W, 8, 8, 8));
        float fillW = Math.max(8.0f, norm * SLIDER_W);
        g.setColor(IOS_BLUE);
        g.fill(new RoundRectangle2D.Float(SLIDER_X, NOTIF_SIZE_SLIDER_CY - 4, fillW, 8, 8, 8));

        float notchX = SLIDER_X + defaultNorm * SLIDER_W;
        g.setColor(new Color(0xC7, 0xC7, 0xCC));
        g.fillRect(Math.round(notchX) - 1, NOTIF_SIZE_SLIDER_CY - 9, 2, 18);

        float thumbCx = SLIDER_X + norm * SLIDER_W;
        boolean thumbHover = state.draggingNotifScale || distSq(mx, my, thumbCx, NOTIF_SIZE_SLIDER_CY) <= 22 * 22;
        int thumbR = thumbHover ? 16 : 14;
        g.setColor(new Color(0, 0, 0, 38));
        g.fill(new Ellipse2D.Float(thumbCx - thumbR - 1, NOTIF_SIZE_SLIDER_CY - thumbR + 1, (thumbR + 1) * 2, (thumbR + 1) * 2));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(thumbCx - thumbR, NOTIF_SIZE_SLIDER_CY - thumbR, thumbR * 2, thumbR * 2));

        drawLeftText(g, "Drag slider to preview a live test notification", fontReg15, CARD_X + 14.0f, 386.0f, TEXT_SECONDARY);

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    public static float caseSwatchCenterX(int index) {
        float count = PhoneConfig.CASE_PRESETS.length;
        float span = CARD_W - 56.0f;
        float step = span / count;
        return CARD_X + 28.0f + step * (index + 0.5f);
    }

    private void drawSubHeader(Graphics2D g, float mx, float my, String backLabel, String title) {
        int w = PhoneScreenCanvas.WIDTH;
        boolean backHover = mx >= BACK_X && mx <= BACK_X + BACK_W && my >= BACK_Y && my <= BACK_Y + BACK_H;
        Color backCol = backHover ? new Color(0x00, 0x5A, 0xC8) : IOS_BLUE;
        if (iconBackBlue != null) {
            g.drawImage(iconBackBlue, BACK_X + 2, BACK_Y + 11, null);
        }
        drawLeftText(g, backLabel, fontReg18, BACK_X + 24.0f, BACK_Y + 28.0f, backCol);
        drawCenteredText(g, title, fontBold20, w * 0.5f, 114.0f, TEXT_PRIMARY);
    }

    private static void drawIconTile(Graphics2D g, int x, int y, Color bg, BufferedImage whiteIcon) {
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(x, y, 32, 32, 8, 8));
        if (whiteIcon != null) {
            g.drawImage(whiteIcon, x + 6, y + 6, null);
        }
    }

    private static void drawToggleSwitch(Graphics2D g, int x, int y, boolean on) {
        g.setColor(on ? IOS_GREEN : new Color(0xE0, 0xE0, 0xE6));
        g.fill(new RoundRectangle2D.Float(x, y, SWITCH_W, SWITCH_H, SWITCH_H, SWITCH_H));
        int kx = on ? (x + SWITCH_W - 28) : (x + 3);
        g.setColor(new Color(0, 0, 0, 26));
        g.fill(new Ellipse2D.Float(kx, y + 4, 25, 25));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(kx, y + 3, 26, 26));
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
        try (InputStream is = SettingsAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
