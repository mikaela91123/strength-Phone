package com.strenthphone.phone;

import com.strenthphone.audio.Microphone;
import com.strenthphone.config.PhoneConfig;

public final class SettingsAppState {
    public enum Page {
        MAIN,
        GENERAL,
        WALLPAPER,
        WALLPAPER_GALLERY,
        MIC,
        DISPLAY,
        NOTIFICATIONS
    }

    public Page page = Page.MAIN;
    public boolean draggingBrightness = false;
    public boolean draggingMicGain = false;
    public boolean draggingCallVolume = false;
    public boolean draggingNotifScale = false;
    public boolean wallpaperSources;
    public float wallpaperGalleryScroll;
    public String wallpaperFeedback = "";

    public void open(Page target) {
        this.page = target;
        this.draggingBrightness = false;
        this.draggingMicGain = false;
        this.draggingCallVolume = false;
        this.draggingNotifScale = false;
        if (target != Page.MIC) {
            Microphone.setListenEnabled(false);
        }
        this.wallpaperSources = false;
        this.wallpaperGalleryScroll = 0;
        this.wallpaperFeedback = "";
    }

    public boolean back() {
        this.draggingBrightness = false;
        this.draggingMicGain = false;
        this.draggingCallVolume = false;
        this.draggingNotifScale = false;
        if (page == Page.MIC) {
            Microphone.setListenEnabled(false);
        }
        if (wallpaperSources) {
            wallpaperSources = false;
            return true;
        }
        if (page == Page.WALLPAPER_GALLERY) {
            open(Page.WALLPAPER);
            return true;
        }
        if (page == Page.WALLPAPER) {
            page = Page.GENERAL;
            return true;
        }
        if (page == Page.GENERAL || page == Page.DISPLAY || page == Page.MIC || page == Page.NOTIFICATIONS) {
            page = Page.MAIN;
            return true;
        }
        return false;
    }

    public void resetToMain() {
        open(Page.MAIN);
    }

    public int stateHash(PhoneConfig cfg) {
        int h = 17;
        h = 31 * h + page.ordinal();
        h = 31 * h + (draggingBrightness ? 1 : 0);
        h = 31 * h + (draggingMicGain ? 1 : 0);
        h = 31 * h + (draggingCallVolume ? 1 : 0);
        h = 31 * h + (draggingNotifScale ? 1 : 0);
        h = 31 * h + (Microphone.listenEnabled ? 1 : 0);
        h = 31 * h + Math.round(cfg.getMicGain() * 100.0f);
        h = 31 * h + Math.round(cfg.getCallVolume() * 100.0f);
        h = 31 * h + cfg.getCameraQuality();
        h = 31 * h + (cfg.isTripodPreview() ? 1 : 0);
        h = 31 * h + (cfg.isNotificationsEnabled() ? 1 : 0);
        h = 31 * h + Math.round(cfg.getNotificationScale() * 100.0f);
        h = 31 * h + (cfg.isAirplaneMode() ? 1 : 0);
        h = 31 * h + (cfg.isMinecraftFont() ? 1 : 0);
        h = 31 * h + (cfg.isShowUsingItemInSelfie() ? 1 : 0);
        h = 31 * h + cfg.getWallpaperIndex();
        h = 31 * h + (wallpaperSources ? 1 : 0);
        h = 31 * h + Math.round(wallpaperGalleryScroll);
        h = 31 * h + wallpaperFeedback.hashCode();
        h = 31 * h + Math.round(cfg.getBrightness() * 100.0f);
        return h;
    }
}
