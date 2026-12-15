package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.Microphone;
import com.strenthphone.net.GroupCallMedia;
import com.strenthphone.phone.FaceTimeAppState;
import com.strenthphone.phone.MessagesDataStore;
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
import java.util.ArrayList;
import java.util.List;

public final class FaceTimeAppRenderer {
    public static final int LIST_TOP = 198;
    public static final int ROW_HEIGHT = 82;
    public static final int INFO_CX = PhoneScreenCanvas.WIDTH - 104;
    public static final int CALL_CX = PhoneScreenCanvas.WIDTH - 46;

    public static final int ACTION_CY = 632;
    public static final int[] ACTION_XS = new int[] {66, 161, 256, 351, 446};
    public static final int END_CY = 754;

    public static final int GROUP_LEAVE_X = 398;
    public static final int GROUP_LEAVE_Y = 70;
    public static final int GROUP_LEAVE_W = 88;
    public static final int GROUP_LEAVE_H = 38;
    public static final int GROUP_CTRL_CY = 158;
    public static final int[] GROUP_CTRL_XS = new int[] {68, 162, 256, 350, 444};

    public record GroupTileHitbox(float x, float y, float w, float h, String peerKey) {}

    private final List<GroupTileHitbox> groupTileHitboxes = new ArrayList<>();
    private float pipFlipCx = -1.0f;
    private float pipFlipCy = -1.0f;
    private float pipFlipR = 18.0f;

