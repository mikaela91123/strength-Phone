package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.PlayerAvatarCache;
import com.strenthphone.phone.TicTacToeBot;
import com.strenthphone.phone.TicTacToeState;

import javax.imageio.ImageIO;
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
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;

public final class TicTacToeRenderer {
    public static final int BTN_FRIEND_X = 28;
    public static final int BTN_FRIEND_Y = 248;
    public static final int BTN_FRIEND_W = 456;
    public static final int BTN_FRIEND_H = 104;

    public static final int DIFF_BAR_X = 48;
    public static final int DIFF_BAR_Y = 464;
    public static final int DIFF_BAR_W = 416;
    public static final int DIFF_BAR_H = 40;

    public static final int BTN_BOT_X = 48;
    public static final int BTN_BOT_Y = 516;
    public static final int BTN_BOT_W = 416;
    public static final int BTN_BOT_H = 42;

    public static final int BACK_X = 22;
    public static final int BACK_Y = 66;
    public static final int BACK_SIZE = 42;

    public static final int FRIEND_LIST_TOP = 132;
    public static final int FRIEND_LIST_BOTTOM = 824;
    public static final int FRIEND_ROW_H = 76;
    public static final int INVITE_BTN_X = 374;
    public static final int INVITE_BTN_W = 96;
    public static final int INVITE_BTN_H = 34;

    public static final int CANCEL_INVITE_X = 146;
    public static final int CANCEL_INVITE_Y = 516;
    public static final int CANCEL_INVITE_W = 220;
    public static final int CANCEL_INVITE_H = 46;

    public static final int BOARD_X = 46;
    public static final int BOARD_Y = 280;
    public static final int BOARD_SIZE = 420;
    public static final int BOARD_CELL = 140;

    public static final int REMATCH_X = 46;
    public static final int REMATCH_Y = 736;
    public static final int REMATCH_W = 284;
    public static final int REMATCH_FULL_W = 420;
    public static final int REMATCH_H = 54;

    public static final int MENU_BTN_X = 342;
    public static final int MENU_BTN_Y = 736;
    public static final int MENU_BTN_W = 124;
    public static final int MENU_BTN_H = 54;

