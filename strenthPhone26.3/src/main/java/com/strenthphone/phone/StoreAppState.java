package com.strenthphone.phone;

import com.strenthphone.config.PhoneConfig;
import com.strenthphone.ui.PhoneApp;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class StoreAppState {
    public enum Tab {
        TODAY,
        GAMES,
        APPS,
        SEARCH
    }

    public record StoreListing(
            PhoneApp app,
            String subtitle,
            String category,
            String rating,
            String ratingCount,
            String sizeLabel,
            String description,
            Color accentTop,
            Color accentBottom
    ) {}

    public static final List<StoreListing> SYSTEM_APPS = List.of(
            new StoreListing(
                    PhoneApp.MINETOK,
                    "Short clips from players",
                    "Social",
                    "4.9",
                    "14K",
                    "2.1 MB",
                    "Record vertical clips with your phone camera and share them on the community feed. Like, comment, and follow creators.",
                    new Color(0xFE, 0x2C, 0x55),
                    new Color(0x16, 0x18, 0x23)
            ),
            new StoreListing(
                    PhoneApp.MESSAGES,
                    "Encrypted chats with friends",
                    "Social",
                    "4.9",
                    "12K",
                    "2.4 MB",
                    "Text friends on other servers or send a voice note. Found diamonds? A screenshot beats 'trust me.'",
                    new Color(0x34, 0xC7, 0x59),
                    new Color(0x16, 0x8F, 0x3D)
            ),
            new StoreListing(
                    PhoneApp.VIDEO,
                    "Show a friend your world",
                    "Social",
                    "4.9",
                    "9.8K",
                    "1.8 MB",
                    "Video call a friend and show them what you're building. Flip the camera for a selfie.",
                    new Color(0x30, 0xD1, 0x58),
                    new Color(0x1B, 0x8A, 0x3E)
            ),
            new StoreListing(
                    PhoneApp.CAMERA,
                    "Get everyone in the shot",
                    "Photo",
                    "4.8",
                    "18K",
                    "1.2 MB",
                    "Take Minecraft screenshots or switch to selfie mode. Use the timer for group shots.",
                    new Color(0x2C, 0x2C, 0x34),
                    new Color(0x11, 0x13, 0x18)
            ),
            new StoreListing(
                    PhoneApp.LIBRARY,
                    "Your photos live here",
                    "Photo",
                    "4.8",
                    "7.4K",
                    "0.9 MB",
                    "Find your screenshots, star the good ones, and delete the accidental shots of the floor.",
                    new Color(0x00, 0x7A, 0xFF),
                    new Color(0x58, 0x56, 0xD6)
            ),
            new StoreListing(
                    PhoneApp.PHONE,
                    "Clear calls across servers",
                    "Social",
                    "4.9",
                    "15K",
                    "1.5 MB",
                    "Clear voice calls through an encrypted tunnel, so other players never see your IP address.",
                    new Color(0x28, 0xCD, 0x41),
                    new Color(0x14, 0x82, 0x2B)
            ),
            new StoreListing(
                    PhoneApp.CONTACTS,
                    "Pick who can reach you",
                    "Social",
                    "4.7",
                    "6.1K",
                    "0.7 MB",
                    "Add friends, block players, or turn off friend requests in My Card.",
                    new Color(0x5E, 0x5C, 0xE6),
                    new Color(0x36, 0x34, 0xA3)
            ),
            new StoreListing(
                    PhoneApp.SHARE,
                    "Share with nearby friends",
                    "Utilities",
                    "4.8",
                    "5.3K",
                    "0.8 MB",
                    "Find nearby players, send a friend request, and share screenshots with friends.",
                    new Color(0x0A, 0x84, 0xFF),
                    new Color(0x00, 0x55, 0xCC)
            ),
            new StoreListing(
                    PhoneApp.CLOCK,
                    "World time, alarms and timers",
                    "Utilities",
                    "4.7",
                    "4.2K",
                    "0.6 MB",
                    "Check the world time, set an alarm, or start a timer for the furnace.",
                    new Color(0xFF, 0x9F, 0x0A),
                    new Color(0xCC, 0x6D, 0x00)
            ),
            new StoreListing(
                    PhoneApp.COMPASS,
                    "Find your bearings",
                    "Navigation",
                    "4.9",
                    "8.9K",
                    "0.5 MB",
                    "Check your heading or copy your coordinates. 'By the big tree' only gets you so far.",
                    new Color(0x1C, 0x1C, 0x24),
                    new Color(0x0B, 0x0C, 0x10)
            ),
            new StoreListing(
                    PhoneApp.SETTINGS,
                    "Make this phone yours",
                    "System",
                    "4.8",
                    "3.1K",
                    "0.4 MB",
                    "Change your wallpaper, font, and brightness. Pick your mic here too.",
                    new Color(0x63, 0x63, 0x6E),
                    new Color(0x3A, 0x3A, 0x42)
            )
    );

    public static final List<StoreListing> GAME_APPS = List.of(
            new StoreListing(
                    PhoneApp.SUBWAY_SURFERS,
                    "dodge trains",
                    "Games",
                    "4.9",
                    "48K",
                    "3.4 MB",
                    "run across the tracks while judelow chases you down",
                    new Color(0xFF, 0x9F, 0x0A),
                    new Color(0xFF, 0x37, 0x5F)
            ),
            new StoreListing(
                    PhoneApp.FLAPPY_CRAFT,
                    "tap to fly",
                    "Games",
                    "4.8",
                    "31K",
                    "1.1 MB",
                    "tap to fly between pipes and beat your best score",
                    new Color(0x38, 0xC6, 0xF4),
                    new Color(0x2E, 0xA8, 0x4A)
            ),
            new StoreListing(
                    PhoneApp.TIC_TAC_TOE,
                    "js an X O game",
                    "Games",
                    "4.9",
                    "27K",
                    "0.9 MB",
                    "js an X O game. play vs friends or bots.",
                    new Color(0x0A, 0x84, 0xFF),
                    new Color(0x4B, 0x5E, 0xFF)
            ),
            new StoreListing(
                    PhoneApp.MINE_SLITHER,
                    "eat orbs & grow",
                    "Games",
                    "4.8",
                    "19K",
                    "1.6 MB",
                    "slither around online with players and bots",
                    new Color(0x00, 0xD9, 0xFF),
                    new Color(0x00, 0xC8, 0x7A)
            )
    );

    public Tab activeTab = Tab.APPS;
    public PhoneApp detailApp = null;
    public String searchQuery = "";
    public boolean searchFocused = false;
    public float scrollOffset = 0.0f;
    public PhoneApp downloadingApp = null;
    public float downloadProgress = 0.0f;

    public void switchTab(Tab tab) {
        this.activeTab = tab;
        this.detailApp = null;
        this.scrollOffset = 0.0f;
        this.searchFocused = tab == Tab.SEARCH;
    }

    public void openDetail(PhoneApp app) {
        this.detailApp = app;
        this.searchFocused = false;
    }

    public void closeDetail() {
        this.detailApp = null;
    }

    public void resetToHome() {
        this.detailApp = null;
        this.searchFocused = false;
    }

    public void startDownload(PhoneApp app) {
        if (app == null) {
            return;
        }
        this.downloadingApp = app;
        this.downloadProgress = 0.02f;
    }

    public boolean isDownloading(PhoneApp app) {
        return downloadingApp == app;
    }

    public boolean update(float dt, PhoneConfig cfg) {
        if (downloadingApp == null) {
            return false;
        }
        downloadProgress += dt * 0.92f;
        if (downloadProgress >= 1.0f) {
            cfg.setAppInstalled(downloadingApp, true);
            downloadingApp = null;
            downloadProgress = 0.0f;
        }
        return true;
    }

    public StoreListing findListing(PhoneApp app) {
        for (StoreListing l : SYSTEM_APPS) {
            if (l.app() == app) {
                return l;
            }
        }
        for (StoreListing l : GAME_APPS) {
            if (l.app() == app) {
                return l;
            }
        }
        return SYSTEM_APPS.get(0);
    }

    public List<StoreListing> allListings() {
        List<StoreListing> all = new ArrayList<>(GAME_APPS.size() + SYSTEM_APPS.size());
        all.addAll(GAME_APPS);
        all.addAll(SYSTEM_APPS);
        return all;
    }

    public List<StoreListing> filteredListings() {
        String q = searchQuery.trim().toLowerCase(Locale.ENGLISH);
        List<StoreListing> pool = allListings();
        if (q.isEmpty()) {
            return pool;
        }
        List<StoreListing> list = new ArrayList<>();
        for (StoreListing l : pool) {
            if (l.app().label().toLowerCase(Locale.ENGLISH).contains(q)
                    || l.subtitle().toLowerCase(Locale.ENGLISH).contains(q)
                    || l.category().toLowerCase(Locale.ENGLISH).contains(q)) {
                list.add(l);
            }
        }
        return list;
    }

    public int stateHash(PhoneConfig cfg) {
        int h = 17;
        h = 31 * h + activeTab.ordinal();
        h = 31 * h + (detailApp == null ? -1 : detailApp.ordinal());
        h = 31 * h + searchQuery.hashCode();
        h = 31 * h + (searchFocused ? 1 : 0);
        h = 31 * h + Math.round(scrollOffset);
        h = 31 * h + (downloadingApp == null ? -1 : downloadingApp.ordinal());
        h = 31 * h + Math.round(downloadProgress * 100.0f);
        for (StoreListing l : SYSTEM_APPS) {
            h = 31 * h + (cfg.isAppInstalled(l.app()) ? 1 : 0);
        }
        for (StoreListing l : GAME_APPS) {
            h = 31 * h + (cfg.isAppInstalled(l.app()) ? 1 : 0);
        }
        return h;
    }
}
