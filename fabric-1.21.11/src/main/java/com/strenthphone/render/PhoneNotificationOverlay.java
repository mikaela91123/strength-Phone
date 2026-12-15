package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.PlayerAvatarCache;
import com.strenthphone.ui.PhoneNotificationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.InputStream;
import java.util.List;

public final class PhoneNotificationOverlay {
    public static final int CANVAS_W = 640;
    public static final int CANVAS_H = 264;
    public static final Identifier TEXTURE_ID = Identifier.of(StrenthphoneClient.MOD_ID, "dynamic/notifications");

    private static final int CALL_PILL_X = 20;
    private static final int CALL_PILL_W = 600;
    private static final int CALL_PILL_H = 104;
    private static final int CALL_DECLINE_CX = CALL_PILL_X + CALL_PILL_W - 126;
    private static final int CALL_ANSWER_CX = CALL_PILL_X + CALL_PILL_W - 48;
    private static final int CALL_BTN_R = 32;

    private static final int MSG_PILL_X = 42;
    private static final int MSG_PILL_W = 556;

    private final BufferedImage buffer;
    private final int[] bufferPixels;
    private LinearDynamicTexture gpuTexture;
    private boolean registered = false;

    private final Font proximaRegular;
    private final Font proximaBold;
    private final Font minecraftRegular;
    private final Font minecraftBold;
    private boolean appliedMinecraftFont = false;
    private Font fontBold24;
    private Font fontBold26;
    private Font fontReg19;
    private Font fontReg21;

    private final BufferedImage iconBubbleWhite;
    private final BufferedImage iconBellWhite;
    private final BufferedImage iconPhoneDownWhite;
    private final BufferedImage iconPhoneAcceptWhite;
    private final BufferedImage iconVideoAcceptWhite;
    private final BufferedImage iconCheckWhite;
    private final BufferedImage iconXmarkWhite;
    private final BufferedImage iconTttBadge;

    private int drawX = 0;
    private int drawY = 8;
    private int drawW = 320;
    private int drawH = 132;
    private float declineHudCx = -1.0f;
    private float declineHudCy = -1.0f;
    private float answerHudCx = -1.0f;
    private float answerHudCy = -1.0f;
    private float btnHudR = 16.0f;
    private float inviteDeclineHudCx = -1.0f;
    private float inviteDeclineHudCy = -1.0f;
    private float inviteAnswerHudCx = -1.0f;
    private float inviteAnswerHudCy = -1.0f;
    private float inviteBtnHudR = 16.0f;
    private float msgHudX0 = -1.0f;
    private float msgHudY0 = -1.0f;
    private float msgHudX1 = -1.0f;
    private float msgHudY1 = -1.0f;

    public PhoneNotificationOverlay() {
        this.buffer = new BufferedImage(CANVAS_W, CANVAS_H, BufferedImage.TYPE_INT_ARGB);
        this.bufferPixels = ((DataBufferInt) this.buffer.getRaster().getDataBuffer()).getData();

        Font base = loadFont("/assets/strenthphone/font/proxima.ttf");
        this.proximaRegular = base.deriveFont(Font.PLAIN, 22.0f);
        this.proximaBold = base.deriveFont(Font.BOLD, 22.0f);
        Font mcRegRaw = loadFont("/assets/strenthphone/font/minecraft.ttf");
        Font mcBoldRaw = loadFont("/assets/strenthphone/font/minecraft_bold.ttf");
        AffineTransform mcScale = AffineTransform.getScaleInstance(0.76, 0.86);
        this.minecraftRegular = mcRegRaw.deriveFont(Font.PLAIN, 22.0f).deriveFont(mcScale);
        this.minecraftBold = mcBoldRaw.deriveFont(Font.PLAIN, 22.0f).deriveFont(mcScale);
        applyFont(false);

        this.iconBubbleWhite = tinted(loadIcon("bubble_fill"), 14, 14, Color.WHITE);
        this.iconBellWhite = tinted(loadIcon("bell_fill"), 32, 32, Color.WHITE);
        this.iconPhoneDownWhite = tinted(loadIcon("phone_down_fill"), 32, 32, Color.WHITE);
        this.iconPhoneAcceptWhite = tinted(loadIcon("phone_fill"), 30, 30, Color.WHITE);
        this.iconVideoAcceptWhite = tinted(loadIcon("video_fill"), 30, 30, Color.WHITE);
        this.iconCheckWhite = tinted(loadIcon("checkmark_circle"), 30, 30, Color.WHITE);
        this.iconXmarkWhite = tinted(loadIcon("xmark_circle_fill"), 30, 30, Color.WHITE);
        this.iconTttBadge = loadResourceImage("/assets/strenthphone/textures/icons/tictactoe.png");
    }