    private static final Color BG_LIGHT = new Color(0xF5, 0xF6, 0xFA);
    private static final Color CARD_WHITE = Color.WHITE;
    private static final Color CARD_BORDER = new Color(0xE4, 0xE7, 0xF0);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x6E, 0x73, 0x82);
    private static final Color PILL_LIGHT = new Color(0xEE, 0xF0, 0xF6);
    private static final Color IOS_BLUE = new Color(0x0A, 0x84, 0xFF);
    private static final Color IOS_INDIGO = new Color(0x4B, 0x5E, 0xFF);
    private static final Color X_COLOR = new Color(0x0A, 0x84, 0xFF);
    private static final Color O_COLOR = new Color(0xFF, 0x4F, 0x6B);
    private static final Color GREEN_OK = new Color(0x24, 0xA1, 0x48);
    private static final Color AMBER_DRAW = new Color(0xD9, 0x77, 0x06);
    private static final Color RED_DANGER = new Color(0xE5, 0x39, 0x35);

    private final Font fontBold12;
    private final Font fontReg13;
    private final Font fontBold14;
    private final Font fontReg14;
    private final Font fontBold15;
    private final Font fontReg15;
    private final Font fontBold17;
    private final Font fontBold20;
    private final Font fontBold22;
    private final Font fontBold28;
    private final Font fontBold30;

    private final BufferedImage appIcon;
    private final BufferedImage iconPersonWhite;
    private final BufferedImage iconPersonBlue;
    private final BufferedImage iconBotIndigo;
    private final BufferedImage iconBotWhite;
    private final BufferedImage iconTrophyAmber;
    private final BufferedImage iconTrophyWhite;
    private final BufferedImage iconPlayWhite;
    private final BufferedImage iconBackDark;
    private final BufferedImage iconChevronWhite;
    private final BufferedImage iconReplayWhite;
    private final BufferedImage iconCancelWhite;
    private final BufferedImage iconCheckWhite;

    public TicTacToeRenderer(Font regularBase, Font boldBase) {
        this.fontBold12 = boldBase.deriveFont(12.0f);
        this.fontReg13 = regularBase.deriveFont(13.5f);
        this.fontBold14 = boldBase.deriveFont(14.0f);
        this.fontReg14 = regularBase.deriveFont(14.5f);
        this.fontBold15 = boldBase.deriveFont(15.5f);
        this.fontReg15 = regularBase.deriveFont(15.5f);
        this.fontBold17 = boldBase.deriveFont(17.5f);
        this.fontBold20 = boldBase.deriveFont(20.5f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold28 = boldBase.deriveFont(28.5f);
        this.fontBold30 = boldBase.deriveFont(30.5f);

        this.appIcon = loadResourceImage("/assets/strenthphone/textures/icons/tictactoe.png");
        this.iconPersonWhite = tinted(loadUiIcon("person_fill"), 26, 26, Color.WHITE);
        this.iconPersonBlue = tinted(loadUiIcon("person_fill"), 34, 34, IOS_BLUE);
        this.iconBotIndigo = tinted(loadUiIcon("gamecontroller_fill"), 26, 26, IOS_INDIGO);
        this.iconBotWhite = tinted(loadUiIcon("gamecontroller_fill"), 22, 22, Color.WHITE);
        this.iconTrophyAmber = tinted(loadUiIcon("trophy_fill"), 18, 18, new Color(0xF5, 0x9E, 0x0B));
        this.iconTrophyWhite = tinted(loadUiIcon("trophy_fill"), 18, 18, Color.WHITE);
        this.iconPlayWhite = tinted(loadUiIcon("play_fill"), 15, 15, Color.WHITE);
        this.iconBackDark = tinted(loadUiIcon("chevron_left"), 20, 20, TEXT_PRIMARY);
        this.iconChevronWhite = tinted(loadUiIcon("chevron_right"), 20, 20, new Color(255, 255, 255, 225));
        this.iconReplayWhite = tinted(loadUiIcon("arrow_clockwise"), 20, 20, Color.WHITE);
        this.iconCancelWhite = tinted(loadUiIcon("xmark_circle_fill"), 20, 20, Color.WHITE);
        this.iconCheckWhite = tinted(loadUiIcon("checkmark_circle"), 20, 20, Color.WHITE);
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            TicTacToeState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(BG_LIGHT);
        g.fillRect(0, 0, w, h);

        switch (state.screen) {
            case MENU -> renderMenu(g, w, mx, my, state);
            case FRIEND_LIST -> renderFriendList(g, w, mx, my, state, animTime);
            case PLAYING -> renderPlaying(g, w, mx, my, state, animTime);
        }

        if (statusBarDrawer != null) {
            statusBarDrawer.draw(g, false, true);
        }
        drawDarkHomeBar(g, draggingHomeBar);
    }

    private void renderMenu(Graphics2D g, int w, float mx, float my, TicTacToeState state) {
        g.setPaint(new GradientPaint(0, 0, new Color(0xE8, 0xEE, 0xFF), 0, 260, BG_LIGHT));
        g.fillRect(0, 0, w, 260);

        if (appIcon != null) {
            g.setColor(new Color(20, 32, 80, 28));
            g.fill(new RoundRectangle2D.Float(216, 84, 80, 80, 22, 22));
            g.drawImage(appIcon, 218, 80, 76, 76, null);
        }

        drawCenteredText(g, "Tic-Tac-Toe", fontBold30, w * 0.5f, 202.0f, TEXT_PRIMARY);

        boolean friendHover = inRect(mx, my, BTN_FRIEND_X, BTN_FRIEND_Y, BTN_FRIEND_W, BTN_FRIEND_H);
        g.setColor(new Color(0x0A, 0x52, 0xCC, 38));
        g.fill(new RoundRectangle2D.Float(BTN_FRIEND_X + 2, BTN_FRIEND_Y + 6, BTN_FRIEND_W - 4, BTN_FRIEND_H, 24, 24));
        Shape oldClip = g.getClip();
        RoundRectangle2D.Float fCard = new RoundRectangle2D.Float(BTN_FRIEND_X, BTN_FRIEND_Y, BTN_FRIEND_W, BTN_FRIEND_H, 24, 24);
        g.setClip(fCard);
        Color topC = friendHover ? new Color(0x16, 0x8F, 0xFF) : IOS_BLUE;
        Color botC = friendHover ? new Color(0x5A, 0x6C, 0xFF) : IOS_INDIGO;
        g.setPaint(new GradientPaint(BTN_FRIEND_X, BTN_FRIEND_Y, topC, BTN_FRIEND_X + BTN_FRIEND_W, BTN_FRIEND_Y + BTN_FRIEND_H, botC));
        g.fill(fCard);
        g.setColor(new Color(255, 255, 255, 26));
        g.fill(new Ellipse2D.Float(BTN_FRIEND_X + 336, BTN_FRIEND_Y - 38, 160, 160));
        g.setClip(oldClip);

        g.setColor(new Color(255, 255, 255, 42));
        g.fill(new Ellipse2D.Float(BTN_FRIEND_X + 20, BTN_FRIEND_Y + 24, 56, 56));
        if (iconPersonWhite != null) {
            g.drawImage(iconPersonWhite, BTN_FRIEND_X + 35, BTN_FRIEND_Y + 39, null);
        }

        drawLeftText(g, "Play vs Friend", fontBold22, BTN_FRIEND_X + 94.0f, BTN_FRIEND_Y + 48.0f, Color.WHITE);
        int onlineCount = state.onlineFriends != null ? state.onlineFriends.size() : 0;
        if (onlineCount > 0) {
            g.setColor(new Color(0x4A, 0xDE, 0x80));
            g.fill(new Ellipse2D.Float(BTN_FRIEND_X + 94, BTN_FRIEND_Y + 63, 10, 10));
            String countLabel = onlineCount == 1 ? "1 friend online" : (onlineCount + " friends online");
            drawLeftText(g, countLabel, fontReg14, BTN_FRIEND_X + 111.0f, BTN_FRIEND_Y + 73.0f, new Color(255, 255, 255, 232));
        } else {
            drawLeftText(g, "No friends online", fontReg14, BTN_FRIEND_X + 94.0f, BTN_FRIEND_Y + 73.0f, new Color(255, 255, 255, 200));
        }
        if (iconChevronWhite != null) {
            g.drawImage(iconChevronWhite, BTN_FRIEND_X + BTN_FRIEND_W - 36, BTN_FRIEND_Y + 42, null);
        }

        drawCard(g, 28, 372, 456, 204, 24);
        g.setColor(new Color(0xEE, 0xF2, 0xFF));
        g.fill(new Ellipse2D.Float(48, 392, 52, 52));
        if (iconBotIndigo != null) {
            g.drawImage(iconBotIndigo, 61, 405, null);
        }
        drawLeftText(g, "Play vs Bot", fontBold20, 114.0f, 425.0f, TEXT_PRIMARY);

        g.setColor(PILL_LIGHT);
        g.fill(new RoundRectangle2D.Float(DIFF_BAR_X, DIFF_BAR_Y, DIFF_BAR_W, DIFF_BAR_H, 13, 13));
        TicTacToeBot.Difficulty[] diffs = TicTacToeBot.Difficulty.values();
        float segW = DIFF_BAR_W / 3.0f;
        for (int i = 0; i < diffs.length; i++) {
            float sx = DIFF_BAR_X + i * segW;
            boolean selected = state.difficulty == diffs[i];
            boolean hover = mx >= sx && mx <= sx + segW && my >= DIFF_BAR_Y && my <= DIFF_BAR_Y + DIFF_BAR_H;
            if (selected) {
                g.setColor(new Color(0, 0, 0, 16));
                g.fill(new RoundRectangle2D.Float(sx + 3, DIFF_BAR_Y + 4, segW - 6, DIFF_BAR_H - 6, 10, 10));
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Float(sx + 3, DIFF_BAR_Y + 3, segW - 6, DIFF_BAR_H - 6, 10, 10));
            } else if (hover) {
                g.setColor(new Color(255, 255, 255, 110));
                g.fill(new RoundRectangle2D.Float(sx + 3, DIFF_BAR_Y + 3, segW - 6, DIFF_BAR_H - 6, 10, 10));
            }
            Color lblCol = selected ? difficultyColor(diffs[i]) : TEXT_SECONDARY;
            drawCenteredText(g, diffs[i].label(), fontBold14, sx + segW * 0.5f, DIFF_BAR_Y + 25.0f, lblCol);
        }

        boolean botHover = inRect(mx, my, BTN_BOT_X, BTN_BOT_Y, BTN_BOT_W, BTN_BOT_H);
        g.setColor(botHover ? new Color(0x28, 0x2D, 0x3D) : new Color(0x18, 0x1B, 0x26));
        g.fill(new RoundRectangle2D.Float(BTN_BOT_X, BTN_BOT_Y, BTN_BOT_W, BTN_BOT_H, 14, 14));
        String botBtnLabel = "Start " + state.difficulty.label() + " Match";
        g.setFont(fontBold15);
        int textW = g.getFontMetrics().stringWidth(botBtnLabel);
        int contentStart = Math.round(BTN_BOT_X + (BTN_BOT_W - (textW + 22)) * 0.5f);
        if (iconPlayWhite != null) {
            g.drawImage(iconPlayWhite, contentStart, BTN_BOT_Y + 13, null);
        }
        drawLeftText(g, botBtnLabel, fontBold15, contentStart + 22.0f, BTN_BOT_Y + 26.5f, Color.WHITE);

        drawCard(g, 28, 596, 456, 152, 24);
        if (iconTrophyAmber != null) {
            g.drawImage(iconTrophyAmber, 48, 614, null);
        }
        drawLeftText(g, "Your Record", fontBold17, 74.0f, 629.0f, TEXT_PRIMARY);
        String acct = ellipsize(state.playerUsername, g.getFontMetrics(fontReg13), 160.0f);
        g.setFont(fontReg13);
        int acctW = g.getFontMetrics().stringWidth(acct);
        drawLeftText(g, acct, fontReg13, 464.0f - acctW, 628.0f, TEXT_SECONDARY);

        g.setColor(CARD_BORDER);
        g.fillRect(48, 646, 416, 1);

        int colW = 416 / 3;
        drawStatColumn(g, 48 + colW * 0.5f, 692.0f, String.valueOf(state.wins), "WINS", GREEN_OK);
        drawStatColumn(g, 48 + colW * 1.5f, 692.0f, String.valueOf(state.draws), "DRAWS", TEXT_SECONDARY);
        drawStatColumn(g, 48 + colW * 2.5f, 692.0f, String.valueOf(state.losses), "LOSSES", RED_DANGER);
        g.setColor(CARD_BORDER);
        g.fillRect(48 + colW, 666, 1, 56);
        g.fillRect(48 + colW * 2, 666, 1, 56);

        if (state.statusBannerTimer > 0.0f && state.statusBanner != null && !state.statusBanner.isEmpty()) {
            drawToastPill(g, w * 0.5f, 780.0f, state.statusBanner);
        }
    }

    private void renderFriendList(Graphics2D g, int w, float mx, float my, TicTacToeState state, float animTime) {
        drawBackButton(g, mx, my);
        drawCenteredText(g, "Play vs Friend", fontBold20, w * 0.5f, 94.0f, TEXT_PRIMARY);

        int onlineCount = state.onlineFriends != null ? state.onlineFriends.size() : 0;
        String badge = onlineCount + " online";
        g.setFont(fontBold12);
        int bw = g.getFontMetrics().stringWidth(badge) + 22;
        g.setColor(onlineCount > 0 ? new Color(0xE6, 0xF7, 0xEC) : PILL_LIGHT);
        g.fill(new RoundRectangle2D.Float(w - 22 - bw, 74, bw, 26, 26, 26));
        drawCenteredText(g, badge, fontBold12, w - 22 - bw * 0.5f, 91.5f, onlineCount > 0 ? GREEN_OK : TEXT_SECONDARY);

        if (state.pendingInviteId != null) {
            drawCard(g, 36, 210, 440, 384, 28);

            int avSize = 84;
            int avX = (w - avSize) / 2;
            int avY = 252;
            drawPlayerAvatar(g, state.pendingInviteUsername, avX, avY, avSize, IOS_BLUE);

            float pulse = 0.55f + 0.45f * (float) Math.sin(animTime * 4.5f);
            g.setColor(new Color(0x0A, 0x84, 0xFF, Math.round(50 + pulse * 80)));
            g.setStroke(new BasicStroke(3.0f));
            g.draw(new RoundRectangle2D.Float(avX - 6, avY - 6, avSize + 12, avSize + 12, 24, 24));

            int dotCount = ((int) (animTime * 2.2f)) % 4;
            String dots = ".".repeat(dotCount);
            String target = ellipsize(state.pendingInviteUsername, g.getFontMetrics(fontBold22), 340.0f);
            drawCenteredText(g, "Waiting for " + target + dots, fontBold22, w * 0.5f, 382.0f, TEXT_PRIMARY);
            drawCenteredText(g, "They can press Accept on their screen", fontReg14, w * 0.5f, 412.0f, TEXT_SECONDARY);

            int secs = state.pendingInviteSecondsLeft();
            float frac = Math.max(0.0f, Math.min(1.0f, secs / 25.0f));
            g.setColor(PILL_LIGHT);
            g.fill(new RoundRectangle2D.Float(96, 442, 320, 10, 10, 10));
            g.setColor(IOS_BLUE);
            g.fill(new RoundRectangle2D.Float(96, 442, Math.max(10.0f, 320.0f * frac), 10, 10, 10));
            drawCenteredText(g, secs + "s remaining", fontBold14, w * 0.5f, 478.0f, TEXT_SECONDARY);

            boolean cancelHover = inRect(mx, my, CANCEL_INVITE_X, CANCEL_INVITE_Y, CANCEL_INVITE_W, CANCEL_INVITE_H);
            g.setColor(cancelHover ? new Color(0xC9, 0x2A, 0x26) : RED_DANGER);
            g.fill(new RoundRectangle2D.Float(CANCEL_INVITE_X, CANCEL_INVITE_Y, CANCEL_INVITE_W, CANCEL_INVITE_H, 23, 23));
            if (iconCancelWhite != null) {
                g.drawImage(iconCancelWhite, CANCEL_INVITE_X + 54, CANCEL_INVITE_Y + 13, null);
            }
            drawLeftText(g, "Cancel Invite", fontBold15, CANCEL_INVITE_X + 82.0f, CANCEL_INVITE_Y + 28.5f, Color.WHITE);
            return;
        }

        List<TicTacToeState.OnlineFriend> friends = state.onlineFriends;
        if (friends == null || friends.isEmpty()) {
            drawCard(g, 36, 224, 440, 264, 26);
            g.setColor(new Color(0xEA, 0xF3, 0xFF));
            g.fill(new Ellipse2D.Float((w - 76) * 0.5f, 262, 76, 76));
            if (iconPersonBlue != null) {
                g.drawImage(iconPersonBlue, (w - 34) / 2, 283, null);
            }
            drawCenteredText(g, "No Friends Online", fontBold20, w * 0.5f, 376.0f, TEXT_PRIMARY);
            drawCenteredText(g, "When accepted friends come online,", fontReg14, w * 0.5f, 408.0f, TEXT_SECONDARY);
            drawCenteredText(g, "you can invite them right here.", fontReg14, w * 0.5f, 430.0f, TEXT_SECONDARY);
        } else {
            Shape oldClip = g.getClip();
            g.setClip(0, FRIEND_LIST_TOP, w, FRIEND_LIST_BOTTOM - FRIEND_LIST_TOP);
            for (int i = 0; i < friends.size(); i++) {
                TicTacToeState.OnlineFriend friend = friends.get(i);
                int rowY = Math.round(FRIEND_LIST_TOP + i * FRIEND_ROW_H - state.friendListScroll);
                if (rowY + FRIEND_ROW_H < FRIEND_LIST_TOP || rowY > FRIEND_LIST_BOTTOM) {
                    continue;
                }
                int cardY = rowY + 4;
                int cardH = FRIEND_ROW_H - 10;
                drawCard(g, 24, cardY, w - 48, cardH, 18);

                int avX = 40;
                int avY = cardY + (cardH - 44) / 2;
                drawPlayerAvatar(g, friend.username(), avX, avY, 44, IOS_BLUE);
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(avX + 31, avY + 31, 15, 15));
                g.setColor(GREEN_OK);
                g.fill(new Ellipse2D.Float(avX + 33, avY + 33, 11, 11));

                String name = ellipsize(friend.username(), g.getFontMetrics(fontBold17), 240.0f);
                drawLeftText(g, name, fontBold17, 98.0f, cardY + 30.0f, TEXT_PRIMARY);
                drawLeftText(g, "Online now", fontReg13, 98.0f, cardY + 50.0f, GREEN_OK);

                int btnY = cardY + (cardH - INVITE_BTN_H) / 2;
                boolean hover = mx >= INVITE_BTN_X && mx <= INVITE_BTN_X + INVITE_BTN_W
                        && my >= Math.max(FRIEND_LIST_TOP, btnY) && my <= Math.min(FRIEND_LIST_BOTTOM, btnY + INVITE_BTN_H);
                g.setColor(hover ? new Color(0x00, 0x6A, 0xDC) : IOS_BLUE);
                g.fill(new RoundRectangle2D.Float(INVITE_BTN_X, btnY, INVITE_BTN_W, INVITE_BTN_H, INVITE_BTN_H, INVITE_BTN_H));
                drawCenteredText(g, "Invite", fontBold14, INVITE_BTN_X + INVITE_BTN_W * 0.5f, btnY + 22.0f, Color.WHITE);
            }
            g.setClip(oldClip);
        }

        if (state.statusBannerTimer > 0.0f && state.statusBanner != null && !state.statusBanner.isEmpty()) {
            drawToastPill(g, w * 0.5f, 780.0f, state.statusBanner);
        }
    }

    private void renderPlaying(Graphics2D g, int w, float mx, float my, TicTacToeState state, float animTime) {
        drawBackButton(g, mx, my);

        String modeText = state.vsFriend ? "Online Match" : ("Bot · " + state.difficulty.label());
        g.setFont(fontBold14);
        int mw = g.getFontMetrics().stringWidth(modeText) + 28;
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float((w - mw) * 0.5f, 71, mw, 32, 32, 32));
        g.setColor(CARD_BORDER);
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Float((w - mw) * 0.5f, 71, mw, 32, 32, 32));
        drawCenteredText(g, modeText, fontBold14, w * 0.5f, 92.0f, TEXT_PRIMARY);

        String xName = state.localMark == TicTacToeBot.X ? state.playerUsername : state.opponentUsername;
        String oName = state.localMark == TicTacToeBot.O ? state.playerUsername : state.opponentUsername;
        boolean xIsBot = !state.vsFriend && state.localMark != TicTacToeBot.X;
        boolean oIsBot = !state.vsFriend && state.localMark != TicTacToeBot.O;
        boolean xActive = state.winner == 0 && !state.peerLeft && state.currentTurn == TicTacToeBot.X;
        boolean oActive = state.winner == 0 && !state.peerLeft && state.currentTurn == TicTacToeBot.O;

        drawPlayerBadgeCard(g, 24, 122, 224, 86, xName, "X", X_COLOR, xActive, xIsBot, state.localMark == TicTacToeBot.X);
        drawPlayerBadgeCard(g, 264, 122, 224, 86, oName, "O", O_COLOR, oActive, oIsBot, state.localMark == TicTacToeBot.O);

        renderStatusPill(g, w, state, animTime);

        g.setColor(new Color(16, 24, 48, 20));
        g.fill(new RoundRectangle2D.Float(BOARD_X - 2, BOARD_Y + 6, BOARD_SIZE + 4, BOARD_SIZE + 4, 30, 30));
        g.setColor(CARD_WHITE);
        g.fill(new RoundRectangle2D.Float(BOARD_X, BOARD_Y, BOARD_SIZE, BOARD_SIZE, 28, 28));
        g.setColor(CARD_BORDER);
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new RoundRectangle2D.Float(BOARD_X, BOARD_Y, BOARD_SIZE, BOARD_SIZE, 28, 28));

        int pad = 12;
        int gap = 10;
        int tileSize = (BOARD_SIZE - pad * 2 - gap * 2) / 3;
        boolean localTurn = state.isLocalTurn();

        for (int i = 0; i < 9; i++) {
            int col = i % 3;
            int row = i / 3;
            int tx = BOARD_X + pad + col * (tileSize + gap);
            int ty = BOARD_Y + pad + row * (tileSize + gap);
            boolean isWinCell = isInWinLine(state.winLine, i);
            boolean hovered = localTurn && state.board[i] == TicTacToeBot.EMPTY
                    && mx >= tx && mx <= tx + tileSize && my >= ty && my <= ty + tileSize;

            Color tileBg;
            if (isWinCell) {
                tileBg = state.winner == TicTacToeBot.X ? new Color(0xE3, 0xF2, 0xFF) : new Color(0xFF, 0xE8, 0xEC);
            } else if (hovered) {
                tileBg = state.localMark == TicTacToeBot.X ? new Color(0xEC, 0xF5, 0xFF) : new Color(0xFF, 0xF0, 0xF3);
            } else {
                tileBg = new Color(0xF6, 0xF7, 0xFB);
            }
            g.setColor(tileBg);
            g.fill(new RoundRectangle2D.Float(tx, ty, tileSize, tileSize, 20, 20));

            if (isWinCell) {
                g.setColor(state.winner == TicTacToeBot.X ? new Color(0x0A, 0x84, 0xFF, 90) : new Color(0xFF, 0x4F, 0x6B, 90));
                g.setStroke(new BasicStroke(2.2f));
                g.draw(new RoundRectangle2D.Float(tx + 1, ty + 1, tileSize - 2, tileSize - 2, 20, 20));
            } else if (hovered) {
                g.setColor(state.localMark == TicTacToeBot.X ? new Color(0x0A, 0x84, 0xFF, 70) : new Color(0xFF, 0x4F, 0x6B, 70));
                g.setStroke(new BasicStroke(1.8f));
                g.draw(new RoundRectangle2D.Float(tx + 1, ty + 1, tileSize - 2, tileSize - 2, 20, 20));
            }

            float cx = tx + tileSize * 0.5f;
            float cy = ty + tileSize * 0.5f;
            int mark = state.board[i];
            if (mark != TicTacToeBot.EMPTY) {
                float scale = easeOutBack(state.cellAnim[i]);
                float r = tileSize * 0.27f * scale;
                if (mark == TicTacToeBot.X) {
                    drawMarkX(g, cx, cy, r, 13.0f * Math.max(0.5f, scale), X_COLOR);
                } else {
                    drawMarkO(g, cx, cy, r, 12.5f * Math.max(0.5f, scale), O_COLOR);
                }
            } else if (hovered) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.26f));
                float r = tileSize * 0.25f;
                if (state.localMark == TicTacToeBot.X) {
                    drawMarkX(g, cx, cy, r, 11.0f, X_COLOR);
                } else {
                    drawMarkO(g, cx, cy, r, 11.0f, O_COLOR);
                }
                g.setComposite(AlphaComposite.SrcOver);
            }
        }

        if (state.winLine != null && state.winLine.length == 3) {
            int first = state.winLine[0];
            int last = state.winLine[2];
            float x1 = BOARD_X + pad + (first % 3) * (tileSize + gap) + tileSize * 0.5f;
            float y1 = BOARD_Y + pad + (first / 3) * (tileSize + gap) + tileSize * 0.5f;
            float x2 = BOARD_X + pad + (last % 3) * (tileSize + gap) + tileSize * 0.5f;
            float y2 = BOARD_Y + pad + (last / 3) * (tileSize + gap) + tileSize * 0.5f;
            float t = Math.max(0.0f, Math.min(1.0f, state.winLineAnim));
            float ex = x1 + (x2 - x1) * t;
            float ey = y1 + (y2 - y1) * t;

            Color winCol = state.winner == TicTacToeBot.X ? X_COLOR : O_COLOR;
            g.setStroke(new BasicStroke(18.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(winCol.getRed(), winCol.getGreen(), winCol.getBlue(), 64));
            g.draw(new Line2D.Float(x1, y1, ex, ey));

            g.setStroke(new BasicStroke(8.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(winCol);
            g.draw(new Line2D.Float(x1, y1, ex, ey));
        }

        renderBottomPlayingControls(g, w, mx, my, state);
    }

    private void renderStatusPill(Graphics2D g, int w, TicTacToeState state, float animTime) {
        String text;
        Color bg;
        Color fg;
        boolean showTrophy = false;

        if (state.peerLeft) {
            text = state.opponentUsername + " left the match";
            bg = new Color(0xEC, 0xEE, 0xF4);
            fg = TEXT_SECONDARY;
        } else if (state.winner == TicTacToeBot.DRAW) {
            text = "It's a Draw!";
            bg = new Color(0xFE, 0xF3, 0xC7);
            fg = AMBER_DRAW;
        } else if (state.winner != 0) {
            if (state.winner == state.localMark) {
                text = "You Win!";
                bg = GREEN_OK;
                fg = Color.WHITE;
                showTrophy = true;
            } else {
                text = state.vsFriend ? (state.opponentUsername + " Wins") : "Bot Wins";
                bg = new Color(0xFF, 0xEB, 0xEE);
                fg = RED_DANGER;
            }
        } else if (state.currentTurn == state.localMark) {
            text = "Your Turn (" + (state.localMark == TicTacToeBot.X ? "X" : "O") + ")";
            bg = state.localMark == TicTacToeBot.X ? new Color(0xE6, 0xF2, 0xFF) : new Color(0xFF, 0xEB, 0xEF);
            fg = state.localMark == TicTacToeBot.X ? X_COLOR : O_COLOR;
        } else if (!state.vsFriend) {
            int dots = ((int) (animTime * 4.0f)) % 4;
            text = "Bot thinking" + ".".repeat(dots);
            bg = PILL_LIGHT;
            fg = TEXT_SECONDARY;
        } else {
            text = state.opponentUsername + "'s Turn";
            bg = PILL_LIGHT;
            fg = TEXT_SECONDARY;
        }

        g.setFont(fontBold15);
        int textW = g.getFontMetrics().stringWidth(text);
        int extra = showTrophy ? 24 : 0;
        int pillW = Math.min(430, textW + extra + 34);
        int pillX = (w - pillW) / 2;
        int pillY = 224;
        int pillH = 38;

        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, pillH, pillH));
        if (showTrophy && iconTrophyWhite != null) {
            int startX = pillX + (pillW - (textW + 24)) / 2;
            g.drawImage(iconTrophyWhite, startX, pillY + 10, null);
            drawLeftText(g, text, fontBold15, startX + 24.0f, pillY + 24.5f, fg);
        } else {
            drawCenteredText(g, ellipsize(text, g.getFontMetrics(fontBold15), pillW - 22), fontBold15, w * 0.5f, pillY + 24.5f, fg);
        }
    }

    private void renderBottomPlayingControls(Graphics2D g, int w, float mx, float my, TicTacToeState state) {
        if (state.peerLeft) {
            boolean hover = inRect(mx, my, REMATCH_X, REMATCH_Y, REMATCH_FULL_W, REMATCH_H);
            g.setColor(hover ? new Color(0x00, 0x6A, 0xDC) : IOS_BLUE);
            g.fill(new RoundRectangle2D.Float(REMATCH_X, REMATCH_Y, REMATCH_FULL_W, REMATCH_H, 18, 18));
            drawCenteredText(g, "Back to Menu", fontBold17, REMATCH_X + REMATCH_FULL_W * 0.5f, REMATCH_Y + 33.5f, Color.WHITE);
            return;
        }

        if (state.winner == 0) {
            String hint = state.isLocalTurn()
                    ? "Tap any empty square to place your mark"
                    : (state.vsFriend ? ("Waiting for " + state.opponentUsername + " to move...") : "Bot is choosing its next move...");
            drawCenteredText(g, hint, fontReg14, w * 0.5f, 766.0f, TEXT_SECONDARY);
            return;
        }

        if (state.vsFriend && state.rematchRequestedByPeer && !state.rematchRequestedByMe) {
            drawCenteredText(g, state.opponentUsername + " wants a rematch!", fontBold14, w * 0.5f, 724.0f, GREEN_OK);
        }

        boolean rematchHover = inRect(mx, my, REMATCH_X, REMATCH_Y, REMATCH_W, REMATCH_H);
        String rematchLabel;
        Color rematchBg;
        BufferedImage rematchIcon;
        if (!state.vsFriend) {
            rematchLabel = "Play Again";
            rematchBg = rematchHover ? new Color(0x00, 0x6A, 0xDC) : IOS_BLUE;
            rematchIcon = iconReplayWhite;
        } else if (state.rematchRequestedByMe && !state.rematchRequestedByPeer) {
            rematchLabel = "Waiting for Friend...";
            rematchBg = new Color(0x7B, 0xA8, 0xEB);
            rematchIcon = null;
        } else if (state.rematchRequestedByPeer) {
            rematchLabel = "Accept Rematch";
            rematchBg = rematchHover ? new Color(0x1D, 0x8A, 0x3D) : GREEN_OK;
            rematchIcon = iconCheckWhite;
        } else {
            rematchLabel = "Rematch";
            rematchBg = rematchHover ? new Color(0x00, 0x6A, 0xDC) : IOS_BLUE;
            rematchIcon = iconReplayWhite;
        }

        g.setColor(rematchBg);
        g.fill(new RoundRectangle2D.Float(REMATCH_X, REMATCH_Y, REMATCH_W, REMATCH_H, 18, 18));
        g.setFont(fontBold17);
        int lw = g.getFontMetrics().stringWidth(rematchLabel);
        if (rematchIcon != null) {
            int sx = REMATCH_X + (REMATCH_W - (lw + 26)) / 2;
            g.drawImage(rematchIcon, sx, REMATCH_Y + 17, null);
            drawLeftText(g, rematchLabel, fontBold17, sx + 26.0f, REMATCH_Y + 33.5f, Color.WHITE);
        } else {
            drawCenteredText(g, rematchLabel, fontBold17, REMATCH_X + REMATCH_W * 0.5f, REMATCH_Y + 33.5f, Color.WHITE);
        }

        boolean menuHover = inRect(mx, my, MENU_BTN_X, MENU_BTN_Y, MENU_BTN_W, MENU_BTN_H);
        g.setColor(menuHover ? new Color(0xE0, 0xE4, 0xEE) : PILL_LIGHT);
        g.fill(new RoundRectangle2D.Float(MENU_BTN_X, MENU_BTN_Y, MENU_BTN_W, MENU_BTN_H, 18, 18));
        drawCenteredText(g, "Menu", fontBold17, MENU_BTN_X + MENU_BTN_W * 0.5f, MENU_BTN_Y + 33.5f, TEXT_PRIMARY);
    }

    private void drawPlayerBadgeCard(
            Graphics2D g,
            int x,
            int y,
            int w,
            int h,
            String name,
            String symbol,
            Color accent,
            boolean active,
            boolean isBot,
            boolean isYou
    ) {
        g.setColor(new Color(0, 0, 0, 12));
        g.fill(new RoundRectangle2D.Float(x, y + 3, w, h, 20, 20));
        g.setColor(active ? blend(Color.WHITE, accent, 0.08f) : Color.WHITE);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 20, 20));
        g.setColor(active ? accent : CARD_BORDER);
        g.setStroke(new BasicStroke(active ? 2.4f : 1.2f));
        g.draw(new RoundRectangle2D.Float(x, y, w, h, 20, 20));

        int avX = x + 12;
        int avY = y + (h - 44) / 2;
        if (isBot) {
            g.setColor(IOS_INDIGO);
            g.fill(new RoundRectangle2D.Float(avX, avY, 44, 44, 14, 14));
            if (iconBotWhite != null) {
                g.drawImage(iconBotWhite, avX + 11, avY + 11, null);
            }
        } else {
            drawPlayerAvatar(g, name, avX, avY, 44, accent);
        }

        int markBgX = x + w - 34;
        int markBgY = y + 12;
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 26));
        g.fill(new RoundRectangle2D.Float(markBgX, markBgY, 24, 24, 8, 8));
        drawCenteredText(g, symbol, fontBold14, markBgX + 12.0f, markBgY + 17.0f, accent);

        String displayName = ellipsize(name, g.getFontMetrics(fontBold15), w - 102);
        drawLeftText(g, displayName, fontBold15, x + 66.0f, y + 38.0f, TEXT_PRIMARY);
        drawLeftText(g, isYou ? "You" : (isBot ? "AI Bot" : "Friend"), fontReg13, x + 66.0f, y + 58.0f, active ? accent : TEXT_SECONDARY);
    }

    private void drawPlayerAvatar(Graphics2D g, String username, int x, int y, int size, Color fallbackBg) {
        BufferedImage avatar = null;
        try {
            PlayerAvatarCache cache = StrenthphoneClient.avatars();
            if (cache != null && username != null && !username.isBlank()) {
                avatar = cache.getSmallAvatar(username);
            }
        } catch (Throwable ignored) {
        }
        Shape oldClip = g.getClip();
        RoundRectangle2D.Float rr = new RoundRectangle2D.Float(x, y, size, size, size * 0.32f, size * 0.32f);
        g.setClip(rr);
        if (avatar != null) {
            g.drawImage(avatar, x, y, size, size, null);
        } else {
            g.setColor(fallbackBg);
            g.fill(rr);
            String initial = (username != null && !username.isBlank()) ? username.substring(0, 1).toUpperCase() : "?";
            drawCenteredText(g, initial, fontBold20, x + size * 0.5f, y + size * 0.65f, Color.WHITE);
        }
        g.setClip(oldClip);
    }

    private void drawBackButton(Graphics2D g, float mx, float my) {
        boolean hover = distSq(mx, my, BACK_X + BACK_SIZE * 0.5f, BACK_Y + BACK_SIZE * 0.5f) <= 23 * 23;
        g.setColor(hover ? new Color(0xE2, 0xE5, 0xEE) : Color.WHITE);
        g.fill(new Ellipse2D.Float(BACK_X, BACK_Y, BACK_SIZE, BACK_SIZE));
        g.setColor(CARD_BORDER);
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new Ellipse2D.Float(BACK_X, BACK_Y, BACK_SIZE, BACK_SIZE));
        if (iconBackDark != null) {
            g.drawImage(iconBackDark, BACK_X + 10, BACK_Y + 11, null);
        }
    }

    private void drawStatColumn(Graphics2D g, float cx, float numY, String value, String label, Color valueColor) {
        drawCenteredText(g, value, fontBold28, cx, numY, valueColor);
        drawCenteredText(g, label, fontBold12, cx, numY + 24.0f, TEXT_SECONDARY);
    }

    private void drawToastPill(Graphics2D g, float cx, float cy, String message) {
        g.setFont(fontBold14);
        int tw = g.getFontMetrics().stringWidth(message);
        int pw = Math.min(440, tw + 36);
        int ph = 36;
        g.setColor(new Color(0x1C, 0x1E, 0x26, 232));
        g.fill(new RoundRectangle2D.Float(cx - pw * 0.5f, cy - ph * 0.5f, pw, ph, ph, ph));
        drawCenteredText(g, ellipsize(message, g.getFontMetrics(fontBold14), pw - 20), fontBold14, cx, cy + 5.0f, Color.WHITE);
    }

    private static void drawCard(Graphics2D g, int x, int y, int w, int h, int arc) {
        g.setColor(new Color(16, 24, 48, 14));
        g.fill(new RoundRectangle2D.Float(x, y + 4, w, h, arc, arc));
        g.setColor(CARD_WHITE);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, arc, arc));
        g.setColor(CARD_BORDER);
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Float(x, y, w, h, arc, arc));
    }

    private static void drawMarkX(Graphics2D g, float cx, float cy, float r, float stroke, Color color) {
        g.setColor(color);
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(cx - r, cy - r, cx + r, cy + r));
        g.draw(new Line2D.Float(cx + r, cy - r, cx - r, cy + r));
    }

    private static void drawMarkO(Graphics2D g, float cx, float cy, float r, float stroke, Color color) {
        g.setColor(color);
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2.0f, r * 2.0f));
    }

    private static void drawDarkHomeBar(Graphics2D g, boolean dragging) {
        int barW = 148;
        int barH = 6;
        int bx = (PhoneScreenCanvas.WIDTH - barW) / 2;
        int by = PhoneScreenCanvas.HEIGHT - 20;
        g.setColor(dragging ? new Color(17, 19, 24, 210) : new Color(17, 19, 24, 120));
        g.fill(new RoundRectangle2D.Float(bx, by, barW, barH, barH, barH));
    }

    private static Color difficultyColor(TicTacToeBot.Difficulty diff) {
        return switch (diff) {
            case EASY -> GREEN_OK;
            case MEDIUM -> AMBER_DRAW;
            case HARD -> RED_DANGER;
        };
    }

    private static boolean isInWinLine(int[] winLine, int cell) {
        if (winLine == null) {
            return false;
        }
        return winLine[0] == cell || winLine[1] == cell || winLine[2] == cell;
    }

    private static float easeOutBack(float t) {
        float x = Math.max(0.0f, Math.min(1.0f, t));
        float c1 = 1.70158f;
        float c3 = c1 + 1.0f;
        float u = x - 1.0f;
        return 1.0f + c3 * u * u * u + c1 * u * u;
    }

    private static Color blend(Color a, Color b, float t) {
        int r = Math.round(a.getRed() + (b.getRed() - a.getRed()) * t);
        int gr = Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t);
        int bl = Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t);
        return new Color(Math.max(0, Math.min(255, r)), Math.max(0, Math.min(255, gr)), Math.max(0, Math.min(255, bl)));
    }

    private static boolean inRect(float mx, float my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static void drawLeftText(Graphics2D g, String text, Font font, float x, float y, Color color) {
        if (text == null) {
            return;
        }
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    private static void drawCenteredText(Graphics2D g, String text, Font font, float cx, float y, Color color) {
        if (text == null) {
            return;
        }
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, cx - fm.stringWidth(text) * 0.5f, y);
    }

    private static String ellipsize(String text, FontMetrics fm, float maxW) {
        if (text == null) {
            return "";
        }
        if (fm.stringWidth(text) <= maxW || maxW < 20.0f) {
            return text;
        }
        String s = text;
        while (s.length() > 1 && fm.stringWidth(s + "...") > maxW) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "...";
    }

    private static BufferedImage loadUiIcon(String name) {
        return loadResourceImage("/assets/strenthphone/textures/ui/phone/" + name + ".png");
    }

    private static BufferedImage loadResourceImage(String path) {
        try (InputStream is = TicTacToeRenderer.class.getResourceAsStream(path)) {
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
        g.setComposite(AlphaComposite.SrcIn);
        g.setColor(tint);
        g.fillRect(0, 0, w, h);
        g.dispose();
        return dst;
    }
}
