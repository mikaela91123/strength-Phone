package com.strenthphone.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.strenthphone.ui.PhoneApp;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PhoneConfig {
    public record CasePreset(String name, int rgb) {}

    public record WallpaperPreset(String name, String textureName) {}

    public static final CasePreset[] CASE_PRESETS = new CasePreset[] {
            new CasePreset("Main", 0x31383D),
            new CasePreset("Burgundy", 0x4D1821),
            new CasePreset("Black", 0x3C3C3C),
            new CasePreset("Silver", 0xF7F7F7),
            new CasePreset("Glacier", 0xE8F2FF)
    };

    public static final WallpaperPreset[] WALLPAPER_PRESETS = new WallpaperPreset[] {
            new WallpaperPreset("Lush Cave", "wallpaper_main"),
            new WallpaperPreset("Deep Dark", "wallpaper_deepdark"),
            new WallpaperPreset("Axolotl Cave", "wallpaper_lush"),
            new WallpaperPreset("Sunset Camp", "wallpaper_sunset")
    };

    public static final float MIN_SELFIE_DISTANCE = 1.0f;
    public static final float MAX_SELFIE_DISTANCE = 1.8f;
    public static final float MIN_MIC_GAIN = 0.25f;
    public static final float MAX_MIC_GAIN = 3.0f;
    public static final float MIN_CALL_VOLUME = 0.25f;
    public static final float MAX_CALL_VOLUME = 2.5f;
    public static final float MIN_NOTIFICATION_SCALE = 0.55f;
    public static final float MAX_NOTIFICATION_SCALE = 1.45f;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("strenthphone.json");

    private int caseColor = 0x31383D;
    private int wallpaperIndex = 0;
    private boolean customWallpaperSelected;
    private boolean unlockedOnOpen = false;
    private boolean airplaneMode = false;
    private boolean minecraftFont = false;
    private float brightness = 1.0f;
    private boolean showUsingItemInSelfie = false;
    private boolean tripodPreview = false;
    private float selfieDistance = MIN_SELFIE_DISTANCE;
    private float micGain = 1.0f;
    private float callVolume = 1.0f;
    private int cameraQuality = 1;
    private boolean notificationsEnabled = true;
    private float notificationScale = 1.0f;
    private Set<String> uninstalledApps = new HashSet<>();
    private Set<String> installedOptionalApps = new HashSet<>();
    private List<String> homeAppOrder = new ArrayList<>();
    private List<String> dockAppOrder = new ArrayList<>();

    public static PhoneConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String raw = Files.readString(CONFIG_PATH);
                PhoneConfig loaded = GSON.fromJson(raw, PhoneConfig.class);
                if (loaded != null) {
                    loaded.wallpaperIndex = Math.max(0, Math.min(WALLPAPER_PRESETS.length - 1, loaded.wallpaperIndex));
                    boolean validPreset = false;
                    for (CasePreset preset : CASE_PRESETS) {
                        if (preset.rgb() == loaded.caseColor) {
                            validPreset = true;
                            break;
                        }
                    }
                    if (!validPreset) {
                        loaded.caseColor = 0x31383D;
                        loaded.save();
                    }
                    if (loaded.brightness <= 0.0f || loaded.brightness > 1.0f) {
                        loaded.brightness = 1.0f;
                        loaded.save();
                    } else {
                        loaded.brightness = Math.max(0.25f, loaded.brightness);
                    }
                    if (Float.isNaN(loaded.selfieDistance) || loaded.selfieDistance < MIN_SELFIE_DISTANCE) {
                        loaded.selfieDistance = MIN_SELFIE_DISTANCE;
                        loaded.save();
                    } else if (loaded.selfieDistance > MAX_SELFIE_DISTANCE) {
                        loaded.selfieDistance = MAX_SELFIE_DISTANCE;
                        loaded.save();
                    }
                    if (Float.isNaN(loaded.micGain) || loaded.micGain < MIN_MIC_GAIN || loaded.micGain > MAX_MIC_GAIN) {
                        loaded.micGain = 1.0f;
                        loaded.save();
                    }
                    if (Float.isNaN(loaded.callVolume) || loaded.callVolume < MIN_CALL_VOLUME || loaded.callVolume > MAX_CALL_VOLUME) {
                        loaded.callVolume = 1.0f;
                        loaded.save();
                    }
                    if (loaded.cameraQuality < 0 || loaded.cameraQuality > 2) {
                        loaded.cameraQuality = 1;
                        loaded.save();
                    }
                    if (Float.isNaN(loaded.notificationScale) || loaded.notificationScale < MIN_NOTIFICATION_SCALE || loaded.notificationScale > MAX_NOTIFICATION_SCALE) {
                        loaded.notificationScale = 1.0f;
                        loaded.save();
                    }
                    if (loaded.uninstalledApps == null) {
                        loaded.uninstalledApps = new HashSet<>();
                    }
                    if (loaded.installedOptionalApps == null) {
                        loaded.installedOptionalApps = new HashSet<>();
                    }
                    if (loaded.homeAppOrder == null) {
                        loaded.homeAppOrder = new ArrayList<>();
                    }
                    if (loaded.dockAppOrder == null) {
                        loaded.dockAppOrder = new ArrayList<>();
                    }
                    return loaded;
                }
            } catch (Exception ignored) {
            }
        }
        PhoneConfig config = new PhoneConfig();
        config.save();
        return config;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException ignored) {
        }
    }

    public int getCaseColor() {
        return caseColor;
    }

    public void setCaseColor(int rgb) {
        this.caseColor = rgb & 0xFFFFFF;
        save();
    }

    public String getCaseColorName() {
        for (CasePreset preset : CASE_PRESETS) {
            if (preset.rgb() == caseColor) {
                return preset.name();
            }
        }
        return String.format("#%06X", caseColor);
    }

    public int getWallpaperIndex() {
        return wallpaperIndex;
    }

    public void setWallpaperIndex(int index) {
        this.wallpaperIndex = Math.max(0, Math.min(WALLPAPER_PRESETS.length - 1, index));
        customWallpaperSelected = false;
        save();
    }

    public boolean isCustomWallpaperSelected() {
        return customWallpaperSelected;
    }

    public void selectCustomWallpaper() {
        customWallpaperSelected = true;
        save();
    }

    public boolean isUnlockedOnOpen() {
        return unlockedOnOpen;
    }

    public void setUnlockedOnOpen(boolean unlockedOnOpen) {
        this.unlockedOnOpen = unlockedOnOpen;
        save();
    }

    public boolean isAirplaneMode() {
        return airplaneMode;
    }

    public void setAirplaneMode(boolean airplaneMode) {
        this.airplaneMode = airplaneMode;
        save();
    }

    private volatile String microphone = "";

    public String microphone() {
        return microphone == null ? "" : microphone;
    }

    public void setMicrophone(String device) {
        microphone = device;
        save();
    }

    public boolean isMinecraftFont() {
        return minecraftFont;
    }

    public void setMinecraftFont(boolean minecraftFont) {
        this.minecraftFont = minecraftFont;
        save();
    }

    public float getBrightness() {
        return brightness;
    }

    public void setBrightness(float brightness) {
        this.brightness = Math.max(0.25f, Math.min(1.0f, brightness));
        save();
    }

    public boolean isShowUsingItemInSelfie() {
        return showUsingItemInSelfie;
    }

    public void setShowUsingItemInSelfie(boolean showUsingItemInSelfie) {
        this.showUsingItemInSelfie = showUsingItemInSelfie;
        save();
    }

    public boolean isTripodPreview() {
        return tripodPreview;
    }

    public void setTripodPreview(boolean tripodPreview) {
        this.tripodPreview = tripodPreview;
        save();
    }

    public float getSelfieDistance() {
        return Math.max(MIN_SELFIE_DISTANCE, Math.min(MAX_SELFIE_DISTANCE, selfieDistance));
    }

    public void setSelfieDistanceLive(float distance) {
        this.selfieDistance = Math.max(MIN_SELFIE_DISTANCE, Math.min(MAX_SELFIE_DISTANCE, distance));
    }

    public void setSelfieDistance(float distance) {
        setSelfieDistanceLive(distance);
        save();
    }

    public float getMicGain() {
        return Math.max(MIN_MIC_GAIN, Math.min(MAX_MIC_GAIN, micGain));
    }

    public void setMicGainLive(float gain) {
        this.micGain = Math.max(MIN_MIC_GAIN, Math.min(MAX_MIC_GAIN, gain));
    }

    public void setMicGain(float gain) {
        setMicGainLive(gain);
        save();
    }

    public float getCallVolume() {
        return Math.max(MIN_CALL_VOLUME, Math.min(MAX_CALL_VOLUME, callVolume));
    }

    public void setCallVolumeLive(float volume) {
        this.callVolume = Math.max(MIN_CALL_VOLUME, Math.min(MAX_CALL_VOLUME, volume));
    }

    public void setCallVolume(float volume) {
        setCallVolumeLive(volume);
        save();
    }

    public int getCameraQuality() {
        return Math.max(0, Math.min(2, cameraQuality));
    }

    public void setCameraQuality(int quality) {
        this.cameraQuality = Math.max(0, Math.min(2, quality));
        save();
    }

    public void cycleCameraQuality() {
        setCameraQuality((getCameraQuality() + 1) % 3);
    }

    public String getCameraQualityLabel() {
        return switch (getCameraQuality()) {
            case 0 -> "Performance";
            case 2 -> "High";
            default -> "Balanced";
        };
    }

    public boolean isNotificationsEnabled() {
        return notificationsEnabled;
    }

    public void setNotificationsEnabled(boolean notificationsEnabled) {
        this.notificationsEnabled = notificationsEnabled;
        save();
    }

    public float getNotificationScale() {
        return Math.max(MIN_NOTIFICATION_SCALE, Math.min(MAX_NOTIFICATION_SCALE, notificationScale));
    }

    public void setNotificationScaleLive(float scale) {
        this.notificationScale = Math.max(MIN_NOTIFICATION_SCALE, Math.min(MAX_NOTIFICATION_SCALE, scale));
    }

    public void setNotificationScale(float scale) {
        setNotificationScaleLive(scale);
        save();
    }

    public boolean isOptionalApp(PhoneApp app) {
        return app == PhoneApp.SUBWAY_SURFERS || app == PhoneApp.FLAPPY_CRAFT || app == PhoneApp.TIC_TAC_TOE || app == PhoneApp.MINE_SLITHER;
    }

    public boolean canUninstall(PhoneApp app) {
        return app == PhoneApp.VIDEO
                || app == PhoneApp.CLOCK
                || app == PhoneApp.CAMERA
                || app == PhoneApp.LIBRARY
                || app == PhoneApp.COMPASS
                || app == PhoneApp.SHARE
                || app == PhoneApp.MINETOK
                || isOptionalApp(app);
    }

    public boolean isAppInstalled(PhoneApp app) {
        if (isOptionalApp(app)) {
            return installedOptionalApps != null && installedOptionalApps.contains(app.name());
        }
        if (!canUninstall(app)) {
            return true;
        }
        return uninstalledApps == null || !uninstalledApps.contains(app.name());
    }

    public void setAppInstalled(PhoneApp app, boolean installed) {
        if (isOptionalApp(app)) {
            if (installedOptionalApps == null) {
                installedOptionalApps = new HashSet<>();
            }
            if (installed) {
                installedOptionalApps.add(app.name());
                appendAppToHomeOrder(app);
            } else {
                installedOptionalApps.remove(app.name());
                removeAppFromOrders(app);
            }
            save();
            return;
        }
        if (!canUninstall(app)) {
            return;
        }
        if (uninstalledApps == null) {
            uninstalledApps = new HashSet<>();
        }
        if (installed) {
            uninstalledApps.remove(app.name());
            appendAppToHomeOrder(app);
        } else {
            uninstalledApps.add(app.name());
            removeAppFromOrders(app);
        }
        save();
    }

    public List<PhoneApp> resolveDockApps() {
        List<PhoneApp> result = new ArrayList<>();
        Set<PhoneApp> seen = new HashSet<>();
        if (dockAppOrder != null && !dockAppOrder.isEmpty()) {
            for (String name : dockAppOrder) {
                PhoneApp app = parseApp(name);
                if (app != null && isAppInstalled(app) && seen.add(app)) {
                    result.add(app);
                    if (result.size() >= 4) {
                        break;
                    }
                }
            }
        }
        if (result.isEmpty()) {
            for (PhoneApp app : PhoneApp.values()) {
                if (app.isDock() && isAppInstalled(app) && seen.add(app)) {
                    result.add(app);
                    if (result.size() >= 4) {
                        break;
                    }
                }
            }
        }
        return result;
    }

    public List<PhoneApp> resolveHomeApps() {
        Set<PhoneApp> inDock = new HashSet<>(resolveDockApps());
        List<PhoneApp> result = new ArrayList<>();
        Set<PhoneApp> seen = new HashSet<>(inDock);
        if (homeAppOrder != null && !homeAppOrder.isEmpty()) {
            for (String name : homeAppOrder) {
                PhoneApp app = parseApp(name);
                if (app != null && isAppInstalled(app) && seen.add(app)) {
                    result.add(app);
                }
            }
        }
        for (PhoneApp app : PhoneApp.values()) {
            if (isAppInstalled(app) && seen.add(app)) {
                result.add(app);
            }
        }
        return result;
    }

    public void saveAppLayout(List<PhoneApp> homeOrder, List<PhoneApp> dockOrder) {
        List<String> nextDock = new ArrayList<>();
        Set<PhoneApp> seen = new HashSet<>();
        if (dockOrder != null) {
            for (PhoneApp app : dockOrder) {
                if (app != null && isAppInstalled(app) && seen.add(app)) {
                    nextDock.add(app.name());
                    if (nextDock.size() >= 4) {
                        break;
                    }
                }
            }
        }
        List<String> nextHome = new ArrayList<>();
        if (homeOrder != null) {
            for (PhoneApp app : homeOrder) {
                if (app != null && isAppInstalled(app) && seen.add(app)) {
                    nextHome.add(app.name());
                }
            }
        }
        for (PhoneApp app : PhoneApp.values()) {
            if (isAppInstalled(app) && seen.add(app)) {
                nextHome.add(app.name());
            }
        }
        this.dockAppOrder = nextDock;
        this.homeAppOrder = nextHome;
        save();
    }

    private void appendAppToHomeOrder(PhoneApp app) {
        if (app == null) {
            return;
        }
        String name = app.name();
        if (dockAppOrder != null && dockAppOrder.contains(name)) {
            return;
        }
        if (homeAppOrder != null && !homeAppOrder.isEmpty()) {
            homeAppOrder.remove(name);
            homeAppOrder.add(name);
        }
    }

    private void removeAppFromOrders(PhoneApp app) {
        if (app == null) {
            return;
        }
        String name = app.name();
        if (homeAppOrder != null) {
            homeAppOrder.remove(name);
        }
        if (dockAppOrder != null) {
            dockAppOrder.remove(name);
        }
    }

    private static PhoneApp parseApp(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        try {
            return PhoneApp.valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