    private void applyFont(boolean useMinecraft) {
        this.appliedMinecraftFont = useMinecraft;
        Font reg = useMinecraft ? minecraftRegular : proximaRegular;
        Font bold = useMinecraft ? minecraftBold : proximaBold;
        this.fontBold24 = bold.deriveFont(25.0f);
        this.fontBold26 = bold.deriveFont(27.0f);
        this.fontReg19 = reg.deriveFont(19.0f);
        this.fontReg21 = reg.deriveFont(21.5f);
    }

    public void ensureRegistered(MinecraftClient client) {
        if (registered || client.getTextureManager() == null) {
            return;
        }
        this.gpuTexture = new LinearDynamicTexture("strenthphone_notifications", CANVAS_W, CANVAS_H);
        client.getTextureManager().registerTexture(TEXTURE_ID, this.gpuTexture);
        this.registered = true;
    }

    public void render(DrawContext context, double mouseX, double mouseY, boolean cursorVisible) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PhoneNotificationManager mgr = StrenthphoneClient.notifications();
        if (mgr == null || !mgr.hasActiveBanner()) {
            resetHitboxes();
            return;
        }
        ensureRegistered(mc);
        if (gpuTexture == null) {
            return;
        }

        boolean useMcFont = StrenthphoneClient.config() != null && StrenthphoneClient.config().isMinecraftFont();
        if (useMcFont != appliedMinecraftFont) {
            applyFont(useMcFont);
        }

        int sw = context.getScaledWindowWidth();
        float prefScale = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getNotificationScale() : 1.0f;
        int baseW = Math.min(320, Math.max(220, sw - 20));
        this.drawW = Math.max(120, Math.min(sw - 16, Math.round(baseW * prefScale)));
        this.drawH = Math.round(this.drawW * ((float) CANVAS_H / CANVAS_W));
        this.drawX = (sw - this.drawW) / 2;
        this.drawY = 8;

        float scale = (float) CANVAS_W / this.drawW;
        float cx = cursorVisible ? (float) ((mouseX - this.drawX) * scale) : -1000.0f;
        float cy = cursorVisible ? (float) ((mouseY - this.drawY) * scale) : -1000.0f;

        paintCanvas(mc, mgr, cx, cy);
        uploadCanvas();

        context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE_ID,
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

    public boolean handleClick(double mouseX, double mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PhoneNotificationManager mgr = StrenthphoneClient.notifications();
        if (mgr == null || !mgr.hasActiveBanner()) {
            return false;
        }
        if (mgr.activeCall() != null && declineHudCx >= 0.0f && answerHudCx >= 0.0f) {
            float rSq = btnHudR * btnHudR;
            if (distSq((float) mouseX, (float) mouseY, declineHudCx, declineHudCy) <= rSq) {
                mgr.declineIncomingCall();
                return true;
            }
            if (distSq((float) mouseX, (float) mouseY, answerHudCx, answerHudCy) <= rSq) {
                mgr.acceptIncomingCall(mc);
                return true;
            }
        }
        if (mgr.activeGameInvite() != null && inviteDeclineHudCx >= 0.0f && inviteAnswerHudCx >= 0.0f) {
            float rSq = inviteBtnHudR * inviteBtnHudR;
            if (distSq((float) mouseX, (float) mouseY, inviteDeclineHudCx, inviteDeclineHudCy) <= rSq) {
                mgr.declineGameInvite();
                return true;
            }
            if (distSq((float) mouseX, (float) mouseY, inviteAnswerHudCx, inviteAnswerHudCy) <= rSq) {
                mgr.acceptGameInvite(mc);
                return true;
            }
        }
        PhoneNotificationManager.MessageToast msg = mgr.activeMessage();
        if (msg != null && msgHudX0 >= 0.0f
                && mouseX >= msgHudX0 && mouseX <= msgHudX1
                && mouseY >= msgHudY0 && mouseY <= msgHudY1) {
            boolean isTest = msg.systemTest();
            String peer = msg.groupId() != null && !msg.groupId().isEmpty()
                    ? ("group:" + msg.groupId())
                    : msg.senderName();
            mgr.clearMessageToast();
            if (!isTest && mc.currentScreen instanceof com.strenthphone.ui.PhoneScreen ps) {
                ps.openMessagesChat(peer);
            }
            return true;
        }
        return false;
    }

