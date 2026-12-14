package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.ContactsAppState;
import com.strenthphone.phone.PhoneDataStore;
import com.strenthphone.phone.PlayerAvatarCache;
import net.minecraft.client.MinecraftClient;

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

public final class ContactsAppRenderer {
    public static final int PLUS_X = 444;
    public static final int PLUS_Y = 66;
    public static final int PLUS_SIZE = 44;
    public static final int BACK_X = 22;
    public static final int BACK_Y = 64;
    public static final int BACK_SIZE = 44;
    public static final int SEARCH_X = 24;
    public static final int SEARCH_Y = 122;
    public static final int SEARCH_W = 464;
    public static final int SEARCH_H = 44;
    public static final int LIST_TOP = 178;
    public static final int MY_CARD_H = 86;
    public static final int REQ_HEADER_H = 36;
    public static final int REQ_ROW_H = 76;
    public static final int LETTER_H = 30;
    public static final int FRIEND_ROW_H = 70;

    public static final int BLOCKED_TOP = 502;
    public static final int BLOCKED_ROW_H = 64;
    public static final int BLOCKED_VISIBLE_H = 5 * BLOCKED_ROW_H;

    public static int maxBlockedScroll(int count) {
        return Math.max(0, count * BLOCKED_ROW_H - BLOCKED_VISIBLE_H);
    }

