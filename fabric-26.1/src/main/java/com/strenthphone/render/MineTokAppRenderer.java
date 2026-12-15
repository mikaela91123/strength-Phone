package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.MineTokAppState;
import com.strenthphone.phone.MineTokStore;
import com.strenthphone.phone.PhoneDataStore;
import com.strenthphone.phone.PhotoLibraryStore;
import com.strenthphone.phone.PlayerAvatarCache;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MineTokAppRenderer {
    public static final int TAB_BAR_Y = 776;
    public static final int TAB_BAR_H = 76;

    public static final int TOP_BAR_Y = 54;
    public static final int TOP_BAR_H = 44;
    public static final int MUTE_CX = 36;
    public static final int SEARCH_CX = 474;
    public static final int TOP_BTN_CY = 76;

    public static final int SEARCH_BAR_X = 18;
    public static final int SEARCH_BAR_Y = 104;
    public static final int SEARCH_BAR_W = 476;
    public static final int SEARCH_BAR_H = 40;

    public static final int ACTION_CX = 466;
    public static final int AVATAR_CY = 342;
    public static final int FOLLOW_BADGE_CY = 368;
    public static final int LIKE_CY = 424;
    public static final int COMMENT_CY = 496;
    public static final int BOOKMARK_CY = 568;
    public static final int SHARE_CY = 636;
    public static final int MORE_CY = 696;
    public static final int DISC_CY = 744;

    public static final int COMMENTS_SHEET_Y = 300;
    public static final int COMMENTS_LIST_TOP = 354;
    public static final int COMMENTS_LIST_BOTTOM = 748;
    public static final int COMMENTS_INPUT_X = 18;
    public static final int COMMENTS_INPUT_Y = 782;
    public static final int COMMENTS_INPUT_W = 418;
    public static final int COMMENTS_INPUT_H = 42;
    public static final int COMMENTS_SEND_CX = 472;
    public static final int COMMENTS_SEND_CY = 803;

    public static final int SHARE_SHEET_Y = 430;
    public static final int SHARE_LIST_TOP = 492;
    public static final int SHARE_ROW_H = 62;

    public static final int CREATE_REC_X = 20;
    public static final int CREATE_REC_Y = 114;
    public static final int CREATE_REC_W = 472;
    public static final int CREATE_REC_H = 54;
    public static final int CREATE_GRID_TOP = 212;
    public static final int CREATE_CAPTION_X = 20;
    public static final int CREATE_CAPTION_Y = 396;
    public static final int CREATE_CAPTION_W = 472;
    public static final int CREATE_CAPTION_H = 92;
    public static final int CREATE_POST_X = 20;
    public static final int CREATE_POST_Y = 556;
    public static final int CREATE_POST_W = 472;
    public static final int CREATE_POST_H = 52;

    public static final int PROFILE_FOLLOW_X = 168;
    public static final int PROFILE_FOLLOW_Y = 290;
    public static final int PROFILE_FOLLOW_W = 176;
    public static final int PROFILE_FOLLOW_H = 38;

    private static final Color TIKTOK_PINK = new Color(0xFE, 0x2C, 0x55);
    private static final Color TIKTOK_CYAN = new Color(0x25, 0xF4, 0xEE);
    private static final Color BOOKMARK_GOLD = new Color(0xFA, 0xCE, 0x15);
    private static final Color DANGER_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color TAB_BG = new Color(0x0B, 0x0B, 0x0F);
    private static final Color SHEET_BG = new Color(0x16, 0x16, 0x1C);
    private static final Color CARD_BG = new Color(0x22, 0x22, 0x2A);
    private static final Color TEXT_MUTED = new Color(0x9A, 0x9A, 0xA6);

    public record CommentDeleteHitbox(float x, float y, float w, float h, String commentId) {}
    public record ShareFriendHitbox(float x, float y, float w, float h, String username) {}
    public record UploadVideoHitbox(float x, float y, float w, float h, PhotoLibraryStore.PhotoEntry entry) {}
    public record ProfileVideoHitbox(float x, float y, float w, float h, int index) {}
    public record ProfileDeleteHitbox(float x, float y, float w, float h, String videoId) {}

    private final List<CommentDeleteHitbox> commentDeleteHitboxes = new ArrayList<>();
    private final List<ShareFriendHitbox> shareFriendHitboxes = new ArrayList<>();
    private final List<UploadVideoHitbox> uploadVideoHitboxes = new ArrayList<>();
    private final List<ProfileVideoHitbox> profileVideoHitboxes = new ArrayList<>();
    private final List<ProfileDeleteHitbox> profileDeleteHitboxes = new ArrayList<>();

    private final Font fontBold11;
    private final Font fontReg12;
    private final Font fontBold13;
    private final Font fontReg14;
    private final Font fontBold15;
    private final Font fontReg15;
    private final Font fontBold17;
    private final Font fontBold19;
    private final Font fontBold22;

    private final BufferedImage iconHouseWhite;
    private final BufferedImage iconHouseMuted;
    private final BufferedImage iconFriendsWhite;
    private final BufferedImage iconFriendsMuted;
    private final BufferedImage iconSavedWhite;
    private final BufferedImage iconSavedMuted;
    private final BufferedImage iconProfileWhite;
    private final BufferedImage iconProfileMuted;
    private final BufferedImage iconPlusDark;
    private final BufferedImage iconPlusWhiteTiny;
    private final BufferedImage iconHeartWhite;
    private final BufferedImage iconHeartPink;
    private final BufferedImage iconCommentWhite;
    private final BufferedImage iconBookmarkWhite;
    private final BufferedImage iconBookmarkGold;
    private final BufferedImage iconShareWhite;
    private final BufferedImage iconMusicWhite;
    private final BufferedImage iconPlayBig;
    private final BufferedImage iconPlaySmall;
    private final BufferedImage iconSpeakerOn;
    private final BufferedImage iconSpeakerOff;
    private final BufferedImage iconSearchWhite;
    private final BufferedImage iconSearchMuted;
    private final BufferedImage iconClearMuted;
    private final BufferedImage iconTrashRed;
    private final BufferedImage iconTrashRedSmall;
    private final BufferedImage iconFlagMuted;
    private final BufferedImage iconBackWhite;
    private final BufferedImage iconArrowUpWhite;
    private final BufferedImage iconCameraWhite;

    public MineTokAppRenderer(Font regularBase, Font boldBase) {
        this.fontBold11 = boldBase.deriveFont(11.0f);
        this.fontReg12 = regularBase.deriveFont(12.5f);
        this.fontBold13 = boldBase.deriveFont(13.0f);
        this.fontReg14 = regularBase.deriveFont(14.0f);
        this.fontBold15 = boldBase.deriveFont(15.0f);
        this.fontReg15 = regularBase.deriveFont(15.0f);
        this.fontBold17 = boldBase.deriveFont(17.5f);
        this.fontBold19 = boldBase.deriveFont(19.0f);
        this.fontBold22 = boldBase.deriveFont(22.0f);

        BufferedImage rawHouse = loadIcon("house_fill");
        BufferedImage rawFriends = loadIcon("contacts_fill");
        BufferedImage rawBookmark = loadIcon("bookmark_fill");
        BufferedImage rawPerson = loadIcon("person_fill");
        BufferedImage rawPlus = loadIcon("plus");
        BufferedImage rawHeart = loadIcon("heart_fill");
        BufferedImage rawComment = loadIcon("bubble_fill");
        BufferedImage rawShare = loadIcon("share_arrow_fill");
        BufferedImage rawMusic = loadIcon("music_note");
        BufferedImage rawPlay = loadIcon("play_fill");
        BufferedImage rawSpeakerOn = loadIcon("speaker_fill");
        BufferedImage rawSpeakerOff = loadIcon("speaker_slash_fill");
        BufferedImage rawSearch = loadIcon("search");
        BufferedImage rawClear = loadIcon("xmark_circle_fill");
        BufferedImage rawTrash = loadIcon("trash");
        BufferedImage rawFlag = loadIcon("flag_fill");
        BufferedImage rawBack = loadIcon("chevron_left");
        BufferedImage rawArrowUp = loadIcon("arrow_up");
        BufferedImage rawCamera = loadIcon("camera_fill");

        this.iconHouseWhite = tinted(rawHouse, 24, 24, Color.WHITE);
        this.iconHouseMuted = tinted(rawHouse, 24, 24, TEXT_MUTED);
        this.iconFriendsWhite = tinted(rawFriends, 24, 24, Color.WHITE);
        this.iconFriendsMuted = tinted(rawFriends, 24, 24, TEXT_MUTED);
        this.iconSavedWhite = tinted(rawBookmark, 22, 22, Color.WHITE);
        this.iconSavedMuted = tinted(rawBookmark, 22, 22, TEXT_MUTED);
        this.iconProfileWhite = tinted(rawPerson, 24, 24, Color.WHITE);
        this.iconProfileMuted = tinted(rawPerson, 24, 24, TEXT_MUTED);
        this.iconPlusDark = tinted(rawPlus, 20, 20, new Color(0x11, 0x13, 0x18));
        this.iconPlusWhiteTiny = tinted(rawPlus, 13, 13, Color.WHITE);
        this.iconHeartWhite = tinted(rawHeart, 34, 34, Color.WHITE);
        this.iconHeartPink = tinted(rawHeart, 34, 34, TIKTOK_PINK);
        this.iconCommentWhite = tinted(rawComment, 33, 33, Color.WHITE);
        this.iconBookmarkWhite = tinted(rawBookmark, 30, 30, Color.WHITE);
        this.iconBookmarkGold = tinted(rawBookmark, 30, 30, BOOKMARK_GOLD);
        this.iconShareWhite = tinted(rawShare, 32, 32, Color.WHITE);
        this.iconMusicWhite = tinted(rawMusic, 16, 16, Color.WHITE);
        this.iconPlayBig = tinted(rawPlay, 66, 66, new Color(255, 255, 255, 215));
        this.iconPlaySmall = tinted(rawPlay, 14, 14, Color.WHITE);
        this.iconSpeakerOn = tinted(rawSpeakerOn, 22, 22, Color.WHITE);
        this.iconSpeakerOff = tinted(rawSpeakerOff, 22, 22, TIKTOK_PINK);
        this.iconSearchWhite = tinted(rawSearch, 23, 23, Color.WHITE);
        this.iconSearchMuted = tinted(rawSearch, 18, 18, TEXT_MUTED);
        this.iconClearMuted = tinted(rawClear, 22, 22, TEXT_MUTED);
        this.iconTrashRed = tinted(rawTrash, 24, 24, DANGER_RED);
        this.iconTrashRedSmall = tinted(rawTrash, 18, 18, DANGER_RED);
        this.iconFlagMuted = tinted(rawFlag, 22, 22, new Color(255, 255, 255, 195));
        this.iconBackWhite = tinted(rawBack, 22, 22, Color.WHITE);
        this.iconArrowUpWhite = tinted(rawArrowUp, 20, 20, Color.WHITE);
        this.iconCameraWhite = tinted(rawCamera, 22, 22, Color.WHITE);
    }

    public List<CommentDeleteHitbox> commentDeleteHitboxes() {
        return commentDeleteHitboxes;
    }

    public List<ShareFriendHitbox> shareFriendHitboxes() {
        return shareFriendHitboxes;
    }

    public List<UploadVideoHitbox> uploadVideoHitboxes() {
        return uploadVideoHitboxes;
    }

    public List<ProfileVideoHitbox> profileVideoHitboxes() {
        return profileVideoHitboxes;
    }

    public List<ProfileDeleteHitbox> profileDeleteHitboxes() {
        return profileDeleteHitboxes;
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            MineTokAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer
    ) {
        commentDeleteHitboxes.clear();
        shareFriendHitboxes.clear();
        uploadVideoHitboxes.clear();
        profileVideoHitboxes.clear();
        profileDeleteHitboxes.clear();

        if (state.createOpen) {
            renderCreateOverlay(g, mx, my, state, statusBarDrawer, draggingHomeBar);
            renderToast(g, state);
            return;
        }

        if (state.bottomTab == MineTokAppState.BottomTab.PROFILE && !state.watchingProfileFeed) {
            renderProfileView(g, mx, my, state, statusBarDrawer, draggingHomeBar);
            renderToast(g, state);
            return;
        }

        renderFeedView(g, mx, my, state, animTime, statusBarDrawer, draggingHomeBar);
        if (state.commentsOpen) {
            renderCommentsSheet(g, mx, my, state);
        } else if (state.shareOpen) {
            renderShareSheet(g, mx, my, state);
        }
        renderToast(g, state);
    }

    private void renderFeedView(
            Graphics2D g,
            float mx,
            float my,
            MineTokAppState state,
            float animTime,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            boolean draggingHomeBar
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);

        MineTokAppState.VideoPost video = state.currentVideo();
        MineTokStore store = StrenthphoneClient.mineTokStore();

        if (video != null && store != null) {
            int posMs = state.currentPositionMs();
            BufferedImage frame = store.getFrameAt(video.id, video.videoKey, posMs);
            if (frame != null) {
                drawCover(g, frame, 0, 0, w, TAB_BAR_Y);
            } else {
                g.setPaint(new GradientPaint(0, 0, new Color(0x14, 0x14, 0x1C), 0, TAB_BAR_Y, new Color(0x06, 0x06, 0x0A)));
                g.fillRect(0, 0, w, TAB_BAR_Y);
                String loadLabel = store.isDownloading(video.id) ? "Loading clip..." : "Buffering...";
                drawCenteredPill(g, loadLabel, w * 0.5f, 390, new Color(0, 0, 0, 160), Color.WHITE);
            }
        } else {
            g.setPaint(new GradientPaint(0, 0, new Color(0x16, 0x16, 0x20), 0, TAB_BAR_Y, new Color(0x08, 0x08, 0x0D)));
            g.fillRect(0, 0, w, TAB_BAR_Y);
            if (state.loadingFeed) {
                drawCenteredPill(g, "Loading feed...", w * 0.5f, 388, new Color(255, 255, 255, 24), Color.WHITE);
            } else if (!state.feedError.isEmpty()) {
                drawCenteredText(g, state.feedError, fontBold17, w * 0.5f, 382, new Color(255, 120, 120));
                drawCenteredText(g, "Tap For You to retry", fontReg14, w * 0.5f, 412, TEXT_MUTED);
            } else {
                String emptyTitle = switch (state.bottomTab) {
                    case FRIENDS -> "No friend clips yet";
                    case SAVED -> "No saved clips yet";
                    default -> state.homeFeed == MineTokAppState.HomeFeed.FOLLOWING ? "Follow creators to see clips" : "No clips yet";
                };
                drawCenteredText(g, emptyTitle, fontBold19, w * 0.5f, 376, Color.WHITE);
                drawCenteredText(g, "Tap + below to post your first clip", fontReg14, w * 0.5f, 408, TEXT_MUTED);
            }
        }

        g.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 175), 0, 148, new Color(0, 0, 0, 0)));
        g.fillRect(0, 0, w, 148);
        g.setPaint(new GradientPaint(0, 560, new Color(0, 0, 0, 0), 0, TAB_BAR_Y, new Color(0, 0, 0, 215)));
        g.fillRect(0, 560, w, TAB_BAR_Y - 560);

        statusBarDrawer.draw(g, true, false);
        renderTopBar(g, state);

        if (video != null) {
            if (state.paused && !state.commentsOpen && !state.shareOpen) {
                g.setColor(new Color(0, 0, 0, 92));
                g.fill(new Ellipse2D.Float(w * 0.5f - 48, 342, 96, 96));
                if (iconPlayBig != null) {
                    g.drawImage(iconPlayBig, Math.round(w * 0.5f - 30), 357, null);
                }
            }
            renderRightActionBar(g, video, state, animTime);
            renderBottomMetadata(g, video, state, store);
        }

        renderBottomTabBar(g, state, draggingHomeBar);
    }

    private void renderTopBar(Graphics2D g, MineTokAppState state) {
        int w = PhoneScreenCanvas.WIDTH;
        if (state.watchingProfileFeed) {
            if (iconBackWhite != null) {
                g.drawImage(iconBackWhite, MUTE_CX - 11, TOP_BTN_CY - 11, null);
            }
            String title = "@" + (state.profile != null && !state.profile.username.isEmpty() ? state.profile.username : "Profile");
            drawCenteredShadowText(g, title, fontBold17, w * 0.5f, TOP_BTN_CY + 6, Color.WHITE);
        } else {
            BufferedImage spk = state.muted ? iconSpeakerOff : iconSpeakerOn;
            if (spk != null) {
                g.drawImage(spk, MUTE_CX - 11, TOP_BTN_CY - 11, null);
            }
            if (state.bottomTab == MineTokAppState.BottomTab.HOME) {
                boolean following = state.homeFeed == MineTokAppState.HomeFeed.FOLLOWING;
                Color folColor = following ? Color.WHITE : new Color(255, 255, 255, 165);
                Color fyColor = !following ? Color.WHITE : new Color(255, 255, 255, 165);
                drawCenteredShadowText(g, "Following", fontBold17, 198, TOP_BTN_CY + 6, folColor);
                drawCenteredShadowText(g, "For You", fontBold17, 314, TOP_BTN_CY + 6, fyColor);
                g.setColor(Color.WHITE);
                int barX = following ? 176 : 292;
                g.fill(new RoundRectangle2D.Float(barX, TOP_BTN_CY + 14, 44, 3, 3, 3));
            } else {
                String label = state.bottomTab == MineTokAppState.BottomTab.FRIENDS ? "Friends" : "Saved";
                drawCenteredShadowText(g, label, fontBold17, w * 0.5f, TOP_BTN_CY + 6, Color.WHITE);
            }
        }

        if (iconSearchWhite != null) {
            g.drawImage(iconSearchWhite, SEARCH_CX - 12, TOP_BTN_CY - 12, null);
        }

        if (state.searchOpen) {
            g.setColor(new Color(18, 18, 24, 228));
            g.fill(new RoundRectangle2D.Float(SEARCH_BAR_X, SEARCH_BAR_Y, SEARCH_BAR_W, SEARCH_BAR_H, 20, 20));
            g.setColor(state.searchFocused ? TIKTOK_PINK : new Color(255, 255, 255, 45));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new RoundRectangle2D.Float(SEARCH_BAR_X, SEARCH_BAR_Y, SEARCH_BAR_W, SEARCH_BAR_H, 20, 20));
            if (iconSearchMuted != null) {
                g.drawImage(iconSearchMuted, SEARCH_BAR_X + 12, SEARCH_BAR_Y + 11, null);
            }
            String txt = state.searchQuery.isEmpty()
                    ? (state.searchFocused ? "|" : "Search captions or @creators...")
                    : (state.searchQuery + (state.searchFocused ? "|" : ""));
            g.setFont(fontReg15);
            g.setColor(state.searchQuery.isEmpty() && !state.searchFocused ? TEXT_MUTED : Color.WHITE);
            g.drawString(truncate(g, txt, SEARCH_BAR_W - 84), SEARCH_BAR_X + 38, SEARCH_BAR_Y + 25);
            if (iconClearMuted != null) {
                g.drawImage(iconClearMuted, SEARCH_BAR_X + SEARCH_BAR_W - 32, SEARCH_BAR_Y + 9, null);
            }
        }
    }

    private void renderRightActionBar(Graphics2D g, MineTokAppState.VideoPost v, MineTokAppState state, float animTime) {
        drawCircularAvatar(g, v.authorUsername, ACTION_CX, AVATAR_CY, 50, Color.WHITE, 2.2f);
        if (!v.isOwner && !v.following) {
            g.setColor(TIKTOK_PINK);
            g.fill(new Ellipse2D.Float(ACTION_CX - 11, FOLLOW_BADGE_CY - 11, 22, 22));
            if (iconPlusWhiteTiny != null) {
                g.drawImage(iconPlusWhiteTiny, ACTION_CX - 6, FOLLOW_BADGE_CY - 6, null);
            }
        }

        BufferedImage heart = v.liked ? iconHeartPink : iconHeartWhite;
        if (heart != null) {
            g.drawImage(heart, ACTION_CX - 17, LIKE_CY - 17, null);
        }
        drawCenteredShadowText(g, formatCount(v.likesCount), fontBold13, ACTION_CX, LIKE_CY + 30, Color.WHITE);

        if (iconCommentWhite != null) {
            g.drawImage(iconCommentWhite, ACTION_CX - 16, COMMENT_CY - 16, null);
        }
        drawCenteredShadowText(g, formatCount(v.commentsCount), fontBold13, ACTION_CX, COMMENT_CY + 30, Color.WHITE);

        BufferedImage bm = v.bookmarked ? iconBookmarkGold : iconBookmarkWhite;
        if (bm != null) {
            g.drawImage(bm, ACTION_CX - 15, BOOKMARK_CY - 15, null);
        }
        drawCenteredShadowText(g, formatCount(v.bookmarksCount), fontBold13, ACTION_CX, BOOKMARK_CY + 30, Color.WHITE);

        if (iconShareWhite != null) {
            g.drawImage(iconShareWhite, ACTION_CX - 16, SHARE_CY - 16, null);
        }
        drawCenteredShadowText(g, "Share", fontBold11, ACTION_CX, SHARE_CY + 28, Color.WHITE);

        if (v.isOwner) {
            if (iconTrashRed != null) {
                g.drawImage(iconTrashRed, ACTION_CX - 12, MORE_CY - 12, null);
            }
        } else {
            if (iconFlagMuted != null) {
                g.drawImage(iconFlagMuted, ACTION_CX - 11, MORE_CY - 11, null);
            }
        }

        AffineTransform saved = g.getTransform();
        if (!state.paused) {
            g.rotate(animTime * 1.65, ACTION_CX, DISC_CY);
        }
        g.setColor(new Color(0x1C, 0x1C, 0x22));
        g.fill(new Ellipse2D.Float(ACTION_CX - 20, DISC_CY - 20, 40, 40));
        g.setColor(new Color(0x3A, 0x3A, 0x44));
        g.setStroke(new BasicStroke(2.0f));
        g.draw(new Ellipse2D.Float(ACTION_CX - 19, DISC_CY - 19, 38, 38));
        drawCircularAvatar(g, v.authorUsername, ACTION_CX, DISC_CY, 20, new Color(0x11, 0x11, 0x14), 1.0f);
        g.setTransform(saved);
    }

    private void renderBottomMetadata(Graphics2D g, MineTokAppState.VideoPost v, MineTokAppState state, MineTokStore store) {
        int leftX = 18;
        int maxW = 398;

        drawShadowText(g, "@" + v.authorUsername, fontBold17, leftX, 666, Color.WHITE);

        List<String> lines = wrapText(g, fontReg15, v.caption == null ? "" : v.caption, maxW, 2);
        int capY = 692;
        for (String line : lines) {
            drawShadowText(g, line, fontReg15, leftX, capY, new Color(242, 242, 247));
            capY += 21;
        }

        int musicY = 746;
        if (iconMusicWhite != null) {
            g.drawImage(iconMusicWhite, leftX, musicY - 13, null);
        }
        String soundLabel = truncate(g, fontReg14, "Original sound - " + v.authorUsername, maxW - 26);
        drawShadowText(g, soundLabel, fontReg14, leftX + 22, musicY, Color.WHITE);

        int dur = store != null ? store.durationMs(v.id, v.durationMs) : Math.max(400, v.durationMs);
        int pos = state.currentPositionMs();
        float frac = dur > 0 ? Math.max(0.0f, Math.min(1.0f, pos / (float) dur)) : 0.0f;
        g.setColor(new Color(255, 255, 255, 65));
        g.fillRect(0, TAB_BAR_Y - 3, PhoneScreenCanvas.WIDTH, 3);
        g.setColor(Color.WHITE);
        g.fillRect(0, TAB_BAR_Y - 3, Math.round(PhoneScreenCanvas.WIDTH * frac), 3);
    }

    private void renderBottomTabBar(Graphics2D g, MineTokAppState state, boolean draggingHomeBar) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        g.setColor(TAB_BG);
        g.fillRect(0, TAB_BAR_Y, w, h - TAB_BAR_Y);
        g.setColor(new Color(255, 255, 255, 28));
        g.fillRect(0, TAB_BAR_Y, w, 1);

        int slotW = w / 5;
        int iconY = TAB_BAR_Y + 12;
        int labelY = TAB_BAR_Y + 52;

        drawNavTab(g, 0, slotW, iconY, labelY, "Home",
                state.bottomTab == MineTokAppState.BottomTab.HOME ? iconHouseWhite : iconHouseMuted,
                state.bottomTab == MineTokAppState.BottomTab.HOME);
        drawNavTab(g, 1, slotW, iconY, labelY, "Friends",
                state.bottomTab == MineTokAppState.BottomTab.FRIENDS ? iconFriendsWhite : iconFriendsMuted,
                state.bottomTab == MineTokAppState.BottomTab.FRIENDS);

        int plusCx = w / 2;
        int plusCy = TAB_BAR_Y + 32;
        g.setColor(TIKTOK_CYAN);
        g.fill(new RoundRectangle2D.Float(plusCx - 31, plusCy - 17, 54, 34, 12, 12));
        g.setColor(TIKTOK_PINK);
        g.fill(new RoundRectangle2D.Float(plusCx - 23, plusCy - 17, 54, 34, 12, 12));
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(plusCx - 27, plusCy - 17, 54, 34, 12, 12));
        if (iconPlusDark != null) {
            g.drawImage(iconPlusDark, plusCx - 10, plusCy - 10, null);
        }

        drawNavTab(g, 3, slotW, iconY, labelY, "Saved",
                state.bottomTab == MineTokAppState.BottomTab.SAVED ? iconSavedWhite : iconSavedMuted,
                state.bottomTab == MineTokAppState.BottomTab.SAVED);
        drawNavTab(g, 4, slotW, iconY, labelY, "Profile",
                state.bottomTab == MineTokAppState.BottomTab.PROFILE ? iconProfileWhite : iconProfileMuted,
                state.bottomTab == MineTokAppState.BottomTab.PROFILE);

        drawHomeBar(g, draggingHomeBar);
    }

    private void drawNavTab(Graphics2D g, int idx, int slotW, int iconY, int labelY, String label, BufferedImage icon, boolean active) {
        int cx = idx * slotW + slotW / 2;
        if (icon != null) {
            g.drawImage(icon, cx - icon.getWidth() / 2, iconY, null);
        }
        drawCenteredText(g, label, fontBold11, cx, labelY, active ? Color.WHITE : TEXT_MUTED);
    }

    private void renderCommentsSheet(Graphics2D g, float mx, float my, MineTokAppState state) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(new Color(0, 0, 0, 140));
        g.fillRect(0, 0, w, h);

        g.setColor(SHEET_BG);
        g.fill(new RoundRectangle2D.Float(0, COMMENTS_SHEET_Y, w, h - COMMENTS_SHEET_Y + 24, 26, 26));

        int count = state.currentVideo() != null ? state.currentVideo().commentsCount : state.comments.size();
        drawCenteredText(g, count + (count == 1 ? " comment" : " comments"), fontBold15, w * 0.5f, COMMENTS_SHEET_Y + 32, Color.WHITE);
        if (iconClearMuted != null) {
            g.drawImage(iconClearMuted, 466, COMMENTS_SHEET_Y + 14, null);
        }
        g.setColor(new Color(255, 255, 255, 22));
        g.fillRect(0, COMMENTS_SHEET_Y + 50, w, 1);

        Shape oldClip = g.getClip();
        g.setClip(0, COMMENTS_LIST_TOP, w, COMMENTS_LIST_BOTTOM - COMMENTS_LIST_TOP);
        if (state.loadingComments) {
            drawCenteredText(g, "Loading comments...", fontReg14, w * 0.5f, COMMENTS_LIST_TOP + 64, TEXT_MUTED);
        } else if (state.comments.isEmpty()) {
            drawCenteredText(g, "Be the first to comment!", fontReg15, w * 0.5f, COMMENTS_LIST_TOP + 68, TEXT_MUTED);
        } else {
            float y = COMMENTS_LIST_TOP + 12 - state.commentsScroll;
            for (MineTokAppState.CommentItem c : state.comments) {
                List<String> lines = wrapText(g, fontReg14, c.text(), c.canDelete() ? 360 : 412, 3);
                float rowH = Math.max(58, 34 + lines.size() * 19);
                if (y + rowH >= COMMENTS_LIST_TOP && y <= COMMENTS_LIST_BOTTOM) {
                    drawCircularAvatar(g, c.authorUsername(), 36, Math.round(y + 20), 34, null, 0f);
                    g.setFont(fontBold13);
                    g.setColor(TEXT_MUTED);
                    g.drawString("@" + c.authorUsername() + " · " + relativeTime(c.createdAt()), 64, Math.round(y + 16));
                    g.setFont(fontReg14);
                    g.setColor(Color.WHITE);
                    int ly = Math.round(y + 36);
                    for (String line : lines) {
                        g.drawString(line, 64, ly);
                        ly += 19;
                    }
                    if (c.canDelete()) {
                        float dx = 460;
                        float dy = y + 8;
                        if (iconTrashRedSmall != null) {
                            g.drawImage(iconTrashRedSmall, Math.round(dx + 7), Math.round(dy + 7), null);
                        }
                        commentDeleteHitboxes.add(new CommentDeleteHitbox(dx, dy, 34, 34, c.id()));
                    }
                }
                y += rowH + 6;
            }
        }
        g.setClip(oldClip);

        if (state.commentError != null && !state.commentError.isEmpty()) {
            g.setColor(new Color(0xFF, 0x3B, 0x30, 42));
            g.fill(new RoundRectangle2D.Float(18, 748, w - 36, 26, 10, 10));
            drawCenteredText(g, truncate(g, fontBold11, state.commentError, w - 52), fontBold11, w * 0.5f, 765, new Color(0xFF, 0x69, 0x61));
        }

        g.setColor(CARD_BG);
        g.fill(new RoundRectangle2D.Float(COMMENTS_INPUT_X, COMMENTS_INPUT_Y, COMMENTS_INPUT_W, COMMENTS_INPUT_H, 21, 21));
        if (state.commentFocused) {
            g.setColor(TIKTOK_PINK);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new RoundRectangle2D.Float(COMMENTS_INPUT_X, COMMENTS_INPUT_Y, COMMENTS_INPUT_W, COMMENTS_INPUT_H, 21, 21));
        }
        String draft = state.commentDraft.isEmpty()
                ? (state.commentFocused ? "|" : "Add comment...")
                : (state.commentDraft + (state.commentFocused ? "|" : ""));
        g.setFont(fontReg14);
        g.setColor(state.commentDraft.isEmpty() && !state.commentFocused ? TEXT_MUTED : Color.WHITE);
        g.drawString(truncate(g, fontReg14, draft, COMMENTS_INPUT_W - 28), COMMENTS_INPUT_X + 16, COMMENTS_INPUT_Y + 26);

        boolean canSend = !state.commentDraft.trim().isEmpty() && !state.postingComment;
        g.setColor(canSend ? TIKTOK_PINK : new Color(0x36, 0x36, 0x42));
        g.fill(new Ellipse2D.Float(COMMENTS_SEND_CX - 21, COMMENTS_SEND_CY - 21, 42, 42));
        if (iconArrowUpWhite != null) {
            g.drawImage(iconArrowUpWhite, COMMENTS_SEND_CX - 10, COMMENTS_SEND_CY - 10, null);
        }

        drawHomeBar(g, false);
    }

    private void renderShareSheet(Graphics2D g, float mx, float my, MineTokAppState state) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(new Color(0, 0, 0, 140));
        g.fillRect(0, 0, w, h);

        g.setColor(SHEET_BG);
        g.fill(new RoundRectangle2D.Float(0, SHARE_SHEET_Y, w, h - SHARE_SHEET_Y + 24, 26, 26));
        drawCenteredText(g, "Share to Friend", fontBold17, w * 0.5f, SHARE_SHEET_Y + 34, Color.WHITE);
        if (iconClearMuted != null) {
            g.drawImage(iconClearMuted, 466, SHARE_SHEET_Y + 14, null);
        }
        g.setColor(new Color(255, 255, 255, 22));
        g.fillRect(0, SHARE_SHEET_Y + 54, w, 1);

        List<PhoneDataStore.MutualContact> friends = StrenthphoneClient.phoneData().contacts();
        Shape oldClip = g.getClip();
        g.setClip(0, SHARE_LIST_TOP, w, h - SHARE_LIST_TOP - 32);
        if (friends.isEmpty()) {
            drawCenteredText(g, "Add friends in Contacts to share clips", fontReg14, w * 0.5f, SHARE_LIST_TOP + 84, TEXT_MUTED);
        } else {
            float y = SHARE_LIST_TOP - state.shareScroll;
            for (PhoneDataStore.MutualContact f : friends) {
                if (y + SHARE_ROW_H >= SHARE_LIST_TOP && y <= h - 32) {
                    drawCircularAvatar(g, f.username(), 44, Math.round(y + SHARE_ROW_H * 0.5f), 40, null, 0f);
                    g.setFont(fontBold15);
                    g.setColor(Color.WHITE);
                    g.drawString(f.username(), 76, Math.round(y + 30));
                    g.setFont(fontReg12);
                    g.setColor(f.online() ? new Color(0x34, 0xC7, 0x59) : TEXT_MUTED);
                    g.drawString(f.online() ? "Online" : "Offline", 76, Math.round(y + 48));

                    float bx = w - 104;
                    float by = y + 14;
                    g.setColor(TIKTOK_PINK);
                    g.fill(new RoundRectangle2D.Float(bx, by, 84, 34, 17, 17));
                    drawCenteredText(g, "Send", fontBold13, bx + 42, by + 22, Color.WHITE);
                    shareFriendHitboxes.add(new ShareFriendHitbox(16, y, w - 32, SHARE_ROW_H, f.username()));
                }
                y += SHARE_ROW_H;
            }
        }
        g.setClip(oldClip);
        drawHomeBar(g, false);
    }

    private void renderCreateOverlay(
            Graphics2D g,
            float mx,
            float my,
            MineTokAppState state,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            boolean draggingHomeBar
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        g.setColor(TAB_BG);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, false);

        g.setFont(fontReg15);
        g.setColor(Color.WHITE);
        g.drawString("Cancel", 20, 82);
        drawCenteredText(g, "Post to MineTok", fontBold17, w * 0.5f, 82, Color.WHITE);
        boolean canPost = state.selectedUploadVideo != null && !state.uploading;
        g.setFont(fontBold15);
        g.setColor(canPost ? TIKTOK_PINK : TEXT_MUTED);
        g.drawString("Post", w - 58, 82);

        g.setColor(new Color(0xFE, 0x2C, 0x55, 34));
        g.fill(new RoundRectangle2D.Float(CREATE_REC_X, CREATE_REC_Y, CREATE_REC_W, CREATE_REC_H, 16, 16));
        g.setColor(TIKTOK_PINK);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Float(CREATE_REC_X, CREATE_REC_Y, CREATE_REC_W, CREATE_REC_H, 16, 16));
        if (iconCameraWhite != null) {
            g.drawImage(iconCameraWhite, CREATE_REC_X + 124, CREATE_REC_Y + 16, null);
        }
        g.setFont(fontBold15);
        g.setColor(Color.WHITE);
        g.drawString("Record New Video", CREATE_REC_X + 158, CREATE_REC_Y + 33);

        if (state.selectedUploadVideo == null) {
            g.setFont(fontBold15);
            g.setColor(Color.WHITE);
            g.drawString("Your Recorded Videos", 20, 198);

            List<PhotoLibraryStore.PhotoEntry> videos = new ArrayList<>();
            for (PhotoLibraryStore.PhotoEntry e : StrenthphoneClient.photos().allMedia()) {
                if (e.video()) {
                    videos.add(e);
                }
            }

            Shape oldClip = g.getClip();
            g.setClip(0, CREATE_GRID_TOP, w, h - CREATE_GRID_TOP - 32);
            if (videos.isEmpty()) {
                drawCenteredText(g, "No recorded videos yet", fontBold17, w * 0.5f, 360, Color.WHITE);
                drawCenteredText(g, "Tap 'Record New Video' above to film a clip!", fontReg14, w * 0.5f, 392, TEXT_MUTED);
            } else {
                int cols = 3;
                int gap = 4;
                int tileW = (w - 40 - gap * (cols - 1)) / cols;
                int tileH = 196;
                for (int i = 0; i < videos.size(); i++) {
                    PhotoLibraryStore.PhotoEntry entry = videos.get(i);
                    int col = i % cols;
                    int row = i / cols;
                    float tx = 20 + col * (tileW + gap);
                    float ty = CREATE_GRID_TOP + row * (tileH + gap) - state.createPickerScroll;
                    if (ty + tileH < CREATE_GRID_TOP || ty > h - 32) {
                        continue;
                    }
                    g.setColor(CARD_BG);
                    g.fill(new RoundRectangle2D.Float(tx, ty, tileW, tileH, 10, 10));
                    BufferedImage thumb = StrenthphoneClient.photos().getGridThumbnail(entry);
                    if (thumb != null) {
                        Shape tileClip = g.getClip();
                        g.setClip(new RoundRectangle2D.Float(tx, ty, tileW, tileH, 10, 10));
                        drawCover(g, thumb, Math.round(tx), Math.round(ty), tileW, tileH);
                        g.setClip(tileClip);
                    }
                    g.setColor(new Color(0, 0, 0, 155));
                    g.fill(new RoundRectangle2D.Float(tx + tileW - 56, ty + tileH - 26, 48, 20, 8, 8));
                    drawCenteredText(g, entry.formattedDuration(), fontBold11, tx + tileW - 32, ty + tileH - 12, Color.WHITE);
                    if (entry.durationMs() > 15_000) {
                        g.setColor(new Color(0xFE, 0x2C, 0x55, 210));
                        g.fill(new RoundRectangle2D.Float(tx + 6, ty + 6, 74, 18, 6, 6));
                        drawCenteredText(g, "Trims 15s", fontBold11, tx + 43, ty + 19, Color.WHITE);
                    }
                    uploadVideoHitboxes.add(new UploadVideoHitbox(tx, ty, tileW, tileH, entry));
                }
            }
            g.setClip(oldClip);
        } else {
            PhotoLibraryStore.PhotoEntry sel = state.selectedUploadVideo;
            g.setColor(CARD_BG);
            g.fill(new RoundRectangle2D.Float(20, 190, 128, 182, 14, 14));
            BufferedImage thumb = StrenthphoneClient.photos().getGridThumbnail(sel);
            if (thumb != null) {
                Shape old = g.getClip();
                g.setClip(new RoundRectangle2D.Float(20, 190, 128, 182, 14, 14));
                drawCover(g, thumb, 20, 190, 128, 182);
                g.setClip(old);
            }
            g.setFont(fontBold17);
            g.setColor(Color.WHITE);
            g.drawString("Selected Clip", 168, 224);
            g.setFont(fontReg14);
            g.setColor(TEXT_MUTED);
            g.drawString("Duration: " + sel.formattedDuration() + (sel.durationMs() > 15_000 ? " (trimmed to 15s)" : ""), 168, 250);
            g.drawString("Auto-compressed with mic audio", 168, 274);

            g.setColor(CARD_BG);
            g.fill(new RoundRectangle2D.Float(168, 304, 134, 36, 18, 18));
            drawCenteredText(g, "Change Video", fontBold13, 235, 327, Color.WHITE);

            g.setColor(CARD_BG);
            g.fill(new RoundRectangle2D.Float(CREATE_CAPTION_X, CREATE_CAPTION_Y, CREATE_CAPTION_W, CREATE_CAPTION_H, 16, 16));
            if (state.captionFocused) {
                g.setColor(TIKTOK_PINK);
                g.setStroke(new BasicStroke(1.5f));
                g.draw(new RoundRectangle2D.Float(CREATE_CAPTION_X, CREATE_CAPTION_Y, CREATE_CAPTION_W, CREATE_CAPTION_H, 16, 16));
            }
            String capText = state.captionDraft.isEmpty()
                    ? (state.captionFocused ? "|" : "Write a caption... (max 120 chars)")
                    : (state.captionDraft + (state.captionFocused ? "|" : ""));
            g.setColor(state.captionDraft.isEmpty() && !state.captionFocused ? TEXT_MUTED : Color.WHITE);
            List<String> capLines = wrapText(g, fontReg15, capText, CREATE_CAPTION_W - 28, 3);
            int cy = CREATE_CAPTION_Y + 28;
            for (String line : capLines) {
                g.setFont(fontReg15);
                g.drawString(line, CREATE_CAPTION_X + 14, cy);
                cy += 22;
            }
            g.setFont(fontReg12);
            g.setColor(TEXT_MUTED);
            g.drawString(state.captionDraft.length() + "/120", CREATE_CAPTION_X + CREATE_CAPTION_W - 54, CREATE_CAPTION_Y + CREATE_CAPTION_H + 20);

            if (!state.uploadStatus.isEmpty()) {
                drawCenteredText(g, state.uploadStatus, fontBold13, w * 0.5f, 536, state.uploading ? Color.WHITE : DANGER_RED);
            }

            g.setColor(state.uploading ? new Color(0x55, 0x26, 0x33) : TIKTOK_PINK);
            g.fill(new RoundRectangle2D.Float(CREATE_POST_X, CREATE_POST_Y, CREATE_POST_W, CREATE_POST_H, 16, 16));
            drawCenteredText(g, state.uploading ? "Uploading..." : "Post to MineTok", fontBold17, w * 0.5f, CREATE_POST_Y + 32, Color.WHITE);
        }

        drawHomeBar(g, draggingHomeBar);
    }

    private void renderProfileView(
            Graphics2D g,
            float mx,
            float my,
            MineTokAppState state,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            boolean draggingHomeBar
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        g.setColor(new Color(0x0E, 0x0E, 0x13));
        g.fillRect(0, 0, w, h);

        statusBarDrawer.draw(g, true, false);
        MineTokAppState.ProfileData p = state.profile;
        String uname = p != null && !p.username.isEmpty() ? p.username : "Profile";

        if (p != null && !p.isSelf && iconBackWhite != null) {
            g.drawImage(iconBackWhite, 22, 65, null);
        }
        drawCenteredText(g, "@" + uname, fontBold17, w * 0.5f, 82, Color.WHITE);
        g.setColor(new Color(255, 255, 255, 18));
        g.fillRect(0, 102, w, 1);

        drawCircularAvatar(g, uname, w / 2, 158, 86, new Color(255, 255, 255, 50), 2.0f);
        drawCenteredText(g, "@" + uname, fontBold17, w * 0.5f, 222, Color.WHITE);

        int following = p != null ? p.followingCount : 0;
        int followers = p != null ? p.followersCount : 0;
        int likes = p != null ? p.totalLikes : 0;
        drawStatCol(g, 118, 254, formatCount(following), "Following");
        drawStatCol(g, 256, 254, formatCount(followers), "Followers");
        drawStatCol(g, 394, 254, formatCount(likes), "Likes");

        int gridTop = 298;
        if (p != null && !p.isSelf) {
            g.setColor(p.isFollowing ? CARD_BG : TIKTOK_PINK);
            g.fill(new RoundRectangle2D.Float(PROFILE_FOLLOW_X, PROFILE_FOLLOW_Y, PROFILE_FOLLOW_W, PROFILE_FOLLOW_H, 10, 10));
            drawCenteredText(g, p.isFollowing ? "Following" : "Follow", fontBold15, w * 0.5f, PROFILE_FOLLOW_Y + 24, Color.WHITE);
            gridTop = 344;
        }

        g.setColor(new Color(255, 255, 255, 22));
        g.fillRect(0, gridTop - 6, w, 1);

        Shape oldClip = g.getClip();
        g.setClip(0, gridTop, w, TAB_BAR_Y - gridTop);
        if (state.loadingProfile) {
            drawCenteredText(g, "Loading profile...", fontReg14, w * 0.5f, gridTop + 90, TEXT_MUTED);
        } else if (p == null || p.videos == null || p.videos.isEmpty()) {
            drawCenteredText(g, p != null && p.isSelf ? "You haven't posted any clips yet" : "No videos yet", fontReg15, w * 0.5f, gridTop + 96, TEXT_MUTED);
        } else {
            MineTokStore store = StrenthphoneClient.mineTokStore();
            int cols = 3;
            int gap = 3;
            int tileW = (w - gap * (cols - 1)) / cols;
            int tileH = 212;
            for (int i = 0; i < p.videos.size(); i++) {
                MineTokAppState.VideoPost vp = p.videos.get(i);
                int col = i % cols;
                int row = i / cols;
                float tx = col * (tileW + gap);
                float ty = gridTop + row * (tileH + gap) - state.profileScroll;
                if (ty + tileH < gridTop || ty > TAB_BAR_Y) {
                    continue;
                }
                g.setColor(CARD_BG);
                g.fillRect(Math.round(tx), Math.round(ty), tileW, tileH);
                BufferedImage thumb = store != null ? store.getGridThumbnail(vp.id, vp.videoKey) : null;
                if (thumb != null) {
                    drawCover(g, thumb, Math.round(tx), Math.round(ty), tileW, tileH);
                }
                g.setPaint(new GradientPaint(tx, ty + tileH - 44, new Color(0, 0, 0, 0), tx, ty + tileH, new Color(0, 0, 0, 175)));
                g.fillRect(Math.round(tx), Math.round(ty + tileH - 44), tileW, 44);
                if (iconPlaySmall != null) {
                    g.drawImage(iconPlaySmall, Math.round(tx + 8), Math.round(ty + tileH - 22), null);
                }
                g.setFont(fontBold11);
                g.setColor(Color.WHITE);
                g.drawString(formatCount(vp.viewsCount), Math.round(tx + 26), Math.round(ty + tileH - 11));

                profileVideoHitboxes.add(new ProfileVideoHitbox(tx, ty, tileW, tileH, i));
                if (vp.isOwner) {
                    float dx = tx + tileW - 34;
                    float dy = ty + 6;
                    g.setColor(new Color(0, 0, 0, 155));
                    g.fill(new Ellipse2D.Float(dx, dy, 28, 28));
                    if (iconTrashRedSmall != null) {
                        g.drawImage(iconTrashRedSmall, Math.round(dx + 5), Math.round(dy + 5), null);
                    }
                    profileDeleteHitboxes.add(new ProfileDeleteHitbox(dx - 4, dy - 4, 36, 36, vp.id));
                }
            }
        }
        g.setClip(oldClip);

        renderBottomTabBar(g, state, draggingHomeBar);
    }

    private void drawStatCol(Graphics2D g, int cx, int y, String value, String label) {
        drawCenteredText(g, value, fontBold17, cx, y, Color.WHITE);
        drawCenteredText(g, label, fontReg12, cx, y + 18, TEXT_MUTED);
    }

    private void renderToast(Graphics2D g, MineTokAppState state) {
        String msg = state.activeToast();
        if (msg.isEmpty()) {
            return;
        }
        drawCenteredPill(g, msg, PhoneScreenCanvas.WIDTH * 0.5f, 154, new Color(20, 20, 26, 232), Color.WHITE);
    }

    private void drawCenteredPill(Graphics2D g, String text, float cx, float cy, Color bg, Color fg) {
        g.setFont(fontBold13);
        FontMetrics fm = g.getFontMetrics();
        int tw = fm.stringWidth(text);
        int pw = Math.min(440, tw + 34);
        int ph = 34;
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(cx - pw * 0.5f, cy - ph * 0.5f, pw, ph, 17, 17));
        g.setColor(fg);
        g.drawString(truncate(g, fontBold13, text, pw - 20), Math.round(cx - Math.min(tw, pw - 20) * 0.5f), Math.round(cy + 5));
    }

    private void drawCircularAvatar(Graphics2D g, String username, int cx, int cy, int size, Color border, float strokeW) {
        int r = size / 2;
        int x = cx - r;
        int y = cy - r;
        Shape old = g.getClip();
        g.setClip(new Ellipse2D.Float(x, y, size, size));
        PlayerAvatarCache cache = StrenthphoneClient.avatars();
        BufferedImage img = cache != null ? (size >= 60 ? cache.getLargeAvatar(username) : cache.getSmallAvatar(username)) : null;
        if (img != null) {
            g.drawImage(img, x, y, size, size, null);
        } else {
            g.setColor(new Color(0x36, 0x36, 0x42));
            g.fillRect(x, y, size, size);
        }
        g.setClip(old);
        if (border != null && strokeW > 0f) {
            g.setColor(border);
            g.setStroke(new BasicStroke(strokeW));
            g.draw(new Ellipse2D.Float(x, y, size, size));
        }
    }

    private static void drawCover(Graphics2D g, BufferedImage img, int x, int y, int w, int h) {
        float scale = Math.max(w / (float) Math.max(1, img.getWidth()), h / (float) Math.max(1, img.getHeight()));
        int rw = Math.round(img.getWidth() * scale);
        int rh = Math.round(img.getHeight() * scale);
        Shape old = g.getClip();
        g.clipRect(x, y, w, h);
        g.drawImage(img, x + (w - rw) / 2, y + (h - rh) / 2, rw, rh, null);
        g.setClip(old);
    }

    private static void drawHomeBar(Graphics2D g, boolean dragging) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        float barW = dragging ? 202.0f : 178.0f;
        g.setColor(new Color(255, 255, 255, dragging ? 255 : 220));
        g.fill(new RoundRectangle2D.Float((w - barW) * 0.5f, h - 22, barW, 7, 7, 7));
    }

    private void drawCenteredText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, Math.round(cx - fm.stringWidth(text) * 0.5f), Math.round(baselineY));
    }

    private void drawCenteredShadowText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int x = Math.round(cx - fm.stringWidth(text) * 0.5f);
        int y = Math.round(baselineY);
        g.setColor(new Color(0, 0, 0, 150));
        g.drawString(text, x, y + 2);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    private void drawShadowText(Graphics2D g, String text, Font font, int x, int baselineY, Color color) {
        g.setFont(font);
        g.setColor(new Color(0, 0, 0, 165));
        g.drawString(text, x, baselineY + 2);
        g.setColor(color);
        g.drawString(text, x, baselineY);
    }

    private static String truncate(Graphics2D g, String text, int maxW) {
        return truncate(g, g.getFont(), text, maxW);
    }

    private static String truncate(Graphics2D g, Font font, String text, int maxW) {
        if (text == null) {
            return "";
        }
        FontMetrics fm = g.getFontMetrics(font);
        if (fm.stringWidth(text) <= maxW) {
            return text;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (fm.stringWidth(sb.toString() + text.charAt(i) + "...") > maxW) {
                break;
            }
            sb.append(text.charAt(i));
        }
        return sb + "...";
    }

    private static List<String> wrapText(Graphics2D g, Font font, String text, int maxW, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return lines;
        }
        FontMetrics fm = g.getFontMetrics(font);
        String[] words = text.split("\\s+");
        StringBuilder cur = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            String candidate = cur.isEmpty() ? word : cur + " " + word;
            if (fm.stringWidth(candidate) <= maxW) {
                cur.setLength(0);
                cur.append(candidate);
            } else {
                if (!cur.isEmpty()) {
                    lines.add(cur.toString());
                    if (lines.size() >= maxLines) {
                        return lines;
                    }
                    cur.setLength(0);
                }
                cur.append(truncate(g, font, word, maxW));
            }
        }
        if (!cur.isEmpty() && lines.size() < maxLines) {
            lines.add(cur.toString());
        }
        return lines;
    }

    private static String formatCount(int n) {
        if (n >= 1_000_000) {
            return String.format(Locale.ENGLISH, "%.1fM", n / 1_000_000.0);
        }
        if (n >= 1_000) {
            return String.format(Locale.ENGLISH, "%.1fK", n / 1_000.0);
        }
        return String.valueOf(Math.max(0, n));
    }

    private static String relativeTime(long createdAt) {
        long sec = Math.max(0L, (System.currentTimeMillis() - createdAt) / 1000L);
        if (sec < 60) {
            return "now";
        }
        if (sec < 3600) {
            return (sec / 60) + "m";
        }
        if (sec < 86400) {
            return (sec / 3600) + "h";
        }
        return (sec / 86400) + "d";
    }

    private static BufferedImage loadIcon(String name) {
        try (InputStream in = MineTokAppRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
            return in != null ? ImageIO.read(in) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static BufferedImage tinted(BufferedImage src, int w, int h, Color tint) {
        if (src == null) {
            return null;
        }
        BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        int rgb = tint.getRGB() & 0x00FFFFFF;
        float aMul = tint.getAlpha() / 255.0f;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = scaled.getRGB(x, y);
                int a = Math.round(((p >>> 24) & 0xFF) * aMul);
                scaled.setRGB(x, y, (a << 24) | rgb);
            }
        }
        return scaled;
    }
}