    private void resetHitboxes() {
        declineHudCx = -1.0f;
        answerHudCx = -1.0f;
        inviteDeclineHudCx = -1.0f;
        inviteAnswerHudCx = -1.0f;
        msgHudX0 = -1.0f;
    }

    private void paintCanvas(MinecraftClient mc, PhoneNotificationManager mgr, float mx, float my) {
        Graphics2D g = buffer.createGraphics();
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0, 0, CANVAS_W, CANVAS_H);
        g.setComposite(AlphaComposite.SrcOver);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        long now = System.currentTimeMillis();
        float hudPerCanvas = (float) drawW / CANVAS_W;
        PhoneNotificationManager.IncomingCallBanner call = mgr.activeCall();
        PhoneNotificationManager.IncomingGameInviteBanner invite = mgr.activeGameInvite();
        PhoneNotificationManager.MessageToast msg = mgr.activeMessage();

        int curY = 8;
        if (call != null) {
            float enter = easeOutCubic(MathHelper.clamp((now - call.startedAtMs()) / 220.0f, 0.0f, 1.0f));
            int pillY = Math.round(MathHelper.lerp(enter, -CALL_PILL_H, curY));
            drawCallBanner(mc, g, call, CALL_PILL_X, pillY, mx, my);

            int btnCy = pillY + CALL_PILL_H / 2;
            declineHudCx = drawX + CALL_DECLINE_CX * hudPerCanvas;
            declineHudCy = drawY + btnCy * hudPerCanvas;
            answerHudCx = drawX + CALL_ANSWER_CX * hudPerCanvas;
            answerHudCy = drawY + btnCy * hudPerCanvas;
            btnHudR = CALL_BTN_R * hudPerCanvas;
            curY += CALL_PILL_H + 14;
        } else {
            declineHudCx = -1.0f;
            answerHudCx = -1.0f;
        }

        if (invite != null) {
            float enter = easeOutCubic(MathHelper.clamp((now - invite.startedAtMs()) / 220.0f, 0.0f, 1.0f));
            int pillY = Math.round(MathHelper.lerp(enter, -CALL_PILL_H, curY));
            drawGameInviteBanner(g, invite, CALL_PILL_X, pillY, mx, my);

            int btnCy = pillY + CALL_PILL_H / 2;
            inviteDeclineHudCx = drawX + CALL_DECLINE_CX * hudPerCanvas;
            inviteDeclineHudCy = drawY + btnCy * hudPerCanvas;
            inviteAnswerHudCx = drawX + CALL_ANSWER_CX * hudPerCanvas;
            inviteAnswerHudCy = drawY + btnCy * hudPerCanvas;
            inviteBtnHudR = CALL_BTN_R * hudPerCanvas;
            curY += CALL_PILL_H + 14;
        } else {
            inviteDeclineHudCx = -1.0f;
            inviteAnswerHudCx = -1.0f;
        }

        if (msg != null) {
            float enter = MathHelper.clamp((now - msg.shownAtMs()) / 210.0f, 0.0f, 1.0f);
            float exit = MathHelper.clamp((msg.expiresAtMs() - now) / 220.0f, 0.0f, 1.0f);
            float vis = easeOutCubic(Math.min(enter, exit));
            int pillH = drawMessageBanner(g, msg, MSG_PILL_X, curY, vis);
            msgHudX0 = drawX + MSG_PILL_X * hudPerCanvas;
            msgHudY0 = drawY + curY * hudPerCanvas;
            msgHudX1 = drawX + (MSG_PILL_X + MSG_PILL_W) * hudPerCanvas;
            msgHudY1 = drawY + (curY + pillH) * hudPerCanvas;
        } else {
            msgHudX0 = -1.0f;
        }

