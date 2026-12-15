package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.config.PhoneConfig;
import com.strenthphone.phone.PlayerAvatarCache;
import com.strenthphone.phone.StoreAppState;
import com.strenthphone.ui.PhoneApp;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class AppStoreRenderer {
    public static final int HERO_X = 20;
    public static final int HERO_Y = 128;
    public static final int HERO_W = 472;
    public static final int HERO_H = 190;

    public static final int TODAY_LIST_TOP = 368;
    public static final int APPS_LIST_TOP = 368;
    public static final int SEARCH_LIST_TOP = 186;
    public static final int ROW_H = 78;

    public static final int SEARCH_X = 20;
    public static final int SEARCH_Y = 126;
    public static final int SEARCH_W = 472;
    public static final int SEARCH_H = 42;

    public static final int DETAIL_BACK_X = 20;
    public static final int DETAIL_BACK_Y = 62;
    public static final int DETAIL_ACTION_X = 148;
    public static final int DETAIL_ACTION_Y = 200;
    public static final int DETAIL_ACTION_W = 104;
    public static final int DETAIL_ACTION_H = 36;
    public static final int DETAIL_REMOVE_X = 264;
    public static final int DETAIL_REMOVE_W = 104;

    public static final int TAB_BAR_Y = 758;
    public static final int TAB_BAR_H = 66;
    public static final int PILL_X = 20;
    public static final int PILL_W = 392;
    public static final int SEARCH_BTN_X = 424;
    public static final int SEARCH_BTN_SIZE = 66;

    private static final Color IOS_BLUE = new Color(0x00, 0x7A, 0xFF);
    private static final Color IOS_RED = new Color(0xFF, 0x3B, 0x30);
    private static final Color TEXT_PRIMARY = new Color(0x11, 0x13, 0x18);
    private static final Color TEXT_SECONDARY = new Color(0x8E, 0x8E, 0x93);
    private static final Color DIVIDER = new Color(0xE5, 0xE5, 0xEA);
    private static final Color PILL_LIGHT = new Color(0xF2, 0xF2, 0xF7);

    private final Font fontBold11;
    private final Font fontBold13;
    private final Font fontReg14;
    private final Font fontBold15;
    private final Font fontReg16;
    private final Font fontBold18;
    private final Font fontBold22;
    private final Font fontBold24;
    private final Font fontBold32;

    private final BufferedImage iconHouseBlue;
    private final BufferedImage iconHouseDark;
    private final BufferedImage iconGamesBlue;
    private final BufferedImage iconGamesDark;
    private final BufferedImage iconAppsBlue;
    private final BufferedImage iconAppsDark;
    private final BufferedImage iconSearchBlue;
    private final BufferedImage iconSearchDark;
    private final BufferedImage iconSearchGrey;
    private final BufferedImage iconClearGrey;
    private final BufferedImage iconBackDark;
    private final BufferedImage iconStarGrey;
    private final BufferedImage iconGamesBig;

    public AppStoreRenderer(Font regularBase, Font boldBase) {
        this.fontBold11 = boldBase.deriveFont(11.5f);
        this.fontBold13 = boldBase.deriveFont(13.0f);
        this.fontReg14 = regularBase.deriveFont(14.5f);
        this.fontBold15 = boldBase.deriveFont(15.0f);
        this.fontReg16 = regularBase.deriveFont(16.0f);
        this.fontBold18 = boldBase.deriveFont(18.0f);
        this.fontBold22 = boldBase.deriveFont(22.0f);
        this.fontBold24 = boldBase.deriveFont(24.0f);
        this.fontBold32 = boldBase.deriveFont(32.0f);

        BufferedImage rawHouse = loadIcon("house_fill");
        BufferedImage rawGames = loadIcon("gamecontroller_fill");
        BufferedImage rawApps = loadIcon("layers_fill");
        BufferedImage rawSearch = loadIcon("search");

        this.iconHouseBlue = tinted(rawHouse, 24, 24, IOS_BLUE);
        this.iconHouseDark = tinted(rawHouse, 24, 24, TEXT_PRIMARY);
        this.iconGamesBlue = tinted(rawGames, 24, 24, IOS_BLUE);
        this.iconGamesDark = tinted(rawGames, 24, 24, TEXT_PRIMARY);
        this.iconAppsBlue = tinted(rawApps, 24, 24, IOS_BLUE);
        this.iconAppsDark = tinted(rawApps, 24, 24, TEXT_PRIMARY);
        this.iconSearchBlue = tinted(rawSearch, 24, 24, IOS_BLUE);
        this.iconSearchDark = tinted(rawSearch, 24, 24, TEXT_PRIMARY);
        this.iconSearchGrey = tinted(rawSearch, 19, 19, TEXT_SECONDARY);
        this.iconClearGrey = tinted(loadIcon("xmark_circle_fill"), 20, 20, TEXT_SECONDARY);
        this.iconBackDark = tinted(loadIcon("chevron_left"), 20, 20, TEXT_PRIMARY);
        this.iconStarGrey = tinted(loadIcon("star_fill"), 14, 14, TEXT_SECONDARY);
        this.iconGamesBig = tinted(rawGames, 56, 56, IOS_BLUE);
    }

    public static int listTop(StoreAppState state) {
        if (state.activeTab == StoreAppState.Tab.SEARCH) {
            return SEARCH_LIST_TOP;
        }
        if (state.activeTab == StoreAppState.Tab.TODAY) {
            return TODAY_LIST_TOP;
        }
        return APPS_LIST_TOP;
    }

    public void render(
            Graphics2D g,
            float mx,
            float my,
            StoreAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            Function<PhoneApp, BufferedImage> iconProvider
    ) {
        if (state.detailApp != null) {
            renderDetailView(g, mx, my, state, draggingHomeBar, statusBarDrawer, iconProvider);
            return;
        }
        renderBrowseView(g, mx, my, state, animTime, draggingHomeBar, statusBarDrawer, iconProvider);
    }

    private void renderBrowseView(
            Graphics2D g,
            float mx,
            float my,
            StoreAppState state,
            float animTime,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            Function<PhoneApp, BufferedImage> iconProvider
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneConfig cfg = StrenthphoneClient.config();
        PlayerAvatarCache avatars = StrenthphoneClient.avatars();

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        String title = switch (state.activeTab) {
            case TODAY -> "Today";
            case GAMES -> "Games";
            case SEARCH -> "Search";
            default -> "Apps";
        };
        drawLeftText(g, title, fontBold32, 22.0f, 108.0f, TEXT_PRIMARY);

        BufferedImage avatar = avatars.getSmallAvatar(ContactsAppRenderer.localPlayerName());
        if (avatar != null) {
            g.drawImage(avatar, w - 60, 72, 38, 38, null);
        }

        if (state.activeTab == StoreAppState.Tab.SEARCH) {
            g.setColor(PILL_LIGHT);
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
                drawLeftText(g, "Search Apps & Games", fontReg16, SEARCH_X + 40, SEARCH_Y + 27.0f, TEXT_SECONDARY);
            } else {
                boolean cursorOn = state.searchFocused && ((int) (animTime * 2.0f) % 2 == 0);
                drawLeftText(g, state.searchQuery + (cursorOn ? "|" : ""), fontReg16, SEARCH_X + 40, SEARCH_Y + 27.0f, TEXT_PRIMARY);
            }
            if (!state.searchQuery.isEmpty() && iconClearGrey != null) {
                g.drawImage(iconClearGrey, SEARCH_X + SEARCH_W - 32, SEARCH_Y + 11, null);
            }
        } else if (state.activeTab == StoreAppState.Tab.GAMES) {
            StoreAppState.StoreListing featured = state.findListing(PhoneApp.SUBWAY_SURFERS);
            renderFeaturedCard(g, mx, my, state, cfg, featured, iconProvider);
            drawLeftText(g, "Phone Games", fontBold22, 22.0f, listTop(state) - 16.0f, TEXT_PRIMARY);
            drawLeftText(g, StoreAppState.GAME_APPS.size() + (StoreAppState.GAME_APPS.size() == 1 ? " Game" : " Games"), fontReg14, w - 88.0f, listTop(state) - 16.0f, TEXT_SECONDARY);
        } else {
            StoreAppState.StoreListing featured = state.activeTab == StoreAppState.Tab.TODAY
                    ? state.findListing(PhoneApp.CAMERA)
                    : state.findListing(PhoneApp.MESSAGES);
            renderFeaturedCard(g, mx, my, state, cfg, featured, iconProvider);
            String secTitle = state.activeTab == StoreAppState.Tab.TODAY ? "Everyday apps" : "All System Apps";
            drawLeftText(g, secTitle, fontBold22, 22.0f, listTop(state) - 16.0f, TEXT_PRIMARY);
            drawLeftText(g, StoreAppState.SYSTEM_APPS.size() + " Apps", fontReg14, w - 78.0f, listTop(state) - 16.0f, TEXT_SECONDARY);
        }

        int lTop = listTop(state);
        List<StoreAppState.StoreListing> items = switch (state.activeTab) {
            case SEARCH -> state.filteredListings();
            case GAMES -> StoreAppState.GAME_APPS;
            default -> StoreAppState.SYSTEM_APPS;
        };

        Shape oldClip = g.getClip();
        g.setClip(0, lTop, w, TAB_BAR_Y - lTop - 6);
        if (items.isEmpty()) {
            drawCenteredText(g, "No Matching Apps", fontBold18, w * 0.5f, 380.0f, TEXT_PRIMARY);
            drawCenteredText(g, "Try searching for Camera, Share, or Clock", fontReg14, w * 0.5f, 410.0f, TEXT_SECONDARY);
        } else {
            for (int i = 0; i < items.size(); i++) {
                StoreAppState.StoreListing item = items.get(i);
                int rowY = Math.round(lTop + i * ROW_H - state.scrollOffset);
                if (rowY + ROW_H < lTop || rowY > TAB_BAR_Y) {
                    continue;
                }
                boolean rowHover = mx >= 0 && mx <= w && my >= Math.max(lTop, rowY) && my < Math.min(TAB_BAR_Y - 6, rowY + ROW_H);
                if (rowHover) {
                    g.setColor(new Color(0xF7, 0xF8, 0xFA));
                    g.fillRect(0, rowY, w, ROW_H);
                }

                BufferedImage appIcon = iconProvider != null ? iconProvider.apply(item.app()) : null;
                if (appIcon != null) {
                    g.drawImage(appIcon, 22, rowY + 10, 58, 58, null);
                }
                drawLeftText(g, item.app().label(), fontBold18, 94.0f, rowY + 35.0f, TEXT_PRIMARY);
                drawLeftText(g, ellipsize(item.subtitle(), g.getFontMetrics(fontReg14), 296.0f), fontReg14, 94.0f, rowY + 57.0f, TEXT_SECONDARY);

                int btnW = 80;
                int btnH = 32;
                int btnX = w - 22 - btnW;
                int btnY = rowY + (ROW_H - btnH) / 2;
                boolean btnHover = mx >= btnX && mx <= btnX + btnW && my >= btnY && my <= btnY + btnH;

                if (state.isDownloading(item.app())) {
                    drawDownloadProgressCircle(g, btnX + btnW * 0.5f, btnY + btnH * 0.5f, state.downloadProgress);
                } else {
                    boolean installed = cfg.isAppInstalled(item.app());
                    g.setColor(btnHover ? new Color(0xE2, 0xE7, 0xF4) : PILL_LIGHT);
                    g.fill(new RoundRectangle2D.Float(btnX, btnY, btnW, btnH, btnH, btnH));
                    drawCenteredText(g, installed ? "OPEN" : "GET", fontBold13, btnX + btnW * 0.5f, btnY + 21.0f, IOS_BLUE);
                }

                if (i + 1 < items.size()) {
                    g.setColor(DIVIDER);
                    g.fillRect(94, rowY + ROW_H - 1, w - 116, 1);
                }
            }
        }
        g.setClip(oldClip);

        renderFloatingTabBar(g, mx, my, state);
        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderFeaturedCard(
            Graphics2D g,
            float mx,
            float my,
            StoreAppState state,
            PhoneConfig cfg,
            StoreAppState.StoreListing featured,
            Function<PhoneApp, BufferedImage> iconProvider
    ) {
        Shape clip = g.getClip();
        RoundRectangle2D.Float card = new RoundRectangle2D.Float(HERO_X, HERO_Y, HERO_W, HERO_H, 22, 22);
        g.setClip(card);
        g.setPaint(new GradientPaint(HERO_X, HERO_Y, featured.accentTop(), HERO_X + HERO_W, HERO_Y + HERO_H, featured.accentBottom()));
        g.fill(card);
        g.setColor(new Color(255, 255, 255, 32));
        g.fill(new Ellipse2D.Float(HERO_X + 290, HERO_Y - 40, 220, 220));
        g.setClip(clip);

        String badge = "Games".equals(featured.category()) ? "FEATURED GAME" : "FEATURED SYSTEM APP";
        drawLeftText(g, badge, fontBold11, HERO_X + 22.0f, HERO_Y + 34.0f, new Color(255, 255, 255, 210));
        drawLeftText(g, featured.app().label(), fontBold24, HERO_X + 22.0f, HERO_Y + 72.0f, Color.WHITE);
        drawLeftText(g, featured.subtitle(), fontReg16, HERO_X + 22.0f, HERO_Y + 100.0f, new Color(255, 255, 255, 228));

        BufferedImage fIcon = iconProvider != null ? iconProvider.apply(featured.app()) : null;
        if (fIcon != null) {
            g.drawImage(fIcon, HERO_X + HERO_W - 102, HERO_Y + 26, 80, 80, null);
        }

        int pillX = HERO_X + 22;
        int pillY = HERO_Y + HERO_H - 52;
        int pillW = 92;
        int pillH = 32;
        boolean pHover = mx >= pillX && mx <= pillX + pillW && my >= pillY && my <= pillY + pillH;
        g.setColor(pHover ? Color.WHITE : new Color(255, 255, 255, 232));
        g.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, pillH, pillH));
        String txt = state.isDownloading(featured.app()) ? "..." : (cfg.isAppInstalled(featured.app()) ? "OPEN" : "GET");
        drawCenteredText(g, txt, fontBold13, pillX + pillW * 0.5f, pillY + 21.0f, featured.accentBottom());
    }

    private void renderGamesPlaceholder(Graphics2D g) {
        int w = PhoneScreenCanvas.WIDTH;
        g.setColor(new Color(0xEA, 0xF3, 0xFF));
        g.fill(new Ellipse2D.Float((w - 110) * 0.5f, 300, 110, 110));
        if (iconGamesBig != null) {
            g.drawImage(iconGamesBig, (w - 56) / 2, 327, null);
        }
        drawCenteredText(g, "SOON", fontBold24, w * 0.5f, 456.0f, TEXT_PRIMARY);
    }

    private void renderDetailView(
            Graphics2D g,
            float mx,
            float my,
            StoreAppState state,
            boolean draggingHomeBar,
            PhoneAppRenderer.StatusBarDrawer statusBarDrawer,
            Function<PhoneApp, BufferedImage> iconProvider
    ) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        PhoneConfig cfg = StrenthphoneClient.config();
        StoreAppState.StoreListing item = state.findListing(state.detailApp);

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        statusBarDrawer.draw(g, true, true);

        boolean backHover = distSq(mx, my, DETAIL_BACK_X + 21, DETAIL_BACK_Y + 21) <= 23 * 23;
        g.setColor(backHover ? new Color(0xE4, 0xE6, 0xEE) : PILL_LIGHT);
        g.fill(new Ellipse2D.Float(DETAIL_BACK_X, DETAIL_BACK_Y, 42, 42));
        if (iconBackDark != null) {
            g.drawImage(iconBackDark, DETAIL_BACK_X + 10, DETAIL_BACK_Y + 11, null);
        }

        BufferedImage iconImg = iconProvider != null ? iconProvider.apply(item.app()) : null;
        if (iconImg != null) {
            g.drawImage(iconImg, 22, 122, 108, 108, null);
        }
        drawLeftText(g, item.app().label(), fontBold24, 148.0f, 152.0f, TEXT_PRIMARY);
        drawLeftText(g, ellipsize(item.subtitle(), g.getFontMetrics(fontReg14), 340.0f), fontReg14, 148.0f, 178.0f, TEXT_SECONDARY);

        boolean installed = cfg.isAppInstalled(item.app());
        if (state.isDownloading(item.app())) {
            drawDownloadProgressCircle(g, DETAIL_ACTION_X + 20.0f, DETAIL_ACTION_Y + 18.0f, state.downloadProgress);
        } else {
            boolean actHover = mx >= DETAIL_ACTION_X && mx <= DETAIL_ACTION_X + DETAIL_ACTION_W
                    && my >= DETAIL_ACTION_Y && my <= DETAIL_ACTION_Y + DETAIL_ACTION_H;
            g.setColor(actHover ? new Color(0x00, 0x62, 0xD6) : IOS_BLUE);
            g.fill(new RoundRectangle2D.Float(DETAIL_ACTION_X, DETAIL_ACTION_Y, DETAIL_ACTION_W, DETAIL_ACTION_H, DETAIL_ACTION_H, DETAIL_ACTION_H));
            drawCenteredText(g, installed ? "OPEN" : "GET", fontBold15, DETAIL_ACTION_X + DETAIL_ACTION_W * 0.5f, DETAIL_ACTION_Y + 23.0f, Color.WHITE);

            if (installed && cfg.canUninstall(item.app())) {
                boolean remHover = mx >= DETAIL_REMOVE_X && mx <= DETAIL_REMOVE_X + DETAIL_REMOVE_W
                        && my >= DETAIL_ACTION_Y && my <= DETAIL_ACTION_Y + DETAIL_ACTION_H;
                g.setColor(remHover ? new Color(0xFF, 0xE5, 0xE5) : PILL_LIGHT);
                g.fill(new RoundRectangle2D.Float(DETAIL_REMOVE_X, DETAIL_ACTION_Y, DETAIL_REMOVE_W, DETAIL_ACTION_H, DETAIL_ACTION_H, DETAIL_ACTION_H));
                drawCenteredText(g, "Remove", fontBold15, DETAIL_REMOVE_X + DETAIL_REMOVE_W * 0.5f, DETAIL_ACTION_Y + 23.0f, IOS_RED);
            }
        }

        g.setColor(DIVIDER);
        g.fillRect(22, 254, w - 44, 1);

        int colW = (w - 44) / 4;
        String[] headers = new String[] {item.ratingCount() + " RATINGS", "CATEGORY", "SIZE", "PLATFORM"};
        String[] values = new String[] {item.rating(), item.category(), item.sizeLabel(), "1.21+"};
        String[] subs = new String[] {"Included", "Strenthphone", "Local", "Fabric"};
        for (int i = 0; i < 4; i++) {
            float cx = 22.0f + i * colW + colW * 0.5f;
            drawCenteredText(g, headers[i], fontBold11, cx, 276.0f, TEXT_SECONDARY);
            if (i == 0 && iconStarGrey != null) {
                g.drawImage(iconStarGrey, Math.round(cx + 18.0f), 287, null);
                drawCenteredText(g, values[i], fontBold22, cx - 8.0f, 304.0f, new Color(0x63, 0x63, 0x68));
            } else {
                drawCenteredText(g, values[i], fontBold18, cx, 303.0f, new Color(0x63, 0x63, 0x68));
            }
            drawCenteredText(g, subs[i], fontReg14, cx, 326.0f, TEXT_SECONDARY);
            if (i < 3) {
                g.setColor(DIVIDER);
                g.fillRect(22 + (i + 1) * colW, 272, 1, 52);
            }
        }
        g.setColor(DIVIDER);
        g.fillRect(22, 342, w - 44, 1);

        drawLeftText(g, "Preview", fontBold22, 22.0f, 382.0f, TEXT_PRIMARY);

        Shape oldClip = g.getClip();
        RoundRectangle2D.Float previewCard = new RoundRectangle2D.Float(22, 398, w - 44, 214, 22, 22);
        g.setClip(previewCard);
        g.setPaint(new GradientPaint(22, 398, item.accentTop(), w - 22, 612, item.accentBottom()));
        g.fill(previewCard);
        g.setColor(new Color(255, 255, 255, 28));
        g.fill(new Ellipse2D.Float(w - 190, 360, 220, 220));
        g.setClip(oldClip);

        if (iconImg != null) {
            g.drawImage(iconImg, (w - 86) / 2, 430, 86, 86, null);
        }
        drawCenteredText(g, item.app().label(), fontBold22, w * 0.5f, 548.0f, Color.WHITE);
        drawCenteredText(g, item.subtitle(), fontReg16, w * 0.5f, 578.0f, new Color(255, 255, 255, 224));

        drawLeftText(g, "About This App", fontBold22, 22.0f, 650.0f, TEXT_PRIMARY);
        List<String> lines = wrapText(item.description(), g.getFontMetrics(fontReg16), w - 44.0f);
        float ly = 682.0f;
        for (String line : lines) {
            drawLeftText(g, line, fontReg16, 22.0f, ly, new Color(0x3A, 0x3C, 0x45));
            ly += 24.0f;
        }

        drawLightHomeBar(g, mx, my, draggingHomeBar);
    }

    private void renderFloatingTabBar(Graphics2D g, float mx, float my, StoreAppState state) {
        g.setColor(new Color(0, 0, 0, 18));
        g.fill(new RoundRectangle2D.Float(PILL_X, TAB_BAR_Y + 3, PILL_W, TAB_BAR_H, TAB_BAR_H, TAB_BAR_H));
        g.fill(new Ellipse2D.Float(SEARCH_BTN_X, TAB_BAR_Y + 3, SEARCH_BTN_SIZE, SEARCH_BTN_SIZE));

        g.setColor(new Color(246, 247, 251, 244));
        g.fill(new RoundRectangle2D.Float(PILL_X, TAB_BAR_Y, PILL_W, TAB_BAR_H, TAB_BAR_H, TAB_BAR_H));
        g.setColor(new Color(210, 214, 224, 175));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Float(PILL_X, TAB_BAR_Y, PILL_W, TAB_BAR_H, TAB_BAR_H, TAB_BAR_H));

        StoreAppState.Tab[] tabs = new StoreAppState.Tab[] {StoreAppState.Tab.TODAY, StoreAppState.Tab.GAMES, StoreAppState.Tab.APPS};
        String[] labels = new String[] {"Today", "Games", "Apps"};
        float slotW = (PILL_W - 12.0f) / 3.0f;

        for (int i = 0; i < 3; i++) {
            float sx = PILL_X + 6.0f + i * slotW;
            boolean active = state.activeTab == tabs[i];
            boolean hover = mx >= sx && mx < sx + slotW && my >= TAB_BAR_Y && my <= TAB_BAR_Y + TAB_BAR_H;
            if (active || hover) {
                g.setColor(active ? new Color(224, 232, 248, 220) : new Color(235, 238, 246, 170));
                g.fill(new RoundRectangle2D.Float(sx, TAB_BAR_Y + 5, slotW, TAB_BAR_H - 10, TAB_BAR_H - 10, TAB_BAR_H - 10));
            }
            float cx = sx + slotW * 0.5f;
            BufferedImage icon = switch (tabs[i]) {
                case TODAY -> active ? iconHouseBlue : iconHouseDark;
                case GAMES -> active ? iconGamesBlue : iconGamesDark;
                default -> active ? iconAppsBlue : iconAppsDark;
            };
            if (icon != null) {
                g.drawImage(icon, Math.round(cx - 12.0f), TAB_BAR_Y + 11, null);
            }
            drawCenteredText(g, labels[i], fontBold11, cx, TAB_BAR_Y + 53.0f, active ? IOS_BLUE : TEXT_PRIMARY);
        }

        boolean sActive = state.activeTab == StoreAppState.Tab.SEARCH;
        boolean sHover = distSq(mx, my, SEARCH_BTN_X + SEARCH_BTN_SIZE * 0.5f, TAB_BAR_Y + SEARCH_BTN_SIZE * 0.5f) <= 35 * 35;
        g.setColor(sActive ? new Color(224, 232, 248, 244) : (sHover ? Color.WHITE : new Color(246, 247, 251, 244)));
        g.fill(new Ellipse2D.Float(SEARCH_BTN_X, TAB_BAR_Y, SEARCH_BTN_SIZE, SEARCH_BTN_SIZE));
        g.setColor(new Color(210, 214, 224, 175));
        g.draw(new Ellipse2D.Float(SEARCH_BTN_X, TAB_BAR_Y, SEARCH_BTN_SIZE, SEARCH_BTN_SIZE));
        BufferedImage sIcon = sActive ? iconSearchBlue : iconSearchDark;
        if (sIcon != null) {
            g.drawImage(sIcon, SEARCH_BTN_X + 21, TAB_BAR_Y + 21, null);
        }
    }

    private static void drawDownloadProgressCircle(Graphics2D g, float cx, float cy, float progress) {
        float r = 13.0f;
        g.setColor(new Color(0xE0, 0xE2, 0xEC));
        g.setStroke(new BasicStroke(2.6f));
        g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2.0f, r * 2.0f));
        g.setColor(IOS_BLUE);
        g.draw(new Arc2D.Float(cx - r, cy - r, r * 2.0f, r * 2.0f, 90.0f, -progress * 360.0f, Arc2D.OPEN));
        g.fill(new RoundRectangle2D.Float(cx - 4.0f, cy - 4.0f, 8.0f, 8.0f, 2, 2));
    }

    private static List<String> wrapText(String text, FontMetrics fm, float maxW) {
        List<String> out = new ArrayList<>();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        for (String w : words) {
            String cand = line.isEmpty() ? w : (line + " " + w);
            if (!line.isEmpty() && fm.stringWidth(cand) > maxW) {
                out.add(line.toString());
                line.setLength(0);
                line.append(w);
            } else {
                line.setLength(0);
                line.append(cand);
            }
        }
        if (!line.isEmpty()) {
            out.add(line.toString());
        }
        return out;
    }

    private static String ellipsize(String s, FontMetrics fm, float maxW) {
        if (s == null || fm.stringWidth(s) <= maxW) {
            return s == null ? "" : s;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (fm.stringWidth(sb.toString() + s.charAt(i) + "...") > maxW) {
                break;
            }
            sb.append(s.charAt(i));
        }
        return sb + "...";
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
        try (InputStream is = AppStoreRenderer.class.getResourceAsStream("/assets/strenthphone/textures/ui/phone/" + name + ".png")) {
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
