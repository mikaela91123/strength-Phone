package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.PhoneAppState;
import com.strenthphone.phone.PhoneDataStore;
import com.strenthphone.phone.PlayerAvatarCache;
import net.minecraft.util.math.MathHelper;

import javax.imageio.ImageIO;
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
import java.io.InputStream;
import java.util.List;

public final class PhoneAppRenderer {
    public static final int ROW_HEIGHT = 86;
    public static final int LIST_TOP_DEFAULT = 172;
    public static final int LIST_TOP_SEARCH = 228;
    public static final int EDIT_X = 24;
    public static final int EDIT_Y = 66;
    public static final int EDIT_W = 86;
    public static final int EDIT_H = 44;
    public static final int TAB_BAR_Y = 746;
    public static final int TAB_BAR_H = 74;
    public static final int PILL_X = 24;
    public static final int PILL_W = 368;
    public static final int SEARCH_BTN_X = 412;
    public static final int SEARCH_BTN_SIZE = 74;

    private static final Color IOS_BLUE = new Color(0x00, 0x7A, 0xFF);
    private static final Color IOS_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color IOS_GREEN = new Color(0x34, 0xC7, 0x59);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x8E, 0x8E, 0x93);
    private static final Color DIVIDER = new Color(0xE5, 0xE5, 0xEA);
    private static final Color SOFT_CIRCLE = new Color(0xF2, 0xF2, 0xF7);
    private static final Color SOFT_CIRCLE_HOVER = new Color(0xE3, 0xF0, 0xFF);
    private static final Color SEARCH_BG = new Color(0xEF, 0xEF, 0xF4);

    private final Font fontBold16;
    private final Font fontReg17;
    private final Font fontReg19;
    private final Font fontBold20;
    private final Font fontBold22;
    private final Font fontBold26;
    private final Font fontBold30;
    private final Font fontBold34;

    private final BufferedImage iconCallBlue;
    private final BufferedImage iconTabCallsBlue;
    private final BufferedImage iconTabCallsDark;
    private final BufferedImage iconTabContactsBlue;
    private final BufferedImage iconTabContactsDark;
    private final BufferedImage iconSearchDark;
    private final BufferedImage iconSearchBlue;
    private final BufferedImage iconSearchSmallGrey;
    private final BufferedImage iconClearGrey;
    private final BufferedImage iconMinusRed;
    private final BufferedImage iconArrowOutGrey;
    private final BufferedImage iconArrowInGrey;
    private final BufferedImage iconArrowMissedRed;
    private final BufferedImage iconMicWhite;
    private final BufferedImage iconMicSlashDark;
    private final BufferedImage iconSpeakerWhite;
    private final BufferedImage iconSpeakerDark;
    private final BufferedImage iconEndWhite;

    public PhoneAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold16 = boldBase.deriveFont(16.0f);
        this.fontReg17 = regularBase.deriveFont(17.5f);
        this.fontReg19 = regularBase.deriveFont(19.5f);
        this.fontBold20 = boldBase.deriveFont(20.0f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold26 = boldBase.deriveFont(26.0f);
        this.fontBold30 = boldBase.deriveFont(30.0f);
        this.fontBold34 = boldBase.deriveFont(34.0f);

        BufferedImage rawPhone = loadIcon("phone_fill");
        BufferedImage rawContacts = loadIcon("contacts_fill");
        BufferedImage rawSearch = loadIcon("search");
        BufferedImage rawMinus = loadIcon("minus_circle_fill");
        BufferedImage rawOut = loadIcon("arrow_up_right");
        BufferedImage rawIn = loadIcon("arrow_down_left");
        BufferedImage rawXmark = loadIcon("xmark_circle_fill");
        BufferedImage rawMic = loadIcon("mic_fill");
        BufferedImage rawMicSlash = loadIcon("mic_slash_fill");
        BufferedImage rawSpeaker = loadIcon("speaker_fill");
        BufferedImage rawPhoneDown = loadIcon("phone_down_fill");

        this.iconCallBlue = tinted(rawPhone, 22, 22, IOS_BLUE);
        this.iconTabCallsBlue = tinted(rawPhone, 28, 28, IOS_BLUE);
        this.iconTabCallsDark = tinted(rawPhone, 28, 28, TEXT_PRIMARY);
        this.iconTabContactsBlue = tinted(rawContacts, 28, 28, IOS_BLUE);
        this.iconTabContactsDark = tinted(rawContacts, 28, 28, TEXT_PRIMARY);
        this.iconSearchDark = tinted(rawSearch, 28, 28, TEXT_PRIMARY);
        this.iconSearchBlue = tinted(rawSearch, 28, 28, IOS_BLUE);
        this.iconSearchSmallGrey = tinted(rawSearch, 20, 20, TEXT_SECONDARY);
        this.iconClearGrey = tinted(rawXmark, 22, 22, TEXT_SECONDARY);
        this.iconMinusRed = tinted(rawMinus, 30, 30, IOS_RED);
        this.iconArrowOutGrey = tinted(rawOut, 16, 16, TEXT_SECONDARY);
        this.iconArrowInGrey = tinted(rawIn, 16, 16, TEXT_SECONDARY);
        this.iconArrowMissedRed = tinted(rawIn, 16, 16, IOS_RED);
        this.iconMicWhite = tinted(rawMic, 32, 32, Color.WHITE);
        this.iconMicSlashDark = tinted(rawMicSlash, 32, 32, TEXT_PRIMARY);
        this.iconSpeakerWhite = tinted(rawSpeaker, 32, 32, Color.WHITE);
        this.iconSpeakerDark = tinted(rawSpeaker, 32, 32, TEXT_PRIMARY);
        this.iconEndWhite = tinted(rawPhoneDown, 38, 38, Color.WHITE);
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            PhoneAppState state,
            float animTime,
            boolean draggingHomeBar,
            StatusBarDrawer statusBarDrawer
    ) {
        if (state.isInVoiceCall()) {
            renderActiveVoiceCall(g, mx, my, state, animTime, draggingHomeBar, statusBarDrawer);
            return;
        }

        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);

        statusBarDrawer.draw(g, true, true);

        boolean editHover = mx >= EDIT_X && mx <= EDIT_X + EDIT_W && my >= EDIT_Y && my <= EDIT_Y + EDIT_H;
        g.setColor(new Color(0, 0, 0, 14));
        g.fill(new RoundRectangle2D.Float(EDIT_X, EDIT_Y + 2, EDIT_W, EDIT_H, EDIT_H, EDIT_H));
        g.setColor(editHover ? new Color(0xEB, 0xEC, 0xF2) : new Color(0xF6, 0xF6, 0xFA));
        g.fill(new RoundRectangle2D.Float(EDIT_X, EDIT_Y, EDIT_W, EDIT_H, EDIT_H, EDIT_H));
        g.setColor(new Color(0, 0, 0, 18));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Float(EDIT_X, EDIT_Y, EDIT_W, EDIT_H, EDIT_H, EDIT_H));

        String editText = state.editMode ? "Done" : "Edit";
        drawCenteredText(g, editText, fontBold20, EDIT_X + EDIT_W * 0.5f, EDIT_Y + 29.0f, state.editMode ? IOS_BLUE : TEXT_PRIMARY);

        String headerTitle = state.activeTab == PhoneAppState.Tab.RECENTS ? "Calls" : "Contacts";
        drawCenteredText(g, headerTitle, fontBold26, w * 0.5f, EDIT_Y + 31.0f, TEXT_PRIMARY);

        int sectionY = 154;
        if (state.searchOpen) {
            int sx = 24;
            int sy = 122;
            int sw = w - 48;
            int sh = 44;
            g.setColor(SEARCH_BG);
            g.fill(new RoundRectangle2D.Float(sx, sy, sw, sh, 22, 22));
            if (iconSearchSmallGrey != null) {
                g.drawImage(iconSearchSmallGrey, sx + 14, sy + 12, null);
            }
            String qTxt = state.searchQuery.isEmpty() ? "Search by username..." : state.searchQuery + "|";
            drawLeftText(g, qTxt, fontReg19, sx + 44, sy + 29.0f, state.searchQuery.isEmpty() ? TEXT_SECONDARY : TEXT_PRIMARY);
            if (iconClearGrey != null) {
                g.drawImage(iconClearGrey, sx + sw - 34, sy + 11, null);
            }
            sectionY = 210;
        }

        if (state.activeTab == PhoneAppState.Tab.RECENTS) {
            drawLeftText(g, "Recents", fontBold30, 26, sectionY, TEXT_PRIMARY);
        } else {
            drawLeftText(g, "Friends", fontBold30, 26, sectionY, TEXT_PRIMARY);
            drawRightText(g, "Mutual Friends", fontReg17, w - 26, sectionY - 2, TEXT_SECONDARY);
        }

        int listTop = state.searchOpen ? LIST_TOP_SEARCH : LIST_TOP_DEFAULT;
        Shape oldClip = g.getClip();
        g.setClip(0, listTop, w, h - listTop);

        PhoneDataStore store = StrenthphoneClient.phoneData();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        if (state.activeTab == PhoneAppState.Tab.RECENTS) {
            renderRecentsList(g, mx, my, state, store, avatars, listTop, w);
        } else {
            renderContactsList(g, mx, my, state, store, avatars, listTop, w);
        }
        g.setClip(oldClip);

        GradientPaint bottomFade = new GradientPaint(0, h - 165, new Color(255, 255, 255, 0), 0, h - 42, new Color(255, 255, 255, 245));
        g.setPaint(bottomFade);
        g.fillRect(0, h - 165, w, 165);

        renderFloatingGlassNav(g, mx, my, state, store.missedCount());

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(0x1C, 0x1C, 0x1E, homeBarHover ? 235 : 170));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 26, barW, barH, barH, barH));
    }

    private void renderRecentsList(
            Graphics2D g,
            float mx,
            float my,
            PhoneAppState state,
            PhoneDataStore store,
            PlayerAvatarCache avatars,
            int listTop,
            int w
    ) {
        List<PhoneDataStore.CallEntry> list = state.filteredRecents(store);
        if (list.isEmpty()) {
            drawCenteredText(g, "No Recent Calls", fontBold22, w * 0.5f, listTop + 180.0f, TEXT_SECONDARY);
            return;
        }

        int shift = state.editMode ? 42 : 0;
        for (int i = 0; i < list.size(); i++) {
            float ry = listTop + i * ROW_HEIGHT - state.scrollOffset;
            if (ry + ROW_HEIGHT < listTop || ry > PhoneScreenCanvas.HEIGHT) {
                continue;
            }
            PhoneDataStore.CallEntry entry = list.get(i);
            int rowY = Math.round(ry);
            boolean rowHover = my >= Math.max(listTop, rowY) && my < Math.min(TAB_BAR_Y, rowY + ROW_HEIGHT) && mx >= 0 && mx <= w;
            if (rowHover && !state.editMode) {
                g.setColor(new Color(0xF7, 0xF8, 0xFC));
                g.fillRect(0, rowY, w, ROW_HEIGHT);
            }

            if (state.editMode && iconMinusRed != null) {
                g.drawImage(iconMinusRed, 22, rowY + (ROW_HEIGHT - 30) / 2, null);
            }

            int avatarX = 24 + shift;
            int avatarY = rowY + (ROW_HEIGHT - PlayerAvatarCache.AVATAR_SIZE) / 2;
            BufferedImage head = avatars.getSmallAvatar(entry.username());
            if (head != null) {
                g.drawImage(head, avatarX, avatarY, null);
            }

            int textX = avatarX + PlayerAvatarCache.AVATAR_SIZE + 16;
            Color nameColor = entry.isMissed() ? IOS_RED : TEXT_PRIMARY;
            drawLeftText(g, entry.username(), fontBold22, textX, rowY + 37.0f, nameColor);

            BufferedImage dirIcon;
            String dirLabel;
            if (entry.direction() == PhoneDataStore.CallDirection.OUTGOING) {
                dirIcon = iconArrowOutGrey;
                dirLabel = "Voice Call";
            } else if (entry.direction() == PhoneDataStore.CallDirection.INCOMING) {
                dirIcon = iconArrowInGrey;
                dirLabel = "Incoming Voice";
            } else {
                dirIcon = iconArrowMissedRed;
                dirLabel = "Missed Voice";
            }
            if (dirIcon != null) {
                g.drawImage(dirIcon, textX, rowY + 46, null);
            }
            drawLeftText(g, dirLabel, fontReg17, textX + 21, rowY + 60.0f, entry.isMissed() ? new Color(0xD9, 0x45, 0x3C) : TEXT_SECONDARY);

            int btnSize = 44;
            int btnX = w - 24 - btnSize;
            int btnY = rowY + (ROW_HEIGHT - btnSize) / 2;
            if (!state.editMode) {
                drawRightText(g, entry.timeLabel(), fontReg17, btnX - 14, rowY + 49.0f, TEXT_SECONDARY);
                boolean callHover = distSq(mx, my, btnX + btnSize * 0.5f, btnY + btnSize * 0.5f) <= 24 * 24;
                g.setColor(callHover ? SOFT_CIRCLE_HOVER : SOFT_CIRCLE);
                g.fill(new Ellipse2D.Float(btnX, btnY, btnSize, btnSize));
                if (iconCallBlue != null) {
                    g.drawImage(iconCallBlue, btnX + (btnSize - 22) / 2, btnY + (btnSize - 22) / 2, null);
                }
            } else {
                drawRightText(g, entry.timeLabel(), fontReg17, w - 24, rowY + 49.0f, TEXT_SECONDARY);
            }

            if (i + 1 < list.size()) {
                g.setColor(DIVIDER);
                g.fillRect(textX, rowY + ROW_HEIGHT - 1, w - textX - 24, 1);
            }
        }
    }

    private void renderContactsList(
            Graphics2D g,
            float mx,
            float my,
            PhoneAppState state,
            PhoneDataStore store,
            PlayerAvatarCache avatars,
            int listTop,
            int w
    ) {
        List<PhoneDataStore.MutualContact> list = state.filteredContacts(store);
        if (list.isEmpty()) {
            drawCenteredText(g, "No Mutual Friends", fontBold22, w * 0.5f, listTop + 166.0f, TEXT_SECONDARY);
            drawCenteredText(g, "Only mutually accepted friends appear here", fontReg17, w * 0.5f, listTop + 202.0f, TEXT_SECONDARY);
            return;
        }

        int shift = state.editMode ? 42 : 0;
        for (int i = 0; i < list.size(); i++) {
            float ry = listTop + i * ROW_HEIGHT - state.scrollOffset;
            if (ry + ROW_HEIGHT < listTop || ry > PhoneScreenCanvas.HEIGHT) {
                continue;
            }
            PhoneDataStore.MutualContact contact = list.get(i);
            int rowY = Math.round(ry);
            boolean rowHover = my >= Math.max(listTop, rowY) && my < Math.min(TAB_BAR_Y, rowY + ROW_HEIGHT) && mx >= 0 && mx <= w;
            if (rowHover && !state.editMode) {
                g.setColor(new Color(0xF7, 0xF8, 0xFC));
                g.fillRect(0, rowY, w, ROW_HEIGHT);
            }

            if (state.editMode && iconMinusRed != null) {
                g.drawImage(iconMinusRed, 22, rowY + (ROW_HEIGHT - 30) / 2, null);
            }

            int avatarX = 24 + shift;
            int avatarY = rowY + (ROW_HEIGHT - PlayerAvatarCache.AVATAR_SIZE) / 2;
            BufferedImage head = avatars.getSmallAvatar(contact.username());
            if (head != null) {
                g.drawImage(head, avatarX, avatarY, null);
            }

            if (contact.online()) {
                int dotX = avatarX + PlayerAvatarCache.AVATAR_SIZE - 15;
                int dotY = avatarY + PlayerAvatarCache.AVATAR_SIZE - 15;
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(dotX - 2, dotY - 2, 16, 16));
                g.setColor(IOS_GREEN);
                g.fill(new Ellipse2D.Float(dotX, dotY, 12, 12));
            }

            int textX = avatarX + PlayerAvatarCache.AVATAR_SIZE + 16;
            drawLeftText(g, contact.username(), fontBold22, textX, rowY + 37.0f, TEXT_PRIMARY);
            drawLeftText(g, contact.note(), fontReg17, textX, rowY + 60.0f, contact.online() ? IOS_GREEN : TEXT_SECONDARY);

            if (!state.editMode) {
                int btnSize = 44;
                int btnX = w - 24 - btnSize;
                int btnY = rowY + (ROW_HEIGHT - btnSize) / 2;
                boolean callHover = distSq(mx, my, btnX + btnSize * 0.5f, btnY + btnSize * 0.5f) <= 24 * 24;
                g.setColor(callHover ? SOFT_CIRCLE_HOVER : SOFT_CIRCLE);
                g.fill(new Ellipse2D.Float(btnX, btnY, btnSize, btnSize));
                if (iconCallBlue != null) {
                    g.drawImage(iconCallBlue, btnX + (btnSize - 22) / 2, btnY + (btnSize - 22) / 2, null);
                }
            }

            if (i + 1 < list.size()) {
                g.setColor(DIVIDER);
                g.fillRect(textX, rowY + ROW_HEIGHT - 1, w - textX - 24, 1);
            }
        }
    }

    private void renderFloatingGlassNav(Graphics2D g, float mx, float my, PhoneAppState state, int missedCount) {
        g.setColor(new Color(0, 0, 0, 22));
        g.fill(new RoundRectangle2D.Float(PILL_X, TAB_BAR_Y + 5, PILL_W, TAB_BAR_H, TAB_BAR_H, TAB_BAR_H));
        g.fill(new Ellipse2D.Float(SEARCH_BTN_X, TAB_BAR_Y + 5, SEARCH_BTN_SIZE, SEARCH_BTN_SIZE));

        g.setColor(new Color(246, 248, 252, 232));
        g.fill(new RoundRectangle2D.Float(PILL_X, TAB_BAR_Y, PILL_W, TAB_BAR_H, TAB_BAR_H, TAB_BAR_H));
        g.setColor(new Color(255, 255, 255, 245));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(new RoundRectangle2D.Float(PILL_X + 1, TAB_BAR_Y + 1, PILL_W - 2, TAB_BAR_H - 2, TAB_BAR_H - 2, TAB_BAR_H - 2));
        g.setColor(new Color(0, 0, 0, 22));
        g.setStroke(new BasicStroke(1.0f));
        g.draw(new RoundRectangle2D.Float(PILL_X, TAB_BAR_Y, PILL_W, TAB_BAR_H, TAB_BAR_H, TAB_BAR_H));

        int halfW = (PILL_W - 14) / 2;
        int activeX = state.activeTab == PhoneAppState.Tab.RECENTS ? PILL_X + 7 : PILL_X + 7 + halfW;
        g.setColor(new Color(0xE6, 0xE9, 0xF0, 210));
        g.fill(new RoundRectangle2D.Float(activeX, TAB_BAR_Y + 6, halfW, TAB_BAR_H - 12, TAB_BAR_H - 12, TAB_BAR_H - 12));

        boolean recentsActive = state.activeTab == PhoneAppState.Tab.RECENTS;
        float recentsCx = PILL_X + 7 + halfW * 0.5f;
        BufferedImage recIcon = recentsActive ? iconTabCallsBlue : iconTabCallsDark;
        if (recIcon != null) {
            g.drawImage(recIcon, Math.round(recentsCx - 14), TAB_BAR_Y + 13, null);
        }
        if (missedCount > 0) {
            int bx = Math.round(recentsCx + 6);
            int by = TAB_BAR_Y + 8;
            g.setColor(IOS_RED);
            g.fill(new Ellipse2D.Float(bx, by, 22, 22));
            drawCenteredText(g, String.valueOf(Math.min(missedCount, 9)), fontBold16, bx + 11.0f, by + 16.5f, Color.WHITE);
        }
        drawCenteredText(g, "Recents", fontBold16, recentsCx, TAB_BAR_Y + 60.0f, recentsActive ? IOS_BLUE : TEXT_PRIMARY);

        boolean contactsActive = state.activeTab == PhoneAppState.Tab.CONTACTS;
        float contactsCx = PILL_X + 7 + halfW + halfW * 0.5f;
        BufferedImage conIcon = contactsActive ? iconTabContactsBlue : iconTabContactsDark;
        if (conIcon != null) {
            g.drawImage(conIcon, Math.round(contactsCx - 14), TAB_BAR_Y + 13, null);
        }
        drawCenteredText(g, "Contacts", fontBold16, contactsCx, TAB_BAR_Y + 60.0f, contactsActive ? IOS_BLUE : TEXT_PRIMARY);

        boolean searchHover = distSq(mx, my, SEARCH_BTN_X + SEARCH_BTN_SIZE * 0.5f, TAB_BAR_Y + SEARCH_BTN_SIZE * 0.5f) <= 37 * 37;
        g.setColor(state.searchOpen ? new Color(0xE3, 0xF0, 0xFF, 240) : (searchHover ? new Color(0xEC, 0xEE, 0xF4, 240) : new Color(246, 248, 252, 232)));
        g.fill(new Ellipse2D.Float(SEARCH_BTN_X, TAB_BAR_Y, SEARCH_BTN_SIZE, SEARCH_BTN_SIZE));
        g.setColor(new Color(255, 255, 255, 245));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(new Ellipse2D.Float(SEARCH_BTN_X + 1, TAB_BAR_Y + 1, SEARCH_BTN_SIZE - 2, SEARCH_BTN_SIZE - 2));
        g.setColor(new Color(0, 0, 0, 22));
        g.setStroke(new BasicStroke(1.0f));
        g.draw(new Ellipse2D.Float(SEARCH_BTN_X, TAB_BAR_Y, SEARCH_BTN_SIZE, SEARCH_BTN_SIZE));

        BufferedImage sIcon = state.searchOpen ? iconSearchBlue : iconSearchDark;
        if (sIcon != null) {
            g.drawImage(sIcon, SEARCH_BTN_X + (SEARCH_BTN_SIZE - 28) / 2, TAB_BAR_Y + (SEARCH_BTN_SIZE - 28) / 2, null);
        }
    }

    private void renderActiveVoiceCall(
            Graphics2D g,
            float mx,
            float my,
            PhoneAppState state,
            float animTime,
            boolean draggingHomeBar,
            StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        GradientPaint bg = new GradientPaint(0, 0, new Color(0x18, 0x22, 0x35), 0, h, new Color(0x0B, 0x10, 0x1A));
        g.setPaint(bg);
        g.fillRect(0, 0, w, h);

        statusBarDrawer.draw(g, true, false);

        float cx = w * 0.5f;
        float avatarCy = 236.0f;
        float pulse = 0.5f + 0.5f * (float) Math.sin(animTime * 4.0f);
        if (state.isRingingPulse()) {
            float ringR = 72.0f + pulse * 18.0f;
            int ringA = MathHelper.clamp(Math.round((1.0f - pulse) * 90.0f), 10, 100);
            g.setColor(new Color(255, 255, 255, ringA));
            g.setStroke(new BasicStroke(3.0f));
            g.draw(new Ellipse2D.Float(cx - ringR, avatarCy - ringR, ringR * 2.0f, ringR * 2.0f));
        }

        BufferedImage bigHead = StrenthphoneClient.avatars().getLargeAvatar(state.activeCallUser);
        if (bigHead != null) {
            g.drawImage(bigHead, Math.round(cx - PlayerAvatarCache.CALL_AVATAR_SIZE * 0.5f), Math.round(avatarCy - PlayerAvatarCache.CALL_AVATAR_SIZE * 0.5f), null);
        }

        drawCenteredText(g, state.activeCallUser, fontBold34, cx, 354.0f, Color.WHITE);
        drawCenteredText(g, state.formattedCallDuration(), fontReg19, cx, 392.0f, new Color(0xB4, 0xC2, 0xD8));

        if (state.callPhase == PhoneAppState.CallPhase.CONNECTED) {
            drawCenteredText(g, StrenthphoneClient.relay().mediaStatus(), fontReg19, cx, 430.0f, Color.WHITE);
        }

        int btnY = 576;
        int muteX = 166;
        int spkX = w - 166;
        int ctrlSize = 82;

        boolean muteHover = distSq(mx, my, muteX, btnY) <= 44 * 44;
        boolean spkHover = distSq(mx, my, spkX, btnY) <= 44 * 44;

        g.setColor(state.callMuted ? Color.WHITE : new Color(255, 255, 255, muteHover ? 66 : 42));
        g.fill(new Ellipse2D.Float(muteX - ctrlSize * 0.5f, btnY - ctrlSize * 0.5f, ctrlSize, ctrlSize));
        BufferedImage mIcon = state.callMuted ? iconMicSlashDark : iconMicWhite;
        if (mIcon != null) {
            g.drawImage(mIcon, muteX - 16, btnY - 16, null);
        }
        drawCenteredText(g, state.callMuted ? "Unmute" : "Mute", fontReg17, muteX, btnY + 64.0f, new Color(0xE0, 0xE6, 0xF0));

        g.setColor(state.callSpeaker ? Color.WHITE : new Color(255, 255, 255, spkHover ? 66 : 42));
        g.fill(new Ellipse2D.Float(spkX - ctrlSize * 0.5f, btnY - ctrlSize * 0.5f, ctrlSize, ctrlSize));
        BufferedImage sIcon = state.callSpeaker ? iconSpeakerDark : iconSpeakerWhite;
        if (sIcon != null) {
            g.drawImage(sIcon, spkX - 16, btnY - 16, null);
        }
        drawCenteredText(g, "Speaker", fontReg17, spkX, btnY + 64.0f, new Color(0xE0, 0xE6, 0xF0));

        int endCy = 738;
        int endSize = 86;
        boolean endHover = distSq(mx, my, cx, endCy) <= 46 * 46;
        g.setColor(endHover ? new Color(0xFF, 0x4E, 0x45) : IOS_RED);
        g.fill(new Ellipse2D.Float(cx - endSize * 0.5f, endCy - endSize * 0.5f, endSize, endSize));
        if (iconEndWhite != null) {
            g.drawImage(iconEndWhite, Math.round(cx - 19), endCy - 19, null);
        }

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(255, 255, 255, homeBarHover ? 255 : 196));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 26, barW, barH, barH, barH));
    }

    public interface StatusBarDrawer {
        void draw(Graphics2D g, boolean showTimeLeft, boolean darkContent);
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
        try (InputStream is = PhoneAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