    private static final Color IOS_BLUE = new Color(0x00, 0x7A, 0xFF);
    private static final Color IOS_GREEN = new Color(0x34, 0xC7, 0x59);
    private static final Color IOS_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color MISSED_RED = new Color(0xD9, 0x2B, 0x26);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x8E, 0x8E, 0x93);
    private static final Color DIVIDER = new Color(0xE5, 0xE5, 0xEA);

    private final Font fontBold14;
    private final Font fontBold15;
    private final Font fontReg16;
    private final Font fontReg18;
    private final Font fontBold21;
    private final Font fontBold28;
    private final Font fontBold34;

    private final BufferedImage iconInfoBlue;
    private final BufferedImage iconVideoWhiteSmall;
    private final BufferedImage iconMicWhite;
    private final BufferedImage iconMicDark;
    private final BufferedImage iconMicSlashDark;
    private final BufferedImage iconMicSlashWhite;
    private final BufferedImage iconMicSlashWhiteSmall;
    private final BufferedImage iconSpeakerWhite;
    private final BufferedImage iconSpeakerDark;
    private final BufferedImage iconCameraWhite;
    private final BufferedImage iconCameraDark;
    private final BufferedImage iconFlipWhite;
    private final BufferedImage iconFlipDark;
    private final BufferedImage iconFlipWhiteSmall;
    private final BufferedImage iconGridWhite;
    private final BufferedImage iconBubbleWhite;
    private final BufferedImage iconEndWhite;

    public FaceTimeAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold14 = boldBase.deriveFont(14.0f);
        this.fontBold15 = boldBase.deriveFont(15.0f);
        this.fontReg16 = regularBase.deriveFont(16.5f);
        this.fontReg18 = regularBase.deriveFont(18.0f);
        this.fontBold21 = boldBase.deriveFont(21.5f);
        this.fontBold28 = boldBase.deriveFont(28.0f);
        this.fontBold34 = boldBase.deriveFont(34.0f);

        this.iconInfoBlue = tinted(loadIcon("info_circle"), 28, 28, IOS_BLUE);
        this.iconVideoWhiteSmall = tinted(loadIcon("video_fill"), 22, 22, Color.WHITE);
        this.iconMicWhite = tinted(loadIcon("mic_fill"), 28, 28, Color.WHITE);
        this.iconMicDark = tinted(loadIcon("mic_fill"), 24, 24, TEXT_PRIMARY);
        this.iconMicSlashDark = tinted(loadIcon("mic_slash_fill"), 28, 28, TEXT_PRIMARY);
        this.iconMicSlashWhite = tinted(loadIcon("mic_slash_fill"), 24, 24, Color.WHITE);
        this.iconMicSlashWhiteSmall = tinted(loadIcon("mic_slash_fill"), 15, 15, Color.WHITE);
        this.iconSpeakerWhite = tinted(loadIcon("speaker_fill"), 28, 28, Color.WHITE);
        this.iconSpeakerDark = tinted(loadIcon("speaker_fill"), 28, 28, TEXT_PRIMARY);
        this.iconCameraWhite = tinted(loadIcon("camera_fill"), 28, 28, Color.WHITE);
        this.iconCameraDark = tinted(loadIcon("camera_fill"), 28, 28, TEXT_PRIMARY);
        this.iconFlipWhite = tinted(loadIcon("camera_rotate_fill"), 28, 28, Color.WHITE);
        this.iconFlipDark = tinted(loadIcon("camera_rotate_fill"), 28, 28, TEXT_PRIMARY);
        this.iconFlipWhiteSmall = tinted(loadIcon("camera_rotate_fill"), 18, 18, Color.WHITE);
        this.iconGridWhite = tinted(loadIcon("grid"), 24, 24, Color.WHITE);
        this.iconBubbleWhite = tinted(loadIcon("bubble_fill"), 26, 26, Color.WHITE);
        this.iconEndWhite = tinted(loadIcon("phone_down_fill"), 36, 36, Color.WHITE);
    }

    public List<GroupTileHitbox> groupTileHitboxes() {
        return groupTileHitboxes;
    }

    public boolean hitPipFlip(float mx, float my) {
        return pipFlipCx >= 0.0f && distSq(mx, my, pipFlipCx, pipFlipCy) <= pipFlipR * pipFlipR;
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            FaceTimeAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        if (state.isInCall()) {
            if (state.isGroupCall()) {
                renderGroupInCall(g, mx, my, state, animTime, draggingHomeBar, statusBarDrawer);
            } else {
                renderInCall(g, mx, my, state, animTime, draggingHomeBar, statusBarDrawer);
            }
            return;
        }
        renderList(g, mx, my, state, draggingHomeBar, statusBarDrawer);
    }

    private record TileData(
            String key,
            String username,
            BufferedImage video,
            boolean muted,
            boolean speaking,
            boolean isSelf
    ) {}

    private void renderGroupInCall(
            Graphics2D g,
            float mx,
            float my,
            FaceTimeAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        groupTileHitboxes.clear();
        pipFlipCx = -1.0f;
        pipFlipCy = -1.0f;

        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);

        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        MessagesDataStore.ConversationThread groupThread = state.activeGroupId != null
                ? StrenthphoneClient.messages().findGroupThread(state.activeGroupId)
                : null;
        List<GroupCallMedia.PeerView> remotePeers = StrenthphoneClient.relay() != null
                ? StrenthphoneClient.relay().groupCallPeers()
                : List.of();

        BufferedImage selfVideo = null;
        if (state.cameraOn) {
            selfVideo = StrenthphoneClient.cameraState().callFrame();
            if (selfVideo == null) {
                selfVideo = StrenthphoneClient.cameraState().previewFrame();
            }
        }
        String selfName = ContactsAppRenderer.localPlayerName();
        boolean selfSpeaking = !state.muted && Microphone.level >= 15;
        TileData selfTile = new TileData("SELF", selfName == null ? "You" : selfName, selfVideo, state.muted, selfSpeaking, true);

        List<TileData> remotes = new ArrayList<>(remotePeers.size());
        for (GroupCallMedia.PeerView pv : remotePeers) {
            remotes.add(new TileData(pv.uuid(), pv.username(), pv.videoFrame(), pv.muted(), !pv.muted() && pv.speakingLevel() >= 14, false));
        }

        int totalCount = 1 + remotes.size();
        String pinned = state.pinnedPeerUuid;
        if (pinned != null && remotes.size() >= 2) {
            boolean found = "SELF".equals(pinned);
            if (!found) {
                for (TileData td : remotes) {
                    if (pinned.equals(td.key())) {
                        found = true;
                        break;
                    }
                }
            }
            if (!found) {
                state.pinnedPeerUuid = null;
                pinned = null;
            }
        } else {
            pinned = null;
        }

        if (pinned != null) {
            List<TileData> all = new ArrayList<>(remotes);
            all.add(selfTile);
            TileData main = selfTile;
            List<TileData> strip = new ArrayList<>();
            for (TileData td : all) {
                if (pinned.equals(td.key())) {
                    main = td;
                } else {
                    strip.add(td);
                }
            }
            drawGroupTile(g, main, 14, 212, 484, 440, 24, avatars);
            groupTileHitboxes.add(new GroupTileHitbox(14, 212, 484, 440, main.key()));
            int stripCount = strip.size();
            if (stripCount > 0) {
                int gap = 10;
                int sw = (484 - gap * (stripCount - 1)) / stripCount;
                for (int i = 0; i < stripCount; i++) {
                    int sx = 14 + i * (sw + gap);
                    drawGroupTile(g, strip.get(i), sx, 664, sw, 148, 18, avatars);
                    groupTileHitboxes.add(new GroupTileHitbox(sx, 664, sw, 148, strip.get(i).key()));
                }
            }
        } else if (remotes.isEmpty()) {
            drawGroupTile(g, selfTile, 24, 220, 464, 578, 26, avatars);
            String waitStatus = StrenthphoneClient.relay() != null ? StrenthphoneClient.relay().mediaStatus() : "";
            if (waitStatus == null || waitStatus.isEmpty()) {
                waitStatus = "Waiting for friends to join…";
            }
            g.setColor(new Color(0, 0, 0, 155));
            g.fill(new RoundRectangle2D.Float(106, 242, 300, 38, 19, 19));
            drawCenteredText(g, waitStatus, fontBold15, w * 0.5f, 266.0f, Color.WHITE);
        } else if (remotes.size() == 1) {
            TileData r0 = remotes.get(0);
            drawGroupTile(g, r0, 18, 212, 476, 594, 24, avatars);
            groupTileHitboxes.add(new GroupTileHitbox(18, 212, 476, 594, r0.key()));
            drawSelfFloatingPip(g, selfTile, 344, 656, 148, 156, 20, avatars, mx, my);
        } else if (remotes.size() == 2) {
            TileData r0 = remotes.get(0);
            TileData r1 = remotes.get(1);
            drawGroupTile(g, r0, 80, 212, 352, 294, 24, avatars);
            groupTileHitboxes.add(new GroupTileHitbox(80, 212, 352, 294, r0.key()));
            drawGroupTile(g, r1, 80, 518, 352, 294, 24, avatars);
            groupTileHitboxes.add(new GroupTileHitbox(80, 518, 352, 294, r1.key()));
            drawSelfFloatingPip(g, selfTile, 344, 668, 152, 148, 20, avatars, mx, my);
        } else if (totalCount == 4) {
            List<TileData> all = new ArrayList<>(remotes);
            all.add(selfTile);
            int tileW = 236;
            int tileH = 298;
            int gap = 12;
            for (int i = 0; i < 4; i++) {
                int col = i % 2;
                int row = i / 2;
                int tx = 14 + col * (tileW + gap);
                int ty = 212 + row * (tileH + gap);
                drawGroupTile(g, all.get(i), tx, ty, tileW, tileH, 22, avatars);
                groupTileHitboxes.add(new GroupTileHitbox(tx, ty, tileW, tileH, all.get(i).key()));
            }
        } else {
            List<TileData> all = new ArrayList<>(remotes);
            all.add(selfTile);
            int count = Math.min(6, all.size());
            int tileW = 237;
            int tileH = 196;
            int gap = 10;
            for (int i = 0; i < count; i++) {
                int col = i % 2;
                int row = i / 2;
                int tx = 14 + col * (tileW + gap);
                int ty = 212 + row * (tileH + gap);
                drawGroupTile(g, all.get(i), tx, ty, tileW, tileH, 20, avatars);
                groupTileHitboxes.add(new GroupTileHitbox(tx, ty, tileW, tileH, all.get(i).key()));
            }
        }

        statusBarDrawer.draw(g, true, false);

        g.setColor(new Color(28, 28, 32, 232));
        g.fill(new RoundRectangle2D.Float(12, 54, w - 24, 142, 26, 26));
        g.setColor(new Color(255, 255, 255, 24));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Float(12, 54, w - 24, 142, 26, 26));

        List<String> avatarNames = groupThread != null && groupThread.memberUsernames != null
                ? groupThread.memberUsernames : List.of();
        MessagesAppRenderer.drawGroupAvatars(g, avatarNames, 26, 68, 42, avatars);

        String title = state.activeGroupName != null ? state.activeGroupName : "Group Call";
        drawLeftText(g, ellipsize(g, title, fontBold21, 290), fontBold21, 80.0f, 88.0f, Color.WHITE);
        String sub = remotes.isEmpty()
                ? "Calling · " + state.formattedStatus()
                : (totalCount + " People Active · " + state.formattedStatus());
        drawLeftText(g, sub, fontBold14, 80.0f, 108.0f, new Color(174, 174, 178));

        boolean leaveHover = mx >= GROUP_LEAVE_X && mx <= GROUP_LEAVE_X + GROUP_LEAVE_W
                && my >= GROUP_LEAVE_Y && my <= GROUP_LEAVE_Y + GROUP_LEAVE_H;
        g.setColor(leaveHover ? new Color(0xFF, 0x52, 0x47) : IOS_RED);
        g.fill(new RoundRectangle2D.Float(GROUP_LEAVE_X, GROUP_LEAVE_Y, GROUP_LEAVE_W, GROUP_LEAVE_H, 19, 19));
        drawCenteredText(g, "Leave", fontBold15, GROUP_LEAVE_X + GROUP_LEAVE_W * 0.5f, GROUP_LEAVE_Y + 24.0f, Color.WHITE);

        boolean[] whiteBg = new boolean[] {false, state.speaker, !state.muted, state.cameraOn, false};
        BufferedImage[] icons = new BufferedImage[] {
                iconBubbleWhite,
                state.speaker ? iconSpeakerDark : iconSpeakerWhite,
                state.muted ? iconMicSlashWhite : iconMicDark,
                state.cameraOn ? iconCameraDark : iconCameraWhite,
                state.pinnedPeerUuid != null ? iconGridWhite : iconFlipWhite
        };

        int btnSize = 50;
        for (int i = 0; i < 5; i++) {
            int bx = GROUP_CTRL_XS[i];
            boolean hover = distSq(mx, my, bx, GROUP_CTRL_CY) <= 27 * 27;
            if (i == 2 && state.muted) {
                g.setColor(hover ? new Color(0xFF, 0x52, 0x47) : IOS_RED);
            } else if (whiteBg[i]) {
                g.setColor(hover ? new Color(235, 238, 245) : Color.WHITE);
            } else {
                g.setColor(hover ? new Color(74, 74, 80) : new Color(54, 54, 58));
            }
            g.fill(new Ellipse2D.Float(bx - btnSize * 0.5f, GROUP_CTRL_CY - btnSize * 0.5f, btnSize, btnSize));
            BufferedImage ic = icons[i];
            if (ic != null) {
                g.drawImage(ic, bx - ic.getWidth() / 2, GROUP_CTRL_CY - ic.getHeight() / 2, null);
            }
        }

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(255, 255, 255, homeBarHover ? 255 : 210));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 24, barW, barH, barH, barH));
    }

    private void drawGroupTile(
            Graphics2D g,
            TileData tile,
            int x,
            int y,
            int w,
            int h,
            int radius,
            PlayerAvatarCache avatars
    ) {
        RoundRectangle2D.Float clip = new RoundRectangle2D.Float(x, y, w, h, radius, radius);
        Shape oldClip = g.getClip();
        g.setClip(clip);

        if (tile.video() != null) {
            Object oldHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            float scale = Math.max(w / (float) tile.video().getWidth(), h / (float) tile.video().getHeight());
            int rw = Math.round(tile.video().getWidth() * scale);
            int rh = Math.round(tile.video().getHeight() * scale);
            g.drawImage(tile.video(), x + (w - rw) / 2, y + (h - rh) / 2, rw, rh, null);
            if (oldHint != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldHint);
            }
        } else {
            GradientPaint bg = new GradientPaint(x, y, new Color(0x1E, 0x26, 0x38), x, y + h, new Color(0x0E, 0x12, 0x1C));
            g.setPaint(bg);
            g.fill(clip);
            int avSize = Math.min(96, Math.max(54, Math.min(w, h) / 2));
            BufferedImage head = avatars.getLargeAvatar(tile.username());
            if (head != null) {
                g.drawImage(head, x + (w - avSize) / 2, y + (h - avSize) / 2 - 8, avSize, avSize, null);
            }
        }

        String label = tile.isSelf() ? "You" : tile.username();
        g.setFont(fontBold14);
        int textW = g.getFontMetrics().stringWidth(label);
        int pillW = Math.min(w - 20, textW + 20);
        g.setColor(new Color(0, 0, 0, 145));
        g.fill(new RoundRectangle2D.Float(x + 10, y + h - 34, pillW, 24, 12, 12));
        drawLeftText(g, ellipsize(g, label, fontBold14, pillW - 14), fontBold14, x + 18.0f, y + h - 17.0f, Color.WHITE);

        if (tile.muted()) {
            int bx = x + w - 36;
            int by = y + 10;
            g.setColor(IOS_RED);
            g.fill(new Ellipse2D.Float(bx, by, 26, 26));
            if (iconMicSlashWhiteSmall != null) {
                g.drawImage(iconMicSlashWhiteSmall, bx + 5, by + 5, null);
            }
        }

        g.setClip(oldClip);
        if (tile.speaking()) {
            g.setColor(IOS_GREEN);
            g.setStroke(new BasicStroke(3.2f));
            g.draw(clip);
        } else {
            g.setColor(new Color(255, 255, 255, 38));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(clip);
        }
    }

    private void drawSelfFloatingPip(
            Graphics2D g,
            TileData selfTile,
            int x,
            int y,
            int w,
            int h,
            int radius,
            PlayerAvatarCache avatars,
            float mx,
            float my
    ) {
        g.setColor(new Color(0, 0, 0, 110));
        g.fill(new RoundRectangle2D.Float(x, y + 4, w, h, radius, radius));
        drawGroupTile(g, selfTile, x, y, w, h, radius, avatars);

        float fcx = x + w - 22.0f;
        float fcy = y + h - 22.0f;
        pipFlipCx = fcx;
        pipFlipCy = fcy;
        pipFlipR = 17.0f;
        boolean fHover = distSq(mx, my, fcx, fcy) <= 17 * 17;
        g.setColor(new Color(0, 0, 0, fHover ? 200 : 145));
        g.fill(new Ellipse2D.Float(fcx - 15, fcy - 15, 30, 30));
        if (iconFlipWhiteSmall != null) {
            g.drawImage(iconFlipWhiteSmall, Math.round(fcx - 9), Math.round(fcy - 9), null);
        }
    }

    private static String ellipsize(Graphics2D g, String text, Font font, int maxW) {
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

    private void renderList(
            Graphics2D g,
            float mx,
            float my,
            FaceTimeAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        drawLeftText(g, "FaceTime", fontBold34, 24, 112.0f, TEXT_PRIMARY);
        drawLeftText(g, "Your selfie camera comes on as soon as you call", fontReg16, 24, 146.0f, TEXT_SECONDARY);
        drawLeftText(g, "Friends", fontBold21, 24, 184.0f, state.showFriends ? TEXT_PRIMARY : TEXT_SECONDARY);
        drawLeftText(g, "Recent", fontBold21, 158, 184.0f, state.showFriends ? TEXT_SECONDARY : TEXT_PRIMARY);

        PhoneDataStore store = StrenthphoneClient.phoneData();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();
        List<PhoneDataStore.FaceTimeEntry> list = store.faceTimeRecents();

        Shape oldClip = g.getClip();
        g.setClip(0, LIST_TOP, w, h - LIST_TOP - 36);

        int count = state.showFriends ? store.contacts().size() : list.size();
        if (count == 0) {
            drawCenteredText(g, state.showFriends ? "No friends yet" : "No recent video calls", fontBold21, w * 0.5f, LIST_TOP + 180.0f, TEXT_SECONDARY);
        } else {
            for (int i = 0; i < count; i++) {
                float ry = LIST_TOP + i * ROW_HEIGHT - state.scrollOffset;
                if (ry + ROW_HEIGHT < LIST_TOP || ry > h) {
                    continue;
                }
                int rowY = Math.round(ry);
                PhoneDataStore.FaceTimeEntry entry = state.showFriends ? null : list.get(i);
                String username = state.showFriends ? store.contacts().get(i).username() : entry.username();
                boolean rowHover = my >= Math.max(LIST_TOP, rowY) && my < Math.min(h - 36, rowY + ROW_HEIGHT) && mx >= 0 && mx <= w;
                if (rowHover) {
                    g.setColor(new Color(0xF7, 0xF8, 0xFC));
                    g.fillRect(0, rowY, w, ROW_HEIGHT);
                }

                int avX = 24;
                int avY = rowY + (ROW_HEIGHT - 54) / 2;
                BufferedImage head = avatars.getSmallAvatar(username);
                if (head != null) {
                    g.drawImage(head, avX, avY, 54, 54, null);
                }

                PhoneDataStore.MutualContact contact = store.findContact(username);
                boolean online = contact != null && contact.online();
                int dotX = avX + 54 - 14;
                int dotY = avY + 54 - 14;
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(dotX - 2, dotY - 2, 16, 16));
                g.setColor(online ? IOS_GREEN : new Color(0xFF, 0xC1, 0x07));
                g.fill(new Ellipse2D.Float(dotX, dotY, 12, 12));

                int textX = 92;
                drawLeftText(g, username, fontBold21, textX, rowY + 36.0f, entry != null && entry.isMissed() ? MISSED_RED : TEXT_PRIMARY);
                drawLeftText(g, entry == null ? (online ? "Online" : "Offline") : entry.detailText(), fontReg16, textX, rowY + 59.0f, TEXT_SECONDARY);

                int rowCy = rowY + ROW_HEIGHT / 2;
                drawRightText(g, entry == null ? "" : entry.timeLabel(), fontReg16, INFO_CX - 26, rowCy + 5.0f, TEXT_SECONDARY);

                boolean infoHover = distSq(mx, my, INFO_CX, rowCy) <= 18 * 18;
                if (infoHover) {
                    g.setColor(new Color(0xE6, 0xF0, 0xFF));
                    g.fill(new Ellipse2D.Float(INFO_CX - 18, rowCy - 18, 36, 36));
                }
                if (iconInfoBlue != null) {
                    g.drawImage(iconInfoBlue, INFO_CX - 14, rowCy - 14, null);
                }

                boolean callHover = distSq(mx, my, CALL_CX, rowCy) <= 24 * 24;
                g.setColor(callHover ? new Color(0x28, 0xB4, 0x4C) : IOS_GREEN);
                g.fill(new Ellipse2D.Float(CALL_CX - 22, rowCy - 22, 44, 44));
                if (iconVideoWhiteSmall != null) {
                    g.drawImage(iconVideoWhiteSmall, CALL_CX - 11, rowCy - 11, null);
                }

                if (i + 1 < count) {
                    g.setColor(DIVIDER);
                    g.fillRect(textX, rowY + ROW_HEIGHT - 1, w - textX - 24, 1);
                }
            }
        }

        g.setClip(oldClip);

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(0x1C, 0x1C, 0x1E, homeBarHover ? 235 : 170));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 26, barW, barH, barH, barH));
    }

    private void renderInCall(
            Graphics2D g,
            float mx,
            float my,
            FaceTimeAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        GradientPaint videoBg = new GradientPaint(0, 0, new Color(0x1A, 0x24, 0x38), 0, h, new Color(0x0A, 0x0E, 0x18));
        g.setPaint(videoBg);
        g.fillRect(0, 0, w, h);

        float cx = w * 0.5f;
        float avatarCy = 372.0f;
        if (state.isRinging()) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(animTime * 4.2f);
            float ringR = 76.0f + pulse * 24.0f;
            int ringA = MathHelper.clamp(Math.round((1.0f - pulse) * 95.0f), 10, 100);
            g.setColor(new Color(255, 255, 255, ringA));
            g.setStroke(new BasicStroke(3.0f));
            g.draw(new Ellipse2D.Float(cx - ringR, avatarCy - ringR, ringR * 2.0f, ringR * 2.0f));
        }

        BufferedImage remote = state.isRinging() ? null : StrenthphoneClient.relay().remoteVideo();
        BufferedImage peerHead = StrenthphoneClient.avatars().getLargeAvatar(state.activeCallUser);
        if (remote != null) {
            Object oldHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            float scale = Math.max(w / (float) remote.getWidth(), h / (float) remote.getHeight());
            int rw = Math.round(remote.getWidth() * scale);
            int rh = Math.round(remote.getHeight() * scale);
            g.drawImage(remote, (w - rw) / 2, (h - rh) / 2, rw, rh, null);
            if (oldHint != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldHint);
            }
        } else if (peerHead != null) {
            g.drawImage(peerHead, Math.round(cx - 68), Math.round(avatarCy - 68), 136, 136, null);
        }
        if (!state.isRinging() && remote == null) {
            String status = StrenthphoneClient.relay().mediaStatus();
            drawCenteredText(g, status.isEmpty() ? "Camera off or waiting for video" : status, fontReg16, cx, avatarCy + 102.0f, new Color(255, 255, 255, 135));
        }

        GradientPaint topScrim = new GradientPaint(0, 0, new Color(0, 0, 0, 145), 0, 200, new Color(0, 0, 0, 0));
        g.setPaint(topScrim);
        g.fillRect(0, 0, w, 200);

        GradientPaint botScrim = new GradientPaint(0, h - 320, new Color(0, 0, 0, 0), 0, h, new Color(0, 0, 0, 195));
        g.setPaint(botScrim);
        g.fillRect(0, h - 320, w, 320);

        statusBarDrawer.draw(g, true, false);

        drawCenteredText(g, state.activeCallUser, fontBold28, cx, 126.0f, Color.WHITE);
        drawCenteredText(g, state.formattedStatus(), fontReg18, cx, 158.0f, new Color(230, 236, 245));

        if (remote != null) {
            drawCenteredText(g, StrenthphoneClient.relay().mediaStatus(), fontReg16, cx, 188, Color.WHITE);
        }

        int pipW = 114;
        int pipH = 164;
        int pipX = w - pipW - 20;
        int pipY = 72;
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new RoundRectangle2D.Float(pipX, pipY + 4, pipW, pipH, 18, 18));

        Shape oldClip = g.getClip();
        RoundRectangle2D.Float pipClip = new RoundRectangle2D.Float(pipX, pipY, pipW, pipH, 18, 18);
        g.setClip(pipClip);
        if (state.cameraOn) {
            BufferedImage liveSelf = StrenthphoneClient.cameraState().callFrame();
            if (liveSelf == null) {
                liveSelf = StrenthphoneClient.cameraState().previewFrame();
            }
            if (liveSelf != null) {
                Object oldPipHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                int lw = liveSelf.getWidth();
                int lh = liveSelf.getHeight();
                int cropW = Math.min(lw, Math.round(lh * ((float) pipW / (float) pipH)));
                int sx = (lw - cropW) / 2;
                g.drawImage(liveSelf, pipX, pipY, pipX + pipW, pipY + pipH, sx, 0, sx + cropW, lh, null);
                if (oldPipHint != null) {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldPipHint);
                }
            } else {
                GradientPaint pipBg = state.frontCamera
                        ? new GradientPaint(pipX, pipY, new Color(0x36, 0x52, 0x7A), pipX, pipY + pipH, new Color(0x19, 0x26, 0x3D))
                        : new GradientPaint(pipX, pipY, new Color(0x2D, 0x55, 0x48), pipX, pipY + pipH, new Color(0x16, 0x2B, 0x24));
                g.setPaint(pipBg);
                g.fill(pipClip);
                String selfName = ContactsAppRenderer.localPlayerName();
                BufferedImage selfHead = StrenthphoneClient.avatars().getSmallAvatar(selfName);
                if (selfHead != null) {
                    g.drawImage(selfHead, pipX + (pipW - 64) / 2, pipY + 34, 64, 64, null);
                }
            }
            g.setColor(new Color(0, 0, 0, 110));
            g.fill(new RoundRectangle2D.Float(pipX + 18, pipY + pipH - 34, pipW - 36, 22, 11, 11));
            drawCenteredText(g, state.frontCamera ? "Selfie" : "World", fontBold14, pipX + pipW * 0.5f, pipY + pipH - 18.0f, Color.WHITE);
        } else {
            g.setColor(new Color(22, 26, 36, 235));
            g.fill(pipClip);
            if (iconCameraWhite != null) {
                g.drawImage(iconCameraWhite, pipX + (pipW - 28) / 2, pipY + 52, null);
            }
            drawCenteredText(g, "Cam Off", fontBold14, pipX + pipW * 0.5f, pipY + 108.0f, new Color(180, 188, 204));
        }
        g.setClip(oldClip);
        g.setColor(new Color(255, 255, 255, 110));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(pipClip);

        if (state.muted) {
            g.setColor(IOS_RED);
            g.fill(new Ellipse2D.Float(pipX + 8, pipY + 8, 26, 26));
            if (iconMicSlashWhiteSmall != null) {
                g.drawImage(iconMicSlashWhiteSmall, pipX + 13, pipY + 13, null);
            }
        }

        if (!state.isRinging() && StrenthphoneClient.relay().isPeerMuted()) {
            g.setColor(new Color(20, 22, 28, 204));
            g.fill(new RoundRectangle2D.Float(20, 74, 104, 34, 17, 17));
            g.setColor(new Color(255, 255, 255, 42));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new RoundRectangle2D.Float(20, 74, 104, 34, 17, 17));
            g.setColor(IOS_RED);
            g.fill(new Ellipse2D.Float(25, 79, 24, 24));
            if (iconMicSlashWhiteSmall != null) {
                g.drawImage(iconMicSlashWhiteSmall, 29, 83, null);
            }
            drawLeftText(g, "Muted", fontBold14, 57.0f, 96.0f, Color.WHITE);
        }

        String[] labels = new String[] {"mute", "speaker", "camera", "flip", "message"};
        boolean[] activeFlags = new boolean[] {state.muted, state.speaker, !state.cameraOn, !state.frontCamera, false};
        BufferedImage[] activeIcons = new BufferedImage[] {iconMicSlashDark, iconSpeakerDark, iconCameraDark, iconFlipDark, iconBubbleWhite};
        BufferedImage[] normalIcons = new BufferedImage[] {iconMicWhite, iconSpeakerWhite, iconCameraWhite, iconFlipWhite, iconBubbleWhite};

        int btnSize = 66;
        for (int i = 0; i < 5; i++) {
            int bx = ACTION_XS[i];
            boolean hover = distSq(mx, my, bx, ACTION_CY) <= 35 * 35;
            boolean active = activeFlags[i];
            g.setColor(active
                    ? new Color(255, 255, 255, 242)
                    : new Color(255, 255, 255, hover ? 86 : 58));
            g.fill(new Ellipse2D.Float(bx - btnSize * 0.5f, ACTION_CY - btnSize * 0.5f, btnSize, btnSize));
            BufferedImage ic = active ? activeIcons[i] : normalIcons[i];
            if (ic != null) {
                g.drawImage(ic, bx - ic.getWidth() / 2, ACTION_CY - ic.getHeight() / 2, null);
            }
            drawCenteredText(g, labels[i], fontReg16, bx, ACTION_CY + 55.0f, Color.WHITE);
        }

        int endSize = 84;
        boolean endHover = distSq(mx, my, cx, END_CY) <= 45 * 45;
        g.setColor(endHover ? new Color(0xFF, 0x4F, 0x45) : IOS_RED);
        g.fill(new Ellipse2D.Float(cx - endSize * 0.5f, END_CY - endSize * 0.5f, endSize, endSize));
        if (iconEndWhite != null) {
            g.drawImage(iconEndWhite, Math.round(cx - 18), END_CY - 18, null);
        }
        drawCenteredText(g, "end", fontReg16, cx, END_CY + 62.0f, Color.WHITE);

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= w - 110 && my >= h - 52 && my <= h);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(255, 255, 255, homeBarHover ? 255 : 210));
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
        try (InputStream is = FaceTimeAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
