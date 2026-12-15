package com.strenthphone.ui;

import com.strenthphone.StrenthphoneClient;
import net.minecraft.resources.Identifier;

public enum PhoneApp {
    PHONE("Phone", "phone", false, 0),
    CONTACTS("Contacts", "contacts", false, 0),
    VIDEO("FaceTime", "video", false, 0),
    CLOCK("Clock", "clock", false, 0),
    CAMERA("Camera", "camera", false, 0),
    LIBRARY("Library", "photos", false, 0),
    COMPASS("Compass", "compass", false, 0),
    SHARE("Share", "share", false, 0),
    MINETOK("MineTok", "minetok", false, 0),
    SUBWAY_SURFERS("Mineway Surfers", "subway", false, 0),
    FLAPPY_CRAFT("Flappy Craft", "flappy", false, 0),
    TIC_TAC_TOE("Tic-Tac-Toe", "tictactoe", false, 0),
    MINE_SLITHER("MineSlither", "slither", false, 0),
    STORE("App Store", "store", true, 0),
    SETTINGS("Settings", "settings", true, 0),
    MESSAGES("Messages", "messages", true, 0);

    private final String label;
    private final Identifier icon;
    private final boolean dock;
    private final int badgeCount;

    PhoneApp(String label, String iconName, boolean dock, int badgeCount) {
        this.label = label;
        this.icon = Identifier.fromNamespaceAndPath(StrenthphoneClient.MOD_ID, "textures/icons/" + iconName + ".png");
        this.dock = dock;
        this.badgeCount = badgeCount;
    }

    public String label() {
        return label;
    }

    public Identifier icon() {
        return icon;
    }

    public boolean isDock() {
        return dock;
    }

    public int badgeCount() {
        if (this == MESSAGES && StrenthphoneClient.messages() != null) {
            return StrenthphoneClient.messages().totalUnreadCount();
        }
        return badgeCount;
    }
}
