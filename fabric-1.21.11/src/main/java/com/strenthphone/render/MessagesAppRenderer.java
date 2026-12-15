package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.VoiceAudioEngine;
import com.strenthphone.phone.MessagesAppState;
import com.strenthphone.phone.MessagesDataStore;
import com.strenthphone.phone.PhoneDataStore;
import com.strenthphone.phone.PhotoLibraryStore;
import com.strenthphone.phone.PlayerAvatarCache;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public final class MessagesAppRenderer {
    public static final int EDIT_X = 20;
    public static final int EDIT_Y = 58;
    public static final int EDIT_W = 74;
    public static final int EDIT_H = 36;

    public static final int NEW_GROUP_X = 400;
    public static final int NEW_GROUP_Y = 56;
    public static final int NEW_GROUP_SIZE = 42;

    public static final int COMPOSE_X = 450;
    public static final int COMPOSE_Y = 56;
    public static final int COMPOSE_SIZE = 42;

    public static final int GROUP_NAME_X = 24;
    public static final int GROUP_NAME_Y = 114;
    public static final int GROUP_NAME_W = 464;
    public static final int GROUP_NAME_H = 44;
    public static final int NEW_GROUP_LIST_TOP = 198;
    public static final int NEW_GROUP_ROW_H = 68;

    public static final int GROUP_INFO_CALL_Y = 236;
    public static final int GROUP_INFO_CALL_H = 74;
    public static final int GROUP_INFO_AUDIO_X = 28;
    public static final int GROUP_INFO_VIDEO_X = 264;
    public static final int GROUP_INFO_BTN_W = 220;
    public static final int GROUP_INFO_LIST_TOP = 328;

    public static final int SEARCH_X = 24;
    public static final int SEARCH_Y = 144;
    public static final int SEARCH_W = 464;
    public static final int SEARCH_H = 40;

    public static final int INBOX_LIST_TOP = 198;
    public static final int INBOX_ROW_H = 82;

    public static final int COMPOSE_LIST_TOP = 152;
    public static final int COMPOSE_ROW_H = 70;

    public static final int CHAT_TOP = 144;
    public static final int CHAT_BOTTOM = 772;
    public static final int EMOJI_DRAWER_TOP = 518;
    public static final int EMOJI_SEARCH_X = 16;
    public static final int EMOJI_SEARCH_Y = 528;
    public static final int EMOJI_SEARCH_W = 480;
    public static final int EMOJI_SEARCH_H = 34;
    public static final int EMOJI_TAB_Y = 568;
    public static final int EMOJI_TAB_H = 36;
    public static final int EMOJI_GRID_TOP = 610;
    public static final int EMOJI_GRID_BOTTOM = 836;
    public static final int EMOJI_COLS = 7;
    public static final int EMOJI_CELL = 64;
    public static final int EMOJI_GRID_X = 32;

    public static final int CHAT_BACK_X = 12;
    public static final int CHAT_BACK_Y = 58;
    public static final int CHAT_BACK_W = 96;
    public static final int CHAT_BACK_H = 52;
    public static final int CHAT_VIDEO_CX = 418;
    public static final int CHAT_PHONE_CX = 468;
    public static final int CHAT_CALL_CY = 84;

    public static final int PLUS_CX = 33;
    public static final int EMOJI_BTN_CX = 75;
    public static final int INPUT_X = 102;
    public static final int INPUT_W = 392;
    public static final int INPUT_H = 42;
    public static final int SEND_CX = 473;

    public static final int PICKER_BACK_X = 22;
    public static final int PICKER_BACK_Y = 64;
    public static final int PICKER_GRID_TOP = 148;
    public static final int PICKER_TILE = 168;
    public static final int PICKER_GAP = 4;

    private static final Color IOS_BLUE = new Color(0x00, 0x7A, 0xFF);
    private static final Color IOS_GREEN = new Color(0x34, 0xC7, 0x59);
    private static final Color BUBBLE_IN = new Color(0xE9, 0xE9, 0xEB);
    private static final Color HEADER_BG = new Color(0xF9, 0xF9, 0xFB);
    private static final Color DRAWER_BG = new Color(0xF2, 0xF2, 0xF7);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x8E, 0x8E, 0x93);
    private static final Color DIVIDER = new Color(0xE5, 0xE5, 0xEA);
    private static final Color SEARCH_BG = new Color(0xEE, 0xEE, 0xF3);

    public record PhotoBubbleHitbox(float x, float y, float w, float h, String fileName, String sender) {}

    public record VoiceBubbleHitbox(float x, float y, float w, float h, String msgId, String fileName, long durationMs) {}

    private final Font fontBold13;
    private final Font fontReg14;
    private final Font fontReg16;
    private final Font fontBold16;
    private final Font fontReg17;
    private final Font fontBold18;
    private final Font fontBold22;
    private final Font fontBold32;

    private final BufferedImage iconComposeBlue;
    private final BufferedImage iconPlusBlue;
    private final BufferedImage iconCheckBlue;
    private final BufferedImage iconPersonPlusBlue;
    private final BufferedImage iconSearchGrey;
    private final BufferedImage iconClearGrey;
    private final BufferedImage iconChevronRight;
    private final BufferedImage iconMinusRed;
    private final BufferedImage iconBackBlue;
    private final BufferedImage iconBackDark;
    private final BufferedImage iconBackWhite;
    private final BufferedImage iconVideoBlue;
    private final BufferedImage iconPhoneBlue;
    private final BufferedImage iconPlusDark;
    private final BufferedImage iconSmileyDark;
    private final BufferedImage iconSmileyBlue;
    private final BufferedImage iconArrowUpWhite;
    private final BufferedImage iconArrowUpMuted;
    private final BufferedImage iconPhotoStackGrey;
    private final BufferedImage iconMicBlue;
    private final BufferedImage iconMicWhite;
    private final BufferedImage iconTrashRed;

    private final List<PhotoBubbleHitbox> photoHitboxes = new ArrayList<>();
    private final List<VoiceBubbleHitbox> voiceHitboxes = new ArrayList<>();

    public MessagesAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold13 = boldBase.deriveFont(13.0f);
        this.fontReg14 = regularBase.deriveFont(14.0f);
        this.fontReg16 = regularBase.deriveFont(16.0f);
        this.fontBold16 = boldBase.deriveFont(16.0f);
        this.fontReg17 = regularBase.deriveFont(17.5f);
        this.fontBold18 = boldBase.deriveFont(18.5f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold32 = boldBase.deriveFont(32.0f);

        this.iconComposeBlue = tinted(loadIcon("square_pencil"), 24, 24, IOS_BLUE);
        this.iconPlusBlue = tinted(loadIcon("plus"), 22, 22, IOS_BLUE);
        this.iconCheckBlue = tinted(loadIcon("checkmark_circle"), 24, 24, IOS_BLUE);
        this.iconPersonPlusBlue = tinted(loadIcon("person_plus"), 20, 20, IOS_BLUE);
        this.iconSearchGrey = tinted(loadIcon("search"), 19, 19, TEXT_SECONDARY);
        this.iconClearGrey = tinted(loadIcon("xmark_circle_fill"), 20, 20, TEXT_SECONDARY);
        this.iconChevronRight = tinted(loadIcon("chevron_right"), 14, 14, new Color(0xC7, 0xC7, 0xCC));
        this.iconMinusRed = tinted(loadIcon("minus_circle_fill"), 24, 24, new Color(0xFF, 0x3B, 0x30));
        this.iconBackBlue = tinted(loadIcon("chevron_left"), 22, 22, IOS_BLUE);
        this.iconBackDark = tinted(loadIcon("chevron_left"), 20, 20, TEXT_PRIMARY);
        this.iconBackWhite = tinted(loadIcon("chevron_left"), 20, 20, Color.WHITE);
        this.iconVideoBlue = tinted(loadIcon("video_fill"), 25, 25, IOS_BLUE);
        this.iconPhoneBlue = tinted(loadIcon("phone_fill"), 21, 21, IOS_BLUE);
        this.iconPlusDark = tinted(loadIcon("plus"), 18, 18, new Color(0x48, 0x48, 0x4A));
        BufferedImage rawSmiley = loadIcon("smiley");
        this.iconSmileyDark = tinted(rawSmiley, 20, 20, new Color(0x48, 0x48, 0x4A));
        this.iconSmileyBlue = tinted(rawSmiley, 20, 20, IOS_BLUE);
        BufferedImage rawArrow = loadIcon("arrow_up");
        this.iconArrowUpWhite = tinted(rawArrow, 18, 18, Color.WHITE);
        this.iconArrowUpMuted = tinted(rawArrow, 18, 18, new Color(0xAE, 0xAE, 0xB2));
        this.iconPhotoStackGrey = tinted(loadIcon("photo_stack"), 60, 60, new Color(0xC2, 0xC4, 0xCC));
        BufferedImage rawMic = loadIcon("mic_fill");
        this.iconMicBlue = tinted(rawMic, 18, 18, IOS_BLUE);
        this.iconMicWhite = tinted(rawMic, 18, 18, Color.WHITE);
        this.iconTrashRed = tinted(loadIcon("trash"), 18, 18, new Color(0xFF, 0x3B, 0x30));
    }

    public static int chatBottom(MessagesAppState state) {
        return state.emojiDrawerOpen ? (EMOJI_DRAWER_TOP - 66) : CHAT_BOTTOM;
    }

    public static int composeCenterY(MessagesAppState state) {
        return chatBottom(state) + 31;
    }

    public static int inputTopY(MessagesAppState state) {
        return chatBottom(state) + 10;
    }

    public List<PhotoBubbleHitbox> photoHitboxes() {
        return photoHitboxes;
    }

    public List<VoiceBubbleHitbox> voiceHitboxes() {
        return voiceHitboxes;
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        switch (state.view) {
            case COMPOSE_PICKER -> renderComposePicker(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            case NEW_GROUP -> renderNewGroup(g, mx, my, state, animTime, draggingHomeBar, statusBarDrawer);
            case CHAT -> renderChatView(g, mx, my, state, animTime, draggingHomeBar, statusBarDrawer);
            case GROUP_INFO -> renderGroupInfo(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            case PHOTO_PICKER -> renderPhotoPicker(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            case PHOTO_VIEWER -> renderPhotoViewer(g, mx, my, state, draggingHomeBar, statusBarDrawer);
            default -> renderInbox(g, mx, my, state, animTime, draggingHomeBar, statusBarDrawer);
        }
    }

    private void renderInbox(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        MessagesDataStore msgStore = StrenthphoneClient.messages();
        PhoneDataStore phoneStore = StrenthphoneClient.phoneData();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        TwemojiRegistry twemoji = TwemojiRegistry.get();

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        boolean editHover = mx >= EDIT_X && mx <= EDIT_X + EDIT_W && my >= EDIT_Y && my <= EDIT_Y + EDIT_H;
        drawLeftText(g, state.editMode ? "Done" : "Edit", fontReg17, EDIT_X + 2.0f, EDIT_Y + 24.0f, editHover ? new Color(0x00, 0x5A, 0xC8) : IOS_BLUE);

        boolean newGroupHover = distSq(mx, my, NEW_GROUP_X + 21, NEW_GROUP_Y + 21) <= 24 * 24;
        if (newGroupHover) {
            g.setColor(new Color(0xE8, 0xF2, 0xFF));
            g.fill(new Ellipse2D.Float(NEW_GROUP_X, NEW_GROUP_Y, NEW_GROUP_SIZE, NEW_GROUP_SIZE));
        }
        if (iconPlusBlue != null) {
            g.drawImage(iconPlusBlue, NEW_GROUP_X + 10, NEW_GROUP_Y + 10, null);
        }

        boolean compHover = distSq(mx, my, COMPOSE_X + 21, COMPOSE_Y + 21) <= 24 * 24;
        if (compHover) {
            g.setColor(new Color(0xE8, 0xF2, 0xFF));
            g.fill(new Ellipse2D.Float(COMPOSE_X, COMPOSE_Y, COMPOSE_SIZE, COMPOSE_SIZE));
        }
        if (iconComposeBlue != null) {
            g.drawImage(iconComposeBlue, COMPOSE_X + 9, COMPOSE_Y + 9, null);
        }

        drawLeftText(g, "Messages", fontBold32, 24.0f, 128.0f, TEXT_PRIMARY);

        g.setColor(SEARCH_BG);
        g.fill(new RoundRectangle2D.Float(SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H, 12, 12));
        if (state.searchFocused) {
            g.setColor(new Color(0x00, 0x7A, 0xFF, 110));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new RoundRectangle2D.Float(SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H, 12, 12));
        }
        if (iconSearchGrey != null) {
            g.drawImage(iconSearchGrey, SEARCH_X + 12, SEARCH_Y + 11, null);
        }
        if (state.searchQuery.isEmpty() && !state.searchFocused) {
            drawLeftText(g, "Search", fontReg16, SEARCH_X + 40, SEARCH_Y + 26.0f, TEXT_SECONDARY);
        } else {
            boolean cursorOn = state.searchFocused && ((int) (animTime * 2.0f) % 2 == 0);
            drawLeftText(g, state.searchQuery + (cursorOn ? "|" : ""), fontReg16, SEARCH_X + 40, SEARCH_Y + 26.0f, TEXT_PRIMARY);
        }
        if (!state.searchQuery.isEmpty() && iconClearGrey != null) {
            g.drawImage(iconClearGrey, SEARCH_X + SEARCH_W - 32, SEARCH_Y + 10, null);
        }

        List<MessagesDataStore.ConversationThread> threads = state.filteredThreads(msgStore);
        Shape oldClip = g.getClip();
        g.setClip(0, INBOX_LIST_TOP, w, h - INBOX_LIST_TOP - 36);

        if (threads.isEmpty()) {
            drawCenteredText(g, "No Messages", fontBold22, w * 0.5f, 410.0f, TEXT_PRIMARY);
            drawCenteredText(g, "Tap the compose button to message a friend", fontReg16, w * 0.5f, 444.0f, TEXT_SECONDARY);
        } else {
            for (int i = 0; i < threads.size(); i++) {
                MessagesDataStore.ConversationThread t = threads.get(i);
                int rowY = Math.round(INBOX_LIST_TOP + i * INBOX_ROW_H - state.inboxScroll);
                if (rowY + INBOX_ROW_H < INBOX_LIST_TOP || rowY > h - 36) {
                    continue;
                }
                boolean rowHover = mx >= 0 && mx <= w && my >= Math.max(INBOX_LIST_TOP, rowY) && my < Math.min(h - 36, rowY + INBOX_ROW_H);
                if (rowHover && !state.editMode) {
                    g.setColor(new Color(0xF6, 0xF7, 0xFA));
                    g.fillRect(0, rowY, w, INBOX_ROW_H);
                }

                int avatarX = state.editMode ? 54 : 30;
                int avatarY = rowY + 13;
                if (state.editMode && iconMinusRed != null) {
                    g.drawImage(iconMinusRed, 18, rowY + 29, null);
                } else if (t.unreadCount > 0) {
                    g.setColor(IOS_BLUE);
                    g.fill(new Ellipse2D.Float(11, rowY + 36, 10, 10));
                }

                boolean isGroup = t.isGroupThread();
                boolean online;
                if (isGroup) {
                    drawGroupAvatars(g, t.memberUsernames, avatarX, avatarY, 56, avatars);
                    online = anyGroupMemberOnline(t, phoneStore);
                } else {
                    BufferedImage head = avatars.getSmallAvatar(t.username);
                    if (head != null) {
                        g.drawImage(head, avatarX, avatarY, 56, 56, null);
                    }
                    PhoneDataStore.MutualContact contact = phoneStore.findContact(t.username);
                    online = contact != null && contact.online();
                }
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(avatarX + 41, avatarY + 41, 16, 16));
                g.setColor(online ? IOS_GREEN : new Color(0xAE, 0xAE, 0xB2));
                g.fill(new Ellipse2D.Float(avatarX + 43, avatarY + 43, 12, 12));

                int textX = avatarX + 70;
                drawLeftText(g, ellipsizeText(g, t.displayName(), fontBold18, w - textX - 110), fontBold18, textX, rowY + 35.0f, TEXT_PRIMARY);

                String timeTxt = t.lastTimeLabel();
                g.setFont(fontReg14);
                int timeW = g.getFontMetrics().stringWidth(timeTxt);
                g.setColor(TEXT_SECONDARY);
                g.drawString(timeTxt, w - 40 - timeW, rowY + 33.0f);
                if (iconChevronRight != null) {
                    g.drawImage(iconChevronRight, w - 30, rowY + 21, null);
                }

                twemoji.drawEllipsizedRichText(g, t.lastPreviewText(), fontReg16, textX, rowY + 61.0f, w - textX - 32, TEXT_SECONDARY, 18.0f);

                if (i + 1 < threads.size()) {
                    g.setColor(DIVIDER);
                    g.fillRect(textX, rowY + INBOX_ROW_H - 1, w - textX - 24, 1);
                }
            }
        }
        g.setClip(oldClip);
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderComposePicker(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneDataStore phoneStore = StrenthphoneClient.phoneData();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        drawCenteredText(g, "New Message", fontBold22, w * 0.5f, 92.0f, TEXT_PRIMARY);
        boolean cancelHover = mx >= w - 96 && mx <= w - 16 && my >= 62 && my <= 104;
        drawLeftText(g, "Cancel", fontReg17, w - 84.0f, 92.0f, cancelHover ? new Color(0x00, 0x5A, 0xC8) : IOS_BLUE);
        drawLeftText(g, "Mutual Friends", fontBold16, 24.0f, 136.0f, TEXT_SECONDARY);
        g.setColor(DIVIDER);
        g.fillRect(24, COMPOSE_LIST_TOP - 1, w - 48, 1);

        List<PhoneDataStore.MutualContact> friends = phoneStore.contacts();
        Shape oldClip = g.getClip();
        g.setClip(0, COMPOSE_LIST_TOP, w, h - COMPOSE_LIST_TOP - 36);
        if (friends.isEmpty()) {
            drawCenteredText(g, "No Mutual Friends Yet", fontBold18, w * 0.5f, 400.0f, TEXT_PRIMARY);
            drawCenteredText(g, "Add friends in Contacts or Share first", fontReg16, w * 0.5f, 434.0f, TEXT_SECONDARY);
        } else {
            for (int i = 0; i < friends.size(); i++) {
                PhoneDataStore.MutualContact c = friends.get(i);
                int rowY = Math.round(COMPOSE_LIST_TOP + i * COMPOSE_ROW_H - state.pickerScroll);
                if (rowY + COMPOSE_ROW_H < COMPOSE_LIST_TOP || rowY > h - 36) {
                    continue;
                }
                boolean hover = my >= Math.max(COMPOSE_LIST_TOP, rowY) && my < Math.min(h - 36, rowY + COMPOSE_ROW_H);
                if (hover) {
                    g.setColor(new Color(0xF6, 0xF7, 0xFA));
                    g.fillRect(0, rowY, w, COMPOSE_ROW_H);
                }
                BufferedImage head = avatars.getSmallAvatar(c.username());
                if (head != null) {
                    g.drawImage(head, 24, rowY + 11, 48, 48, null);
                }
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(58, rowY + 45, 15, 15));
                g.setColor(c.online() ? IOS_GREEN : new Color(0xAE, 0xAE, 0xB2));
                g.fill(new Ellipse2D.Float(60, rowY + 47, 11, 11));

                drawLeftText(g, c.username(), fontBold18, 86.0f, rowY + 34.0f, TEXT_PRIMARY);
                drawLeftText(g, c.note(), fontReg14, 86.0f, rowY + 55.0f, c.online() ? IOS_GREEN : TEXT_SECONDARY);
                if (i + 1 < friends.size()) {
                    g.setColor(DIVIDER);
                    g.fillRect(86, rowY + COMPOSE_ROW_H - 1, w - 110, 1);
                }
            }
        }
        g.setClip(oldClip);
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderChatView(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        MessagesDataStore msgStore = StrenthphoneClient.messages();
        PhoneDataStore phoneStore = StrenthphoneClient.phoneData();
        PhotoLibraryStore photoStore = StrenthphoneClient.photos();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        TwemojiRegistry twemoji = TwemojiRegistry.get();

        String peer = state.activePeer == null ? "Friend" : state.activePeer;
        MessagesDataStore.ConversationThread thread = msgStore.findThread(peer);
        boolean isGroup = thread != null && thread.isGroupThread();
        int cBottom = chatBottom(state);

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);

        photoHitboxes.clear();
        voiceHitboxes.clear();

        if (thread != null) {
            List<MessagesDataStore.MessageEntry> msgs = thread.messages;
            List<MeasuredBubble> measured = measureChatLayout(g, msgs, isGroup, twemoji);
            float totalH = measured.isEmpty() ? 0.0f : measured.get(measured.size() - 1).bottomY + 10.0f;
            state.measuredChatHeight = totalH;

            float visibleH = cBottom - CHAT_TOP - 28.0f;
            float maxScroll = Math.max(0.0f, totalH - visibleH);
            float scroll = Math.max(0.0f, Math.min(maxScroll, state.chatScroll));
            state.chatScroll = scroll;
            float baseY = totalH <= visibleH
                    ? (CHAT_TOP + 14.0f)
                    : (cBottom - 16.0f - totalH + scroll);

            Shape oldClip = g.getClip();
            g.setClip(0, CHAT_TOP, w, cBottom - CHAT_TOP);

            if (msgs.isEmpty()) {
                drawCenteredText(g, "No messages yet", fontBold18, w * 0.5f, CHAT_TOP + 120.0f, TEXT_SECONDARY);
                drawCenteredText(g, isGroup ? "Say hi to the group!" : "Say hi or tap + to send a screenshot", fontReg16, w * 0.5f, CHAT_TOP + 150.0f, new Color(0xAE, 0xAE, 0xB2));
            } else {
                FontMetrics fm = g.getFontMetrics(fontReg17);
                float inLeftX = isGroup ? 50.0f : 18.0f;
                for (MeasuredBubble mb : measured) {
                    float y = baseY + mb.y;
                    if (y + mb.h + 36 < CHAT_TOP || y - 36 > cBottom) {
                        continue;
                    }
                    if (mb.timeHeader != null) {
                        float hdrY = mb.senderHeader != null ? (y - 26.0f) : (y - 10.0f);
                        drawCenteredText(g, mb.timeHeader, fontReg14, w * 0.5f, hdrY, TEXT_SECONDARY);
                    }
                    MessagesDataStore.MessageEntry entry = mb.entry;
                    if (isGroup && mb.senderHeader != null && !entry.fromSelf) {
                        drawLeftText(g, mb.senderHeader, fontBold13, inLeftX + 6.0f, y - 6.0f, TEXT_SECONDARY);
                    }
                    if (isGroup && !entry.fromSelf && mb.drawTail && entry.senderUsername != null && !entry.senderUsername.isEmpty()) {
                        BufferedImage sHead = avatars.getSmallAvatar(entry.senderUsername);
                        if (sHead != null) {
                            Shape aClip = g.getClip();
                            g.setClip(new Ellipse2D.Float(14.0f, y + mb.h - 28.0f, 28.0f, 28.0f));
                            g.drawImage(sHead, 14, Math.round(y + mb.h - 28.0f), 28, 28, null);
                            g.setClip(aClip);
                        }
                    }
                    String senderDisp = entry.fromSelf ? "You"
                            : (isGroup && entry.senderUsername != null && !entry.senderUsername.isEmpty() ? entry.senderUsername : peer);
                    if (entry.hasPhoto()) {
                        float bx = entry.fromSelf ? (w - 18.0f - mb.w) : inLeftX;
                        PhotoLibraryStore.PhotoEntry photoEntry = photoStore.findByName(entry.photoFileName);
                        BufferedImage thumb = photoEntry != null ? photoStore.getGridThumbnail(photoEntry) : null;
                        Shape bClip = g.getClip();
                        g.setClip(new RoundRectangle2D.Float(bx, y, mb.w, mb.h, 22, 22));
                        if (thumb != null) {
                            g.drawImage(thumb, Math.round(bx), Math.round(y), Math.round(mb.w), Math.round(mb.h), null);
                        } else {
                            g.setColor(entry.fromSelf ? IOS_BLUE : BUBBLE_IN);
                            g.fillRect(Math.round(bx), Math.round(y), Math.round(mb.w), Math.round(mb.h));
                            drawCenteredText(g, "Photo", fontBold16, bx + mb.w * 0.5f, y + mb.h * 0.5f + 6.0f, entry.fromSelf ? Color.WHITE : TEXT_PRIMARY);
                        }
                        g.setClip(bClip);
                        g.setColor(new Color(0, 0, 0, 26));
                        g.setStroke(new BasicStroke(1.2f));
                        g.draw(new RoundRectangle2D.Float(bx, y, mb.w, mb.h, 22, 22));
                        photoHitboxes.add(new PhotoBubbleHitbox(bx, y, mb.w, mb.h, entry.photoFileName, senderDisp));
                    } else if (entry.hasVoice()) {
                        float bx = entry.fromSelf ? (w - 18.0f - mb.w) : inLeftX;
                        drawVoiceBubble(g, entry, bx, y, mb.w, mb.h, mb.drawTail);
                        voiceHitboxes.add(new VoiceBubbleHitbox(bx, y, mb.w, mb.h, entry.id, entry.voiceFileName, entry.voiceDurationMs));
                    } else if (mb.jumboSlugs != null && !mb.jumboSlugs.isEmpty()) {
                        float bx = entry.fromSelf ? (w - 18.0f - mb.w) : inLeftX;
                        for (int j = 0; j < mb.jumboSlugs.size(); j++) {
                            BufferedImage ej = twemoji.getEmojiImage(mb.jumboSlugs.get(j), 46);
                            if (ej != null) {
                                g.drawImage(ej, Math.round(bx + j * 52.0f), Math.round(y + 2.0f), 46, 46, null);
                            }
                        }
                    } else {
                        float bx = entry.fromSelf ? (w - 18.0f - mb.w) : inLeftX;
                        Color fill = entry.fromSelf ? IOS_BLUE : BUBBLE_IN;
                        Color fg = entry.fromSelf ? Color.WHITE : TEXT_PRIMARY;
                        g.setColor(fill);
                        g.fill(new RoundRectangle2D.Float(bx, y, mb.w, mb.h, 22, 22));
                        if (mb.drawTail) {
                            drawBubbleTail(g, bx, y, mb.w, mb.h, entry.fromSelf, fill);
                        }
                        float baseline = y + 11.0f + fm.getAscent();
                        for (List<TwemojiRegistry.Segment> line : mb.lines) {
                            twemoji.drawRichLine(g, line, fontReg17, bx + 15.0f, baseline, fg, 20.0f);
                            baseline += 22.0f;
                        }
                    }

                    if (mb.footerLabel != null && !mb.footerLabel.isEmpty()) {
                        g.setFont(fontReg14);
                        int lw = g.getFontMetrics().stringWidth(mb.footerLabel);
                        g.setColor(TEXT_SECONDARY);
                        g.drawString(mb.footerLabel, w - 22.0f - lw, y + mb.h + 18.0f);
                    }
                }
            }
            g.setClip(oldClip);
        }

        g.setColor(HEADER_BG);
        g.fillRect(0, 0, w, CHAT_TOP);
        g.setColor(DIVIDER);
        g.fillRect(0, CHAT_TOP - 1, w, 1);
        statusBarDrawer.draw(g, true, true);

        if (iconBackBlue != null) {
            g.drawImage(iconBackBlue, 14, 73, null);
        }
        int otherUnread = msgStore.otherUnreadCount(peer);
        if (otherUnread > 0) {
            g.setColor(IOS_BLUE);
            g.fill(new RoundRectangle2D.Float(40, 71, 28, 26, 26, 26));
            drawCenteredText(g, String.valueOf(Math.min(otherUnread, 99)), fontBold13, 54.0f, 89.0f, Color.WHITE);
        }

        PhoneDataStore.MutualContact contact = isGroup ? null : phoneStore.findContact(peer);
        boolean canMessage = isGroup || contact != null;
        if (isGroup) {
            drawGroupAvatars(g, thread.memberUsernames, (w - 50) / 2, 58, 50, avatars);
            boolean online = anyGroupMemberOnline(thread, phoneStore);
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Float(w * 0.5f + 13, 94, 15, 15));
            g.setColor(online ? IOS_GREEN : new Color(0xAE, 0xAE, 0xB2));
            g.fill(new Ellipse2D.Float(w * 0.5f + 15, 96, 11, 11));
            String headerTitle = ellipsizeText(g, thread.displayName(), fontReg14, 210) + " >";
            drawCenteredText(g, headerTitle, fontReg14, w * 0.5f, 129.0f, TEXT_PRIMARY);
        } else {
            BufferedImage head = avatars.getSmallAvatar(peer);
            if (head != null) {
                g.drawImage(head, (w - 50) / 2, 58, 50, 50, null);
            }
            boolean online = contact != null && contact.online();
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Float(w * 0.5f + 13, 94, 15, 15));
            g.setColor(online ? IOS_GREEN : new Color(0xAE, 0xAE, 0xB2));
            g.fill(new Ellipse2D.Float(w * 0.5f + 15, 96, 11, 11));
            drawCenteredText(g, contact == null ? peer : peer + " >", fontReg14, w * 0.5f, 129.0f, TEXT_PRIMARY);
        }

        if (!canMessage) {
            g.setColor(Color.WHITE);
            g.fillRect(0, cBottom, w, h - cBottom);
            g.setColor(DIVIDER);
            g.fillRect(0, cBottom, w, 1);
            drawCenteredText(g, "You can only message friends.", fontReg16, w * 0.5f, cBottom + 31, TEXT_SECONDARY);
            drawLightHomeBar(g, mx, my, draggingHomeBar);
            return;
        }

        boolean vidHover = distSq(mx, my, CHAT_VIDEO_CX, CHAT_CALL_CY) <= 22 * 22;
        if (vidHover) {
            g.setColor(new Color(0xE8, 0xF2, 0xFF));
            g.fill(new Ellipse2D.Float(CHAT_VIDEO_CX - 20, CHAT_CALL_CY - 20, 40, 40));
        }
        if (iconVideoBlue != null) {
            g.drawImage(iconVideoBlue, CHAT_VIDEO_CX - 12, CHAT_CALL_CY - 12, null);
        }

        boolean phHover = distSq(mx, my, CHAT_PHONE_CX, CHAT_CALL_CY) <= 22 * 22;
        if (phHover) {
            g.setColor(new Color(0xE8, 0xF2, 0xFF));
            g.fill(new Ellipse2D.Float(CHAT_PHONE_CX - 20, CHAT_CALL_CY - 20, 40, 40));
        }
        if (iconPhoneBlue != null) {
            g.drawImage(iconPhoneBlue, CHAT_PHONE_CX - 10, CHAT_CALL_CY - 10, null);
        }

        int barH = (state.emojiDrawerOpen ? EMOJI_DRAWER_TOP : h) - cBottom;
        g.setColor(Color.WHITE);
        g.fillRect(0, cBottom, w, barH);
        g.setColor(DIVIDER);
        g.fillRect(0, cBottom, w, 1);

        int cy = composeCenterY(state);
        int inputY = inputTopY(state);
        VoiceAudioEngine voice = StrenthphoneClient.voiceAudio();
        boolean recordingHere = voice != null && voice.isRecordingFor(peer);

        if (recordingHere) {
            boolean cancelHover = distSq(mx, my, PLUS_CX, cy) <= 19 * 19;
            g.setColor(cancelHover ? new Color(0xFF, 0xD6, 0xD4) : new Color(0xFF, 0xEB, 0xEA));
            g.fill(new Ellipse2D.Float(PLUS_CX - 17, cy - 17, 34, 34));
            if (iconTrashRed != null) {
                g.drawImage(iconTrashRed, PLUS_CX - 9, cy - 9, null);
            }

            int recX = 60;
            int recW = w - 76;
            g.setColor(new Color(0xFF, 0xF2, 0xF1));
            g.fill(new RoundRectangle2D.Float(recX, inputY, recW, INPUT_H, 42, 42));
            g.setColor(new Color(0xFF, 0x3B, 0x30, 140));
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new RoundRectangle2D.Float(recX, inputY, recW, INPUT_H, 42, 42));

            float pulse = 0.5f + 0.5f * (float) Math.sin(animTime * 6.0f);
            g.setColor(new Color(0xFF, 0x3B, 0x30, Math.round(130 + pulse * 125)));
            g.fill(new Ellipse2D.Float(recX + 14, cy - 6, 12, 12));

            long elapsedMs = voice.recordingElapsedMs();
            String timerTxt = VoiceAudioEngine.formatDuration(elapsedMs) + " / 1:00";
            drawLeftText(g, timerTxt, fontBold13, recX + 34, inputY + 26.0f, new Color(0xD9, 0x2B, 0x26));

            int[] peaks = voice.snapshotLivePeaks();
            int barsStart = recX + 124;
            int barsEnd = SEND_CX - 26;
            int barsCount = Math.min(peaks.length, Math.max(8, (barsEnd - barsStart) / 6));
            int startIdx = peaks.length - barsCount;
            g.setColor(new Color(0xFF, 0x3B, 0x30, 200));
            for (int i = 0; i < barsCount; i++) {
                int lvl = peaks[startIdx + i];
                float bh = Math.max(4.0f, (lvl / 100.0f) * 24.0f);
                g.fill(new RoundRectangle2D.Float(barsStart + i * 6.0f, cy - bh * 0.5f, 3.5f, bh, 3.5f, 3.5f));
            }

            boolean stopHover = distSq(mx, my, SEND_CX, cy) <= 19 * 19;
            g.setColor(stopHover ? new Color(0xD9, 0x2B, 0x26) : new Color(0xFF, 0x3B, 0x30));
            g.fill(new Ellipse2D.Float(SEND_CX - 16, cy - 16, 32, 32));
            if (iconArrowUpWhite != null) {
                g.drawImage(iconArrowUpWhite, SEND_CX - 9, cy - 9, null);
            }
        } else {
            boolean plusHover = distSq(mx, my, PLUS_CX, cy) <= 19 * 19;
            g.setColor(plusHover ? new Color(0xDC, 0xDC, 0xE2) : BUBBLE_IN);
            g.fill(new Ellipse2D.Float(PLUS_CX - 17, cy - 17, 34, 34));
            if (iconPlusDark != null) {
                g.drawImage(iconPlusDark, PLUS_CX - 9, cy - 9, null);
            }

            boolean emojiHover = distSq(mx, my, EMOJI_BTN_CX, cy) <= 19 * 19;
            g.setColor(state.emojiDrawerOpen ? new Color(0xE2, 0xEE, 0xFF) : (emojiHover ? new Color(0xDC, 0xDC, 0xE2) : BUBBLE_IN));
            g.fill(new Ellipse2D.Float(EMOJI_BTN_CX - 17, cy - 17, 34, 34));
            BufferedImage emojiBtnIcon = state.emojiDrawerOpen ? iconSmileyBlue : iconSmileyDark;
            if (emojiBtnIcon != null) {
                g.drawImage(emojiBtnIcon, EMOJI_BTN_CX - 10, cy - 10, null);
            }

            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Float(INPUT_X, inputY, INPUT_W, INPUT_H, 42, 42));
            g.setColor(state.inputFocused ? IOS_BLUE : new Color(0xD1, 0xD1, 0xD6));
            g.setStroke(new BasicStroke(state.inputFocused ? 1.6f : 1.2f));
            g.draw(new RoundRectangle2D.Float(INPUT_X, inputY, INPUT_W, INPUT_H, 42, 42));

            boolean canSend = !state.draftText.trim().isEmpty();
            Shape inputClip = g.getClip();
            g.setClip(INPUT_X + 14, inputY + 2, INPUT_W - 60, INPUT_H - 4);
            if (state.draftText.isEmpty()) {
                String ph = voice != null && voice.lastError() != null
                        ? voice.lastError()
                        : (state.inputFocused ? "Type a message..." : "Message");
                Color phColor = voice != null && voice.lastError() != null
                        ? new Color(0xFF, 0x3B, 0x30)
                        : new Color(0xAE, 0xAE, 0xB2);
                boolean cursorOn = state.inputFocused && ((int) (animTime * 2.0f) % 2 == 0);
                drawLeftText(g, (cursorOn ? "|" : "") + ph, fontReg17, INPUT_X + 16, inputY + 27.0f, phColor);
            } else {
                boolean cursorOn = state.inputFocused && ((int) (animTime * 2.0f) % 2 == 0);
                String full = state.draftText + (cursorOn ? "|" : "");
                g.setFont(fontReg17);
                FontMetrics fm = g.getFontMetrics();
                List<TwemojiRegistry.Segment> segs = twemoji.tokenize(full, fm, 20.0f);
                float tw = 0.0f;
                for (TwemojiRegistry.Segment seg : segs) {
                    tw += seg.width() + (seg.isEmoji() ? 1.5f : 0.0f);
                }
                int maxW = INPUT_W - 64;
                float tx = tw > maxW ? (INPUT_X + 16 - (tw - maxW)) : (INPUT_X + 16);
                twemoji.drawRichLine(g, segs, fontReg17, tx, inputY + 27.0f, TEXT_PRIMARY, 20.0f);
            }
            g.setClip(inputClip);

            if (canSend) {
                g.setColor(IOS_BLUE);
                g.fill(new Ellipse2D.Float(SEND_CX - 16, cy - 16, 32, 32));
                if (iconArrowUpWhite != null) {
                    g.drawImage(iconArrowUpWhite, SEND_CX - 9, cy - 9, null);
                }
            } else {
                boolean micHover = distSq(mx, my, SEND_CX, cy) <= 19 * 19;
                g.setColor(micHover ? IOS_BLUE : new Color(0xE8, 0xF2, 0xFF));
                g.fill(new Ellipse2D.Float(SEND_CX - 16, cy - 16, 32, 32));
                BufferedImage micIc = micHover ? iconMicWhite : iconMicBlue;
                if (micIc != null) {
                    g.drawImage(micIc, SEND_CX - 9, cy - 9, null);
                }
            }
        }

        if (state.emojiDrawerOpen) {
            renderEmojiDrawer(g, mx, my, state, msgStore, animTime, twemoji);
        }

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderEmojiDrawer(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
            MessagesDataStore msgStore,
            float animTime,
            TwemojiRegistry twemoji
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(DRAWER_BG);
        g.fillRect(0, EMOJI_DRAWER_TOP, w, h - EMOJI_DRAWER_TOP);
        g.setColor(DIVIDER);
        g.fillRect(0, EMOJI_DRAWER_TOP, w, 1);

        g.setColor(new Color(0xE3, 0xE4, 0xEC));
        g.fill(new RoundRectangle2D.Float(EMOJI_SEARCH_X, EMOJI_SEARCH_Y, EMOJI_SEARCH_W, EMOJI_SEARCH_H, 10, 10));
        if (state.emojiSearchFocused) {
            g.setColor(new Color(0x00, 0x7A, 0xFF, 110));
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new RoundRectangle2D.Float(EMOJI_SEARCH_X, EMOJI_SEARCH_Y, EMOJI_SEARCH_W, EMOJI_SEARCH_H, 10, 10));
        }
        if (iconSearchGrey != null) {
            g.drawImage(iconSearchGrey, EMOJI_SEARCH_X + 10, EMOJI_SEARCH_Y + 8, null);
        }
        if (state.emojiSearchQuery.isEmpty() && !state.emojiSearchFocused) {
            drawLeftText(g, "Search Emoji", fontReg14, EMOJI_SEARCH_X + 36, EMOJI_SEARCH_Y + 22.0f, TEXT_SECONDARY);
        } else {
            boolean cursorOn = state.emojiSearchFocused && ((int) (animTime * 2.0f) % 2 == 0);
            drawLeftText(g, state.emojiSearchQuery + (cursorOn ? "|" : ""), fontReg14, EMOJI_SEARCH_X + 36, EMOJI_SEARCH_Y + 22.0f, TEXT_PRIMARY);
        }
        if (!state.emojiSearchQuery.isEmpty() && iconClearGrey != null) {
            g.drawImage(iconClearGrey, EMOJI_SEARCH_X + EMOJI_SEARCH_W - 28, EMOJI_SEARCH_Y + 7, null);
        }

        TwemojiRegistry.Category[] cats = TwemojiRegistry.Category.values();
        float tabW = (float) (w - 32) / cats.length;
        for (int i = 0; i < cats.length; i++) {
            float tx = 16.0f + i * tabW;
            boolean activeTab = state.emojiSearchQuery.trim().isEmpty() && state.emojiCategory == cats[i];
            boolean tabHover = mx >= tx && mx < tx + tabW && my >= EMOJI_TAB_Y && my <= EMOJI_TAB_Y + EMOJI_TAB_H;
            if (activeTab || tabHover) {
                g.setColor(activeTab ? Color.WHITE : new Color(0xE8, 0xEA, 0xF2));
                g.fill(new RoundRectangle2D.Float(tx + 2, EMOJI_TAB_Y + 2, tabW - 4, EMOJI_TAB_H - 4, 10, 10));
            }
            BufferedImage catImg = twemoji.getEmojiImage(cats[i].iconSlug(), 22);
            if (catImg != null) {
                g.drawImage(catImg, Math.round(tx + (tabW - 22.0f) * 0.5f), EMOJI_TAB_Y + 7, 22, 22, null);
            }
        }
        g.setColor(DIVIDER);
        g.fillRect(16, EMOJI_GRID_TOP - 2, w - 32, 1);

        List<TwemojiRegistry.EmojiEntry> list = twemoji.entriesFor(state.emojiCategory, state.emojiSearchQuery, msgStore.recentEmojis());
        Shape oldClip = g.getClip();
        g.setClip(0, EMOJI_GRID_TOP, w, EMOJI_GRID_BOTTOM - EMOJI_GRID_TOP);
        if (list.isEmpty()) {
            drawCenteredText(g, "No Emojis Found", fontBold16, w * 0.5f, (EMOJI_GRID_TOP + EMOJI_GRID_BOTTOM) * 0.5f, TEXT_SECONDARY);
        } else {
            for (int i = 0; i < list.size(); i++) {
                int col = i % EMOJI_COLS;
                int row = i / EMOJI_COLS;
                int cx = EMOJI_GRID_X + col * EMOJI_CELL;
                int cy = Math.round(EMOJI_GRID_TOP + row * EMOJI_CELL - state.emojiScroll);
                if (cy + EMOJI_CELL < EMOJI_GRID_TOP || cy > EMOJI_GRID_BOTTOM) {
                    continue;
                }
                boolean hover = mx >= cx && mx < cx + EMOJI_CELL && my >= Math.max(EMOJI_GRID_TOP, cy) && my < Math.min(EMOJI_GRID_BOTTOM, cy + EMOJI_CELL);
                if (hover) {
                    g.setColor(new Color(0xDF, 0xE2, 0xEE));
                    g.fill(new RoundRectangle2D.Float(cx + 4, cy + 4, EMOJI_CELL - 8, EMOJI_CELL - 8, 12, 12));
                }
                BufferedImage img = twemoji.getEmojiImage(list.get(i).slug(), 36);
                if (img != null) {
                    g.drawImage(img, cx + (EMOJI_CELL - 36) / 2, cy + (EMOJI_CELL - 36) / 2, 36, 36, null);
                }
            }
        }
        g.setClip(oldClip);
    }

    private void renderPhotoPicker(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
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

        String peer = state.activePeer == null ? "Friend" : state.activePeer;
        MessagesDataStore.ConversationThread activeThread = StrenthphoneClient.messages().findThread(peer);
        String destName = activeThread != null ? activeThread.displayName() : peer;
        drawCenteredText(g, ellipsizeText(g, "Send to " + destName, fontBold22, 340), fontBold22, w * 0.5f, 94.0f, TEXT_PRIMARY);
        drawCenteredText(g, "Tap an in-game photo from Library", fontReg16, w * 0.5f, 128.0f, TEXT_SECONDARY);

        PhotoLibraryStore store = StrenthphoneClient.photos();
        List<PhotoLibraryStore.PhotoEntry> photos = store.photos();

        if (photos.isEmpty()) {
            if (iconPhotoStackGrey != null) {
                g.drawImage(iconPhotoStackGrey, (w - 60) / 2, 340, null);
            }
            drawCenteredText(g, "No Photos in Library", fontBold18, w * 0.5f, 440.0f, TEXT_PRIMARY);
            drawCenteredText(g, "Take a screenshot in Camera first", fontReg16, w * 0.5f, 472.0f, TEXT_SECONDARY);
            drawLightHomeBar(g, mx, my, draggingHomeBar);
            return;
        }

        Shape oldClip = g.getClip();
        g.setClip(0, PICKER_GRID_TOP, w, h - PICKER_GRID_TOP - 36);
        for (int i = 0; i < photos.size(); i++) {
            int col = i % 3;
            int row = i / 3;
            int tx = col * (PICKER_TILE + PICKER_GAP);
            int ty = Math.round(PICKER_GRID_TOP + row * (PICKER_TILE + PICKER_GAP) - state.pickerScroll);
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
                g.setColor(new Color(0x00, 0x7A, 0xFF, 64));
                g.fillRect(tx, ty, PICKER_TILE, PICKER_TILE);
            }
        }
        g.setClip(oldClip);
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderPhotoViewer(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, false);

        boolean backHover = distSq(mx, my, PICKER_BACK_X + 22, PICKER_BACK_Y + 22) <= 24 * 24;
        g.setColor(backHover ? new Color(56, 56, 66) : new Color(34, 34, 40));
        g.fill(new Ellipse2D.Float(PICKER_BACK_X, PICKER_BACK_Y, 44, 44));
        if (iconBackWhite != null) {
            g.drawImage(iconBackWhite, PICKER_BACK_X + 11, PICKER_BACK_Y + 12, null);
        }
        drawCenteredText(g, state.viewingPhotoSender == null ? "Photo" : state.viewingPhotoSender, fontBold18, w * 0.5f, 92.0f, Color.WHITE);

        PhotoLibraryStore store = StrenthphoneClient.photos();
        PhotoLibraryStore.PhotoEntry entry = store.findByName(state.viewingPhotoFile);
        BufferedImage full = entry != null ? store.getFullPreview(entry) : null;
        if (full != null) {
            int ix = (w - full.getWidth()) / 2;
            int iy = 132 + Math.max(0, (590 - full.getHeight()) / 2);
            g.drawImage(full, ix, iy, null);
        } else {
            drawCenteredText(g, "Photo unavailable locally", fontReg16, w * 0.5f, h * 0.5f, TEXT_SECONDARY);
        }

        boolean homeHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(255, 255, 255, homeHover ? 255 : 196));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 26, barW, barH, barH, barH));
    }

    private record MeasuredBubble(
            MessagesDataStore.MessageEntry entry,
            List<List<TwemojiRegistry.Segment>> lines,
            List<String> jumboSlugs,
            float y,
            float bottomY,
            float w,
            float h,
            boolean drawTail,
            String timeHeader,
            String senderHeader,
            String footerLabel
    ) {}

    private List<MeasuredBubble> measureChatLayout(
            Graphics2D g,
            List<MessagesDataStore.MessageEntry> msgs,
            boolean isGroup,
            TwemojiRegistry twemoji
    ) {
        List<MeasuredBubble> list = new ArrayList<>(msgs.size());
        FontMetrics fm = g.getFontMetrics(fontReg17);
        float curY = 0.0f;
        long prevTime = 0L;
        int lastSelfIdx = -1;
        for (int i = msgs.size() - 1; i >= 0; i--) {
            if (msgs.get(i).fromSelf) {
                lastSelfIdx = i;
                break;
            }
        }

        for (int i = 0; i < msgs.size(); i++) {
            MessagesDataStore.MessageEntry m = msgs.get(i);
            MessagesDataStore.MessageEntry prev = i > 0 ? msgs.get(i - 1) : null;
            MessagesDataStore.MessageEntry next = i + 1 < msgs.size() ? msgs.get(i + 1) : null;

            boolean samePrevSender = prev != null && prev.fromSelf == m.fromSelf
                    && (!isGroup || m.fromSelf || equalsIgnoreCaseSafe(prev.senderUsername, m.senderUsername));
            boolean sameNextSender = next != null && next.fromSelf == m.fromSelf
                    && (!isGroup || m.fromSelf || equalsIgnoreCaseSafe(next.senderUsername, m.senderUsername));

            String timeHdr = null;
            if (i == 0 || Math.abs(m.timestampMillis - prevTime) > 1_200_000L) {
                timeHdr = m.timeLabel == null || m.timeLabel.isEmpty() ? "Today" : m.timeLabel;
                curY += (i == 0 ? 22.0f : 34.0f);
            } else if (samePrevSender) {
                curY += 5.0f;
            } else {
                curY += 14.0f;
            }
            prevTime = m.timestampMillis;

            String senderHdr = null;
            if (isGroup && !m.fromSelf && (!samePrevSender || timeHdr != null)
                    && m.senderUsername != null && !m.senderUsername.isEmpty()) {
                senderHdr = m.senderUsername;
                curY += 18.0f;
            }

            float bw;
            float bh;
            List<List<TwemojiRegistry.Segment>> lines = List.of();
            List<String> jumbo = null;
            boolean tail = !sameNextSender;

            if (m.hasPhoto()) {
                bw = 216.0f;
                bh = 216.0f;
                tail = false;
            } else if (m.hasVoice()) {
                bw = 258.0f;
                bh = 56.0f;
            } else {
                int jCount = twemoji.countStandaloneEmojis(m.text);
                if (jCount >= 1 && jCount <= 3) {
                    jumbo = twemoji.extractStandaloneSlugs(m.text);
                    bw = jumbo.size() * 46.0f + Math.max(0, jumbo.size() - 1) * 6.0f;
                    bh = 50.0f;
                    tail = false;
                } else {
                    float maxWrap = isGroup ? 276.0f : 304.0f;
                    lines = twemoji.wrapRichText(m.text, fm, maxWrap, 20.0f);
                    float maxLineW = 0.0f;
                    for (List<TwemojiRegistry.Segment> ln : lines) {
                        float lw = 0.0f;
                        for (TwemojiRegistry.Segment seg : ln) {
                            lw += seg.width() + (seg.isEmoji() ? 1.5f : 0.0f);
                        }
                        maxLineW = Math.max(maxLineW, lw);
                    }
                    bw = Math.max(54.0f, maxLineW + 30.0f);
                    bh = Math.max(40.0f, lines.size() * 22.0f + 20.0f);
                }
            }

            String status = m.statusLabel;
            boolean sendFailed = status != null && (status.startsWith("Too fast") || status.startsWith("Can't send")
                    || status.equals("Not sent") || status.equals("Photo too large"));
            String footer = m.fromSelf && (i == lastSelfIdx || sendFailed) && status != null && !status.isEmpty() ? status : null;
            float bottom = curY + bh + (footer != null ? 22.0f : 0.0f);
            list.add(new MeasuredBubble(m, lines, jumbo, curY, bottom, bw, bh, tail, timeHdr, senderHdr, footer));
            curY = bottom;
        }
        return list;
    }

    private void renderNewGroup(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneDataStore phoneStore = StrenthphoneClient.phoneData();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        boolean cancelHover = mx >= 14 && mx <= 96 && my >= 60 && my <= 104;
        drawLeftText(g, "Cancel", fontReg17, 22.0f, 92.0f, cancelHover ? new Color(0x00, 0x5A, 0xC8) : IOS_BLUE);
        drawCenteredText(g, "New Group", fontBold22, w * 0.5f, 92.0f, TEXT_PRIMARY);

        boolean canCreate = !state.selectedGroupFriends.isEmpty() && !state.groupBusy;
        boolean createHover = canCreate && mx >= w - 96 && mx <= w - 14 && my >= 60 && my <= 104;
        Color createColor = !canCreate ? new Color(0xAE, 0xAE, 0xB2)
                : (createHover ? new Color(0x00, 0x5A, 0xC8) : IOS_BLUE);
        drawLeftText(g, state.groupBusy ? "..." : "Create", fontBold18, w - 82.0f, 92.0f, createColor);

        g.setColor(SEARCH_BG);
        g.fill(new RoundRectangle2D.Float(GROUP_NAME_X, GROUP_NAME_Y, GROUP_NAME_W, GROUP_NAME_H, 12, 12));
        if (state.groupNameFocused) {
            g.setColor(new Color(0x00, 0x7A, 0xFF, 110));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new RoundRectangle2D.Float(GROUP_NAME_X, GROUP_NAME_Y, GROUP_NAME_W, GROUP_NAME_H, 12, 12));
        }
        if (state.groupNameDraft.isEmpty() && !state.groupNameFocused) {
            drawLeftText(g, "Group Name (optional)", fontReg16, GROUP_NAME_X + 16, GROUP_NAME_Y + 28.0f, TEXT_SECONDARY);
        } else {
            boolean cursorOn = state.groupNameFocused && ((int) (animTime * 2.0f) % 2 == 0);
            drawLeftText(g, state.groupNameDraft + (cursorOn ? "|" : ""), fontReg16, GROUP_NAME_X + 16, GROUP_NAME_Y + 28.0f, TEXT_PRIMARY);
        }

        if (state.groupActionError != null && !state.groupActionError.isEmpty()) {
            drawLeftText(g, state.groupActionError, fontReg14, 24.0f, 184.0f, new Color(0xFF, 0x3B, 0x30));
        } else {
            String countLabel = "Select Friends (" + state.selectedGroupFriends.size() + " / 11)";
            drawLeftText(g, countLabel, fontBold16, 24.0f, 184.0f, TEXT_SECONDARY);
        }
        g.setColor(DIVIDER);
        g.fillRect(24, NEW_GROUP_LIST_TOP - 1, w - 48, 1);

        List<PhoneDataStore.MutualContact> friends = phoneStore.contacts();
        Shape oldClip = g.getClip();
        g.setClip(0, NEW_GROUP_LIST_TOP, w, h - NEW_GROUP_LIST_TOP - 36);
        if (friends.isEmpty()) {
            drawCenteredText(g, "No Mutual Friends Yet", fontBold18, w * 0.5f, 410.0f, TEXT_PRIMARY);
            drawCenteredText(g, "Add friends in Contacts first", fontReg16, w * 0.5f, 444.0f, TEXT_SECONDARY);
        } else {
            for (int i = 0; i < friends.size(); i++) {
                PhoneDataStore.MutualContact c = friends.get(i);
                int rowY = Math.round(NEW_GROUP_LIST_TOP + i * NEW_GROUP_ROW_H - state.pickerScroll);
                if (rowY + NEW_GROUP_ROW_H < NEW_GROUP_LIST_TOP || rowY > h - 36) {
                    continue;
                }
                boolean selected = state.isFriendSelected(c.username());
                boolean hover = my >= Math.max(NEW_GROUP_LIST_TOP, rowY) && my < Math.min(h - 36, rowY + NEW_GROUP_ROW_H);
                if (hover) {
                    g.setColor(new Color(0xF6, 0xF7, 0xFA));
                    g.fillRect(0, rowY, w, NEW_GROUP_ROW_H);
                }
                BufferedImage head = avatars.getSmallAvatar(c.username());
                if (head != null) {
                    g.drawImage(head, 24, rowY + 10, 48, 48, null);
                }
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(58, rowY + 44, 15, 15));
                g.setColor(c.online() ? IOS_GREEN : new Color(0xAE, 0xAE, 0xB2));
                g.fill(new Ellipse2D.Float(60, rowY + 46, 11, 11));

                drawLeftText(g, c.username(), fontBold18, 86.0f, rowY + 33.0f, TEXT_PRIMARY);
                drawLeftText(g, c.note(), fontReg14, 86.0f, rowY + 54.0f, c.online() ? IOS_GREEN : TEXT_SECONDARY);

                int checkX = w - 52;
                int checkY = rowY + 22;
                if (selected && iconCheckBlue != null) {
                    g.drawImage(iconCheckBlue, checkX, checkY, 24, 24, null);
                } else {
                    g.setColor(new Color(0xC7, 0xC7, 0xCC));
                    g.setStroke(new BasicStroke(2.0f));
                    g.draw(new Ellipse2D.Float(checkX + 1, checkY + 1, 22, 22));
                }

                if (i + 1 < friends.size()) {
                    g.setColor(DIVIDER);
                    g.fillRect(86, rowY + NEW_GROUP_ROW_H - 1, w - 110, 1);
                }
            }
        }
        g.setClip(oldClip);
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderGroupInfo(
            Graphics2D g,
            float mx,
            float my,
            MessagesAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        MessagesDataStore msgStore = StrenthphoneClient.messages();
        PhoneDataStore phoneStore = StrenthphoneClient.phoneData();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        MessagesDataStore.ConversationThread thread = state.activePeer != null ? msgStore.findThread(state.activePeer) : null;

        g.setColor(DRAWER_BG);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        if (iconBackBlue != null) {
            g.drawImage(iconBackBlue, 14, 70, null);
        }
        drawLeftText(g, "Back", fontReg17, 38.0f, 88.0f, IOS_BLUE);

        if (thread == null || !thread.isGroupThread()) {
            drawCenteredText(g, "Group Unavailable", fontBold18, w * 0.5f, 320.0f, TEXT_SECONDARY);
            drawLightHomeBar(g, mx, my, draggingHomeBar);
            return;
        }

        drawGroupAvatars(g, thread.memberUsernames, (w - 86) / 2, 92, 86, avatars);
        drawCenteredText(g, ellipsizeText(g, thread.displayName(), fontBold22, 420), fontBold22, w * 0.5f, 204.0f, TEXT_PRIMARY);
        int memberCount = thread.memberUsernames != null ? thread.memberUsernames.size() : 0;
        drawCenteredText(g, memberCount + " Members", fontReg14, w * 0.5f, 224.0f, TEXT_SECONDARY);

        boolean audioHover = mx >= GROUP_INFO_AUDIO_X && mx <= GROUP_INFO_AUDIO_X + GROUP_INFO_BTN_W
                && my >= GROUP_INFO_CALL_Y && my <= GROUP_INFO_CALL_Y + GROUP_INFO_CALL_H;
        g.setColor(audioHover ? new Color(0xEB, 0xEE, 0xF5) : Color.WHITE);
        g.fill(new RoundRectangle2D.Float(GROUP_INFO_AUDIO_X, GROUP_INFO_CALL_Y, GROUP_INFO_BTN_W, GROUP_INFO_CALL_H, 16, 16));
        if (iconPhoneBlue != null) {
            g.drawImage(iconPhoneBlue, GROUP_INFO_AUDIO_X + (GROUP_INFO_BTN_W - 21) / 2, GROUP_INFO_CALL_Y + 14, null);
        }
        drawCenteredText(g, "Audio", fontBold13, GROUP_INFO_AUDIO_X + GROUP_INFO_BTN_W * 0.5f, GROUP_INFO_CALL_Y + 58.0f, IOS_BLUE);

        boolean videoHover = mx >= GROUP_INFO_VIDEO_X && mx <= GROUP_INFO_VIDEO_X + GROUP_INFO_BTN_W
                && my >= GROUP_INFO_CALL_Y && my <= GROUP_INFO_CALL_Y + GROUP_INFO_CALL_H;
        g.setColor(videoHover ? new Color(0xEB, 0xEE, 0xF5) : Color.WHITE);
        g.fill(new RoundRectangle2D.Float(GROUP_INFO_VIDEO_X, GROUP_INFO_CALL_Y, GROUP_INFO_BTN_W, GROUP_INFO_CALL_H, 16, 16));
        if (iconVideoBlue != null) {
            g.drawImage(iconVideoBlue, GROUP_INFO_VIDEO_X + (GROUP_INFO_BTN_W - 25) / 2, GROUP_INFO_CALL_Y + 12, null);
        }
        drawCenteredText(g, "FaceTime", fontBold13, GROUP_INFO_VIDEO_X + GROUP_INFO_BTN_W * 0.5f, GROUP_INFO_CALL_Y + 58.0f, IOS_BLUE);

        Shape oldClip = g.getClip();
        g.setClip(0, GROUP_INFO_LIST_TOP, w, h - GROUP_INFO_LIST_TOP - 36);
        int curY = Math.round(GROUP_INFO_LIST_TOP + 8 - state.groupInfoScroll);

        if (state.addingGroupMembers) {
            List<PhoneDataStore.MutualContact> candidates = new ArrayList<>();
            for (PhoneDataStore.MutualContact f : phoneStore.contacts()) {
                boolean already = false;
                for (String existing : thread.memberUsernames) {
                    if (existing != null && existing.equalsIgnoreCase(f.username())) {
                        already = true;
                        break;
                    }
                }
                if (!already) {
                    candidates.add(f);
                }
            }
            drawLeftText(g, "ADD FRIENDS TO GROUP", fontBold13, 36.0f, curY + 14.0f, TEXT_SECONDARY);
            curY += 24;
            int cardH = Math.max(64, candidates.size() * 62);
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Float(24, curY, w - 48, cardH, 16, 16));
            if (candidates.isEmpty()) {
                drawCenteredText(g, "All mutual friends are already in this group", fontReg14, w * 0.5f, curY + 38.0f, TEXT_SECONDARY);
            } else {
                for (int i = 0; i < candidates.size(); i++) {
                    PhoneDataStore.MutualContact c = candidates.get(i);
                    int ry = curY + i * 62;
                    BufferedImage head = avatars.getSmallAvatar(c.username());
                    if (head != null) {
                        g.drawImage(head, 40, ry + 11, 40, 40, null);
                    }
                    drawLeftText(g, c.username(), fontBold16, 94.0f, ry + 36.0f, TEXT_PRIMARY);
                    drawLeftText(g, "Add", fontBold16, w - 76.0f, ry + 36.0f, IOS_BLUE);
                    if (i + 1 < candidates.size()) {
                        g.setColor(DIVIDER);
                        g.fillRect(94, ry + 61, w - 134, 1);
                    }
                }
            }
            curY += cardH + 16;
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Float(24, curY, w - 48, 52, 14, 14));
            drawCenteredText(g, "Done", fontBold16, w * 0.5f, curY + 32.0f, IOS_BLUE);
        } else {
            drawLeftText(g, "MEMBERS", fontBold13, 36.0f, curY + 14.0f, TEXT_SECONDARY);
            curY += 24;
            int rows = thread.memberUsernames.size() + (thread.memberUsernames.size() < 12 ? 1 : 0);
            int cardH = rows * 58;
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Float(24, curY, w - 48, cardH, 16, 16));
            for (int i = 0; i < thread.memberUsernames.size(); i++) {
                String member = thread.memberUsernames.get(i);
                int ry = curY + i * 58;
                BufferedImage head = avatars.getSmallAvatar(member);
                if (head != null) {
                    g.drawImage(head, 40, ry + 9, 40, 40, null);
                }
                PhoneDataStore.MutualContact mc = phoneStore.findContact(member);
                boolean online = mc != null && mc.online();
                drawLeftText(g, member, fontBold16, 94.0f, ry + 34.0f, TEXT_PRIMARY);
                if (online) {
                    g.setColor(IOS_GREEN);
                    g.fill(new Ellipse2D.Float(w - 52, ry + 24, 10, 10));
                }
                if (i + 1 < rows) {
                    g.setColor(DIVIDER);
                    g.fillRect(94, ry + 57, w - 134, 1);
                }
            }
            if (thread.memberUsernames.size() < 12) {
                int addY = curY + thread.memberUsernames.size() * 58;
                if (iconPersonPlusBlue != null) {
                    g.drawImage(iconPersonPlusBlue, 48, addY + 19, 20, 20, null);
                }
                drawLeftText(g, "Add Friend", fontBold16, 94.0f, addY + 35.0f, IOS_BLUE);
            }
            curY += cardH + 22;

            boolean leaveHover = mx >= 24 && mx <= w - 24 && my >= curY && my <= curY + 54;
            g.setColor(leaveHover ? new Color(0xFF, 0xEC, 0xEB) : Color.WHITE);
            g.fill(new RoundRectangle2D.Float(24, curY, w - 48, 54, 16, 16));
            drawCenteredText(g, "Leave Group", fontBold18, w * 0.5f, curY + 34.0f, new Color(0xFF, 0x3B, 0x30));
        }

        g.setClip(oldClip);
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    public static void drawGroupAvatars(
            Graphics2D g,
            List<String> memberUsernames,
            int x,
            int y,
            int size,
            PlayerAvatarCache avatars
    ) {
        List<String> names = memberUsernames == null ? List.of() : memberUsernames;
        if (names.isEmpty()) {
            g.setColor(new Color(0xD8, 0xDC, 0xE6));
            g.fill(new Ellipse2D.Float(x, y, size, size));
            return;
        }
        if (names.size() == 1) {
            BufferedImage h0 = avatars.getSmallAvatar(names.get(0));
            if (h0 != null) {
                g.drawImage(h0, x, y, size, size, null);
            }
            return;
        }
        int sub = Math.round(size * 0.62f);
        int count = Math.min(3, names.size());
        int[][] pos;
        if (count == 2) {
            pos = new int[][]{
                    {x, y + size - sub},
                    {x + size - sub, y}
            };
        } else {
            sub = Math.round(size * 0.56f);
            pos = new int[][]{
                    {x + (size - sub) / 2, y},
                    {x, y + size - sub},
                    {x + size - sub, y + size - sub}
            };
        }
        Shape oldClip = g.getClip();
        for (int i = 0; i < count; i++) {
            int px = pos[i][0];
            int py = pos[i][1];
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Float(px - 2, py - 2, sub + 4, sub + 4));
            BufferedImage head = avatars.getSmallAvatar(names.get(i));
            if (head != null) {
                g.setClip(new Ellipse2D.Float(px, py, sub, sub));
                g.drawImage(head, px, py, sub, sub, null);
                g.setClip(oldClip);
            } else {
                g.setColor(new Color(0xC7, 0xC7, 0xCC));
                g.fill(new Ellipse2D.Float(px, py, sub, sub));
            }
        }
        g.setClip(oldClip);
    }

    private static boolean anyGroupMemberOnline(MessagesDataStore.ConversationThread thread, PhoneDataStore phoneStore) {
        if (thread == null || thread.memberUsernames == null) {
            return false;
        }
        for (String name : thread.memberUsernames) {
            PhoneDataStore.MutualContact c = phoneStore.findContact(name);
            if (c != null && c.online()) {
                return true;
            }
        }
        return false;
    }

    private static boolean equalsIgnoreCaseSafe(String a, String b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.equalsIgnoreCase(b);
    }

    private static String ellipsizeText(Graphics2D g, String text, Font font, int maxW) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(text) <= maxW) {
            return text;
        }
        int end = text.length();
        while (end > 1 && fm.stringWidth(text.substring(0, end) + "...") > maxW) {
            end--;
        }
        return text.substring(0, end) + "...";
    }

    private void drawVoiceBubble(
            Graphics2D g,
            MessagesDataStore.MessageEntry entry,
            float bx,
            float y,
            float bw,
            float bh,
            boolean drawTail
    ) {
        Color fill = entry.fromSelf ? IOS_BLUE : BUBBLE_IN;
        g.setColor(fill);
        g.fill(new RoundRectangle2D.Float(bx, y, bw, bh, 22, 22));
        if (drawTail) {
            drawBubbleTail(g, bx, y, bw, bh, entry.fromSelf, fill);
        }

        VoiceAudioEngine voice = StrenthphoneClient.voiceAudio();
        boolean playing = voice != null && voice.isPlaying(entry.id);
        float progress = playing ? voice.playbackProgress(entry.id) : 0.0f;

        float playCx = bx + 28.0f;
        float playCy = y + bh * 0.5f;
        g.setColor(entry.fromSelf ? Color.WHITE : IOS_BLUE);
        g.fill(new Ellipse2D.Float(playCx - 16.0f, playCy - 16.0f, 32.0f, 32.0f));

        g.setColor(entry.fromSelf ? IOS_BLUE : Color.WHITE);
        if (playing) {
            g.fill(new RoundRectangle2D.Float(playCx - 5.5f, playCy - 6.0f, 4.0f, 12.0f, 1.5f, 1.5f));
            g.fill(new RoundRectangle2D.Float(playCx + 1.5f, playCy - 6.0f, 4.0f, 12.0f, 1.5f, 1.5f));
        } else {
            GeneralPath tri = new GeneralPath();
            tri.moveTo(playCx - 4.0f, playCy - 6.5f);
            tri.lineTo(playCx + 6.5f, playCy);
            tri.lineTo(playCx - 4.0f, playCy + 6.5f);
            tri.closePath();
            g.fill(tri);
        }

        int bars = 26;
        int[] wf = entry.voiceWaveform;
        float waveX0 = bx + 54.0f;
        float barStep = 5.2f;
        Color playedColor = entry.fromSelf ? Color.WHITE : IOS_BLUE;
        Color idleColor = entry.fromSelf ? new Color(255, 255, 255, 118) : new Color(0xAE, 0xAE, 0xB6);

        for (int i = 0; i < bars; i++) {
            int amp = (wf != null && wf.length > 0)
                    ? wf[(i * wf.length) / bars]
                    : (28 + ((i * 37) % 58));
            float hBar = Math.max(4.5f, (Math.max(12, Math.min(100, amp)) / 100.0f) * 26.0f);
            float frac = (i + 0.5f) / bars;
            g.setColor(playing && frac <= progress ? playedColor : idleColor);
            g.fill(new RoundRectangle2D.Float(waveX0 + i * barStep, playCy - hBar * 0.5f, 3.0f, hBar, 3.0f, 3.0f));
        }

        long displayMs = playing ? voice.playbackElapsedMs(entry.id) : entry.voiceDurationMs;
        String durLabel = VoiceAudioEngine.formatDuration(displayMs);
        g.setFont(fontReg14);
        FontMetrics fm = g.getFontMetrics();
        int tw = fm.stringWidth(durLabel);
        g.setColor(entry.fromSelf ? new Color(255, 255, 255, 235) : TEXT_SECONDARY);
        g.drawString(durLabel, bx + bw - 14.0f - tw, y + bh * 0.5f + fm.getAscent() * 0.35f);
    }

    private static void drawBubbleTail(Graphics2D g, float bx, float y, float bw, float bh, boolean right, Color fill) {
        g.setColor(fill);
        GeneralPath p = new GeneralPath();
        if (right) {
            float ex = bx + bw;
            float ey = y + bh;
            p.moveTo(ex - 14, ey);
            p.curveTo(ex - 2, ey, ex + 4, ey - 1, ex + 7, ey + 2);
            p.curveTo(ex + 2, ey - 6, ex, ey - 11, ex, ey - 16);
            p.lineTo(ex - 14, ey - 10);
            p.closePath();
        } else {
            float ey = y + bh;
            p.moveTo(bx + 14, ey);
            p.curveTo(bx + 2, ey, bx - 4, ey - 1, bx - 7, ey + 2);
            p.curveTo(bx - 2, ey - 6, bx, ey - 11, bx, ey - 16);
            p.lineTo(bx + 14, ey - 10);
            p.closePath();
        }
        g.fill(p);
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
        try (InputStream is = MessagesAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