        g.dispose();
    }

    private void drawCallBanner(
            MinecraftClient mc,
            Graphics2D g,
            PhoneNotificationManager.IncomingCallBanner call,
            int pillX,
            int pillY,
            float mx,
            float my
    ) {
        drawPillBackdrop(g, pillX, pillY, CALL_PILL_W, CALL_PILL_H, CALL_PILL_H);

        if (call.isGroup()) {
            com.strenthphone.phone.MessagesDataStore.ConversationThread gt =
                    StrenthphoneClient.messages().findGroupThread(call.groupId());
            if (gt != null && gt.memberUsernames != null && !gt.memberUsernames.isEmpty()) {
                MessagesAppRenderer.drawGroupAvatars(g, gt.memberUsernames, pillX + 20, pillY + 18, 68, StrenthphoneClient.avatars());
            } else {
                BufferedImage avatar = StrenthphoneClient.avatars().getSmallAvatar(call.callerName());
                if (avatar != null) {
                    g.drawImage(avatar, pillX + 20, pillY + 18, 68, 68, null);
                }
            }
        } else {
            BufferedImage avatar = StrenthphoneClient.avatars().getSmallAvatar(call.callerName());
            if (avatar != null) {
                g.drawImage(avatar, pillX + 20, pillY + 18, 68, 68, null);
            }
        }

        String keyLabel = StrenthphoneClient.answerCallKey() != null
                ? StrenthphoneClient.answerCallKey().getBoundKeyLocalizedText().getString()
                : "K";
        String callTitle = call.isGroup() ? call.groupName() : call.callerName();
        String callType = call.isGroup()
                ? (call.video() ? "Group FaceTime" : "Group Call")
                : (call.video() ? "Video Call" : "Voice Call");
        String sub = callType + " · " + keyLabel + " to join";

        int textX = pillX + 104;
        int maxTextW = (CALL_DECLINE_CX - CALL_BTN_R - 16) - textX;
        drawEllipsized(g, callTitle, fontBold26, textX, pillY + 46.0f, maxTextW, new Color(0x11, 0x13, 0x18));
        drawEllipsized(g, sub, fontReg21, textX, pillY + 76.0f, maxTextW, new Color(0x52, 0x56, 0x62));

        int btnCy = pillY + CALL_PILL_H / 2;
        boolean declHover = distSq(mx, my, CALL_DECLINE_CX, btnCy) <= CALL_BTN_R * CALL_BTN_R;
        g.setColor(declHover ? new Color(0xE0, 0x28, 0x20) : new Color(0xFF, 0x3B, 0x30));
        g.fill(new Ellipse2D.Float(CALL_DECLINE_CX - CALL_BTN_R, btnCy - CALL_BTN_R, CALL_BTN_R * 2, CALL_BTN_R * 2));
        if (iconPhoneDownWhite != null) {
            g.drawImage(iconPhoneDownWhite, CALL_DECLINE_CX - 16, btnCy - 16, null);
        }

        boolean ansHover = distSq(mx, my, CALL_ANSWER_CX, btnCy) <= CALL_BTN_R * CALL_BTN_R;
        g.setColor(ansHover ? new Color(0x28, 0xB3, 0x4B) : new Color(0x34, 0xC7, 0x59));
        g.fill(new Ellipse2D.Float(CALL_ANSWER_CX - CALL_BTN_R, btnCy - CALL_BTN_R, CALL_BTN_R * 2, CALL_BTN_R * 2));
        BufferedImage ansIcon = call.video() ? iconVideoAcceptWhite : iconPhoneAcceptWhite;
        if (ansIcon != null) {
            g.drawImage(ansIcon, CALL_ANSWER_CX - 15, btnCy - 15, null);
        }
    }

    private void drawGameInviteBanner(
            Graphics2D g,
            PhoneNotificationManager.IncomingGameInviteBanner invite,
            int pillX,
            int pillY,
            float mx,
            float my
    ) {
        drawPillBackdrop(g, pillX, pillY, CALL_PILL_W, CALL_PILL_H, CALL_PILL_H);

        int avX = pillX + 20;
        int avY = pillY + 18;
        BufferedImage avatar = StrenthphoneClient.avatars().getSmallAvatar(invite.fromUsername());
        if (avatar != null) {
            g.drawImage(avatar, avX, avY, 68, 68, null);
        }
        if (iconTttBadge != null) {
            int bx = avX + 44;
            int by = avY + 44;
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Float(bx - 2, by - 2, 28, 28, 9, 9));
            g.drawImage(iconTttBadge, bx, by, 24, 24, null);
        }

        String accKey = StrenthphoneClient.answerCallKey() != null
                ? StrenthphoneClient.answerCallKey().getBoundKeyLocalizedText().getString()
                : "K";
        String decKey = StrenthphoneClient.declineCallKey() != null
                ? StrenthphoneClient.declineCallKey().getBoundKeyLocalizedText().getString()
                : "N";
        String title = invite.fromUsername() + " · Tic-Tac-Toe";
        String sub = "[" + accKey + "] Accept  ·  [" + decKey + "] Decline";

        int textX = pillX + 104;
        int maxTextW = (CALL_DECLINE_CX - CALL_BTN_R - 16) - textX;
        drawEllipsized(g, title, fontBold24, textX, pillY + 46.0f, maxTextW, new Color(0x11, 0x13, 0x18));
        drawEllipsized(g, sub, fontReg19, textX, pillY + 76.0f, maxTextW, new Color(0x0A, 0x6A, 0xE6));

        int btnCy = pillY + CALL_PILL_H / 2;
        boolean declHover = distSq(mx, my, CALL_DECLINE_CX, btnCy) <= CALL_BTN_R * CALL_BTN_R;
        g.setColor(declHover ? new Color(0xE0, 0x28, 0x20) : new Color(0xFF, 0x3B, 0x30));
        g.fill(new Ellipse2D.Float(CALL_DECLINE_CX - CALL_BTN_R, btnCy - CALL_BTN_R, CALL_BTN_R * 2, CALL_BTN_R * 2));
        if (iconXmarkWhite != null) {
            g.drawImage(iconXmarkWhite, CALL_DECLINE_CX - 15, btnCy - 15, null);
        }

        boolean ansHover = distSq(mx, my, CALL_ANSWER_CX, btnCy) <= CALL_BTN_R * CALL_BTN_R;
        g.setColor(ansHover ? new Color(0x28, 0xB3, 0x4B) : new Color(0x34, 0xC7, 0x59));
        g.fill(new Ellipse2D.Float(CALL_ANSWER_CX - CALL_BTN_R, btnCy - CALL_BTN_R, CALL_BTN_R * 2, CALL_BTN_R * 2));
        if (iconCheckWhite != null) {
            g.drawImage(iconCheckWhite, CALL_ANSWER_CX - 15, btnCy - 15, null);
        }
    }

    private int drawMessageBanner(
            Graphics2D g,
            PhoneNotificationManager.MessageToast msg,
            int pillX,
            int targetY,
            float visibility
    ) {
        TwemojiRegistry twemoji = TwemojiRegistry.get();
        g.setFont(fontReg21);
        FontMetrics bodyFm = g.getFontMetrics();
        int textX = pillX + 100;
        int maxBodyW = MSG_PILL_W - 128;
        List<List<TwemojiRegistry.Segment>> wrapped = twemoji.wrapRichText(msg.previewText(), bodyFm, maxBodyW, 20.0f);
        int lineCount = Math.min(2, Math.max(1, wrapped.size()));
        int pillH = lineCount >= 2 ? 112 : 96;

        int slideOffset = Math.round((1.0f - visibility) * -28.0f);
        int pillY = targetY + slideOffset;
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, MathHelper.clamp(visibility, 0.0f, 1.0f)));

        drawPillBackdrop(g, pillX, pillY, MSG_PILL_W, pillH, 68);

        int avSize = 64;
        int avX = pillX + 20;
        int avY = pillY + (pillH - avSize) / 2;
        if (msg.systemTest()) {
            g.setColor(new Color(0x34, 0xC7, 0x59));
            g.fill(new RoundRectangle2D.Float(avX, avY, avSize, avSize, 18, 18));
            if (iconBellWhite != null) {
                g.drawImage(iconBellWhite, avX + (avSize - 32) / 2, avY + (avSize - 32) / 2, null);
            }
        } else if (msg.groupId() != null && !msg.groupId().isEmpty()) {
            com.strenthphone.phone.MessagesDataStore.ConversationThread gt =
                    StrenthphoneClient.messages().findGroupThread(msg.groupId());
            if (gt != null && gt.memberUsernames != null && !gt.memberUsernames.isEmpty()) {
                MessagesAppRenderer.drawGroupAvatars(g, gt.memberUsernames, avX, avY, avSize, StrenthphoneClient.avatars());
            }
        } else {
            BufferedImage avatar = StrenthphoneClient.avatars().getSmallAvatar(msg.senderName());
            if (avatar != null) {
                g.drawImage(avatar, avX, avY, avSize, avSize, null);
            }
        }

        int badgeX = avX + 42;
        int badgeY = avY + 42;
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(badgeX - 2, badgeY - 2, 26, 26, 10, 10));
        g.setColor(new Color(0x34, 0xC7, 0x59));
        g.fill(new RoundRectangle2D.Float(badgeX, badgeY, 22, 22, 8, 8));
        if (iconBubbleWhite != null) {
            g.drawImage(iconBubbleWhite, badgeX + 4, badgeY + 4, null);
        }

        g.setFont(fontReg19);
        FontMetrics nowFm = g.getFontMetrics();
        String nowStr = "now";
        int nowW = nowFm.stringWidth(nowStr);
        g.setColor(new Color(0x8E, 0x8E, 0x93));
        g.drawString(nowStr, pillX + MSG_PILL_W - 22 - nowW, pillY + 38.0f);

        int maxSenderW = MSG_PILL_W - 100 - nowW - 34;
        drawEllipsized(g, msg.senderName(), fontBold24, textX, pillY + 40.0f, maxSenderW, new Color(0x11, 0x13, 0x18));

        Color bodyColor = new Color(0x22, 0x25, 0x2C);
        float baseLine = pillY + 67.0f;
        for (int i = 0; i < lineCount; i++) {
            twemoji.drawRichLine(g, wrapped.get(i), fontReg21, textX, baseLine + i * 25.0f, bodyColor, 20.0f);
        }
        g.setComposite(AlphaComposite.SrcOver);
        return pillH;
    }

    private static void drawPillBackdrop(Graphics2D g, int x, int y, int w, int h, int arc) {
        g.setColor(new Color(0, 0, 0, 20));
        g.fill(new RoundRectangle2D.Float(x - 1, y + 4, w + 2, h + 2, arc, arc));
        g.setColor(new Color(0, 0, 0, 32));
        g.fill(new RoundRectangle2D.Float(x, y + 2, w, h, arc, arc));
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, arc, arc));
        g.setColor(new Color(0, 0, 0, 22));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Float(x, y, w, h, arc, arc));
    }

    private static void drawEllipsized(Graphics2D g, String text, Font font, float x, float y, float maxW, Color color) {
        if (text == null) {
            return;
        }
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        String s = text;
        if (fm.stringWidth(s) > maxW && maxW > 12) {
            while (s.length() > 1 && fm.stringWidth(s + "...") > maxW) {
                s = s.substring(0, s.length() - 1);
            }
            s = s + "...";
        }
        g.setColor(color);
        g.drawString(s, x, y);
    }

    private void uploadCanvas() {
        NativeImage img = gpuTexture.getImage();
        if (img == null) {
            return;
        }
        int[] src = bufferPixels;
        for (int y = 0; y < CANVAS_H; y++) {
            int row = y * CANVAS_W;
            for (int x = 0; x < CANVAS_W; x++) {
                img.setColorArgb(x, y, src[row + x]);
            }
        }
        gpuTexture.upload();
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - MathHelper.clamp(t, 0.0f, 1.0f);
        return 1.0f - inv * inv * inv;
    }

    private static Font loadFont(String resource) {
        try (InputStream is = PhoneNotificationOverlay.class.getResourceAsStream(resource)) {
            if (is != null) {
                return Font.createFont(Font.TRUETYPE_FONT, is);
            }
        } catch (Exception ignored) {
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 22);
    }

    private static BufferedImage loadIcon(String name) {
        return loadResourceImage("/assets/strenthphone/textures/ui/phone/" + name + ".png");
    }

    private static BufferedImage loadResourceImage(String path) {
        try (InputStream is = PhoneNotificationOverlay.class.getResourceAsStream(path)) {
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