    private static final Color IOS_BLUE = new Color(0x00, 0x7A, 0xFF);
    private static final Color IOS_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color IOS_GREEN = new Color(0x34, 0xC7, 0x59);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x8E, 0x8E, 0x93);
    private static final Color DIVIDER = new Color(0xE5, 0xE5, 0xEA);
    private static final Color CARD_BG = new Color(0xF6, 0xF7, 0xFA);
    private static final Color SEARCH_BG = new Color(0xEF, 0xEF, 0xF4);

    private final Font fontBold15;
    private final Font fontReg16;
    private final Font fontReg18;
    private final Font fontBold18;
    private final Font fontBold20;
    private final Font fontBold22;
    private final Font fontBold26;
    private final Font fontBold32;

    private final BufferedImage iconPlusBlue;
    private final BufferedImage iconBackDark;
    private final BufferedImage iconChevronRight;
    private final BufferedImage iconSearchGrey;
    private final BufferedImage iconClearGrey;
    private final BufferedImage iconBubbleBlue;
    private final BufferedImage iconPhoneBlue;
    private final BufferedImage iconVideoBlue;
    private final BufferedImage iconPersonPlusBlue;
    private final BufferedImage iconShieldBlue;
    private final BufferedImage iconXmarkGrey;

    public ContactsAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold15 = boldBase.deriveFont(15.0f);
        this.fontReg16 = regularBase.deriveFont(16.5f);
        this.fontReg18 = regularBase.deriveFont(18.5f);
        this.fontBold18 = boldBase.deriveFont(18.0f);
        this.fontBold20 = boldBase.deriveFont(20.5f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold26 = boldBase.deriveFont(26.0f);
        this.fontBold32 = boldBase.deriveFont(32.0f);

        this.iconPlusBlue = tinted(loadIcon("plus"), 22, 22, IOS_BLUE);
        this.iconBackDark = tinted(loadIcon("chevron_left"), 20, 20, TEXT_PRIMARY);
        this.iconChevronRight = tinted(loadIcon("chevron_right"), 16, 16, new Color(0xC7, 0xC7, 0xCC));
        this.iconSearchGrey = tinted(loadIcon("search"), 20, 20, TEXT_SECONDARY);
        this.iconClearGrey = tinted(loadIcon("xmark_circle_fill"), 22, 22, TEXT_SECONDARY);
        this.iconBubbleBlue = tinted(loadIcon("bubble_fill"), 26, 26, IOS_BLUE);
        this.iconPhoneBlue = tinted(loadIcon("phone_fill"), 26, 26, IOS_BLUE);
        this.iconVideoBlue = tinted(loadIcon("video_fill"), 26, 26, IOS_BLUE);
        this.iconPersonPlusBlue = tinted(loadIcon("person_plus"), 42, 42, IOS_BLUE);
        this.iconShieldBlue = tinted(loadIcon("shield_fill"), 22, 22, IOS_BLUE);
        this.iconXmarkGrey = tinted(loadIcon("xmark_circle_fill"), 26, 26, new Color(0xAE, 0xAE, 0xB2));
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            ContactsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        switch (state.view) {
            case DETAIL -> renderDetailView(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            case MY_CARD -> renderMyCardView(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            case ADD_REQUEST -> renderAddRequestView(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            default -> renderListView(g, mx, my, state, draggingHomeBar, statusBarDrawer);
        }
    }

    private void renderListView(
            Graphics2D g,
            float mx,
            float my,
            ContactsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        drawLeftText(g, "Contacts", fontBold32, 24, 102.0f, TEXT_PRIMARY);

        boolean plusHover = distSq(mx, my, PLUS_X + PLUS_SIZE * 0.5f, PLUS_Y + PLUS_SIZE * 0.5f) <= 24 * 24;
        g.setColor(new Color(0, 0, 0, 14));
        g.fill(new Ellipse2D.Float(PLUS_X, PLUS_Y + 2, PLUS_SIZE, PLUS_SIZE));
        g.setColor(plusHover ? new Color(0xE3, 0xF0, 0xFF) : new Color(0xF6, 0xF6, 0xFA));
        g.fill(new Ellipse2D.Float(PLUS_X, PLUS_Y, PLUS_SIZE, PLUS_SIZE));
        if (iconPlusBlue != null) {
            g.drawImage(iconPlusBlue, PLUS_X + (PLUS_SIZE - 22) / 2, PLUS_Y + (PLUS_SIZE - 22) / 2, null);
        }

        g.setColor(SEARCH_BG);
        g.fill(new RoundRectangle2D.Float(SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H, 22, 22));
        if (state.searchFocused) {
            g.setColor(IOS_BLUE);
            g.setStroke(new BasicStroke(1.6f));
            g.draw(new RoundRectangle2D.Float(SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H, 22, 22));
        }
        if (iconSearchGrey != null) {
            g.drawImage(iconSearchGrey, SEARCH_X + 14, SEARCH_Y + 12, null);
        }
        String searchText = state.searchQuery.isEmpty()
                ? (state.searchFocused ? "|" : "Search friends")
                : (state.searchFocused ? state.searchQuery + "|" : state.searchQuery);
        drawLeftText(g, searchText, fontReg18, SEARCH_X + 44, SEARCH_Y + 29.0f, state.searchQuery.isEmpty() ? TEXT_SECONDARY : TEXT_PRIMARY);
        if (!state.searchQuery.isEmpty() && iconClearGrey != null) {
            g.drawImage(iconClearGrey, SEARCH_X + SEARCH_W - 34, SEARCH_Y + 11, null);
        }

        PhoneDataStore store = StrenthphoneClient.phoneData();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        String selfName = localPlayerName();

        Shape oldClip = g.getClip();
        g.setClip(0, LIST_TOP, w, h - LIST_TOP - 34);

        float curY = LIST_TOP - state.scrollOffset;

        int myY = Math.round(curY);
        boolean myHover = my >= Math.max(LIST_TOP, myY) && my < myY + MY_CARD_H && mx >= 0 && mx <= w;
        if (myHover) {
            g.setColor(new Color(0xF7, 0xF8, 0xFC));
            g.fillRect(0, myY, w, MY_CARD_H);
        }
        BufferedImage selfHead = avatars.getSmallAvatar(selfName);
        if (selfHead != null) {
            g.drawImage(selfHead, 24, myY + (MY_CARD_H - PlayerAvatarCache.AVATAR_SIZE) / 2, null);
        }
        drawLeftText(g, selfName, fontBold22, 98, myY + 38.0f, TEXT_PRIMARY);
        String reqBadge = store.isAllowFriendRequests() ? "My Card · Requests ON" : "My Card · Requests OFF";
        drawLeftText(g, reqBadge, fontReg16, 98, myY + 62.0f, store.isAllowFriendRequests() ? IOS_GREEN : TEXT_SECONDARY);
        if (iconChevronRight != null) {
            g.drawImage(iconChevronRight, w - 38, myY + (MY_CARD_H - 16) / 2, null);
        }
        g.setColor(DIVIDER);
        g.fillRect(24, myY + MY_CARD_H - 1, w - 48, 1);
        curY += MY_CARD_H;

        List<PhoneDataStore.FriendRequest> requests = store.friendRequests();
        if (!requests.isEmpty() && state.searchQuery.trim().isEmpty()) {
            int hdrY = Math.round(curY);
            g.setColor(new Color(0xF4, 0xF5, 0xF8));
            g.fillRect(0, hdrY, w, REQ_HEADER_H);
            String reqTitle = "FRIEND REQUESTS (" + requests.size() + ")";
            drawLeftText(g, reqTitle, fontBold15, 24, hdrY + 23.0f, TEXT_SECONDARY);
            curY += REQ_HEADER_H;

            for (int i = 0; i < requests.size(); i++) {
                PhoneDataStore.FriendRequest req = requests.get(i);
                int ry = Math.round(curY);
                BufferedImage head = avatars.getSmallAvatar(req.username());
                if (head != null) {
                    g.drawImage(head, 24, ry + 14, 48, 48, null);
                }
                drawLeftText(g, req.username(), fontBold20, 86, ry + 34.0f, TEXT_PRIMARY);
                String sub = req.incoming() ? ("Incoming · " + req.timeLabel()) : "Sent · Waiting approval";
                drawLeftText(g, sub, fontReg16, 86, ry + 56.0f, req.incoming() ? IOS_BLUE : TEXT_SECONDARY);

                if (req.incoming()) {
                    int accX = w - 150;
                    int accY = ry + 20;
                    int accW = 86;
                    int accH = 36;
                    boolean accHover = mx >= accX && mx <= accX + accW && my >= accY && my <= accY + accH;
                    g.setColor(accHover ? new Color(0x28, 0xB3, 0x4B) : IOS_GREEN);
                    g.fill(new RoundRectangle2D.Float(accX, accY, accW, accH, 18, 18));
                    drawCenteredText(g, "Accept", fontBold15, accX + accW * 0.5f, accY + 23.0f, Color.WHITE);

                    int decX = w - 52;
                    int decY = ry + 25;
                    if (iconXmarkGrey != null) {
                        g.drawImage(iconXmarkGrey, decX, decY, null);
                    }
                } else {
                    int canX = w - 108;
                    int canY = ry + 21;
                    int canW = 84;
                    int canH = 34;
                    boolean canHover = mx >= canX && mx <= canX + canW && my >= canY && my <= canY + canH;
                    g.setColor(canHover ? new Color(0xE4, 0xE5, 0xEC) : SEARCH_BG);
                    g.fill(new RoundRectangle2D.Float(canX, canY, canW, canH, 17, 17));
                    drawCenteredText(g, "Cancel", fontBold15, canX + canW * 0.5f, canY + 22.0f, TEXT_SECONDARY);
                }

                if (i + 1 < requests.size()) {
                    g.setColor(DIVIDER);
                    g.fillRect(86, ry + REQ_ROW_H - 1, w - 110, 1);
                }
                curY += REQ_ROW_H;
            }
        }

        List<PhoneDataStore.MutualContact> friends = state.filteredContacts(store);
        if (friends.isEmpty()) {
            drawCenteredText(g, "No Mutual Friends", fontBold22, w * 0.5f, curY + 90.0f, TEXT_SECONDARY);
            drawCenteredText(g, "Tap + above to send a friend request", fontReg16, w * 0.5f, curY + 124.0f, TEXT_SECONDARY);
        } else {
            char lastLetter = 0;
            for (int i = 0; i < friends.size(); i++) {
                PhoneDataStore.MutualContact c = friends.get(i);
                char letter = c.username().isEmpty() ? '#' : Character.toUpperCase(c.username().charAt(0));
                if (letter != lastLetter) {
                    lastLetter = letter;
                    int ly = Math.round(curY);
                    g.setColor(new Color(0xF4, 0xF5, 0xF8));
                    g.fillRect(0, ly, w, LETTER_H);
                    drawLeftText(g, String.valueOf(letter), fontBold15, 24, ly + 21.0f, TEXT_SECONDARY);
                    curY += LETTER_H;
                }

                int fy = Math.round(curY);
                if (fy + FRIEND_ROW_H >= LIST_TOP && fy <= h) {
                    boolean rowHover = my >= Math.max(LIST_TOP, fy) && my < Math.min(h - 34, fy + FRIEND_ROW_H) && mx >= 0 && mx <= w;
                    if (rowHover) {
                        g.setColor(new Color(0xF7, 0xF8, 0xFC));
                        g.fillRect(0, fy, w, FRIEND_ROW_H);
                    }
                    BufferedImage head = avatars.getSmallAvatar(c.username());
                    if (head != null) {
                        g.drawImage(head, 24, fy + 12, 46, 46, null);
                    }
                    if (c.online()) {
                        int dx = 24 + 46 - 13;
                        int dy = fy + 12 + 46 - 13;
                        g.setColor(Color.WHITE);
                        g.fill(new Ellipse2D.Float(dx - 2, dy - 2, 14, 14));
                        g.setColor(IOS_GREEN);
                        g.fill(new Ellipse2D.Float(dx, dy, 10, 10));
                    }
                    drawLeftText(g, c.username(), fontBold20, 86, fy + 34.0f, TEXT_PRIMARY);
                    drawLeftText(g, c.note(), fontReg16, 86, fy + 54.0f, c.online() ? IOS_GREEN : TEXT_SECONDARY);
                    if (iconChevronRight != null) {
                        g.drawImage(iconChevronRight, w - 38, fy + (FRIEND_ROW_H - 16) / 2, null);
                    }
                    g.setColor(DIVIDER);
                    g.fillRect(86, fy + FRIEND_ROW_H - 1, w - 110, 1);
                }
                curY += FRIEND_ROW_H;
            }
        }

        g.setClip(oldClip);
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderDetailView(
            Graphics2D g,
            float mx,
            float my,
            ContactsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);

        GradientPaint heroBg = new GradientPaint(0, 0, new Color(0xE8, 0xEE, 0xF8), 0, 350, Color.WHITE);
        g.setPaint(heroBg);
        g.fillRect(0, 0, w, 350);

        statusBarDrawer.draw(g, true, true);
        drawBackCircle(g, mx, my);

        String name = state.selectedFriend == null ? "Player" : state.selectedFriend;
        PhoneDataStore.MutualContact contact = StrenthphoneClient.phoneData().findContact(name);
        boolean online = contact != null && contact.online();

        BufferedImage bigHead = StrenthphoneClient.avatars().getLargeAvatar(name);
        if (bigHead != null) {
            g.drawImage(bigHead, (w - 118) / 2, 122, 118, 118, null);
        }

        drawCenteredText(g, name, fontBold32, w * 0.5f, 286.0f, TEXT_PRIMARY);
        drawCenteredText(g, online ? "Online · Mutual Friend" : "Offline · Mutual Friend", fontReg18, w * 0.5f, 318.0f, online ? IOS_GREEN : TEXT_SECONDARY);

        int btnY = 354;
        int btnH = 88;
        int gap = 14;
        int btnW = (w - 48 - gap * 2) / 3;
        String[] labels = new String[] {"Message", "Call", "FaceTime"};
        BufferedImage[] icons = new BufferedImage[] {iconBubbleBlue, iconPhoneBlue, iconVideoBlue};

        for (int i = 0; i < 3; i++) {
            int bx = 24 + i * (btnW + gap);
            boolean hover = mx >= bx && mx <= bx + btnW && my >= btnY && my <= btnY + btnH;
            g.setColor(hover ? new Color(0xE6, 0xF0, 0xFF) : CARD_BG);
            g.fill(new RoundRectangle2D.Float(bx, btnY, btnW, btnH, 18, 18));
            if (icons[i] != null) {
                g.drawImage(icons[i], bx + (btnW - 26) / 2, btnY + 18, null);
            }
            drawCenteredText(g, labels[i], fontBold15, bx + btnW * 0.5f, btnY + 68.0f, IOS_BLUE);
        }

        int infoY = 468;
        g.setColor(CARD_BG);
        g.fill(new RoundRectangle2D.Float(24, infoY, w - 48, 112, 20, 20));
        drawLeftText(g, "Status", fontReg16, 42, infoY + 34.0f, TEXT_SECONDARY);
        drawRightText(g, contact != null ? contact.note() : "Offline", fontBold18, w - 42, infoY + 35.0f, online ? IOS_GREEN : TEXT_PRIMARY);
        g.setColor(DIVIDER);
        g.fillRect(42, infoY + 56, w - 84, 1);
        if (iconShieldBlue != null) {
            g.drawImage(iconShieldBlue, 42, infoY + 72, null);
        }
        drawLeftText(g, "Mutual E2EE Verified", fontBold18, 74, infoY + 90.0f, TEXT_PRIMARY);

        int dangerY = 604;
        g.setColor(CARD_BG);
        g.fill(new RoundRectangle2D.Float(24, dangerY, w - 48, 116, 20, 20));
        boolean remHover = mx >= 24 && mx <= w - 24 && my >= dangerY && my < dangerY + 58;
        boolean blkHover = mx >= 24 && mx <= w - 24 && my >= dangerY + 58 && my <= dangerY + 116;
        if (remHover) {
            g.setColor(new Color(0xFF, 0xEC, 0xEC));
            g.fill(new RoundRectangle2D.Float(24, dangerY, w - 48, 58, 20, 20));
        }
        if (blkHover) {
            g.setColor(new Color(0xFF, 0xEC, 0xEC));
            g.fill(new RoundRectangle2D.Float(24, dangerY + 58, w - 48, 58, 20, 20));
        }
        drawLeftText(g, "Remove Friend", fontBold20, 42, dangerY + 37.0f, IOS_RED);
        g.setColor(DIVIDER);
        g.fillRect(42, dangerY + 58, w - 84, 1);
        drawLeftText(g, "Block Player", fontBold20, 42, dangerY + 95.0f, IOS_RED);

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderMyCardView(
            Graphics2D g,
            float mx,
            float my,
            ContactsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);
        drawBackCircle(g, mx, my);
        drawCenteredText(g, "My Card", fontBold26, w * 0.5f, 94.0f, TEXT_PRIMARY);

        String selfName = localPlayerName();
        BufferedImage selfHead = StrenthphoneClient.avatars().getLargeAvatar(selfName);
        if (selfHead != null) {
            g.drawImage(selfHead, (w - 112) / 2, 134, 112, 112, null);
        }
        drawCenteredText(g, selfName, fontBold32, w * 0.5f, 290.0f, TEXT_PRIMARY);
        drawCenteredText(g, "Privacy & Friend Controls", fontReg18, w * 0.5f, 320.0f, TEXT_SECONDARY);

        PhoneDataStore store = StrenthphoneClient.phoneData();
        boolean allow = store.isAllowFriendRequests();

        int cardY = 356;
        g.setColor(CARD_BG);
        g.fill(new RoundRectangle2D.Float(24, cardY, w - 48, 96, 20, 20));
        drawLeftText(g, "Allow Friend Requests", fontBold20, 42, cardY + 40.0f, TEXT_PRIMARY);
        drawLeftText(g, "Turn off to block incoming requests", fontReg16, 42, cardY + 68.0f, TEXT_SECONDARY);

        int swX = w - 102;
        int swY = cardY + 30;
        int swW = 62;
        int swH = 36;
        g.setColor(allow ? IOS_GREEN : new Color(0xD1, 0xD1, 0xD6));
        g.fill(new RoundRectangle2D.Float(swX, swY, swW, swH, swH, swH));
        int thumbX = allow ? (swX + swW - 32) : (swX + 4);
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(thumbX, swY + 4, 28, 28));

        int blkHdrY = 486;
        drawLeftText(g, "BLOCKED PLAYERS", fontBold15, 28, blkHdrY, TEXT_SECONDARY);
        List<String> blocked = store.blockedPlayers();
        int blkCardY = BLOCKED_TOP;
        if (blocked.isEmpty()) {
            g.setColor(CARD_BG);
            g.fill(new RoundRectangle2D.Float(24, blkCardY, w - 48, 68, 18, 18));
            drawCenteredText(g, "No Blocked Players", fontReg18, w * 0.5f, blkCardY + 41.0f, TEXT_SECONDARY);
        } else {
            int cardH = Math.min(blocked.size() * BLOCKED_ROW_H, BLOCKED_VISIBLE_H);
            int scroll = Math.round(Math.min(state.scrollOffset, maxBlockedScroll(blocked.size())));
            RoundRectangle2D.Float card = new RoundRectangle2D.Float(24, blkCardY, w - 48, cardH, 18, 18);
            Shape clip = g.getClip();
            g.clip(card);
            g.setColor(CARD_BG);
            g.fill(card);
            for (int i = scroll / BLOCKED_ROW_H; i < blocked.size(); i++) {
                int ry = blkCardY + i * BLOCKED_ROW_H - scroll;
                if (ry >= blkCardY + cardH) {
                    break;
                }
                String bName = blocked.get(i);
                drawLeftText(g, bName, fontBold20, 42, ry + 39.0f, TEXT_PRIMARY);
                int ubX = w - 134;
                int ubY = ry + 15;
                int ubW = 92;
                int ubH = 34;
                boolean ubHover = mx >= ubX && mx <= ubX + ubW && my >= ubY && my <= ubY + ubH && my >= blkCardY && my < blkCardY + cardH;
                g.setColor(ubHover ? new Color(0xDC, 0xEA, 0xFF) : new Color(0xE8, 0xF1, 0xFF));
                g.fill(new RoundRectangle2D.Float(ubX, ubY, ubW, ubH, 17, 17));
                drawCenteredText(g, "Unblock", fontBold15, ubX + ubW * 0.5f, ubY + 22.0f, IOS_BLUE);
                if (i + 1 < blocked.size()) {
                    g.setColor(DIVIDER);
                    g.fillRect(42, ry + 63, w - 84, 1);
                }
            }
            g.setClip(clip);
        }

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderAddRequestView(
            Graphics2D g,
            float mx,
            float my,
            ContactsAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);
        drawBackCircle(g, mx, my);
        drawCenteredText(g, "Add Friend", fontBold26, w * 0.5f, 94.0f, TEXT_PRIMARY);

        g.setColor(new Color(0xE8, 0xF2, 0xFF));
        g.fill(new Ellipse2D.Float((w - 88) * 0.5f, 152, 88, 88));
        if (iconPersonPlusBlue != null) {
            g.drawImage(iconPersonPlusBlue, (w - 42) / 2, 175, null);
        }

        drawCenteredText(g, "Send Friend Request", fontBold26, w * 0.5f, 286.0f, TEXT_PRIMARY);
        drawCenteredText(g, "Type their exact Minecraft username", fontReg18, w * 0.5f, 318.0f, TEXT_SECONDARY);

        int inX = 32;
        int inY = 352;
        int inW = w - 64;
        int inH = 58;
        g.setColor(SEARCH_BG);
        g.fill(new RoundRectangle2D.Float(inX, inY, inW, inH, 18, 18));
        g.setColor(IOS_BLUE);
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new RoundRectangle2D.Float(inX, inY, inW, inH, 18, 18));

        String displayInput = state.addUsernameInput.isEmpty() ? "Username..." : state.addUsernameInput + "|";
        drawLeftText(g, displayInput, fontBold20, inX + 20, inY + 36.0f, state.addUsernameInput.isEmpty() ? TEXT_SECONDARY : TEXT_PRIMARY);

        int btnX = 32;
        int btnY = 432;
        int btnW = w - 64;
        int btnH = 58;
        boolean canSend = !state.addUsernameInput.trim().isEmpty();
        boolean btnHover = canSend && mx >= btnX && mx <= btnX + btnW && my >= btnY && my <= btnY + btnH;
        g.setColor(canSend ? (btnHover ? new Color(0x00, 0x62, 0xD6) : IOS_BLUE) : new Color(0xB8, 0xD5, 0xFF));
        g.fill(new RoundRectangle2D.Float(btnX, btnY, btnW, btnH, 18, 18));
        drawCenteredText(g, "Send Friend Request", fontBold20, w * 0.5f, btnY + 36.0f, Color.WHITE);

        if (!state.addFeedback.isEmpty()) {
            drawCenteredText(g, state.addFeedback, fontBold18, w * 0.5f, 526.0f, state.addFeedbackSuccess ? IOS_GREEN : IOS_RED);
        }

        int noteY = 564;
        g.setColor(new Color(0xF3, 0xF7, 0xFE));
        g.fill(new RoundRectangle2D.Float(32, noteY, w - 64, 118, 20, 20));
        if (iconShieldBlue != null) {
            g.drawImage(iconShieldBlue, 52, noteY + 24, null);
        }
        drawLeftText(g, "Mutual Consent Only", fontBold18, 84, noteY + 41.0f, TEXT_PRIMARY);
        drawLeftText(g, "They only appear in Contacts and", fontReg16, 52, noteY + 74.0f, TEXT_SECONDARY);
        drawLeftText(g, "can receive calls after accepting.", fontReg16, 52, noteY + 98.0f, TEXT_SECONDARY);

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void drawBackCircle(Graphics2D g, float mx, float my) {
        boolean hover = distSq(mx, my, BACK_X + BACK_SIZE * 0.5f, BACK_Y + BACK_SIZE * 0.5f) <= 24 * 24;
        g.setColor(new Color(0, 0, 0, 14));
        g.fill(new Ellipse2D.Float(BACK_X, BACK_Y + 2, BACK_SIZE, BACK_SIZE));
        g.setColor(hover ? new Color(0xEB, 0xEC, 0xF2) : new Color(0xF6, 0xF6, 0xFA));
        g.fill(new Ellipse2D.Float(BACK_X, BACK_Y, BACK_SIZE, BACK_SIZE));
        if (iconBackDark != null) {
            g.drawImage(iconBackDark, BACK_X + (BACK_SIZE - 20) / 2 - 1, BACK_Y + (BACK_SIZE - 20) / 2, null);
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

    public static float computeListContentHeight(ContactsAppState state, PhoneDataStore store) {
        float total = MY_CARD_H;
        List<PhoneDataStore.FriendRequest> requests = store.friendRequests();
        if (!requests.isEmpty() && state.searchQuery.trim().isEmpty()) {
            total += REQ_HEADER_H + requests.size() * REQ_ROW_H;
        }
        List<PhoneDataStore.MutualContact> friends = state.filteredContacts(store);
        char lastLetter = 0;
        for (PhoneDataStore.MutualContact c : friends) {
            char letter = c.username().isEmpty() ? '#' : Character.toUpperCase(c.username().charAt(0));
            if (letter != lastLetter) {
                lastLetter = letter;
                total += LETTER_H;
            }
            total += FRIEND_ROW_H;
        }
        return total + 24.0f;
    }

    public static String localPlayerName() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            return mc.player.getName().getString();
        }
        if (mc.getSession() != null && mc.getSession().getUsername() != null) {
            return mc.getSession().getUsername();
        }
        return "Player";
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
        try (InputStream is = ContactsAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
