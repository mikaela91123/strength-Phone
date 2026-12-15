package com.strenthphone.render;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.config.PhoneConfig;
import com.strenthphone.phone.AppSwitcherState;
import com.strenthphone.phone.ContactsAppState;
import com.strenthphone.phone.FaceTimeAppState;
import com.strenthphone.phone.LibraryAppState;
import com.strenthphone.phone.MessagesAppState;
import com.strenthphone.phone.MineTokAppState;
import com.strenthphone.phone.PhoneAppState;
import com.strenthphone.phone.SettingsAppState;
import com.strenthphone.phone.ShareAppState;
import com.strenthphone.phone.StoreAppState;
import com.strenthphone.phone.FlappyBirdState;
import com.strenthphone.phone.SubwaySurfersState;
import com.strenthphone.phone.TicTacToeState;
import com.strenthphone.phone.MineSlitherState;
import com.strenthphone.phone.WallpaperStore;
import com.strenthphone.ui.PhoneApp;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class PhoneScreenCanvas {
    public static final int WIDTH = 512;
    public static final int HEIGHT = 876;
    public static final int GRID_ICON_SIZE = 90;
    public static final int GRID_START_X = 38;
    public static final int GRID_START_Y = 84;
    public static final int GRID_STEP_X = 115;
    public static final int GRID_STEP_Y = 136;
    public static final int MAX_LABEL_WIDTH = GRID_STEP_X - 12;
    public static final int DOCK_X = 30;
    public static final int DOCK_Y = 710;
    public static final int DOCK_W = WIDTH - 60;
    public static final int DOCK_H = 124;
    public static final int DONE_BTN_X = 414;
    public static final int DONE_BTN_Y = 46;
    public static final int DONE_BTN_W = 80;
    public static final int DONE_BTN_H = 30;
    public static final int MINUS_BADGE_SIZE = 30;
    public static final int MINUS_BADGE_OFFSET = -10;
    public static final int REMOVE_CARD_W = 376;
    public static final int REMOVE_CARD_H = 210;
    public static final int REMOVE_CARD_X = (WIDTH - REMOVE_CARD_W) / 2;
    public static final int REMOVE_CARD_Y = 330;
    public static final int REMOVE_BTN_TOP = REMOVE_CARD_Y + 148;
    public static final int REMOVE_BTN_BOTTOM = REMOVE_CARD_Y + REMOVE_CARD_H;
    public static final int REMOVE_BTN_SPLIT_X = WIDTH / 2;
    public static final Identifier TEXTURE_ID = Identifier.of(StrenthphoneClient.MOD_ID, "dynamic/phone_screen");

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH);
    private static final DateTimeFormatter FULL_TIME_FMT = DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.ENGLISH);

    private static final Color BG_FALLBACK = new Color(0x06, 0x08, 0x0E);
    private static final Color BEZEL_BLACK = new Color(0x05, 0x06, 0x08);
    private static final Color FLASH_OVERLAY = new Color(255, 248, 214, 62);
    private static final Color LOCK_TOP_SHADE = new Color(10, 16, 30, 56);
    private static final Color HOME_DIM = new Color(8, 16, 28, 34);
    private static final Color DOCK_GLASS = new Color(22, 32, 48, 112);
    private static final Color BADGE_RED = new Color(0xE5, 0x39, 0x35);
    private static final Color APP_BG = new Color(0x0F, 0x13, 0x1C);
    private static final Color APP_HEADER = new Color(0x17, 0x1D, 0x2B);

    private static final String[][] PIXEL_DIGITS = new String[][] {
            {"011110", "110011", "110111", "111011", "110011", "110011", "011110"},
            {"001100", "011100", "111100", "001100", "001100", "001100", "111111"},
            {"011110", "110011", "000011", "001110", "011000", "110000", "111111"},
            {"011110", "110011", "000011", "001110", "000011", "110011", "011110"},
            {"000110", "001110", "011110", "110110", "111111", "000110", "000110"},
            {"111111", "110000", "111110", "000011", "000011", "110011", "011110"},
            {"011110", "110000", "111110", "110011", "110011", "110011", "011110"},
            {"111111", "000011", "000110", "001100", "011000", "011000", "011000"},
            {"011110", "110011", "110011", "011110", "110011", "110011", "011110"},
            {"011110", "110011", "110011", "011111", "000011", "000110", "011100"}
    };

    private static final String[] PIXEL_COLON = new String[] {
            "00", "11", "11", "00", "11", "11", "00"
    };

    private final BufferedImage buffer;
    private final int[] bufferPixels;
    private final int[] lastUploadedPixels;
    private final int[] abgrPixels = new int[WIDTH * HEIGHT];
    private boolean hasUploadedOnce = false;
    private final BufferedImage appBuffer;

    private final Font proximaRegular;
    private final Font proximaBold;
    private final Font minecraftRegular;
    private final Font minecraftBold;
    private boolean appliedMinecraftFont = false;

    private Font fontReg16;
    private Font fontReg20;
    private Font fontReg21;
    private Font fontReg22;
    private Font fontReg24;
    private Font fontReg26;
    private Font fontBold18;
    private Font fontBold21;
    private Font fontBold22;
    private Font fontBold24;
    private Font fontBold26;
    private Font fontBold28;
    private Font fontBold46;
    private Font fontBold48;

    private final BufferedImage[] wallpapers;
    private final BufferedImage[] wallpaperThumbs;
    private final int[][] wallpaperPixels;
    private final WallpaperStore wallpaperStore;
    private final Map<PhoneApp, BufferedImage> appIcons = new EnumMap<>(PhoneApp.class);
    private final Map<PhoneApp, Color> appBgColors = new EnumMap<>(PhoneApp.class);
    private final BufferedImage iconSignal;
    private final BufferedImage iconWifi;
    private final BufferedImage iconBattery;
    private final BufferedImage iconSignalDark;
    private final BufferedImage iconWifiDark;
    private final BufferedImage iconBatteryDark;
    private final BufferedImage iconAirplaneStatus;
    private final BufferedImage iconLockClosed;
    private final BufferedImage iconLockOpen;
    private final BufferedImage iconFlashlight;
    private final BufferedImage iconFlashlightDark;
    private final BufferedImage iconCameraLock;
    private final BufferedImage iconMinusBadge;
    private final Map<PhoneApp, float[]> animatedIconPos = new EnumMap<>(PhoneApp.class);
    private long lastHomeAnimNanos = 0L;
    private boolean homeReflowAnimating = false;
    private PhoneAppRenderer phoneAppRenderer;
    private ContactsAppRenderer contactsAppRenderer;
    private FaceTimeAppRenderer faceTimeAppRenderer;
    private ClockAppRenderer clockAppRenderer;
    private CameraAppRenderer cameraAppRenderer;
    private LibraryAppRenderer libraryAppRenderer;
    private CompassAppRenderer compassAppRenderer;
    private ShareAppRenderer shareAppRenderer;
    private MessagesAppRenderer messagesAppRenderer;
    private SettingsAppRenderer settingsAppRenderer;
    private AppStoreRenderer appStoreRenderer;
    private MineTokAppRenderer mineTokAppRenderer;
    private SubwaySurfersRenderer subwaySurfersRenderer;
    private FlappyBirdRenderer flappyBirdRenderer;
    private TicTacToeRenderer ticTacToeRenderer;
    private MineSlitherRenderer slitherRenderer;
    private AppSwitcherRenderer appSwitcherRenderer;

    private LinearDynamicTexture gpuTexture;
    private boolean registered = false;

    public PhoneScreenCanvas() {
        this.buffer = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        this.bufferPixels = ((DataBufferInt) this.buffer.getRaster().getDataBuffer()).getData();
        this.lastUploadedPixels = new int[WIDTH * HEIGHT];
        this.appBuffer = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);

        Font base = loadFont("/assets/strenthphone/font/proxima.ttf");
        this.proximaRegular = base.deriveFont(Font.PLAIN, 24.0f);
        this.proximaBold = base.deriveFont(Font.BOLD, 24.0f);
        Font mcRegRaw = loadFont("/assets/strenthphone/font/minecraft.ttf");
        Font mcBoldRaw = loadFont("/assets/strenthphone/font/minecraft_bold.ttf");
        AffineTransform mcScale = AffineTransform.getScaleInstance(0.76, 0.86);
        this.minecraftRegular = mcRegRaw.deriveFont(Font.PLAIN, 24.0f).deriveFont(mcScale);
        this.minecraftBold = mcBoldRaw.deriveFont(Font.PLAIN, 24.0f).deriveFont(mcScale);

        PhoneConfig.WallpaperPreset[] wps = PhoneConfig.WALLPAPER_PRESETS;
        this.wallpaperStore = new WallpaperStore(FabricLoader.getInstance().getGameDir().resolve("strenthphone/wallpaper.png"));
        this.wallpapers = new BufferedImage[wps.length];
        this.wallpaperThumbs = new BufferedImage[wps.length];
        this.wallpaperPixels = new int[wps.length][];
        for (int i = 0; i < wps.length; i++) {
            BufferedImage raw = loadImage("/assets/strenthphone/textures/wallpapers/" + wps[i].textureName() + ".png");
            BufferedImage scaled = prescaleImage(raw, WIDTH, HEIGHT);
            this.wallpapers[i] = scaled;
            this.wallpaperThumbs[i] = prescaleImage(raw, SettingsAppRenderer.WP_CARD_W, SettingsAppRenderer.WP_CARD_H - 36);
            if (scaled != null) {
                this.wallpaperPixels[i] = ((DataBufferInt) scaled.getRaster().getDataBuffer()).getData();
            }
        }

        for (PhoneApp app : PhoneApp.values()) {
            String path = "/assets/strenthphone/" + app.icon().getPath();
            BufferedImage iconImg = toIntArgb(loadImage(path));
            this.appIcons.put(app, iconImg);
            this.appBgColors.put(app, sampleIconBackdropColor(iconImg));
        }

        this.iconSignal = prescaleImage(loadImage("/assets/strenthphone/textures/ui/signal.png"), 31, 22);
        this.iconWifi = prescaleImage(loadImage("/assets/strenthphone/textures/ui/wifi.png"), 31, 22);
        this.iconBattery = prescaleImage(loadImage("/assets/strenthphone/textures/ui/battery.png"), 44, 22);
        Color darkInk = new Color(0x11, 0x13, 0x18);
        this.iconSignalDark = createTintedCopy(this.iconSignal, darkInk);
        this.iconWifiDark = createTintedCopy(this.iconWifi, darkInk);
        this.iconBatteryDark = createTintedCopy(this.iconBattery, darkInk);
        this.iconAirplaneStatus = createTintedCopy(
                prescaleImage(loadImage("/assets/strenthphone/textures/ui/phone/airplane.png"), 22, 22),
                new Color(0xFF, 0x95, 0x00)
        );
        this.iconLockClosed = prescaleImage(loadImage("/assets/strenthphone/textures/ui/lock_closed.png"), 34, 34);
        this.iconLockOpen = prescaleImage(loadImage("/assets/strenthphone/textures/ui/lock_open.png"), 34, 34);
        this.iconFlashlight = prescaleImage(loadImage("/assets/strenthphone/textures/ui/flashlight.png"), 44, 44);
        this.iconFlashlightDark = createTintedCopy(this.iconFlashlight, new Color(24, 26, 34));
        this.iconCameraLock = prescaleImage(loadImage("/assets/strenthphone/textures/ui/camera_lock.png"), 44, 44);
        this.iconMinusBadge = createTintedCopy(
                prescaleImage(loadImage("/assets/strenthphone/textures/ui/phone/minus_badge.png"), MINUS_BADGE_SIZE, MINUS_BADGE_SIZE),
                new Color(236, 240, 246, 224)
        );
        boolean initialMc = StrenthphoneClient.config() != null && StrenthphoneClient.config().isMinecraftFont();
        applySystemFont(initialMc);
    }

    private void applySystemFont(boolean useMinecraft) {
        this.appliedMinecraftFont = useMinecraft;
        Font regular = useMinecraft ? minecraftRegular : proximaRegular;
        Font bold = useMinecraft ? minecraftBold : proximaBold;
        this.fontReg16 = regular.deriveFont(16.5f);
        this.fontReg20 = regular.deriveFont(20.0f);
        this.fontReg21 = regular.deriveFont(21.0f);
        this.fontReg22 = regular.deriveFont(22.0f);
        this.fontReg24 = regular.deriveFont(24.0f);
        this.fontReg26 = regular.deriveFont(26.0f);
        this.fontBold18 = bold.deriveFont(17.5f);
        this.fontBold21 = bold.deriveFont(21.0f);
        this.fontBold22 = bold.deriveFont(22.0f);
        this.fontBold24 = bold.deriveFont(24.0f);
        this.fontBold26 = bold.deriveFont(26.0f);
        this.fontBold28 = bold.deriveFont(28.0f);
        this.fontBold46 = bold.deriveFont(46.0f);
        this.fontBold48 = bold.deriveFont(48.0f);
        this.phoneAppRenderer = new PhoneAppRenderer(regular, bold);
        this.contactsAppRenderer = new ContactsAppRenderer(regular, bold);
        this.faceTimeAppRenderer = new FaceTimeAppRenderer(regular, bold);
        this.clockAppRenderer = new ClockAppRenderer(regular, bold);
        this.cameraAppRenderer = new CameraAppRenderer(regular, bold);
        this.libraryAppRenderer = new LibraryAppRenderer(regular, bold);
        this.compassAppRenderer = new CompassAppRenderer(regular, bold);
        this.shareAppRenderer = new ShareAppRenderer(regular, bold);
        this.messagesAppRenderer = new MessagesAppRenderer(regular, bold);
        this.settingsAppRenderer = new SettingsAppRenderer(regular, bold);
        this.appStoreRenderer = new AppStoreRenderer(regular, bold);
        this.mineTokAppRenderer = new MineTokAppRenderer(regular, bold);
        this.subwaySurfersRenderer = new SubwaySurfersRenderer(regular, bold);
        this.flappyBirdRenderer = new FlappyBirdRenderer(regular, bold);
        this.ticTacToeRenderer = new TicTacToeRenderer(regular, bold);
        this.slitherRenderer = new MineSlitherRenderer(regular, bold);
        this.appSwitcherRenderer = new AppSwitcherRenderer(regular, bold);
    }

    public MessagesAppRenderer messagesAppRenderer() {
        return messagesAppRenderer;
    }

    public FaceTimeAppRenderer faceTimeAppRenderer() {
        return faceTimeAppRenderer;
    }

    public MineTokAppRenderer mineTokAppRenderer() {
        return mineTokAppRenderer;
    }

    public boolean isHomeReflowAnimating() {
        return homeReflowAnimating;
    }

    public static int gridSlotX(int index) {
        return GRID_START_X + (index % 4) * GRID_STEP_X;
    }

    public static int gridSlotY(int index) {
        return GRID_START_Y + (index / 4) * GRID_STEP_Y;
    }

    public static int dockIconSize(int count) {
        return count >= 4 ? 90 : 94;
    }

    public static int dockSlotX(int index, int count) {
        if (count <= 1) {
            return (WIDTH - 94) / 2;
        }
        if (count == 2) {
            return (WIDTH - (94 + 136)) / 2 + index * 136;
        }
        if (count == 3) {
            return DOCK_X + 42 + index * 136;
        }
        return DOCK_X + 19 + index * 108;
    }

    public static int dockSlotY(int count) {
        int sz = dockIconSize(count);
        return DOCK_Y + (DOCK_H - sz) / 2;
    }

    public void ensureRegistered(MinecraftClient client) {
        if (registered || client.getTextureManager() == null) {
            return;
        }
        this.gpuTexture = new LinearDynamicTexture("strenthphone_screen", WIDTH, HEIGHT);
        client.getTextureManager().registerTexture(TEXTURE_ID, this.gpuTexture);
        this.registered = true;
    }

    public void renderAndUpload(
            MinecraftClient client,
            float mx,
            float my,
            float unlockProgress,
            boolean unlocked,
            boolean draggingUnlock,
            boolean flashlightOn,
            boolean searchActive,
            String searchQuery,
            PhoneApp activeApp,
            PhoneAppState phoneAppState,
            ContactsAppState contactsAppState,
            FaceTimeAppState faceTimeAppState,
            LibraryAppState libraryAppState,
            ShareAppState shareAppState,
            MessagesAppState messagesAppState,
            SettingsAppState settingsAppState,
            StoreAppState storeAppState,
            MineTokAppState mineTokAppState,
            SubwaySurfersState subwayState,
            FlappyBirdState flappyState,
            TicTacToeState ticTacToeState,
            MineSlitherState slitherState,
            AppSwitcherState switcherState,
            boolean compassCopiedFlash,
            float appOpenProgress,
            float appOriginX,
            float appOriginY,
            float appOriginSize,
            float appDragOffsetX,
            float appDragOffsetY,
            boolean draggingAppClose,
            float[] iconHoverScale,
            List<PhoneApp> gridApps,
            List<PhoneApp> dockApps,
            float animTime,
            boolean showingBack,
            boolean phoneOnRight,
            boolean jiggleMode,
            PhoneApp draggedApp,
            float dragX,
            float dragY,
            PhoneApp confirmRemoveApp
    ) {
        ensureRegistered(client);
        if (gpuTexture == null) {
            return;
        }

        PhoneConfig cfg = StrenthphoneClient.config();
        if (cfg.isMinecraftFont() != appliedMinecraftFont) {
            applySystemFont(cfg.isMinecraftFont());
        }

        int wpIdx = MathHelper.clamp(cfg.getWallpaperIndex(), 0, wallpapers.length - 1);
        BufferedImage wp = wallpapers[wpIdx];
        int[] wpPx = wallpaperPixels[wpIdx];
        WallpaperStore.Wallpaper custom = wallpaperStore.custom();
        if (cfg.isCustomWallpaperSelected() && custom != null) {
            wp = custom.image();
            wpPx = custom.pixels();
        }

        Graphics2D g = buffer.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);

        boolean settledApp = activeApp != null
                && appOpenProgress >= 0.995f
                && !draggingAppClose
                && Math.abs(appDragOffsetX) < 0.3f
                && Math.abs(appDragOffsetY) < 0.3f
                && unlockProgress > 0.98f;
        if (!settledApp) {
            if (wpPx != null) {
                System.arraycopy(wpPx, 0, bufferPixels, 0, bufferPixels.length);
            } else {
                g.setColor(BG_FALLBACK);
                g.fillRect(0, 0, WIDTH, HEIGHT);
            }
        }

        if (flashlightOn && unlockProgress < 0.95f) {
            g.setColor(FLASH_OVERLAY);
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }

        if (unlockProgress > 0.01f) {
            float homeAlpha = MathHelper.clamp(unlockProgress, 0.0f, 1.0f);
            if (homeAlpha < 0.995f) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, homeAlpha));
            }
            if (settledApp) {
                renderActiveApp(g, mx, my, activeApp, phoneAppState, contactsAppState, faceTimeAppState, libraryAppState, shareAppState, messagesAppState, settingsAppState, storeAppState, mineTokAppState, subwayState, flappyState, ticTacToeState, slitherState, compassCopiedFlash, animTime, showingBack, phoneOnRight, false);
                captureAppSnapshot(activeApp, switcherState);
            } else if (activeApp != null && (appOpenProgress > 0.002f || draggingAppClose)) {
                renderAppLaunchTransition(
                        g,
                        mx,
                        my,
                        unlocked,
                        searchActive,
                        searchQuery,
                        activeApp,
                        phoneAppState,
                        contactsAppState,
                        faceTimeAppState,
                        libraryAppState,
                        shareAppState,
                        messagesAppState,
                        settingsAppState,
                        storeAppState,
                        mineTokAppState,
                        subwayState,
                        flappyState,
                        ticTacToeState,
                        slitherState,
                        compassCopiedFlash,
                        appOpenProgress,
                        appOriginX,
                        appOriginY,
                        appOriginSize,
                        appDragOffsetX,
                        appDragOffsetY,
                        draggingAppClose,
                        iconHoverScale,
                        gridApps,
                        dockApps,
                        animTime,
                        showingBack,
                        phoneOnRight
                );
            } else if (switcherState != null && (switcherState.open || switcherState.progress > 0.005f)) {
                float sp = MathHelper.clamp(switcherState.progress, 0.0f, 1.0f);
                AffineTransform savedTx = g.getTransform();
                float bgScale = MathHelper.lerp(sp, 1.0f, 0.90f);
                g.translate(WIDTH * 0.5, HEIGHT * 0.5);
                g.scale(bgScale, bgScale);
                g.translate(-WIDTH * 0.5, -HEIGHT * 0.5);
                renderHomeScreen(g, mx, my, unlocked, searchActive, searchQuery, iconHoverScale, gridApps, dockApps, null, animTime, false, null, 0.0f, 0.0f, null);
                g.setTransform(savedTx);
                appSwitcherRenderer.render(g, mx, my, switcherState, appIcons, appBgColors, draggingAppClose || switcherState.draggingFromHome);
            } else {
                renderHomeScreen(g, mx, my, unlocked, searchActive, searchQuery, iconHoverScale, gridApps, dockApps, null, animTime, jiggleMode, draggedApp, dragX, dragY, confirmRemoveApp);
            }
            g.setComposite(AlphaComposite.SrcOver);
        }

        if (unlockProgress < 0.99f) {
            renderLockScreen(g, mx, my, wp, unlockProgress, draggingUnlock, flashlightOn, animTime);
        }

        float brightness = cfg.getBrightness();
        if (brightness < 0.995f) {
            int dimA = MathHelper.clamp(Math.round((1.0f - brightness) * 200.0f), 0, 210);
            g.setColor(new Color(0, 0, 0, dimA));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }

        int bezel = 7;
        g.setColor(BEZEL_BLACK);
        g.fillRect(0, 0, WIDTH, bezel);
        g.fillRect(0, HEIGHT - bezel, WIDTH, bezel);
        g.fillRect(0, bezel, bezel, HEIGHT - bezel * 2);
        g.fillRect(WIDTH - bezel, bezel, bezel, HEIGHT - bezel * 2);

        g.dispose();

        NativeImage img = gpuTexture.getImage();
        if (img != null) {
            int[] src = bufferPixels;
            int[] prev = lastUploadedPixels;
            int[] abgr = abgrPixels;
            boolean force = !hasUploadedOnce;
            boolean anyChanged = force;
            int len = WIDTH * HEIGHT;
            for (int i = 0; i < len; i++) {
                int px = src[i];
                if (force || prev[i] != px) {
                    prev[i] = px;
                    abgr[i] = (px & 0xFF00FF00) | ((px & 0x00FF0000) >>> 16) | ((px & 0x000000FF) << 16);
                    anyChanged = true;
                }
            }
            if (anyChanged) {
                long ptr = img.imageId();
                if (ptr != 0L) {
                    org.lwjgl.system.MemoryUtil.memIntBuffer(ptr, len).put(0, abgr, 0, len);
                } else {
                    for (int y = 0; y < HEIGHT; y++) {
                        int row = y * WIDTH;
                        for (int x = 0; x < WIDTH; x++) {
                            img.setColorArgb(x, y, src[row + x]);
                        }
                    }
                }
                hasUploadedOnce = true;
                gpuTexture.upload();
            }
        }
    }

    private void renderLockScreen(
            Graphics2D g,
            float mx,
            float my,
            BufferedImage wp,
            float unlockProgress,
            boolean draggingUnlock,
            boolean flashlightOn,
            float animTime
    ) {
        int slideUp = Math.round(unlockProgress * HEIGHT);
        int visibleH = HEIGHT - slideUp;
        if (visibleH <= 2) {
            return;
        }
        float alpha = MathHelper.clamp(1.0f - unlockProgress * 1.12f, 0.0f, 1.0f);
        if (alpha <= 0.01f) {
            return;
        }

        boolean sliding = unlockProgress > 0.01f;
        Shape oldClip = g.getClip();
        if (sliding) {
            g.setClip(0, 0, WIDTH, visibleH);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g.translate(0, -slideUp);
            if (wp != null) {
                g.drawImage(wp, 0, 0, null);
            }
        }

        g.setColor(LOCK_TOP_SHADE);
        g.fillRect(0, 0, WIDTH, 250);

        renderStatusBar(g, false);

        BufferedImage lockImg = unlockProgress > 0.22f ? iconLockOpen : iconLockClosed;
        if (lockImg != null) {
            g.drawImage(lockImg, (WIDTH - 34) / 2, 62, null);
        }

        String dateStr = LocalDate.now().format(DATE_FMT);
        drawCenteredText(g, dateStr, fontBold26, WIDTH * 0.5f, 134.0f, Color.WHITE, false);

        String timeStr = LocalTime.now().format(TIME_FMT);
        drawSolidPixelClock(g, timeStr, WIDTH * 0.5f, 152.0f, 12);

        int btnCy = 748;
        int fx = 92;
        int cx = WIDTH - 92;
        boolean flashHover = distSq(mx, my + slideUp, fx, btnCy) <= 46 * 46;
        boolean camHover = distSq(mx, my + slideUp, cx, btnCy) <= 46 * 46;

        Color flashBg = flashlightOn
                ? new Color(255, 244, 194, 232)
                : new Color(16, 22, 34, flashHover ? 168 : 124);
        Color camBg = new Color(16, 22, 34, camHover ? 168 : 124);

        g.setColor(flashBg);
        g.fill(new Ellipse2D.Float(fx - 40, btnCy - 40, 80, 80));
        g.setColor(camBg);
        g.fill(new Ellipse2D.Float(cx - 40, btnCy - 40, 80, 80));

        BufferedImage flashIcon = flashlightOn ? iconFlashlightDark : iconFlashlight;
        if (flashIcon != null) {
            g.drawImage(flashIcon, fx - 22, btnCy - 22, null);
        }
        if (iconCameraLock != null) {
            g.drawImage(iconCameraLock, cx - 22, btnCy - 22, null);
        }

        float pulse = 0.55f + 0.45f * (float) Math.sin(animTime * 3.2f);
        int hintA = MathHelper.clamp(Math.round((draggingUnlock ? 0.95f : (0.58f + 0.34f * pulse)) * 255.0f), 0, 255);
        float bob = draggingUnlock ? 0.0f : -(float) Math.sin(animTime * 3.2f) * 4.5f;
        String swipeText = draggingUnlock ? "Release to unlock" : "Drag up to unlock";
        drawCenteredText(g, swipeText, fontReg21, WIDTH * 0.5f, 822.0f + bob, new Color(255, 255, 255, hintA), true);

        g.setColor(new Color(255, 255, 255, draggingUnlock ? 255 : 230));
        g.fill(new RoundRectangle2D.Float((WIDTH - 178) * 0.5f, HEIGHT - 30, 178, 9, 9, 9));

        if (sliding) {
            g.translate(0, slideUp);
            g.setComposite(AlphaComposite.SrcOver);
            g.setClip(oldClip);
        }
    }

    private void renderAppLaunchTransition(
            Graphics2D g,
            float mx,
            float my,
            boolean unlocked,
            boolean searchActive,
            String searchQuery,
            PhoneApp app,
            PhoneAppState phoneAppState,
            ContactsAppState contactsAppState,
            FaceTimeAppState faceTimeAppState,
            LibraryAppState libraryAppState,
            ShareAppState shareAppState,
            MessagesAppState messagesAppState,
            SettingsAppState settingsAppState,
            StoreAppState storeAppState,
            MineTokAppState mineTokAppState,
            SubwaySurfersState subwayState,
            FlappyBirdState flappyState,
            TicTacToeState ticTacToeState,
            MineSlitherState slitherState,
            boolean compassCopiedFlash,
            float progress,
            float originX,
            float originY,
            float originSize,
            float dragOffsetX,
            float dragOffsetY,
            boolean draggingAppClose,
            float[] iconHoverScale,
            List<PhoneApp> gridApps,
            List<PhoneApp> dockApps,
            float animTime,
            boolean showingBack,
            boolean phoneOnRight
    ) {
        float p = MathHelper.clamp(progress, 0.0f, 1.0f);

        AffineTransform savedTx = g.getTransform();
        float bgScale = 1.0f + 0.075f * p;
        g.translate(WIDTH * 0.5, HEIGHT * 0.5);
        g.scale(bgScale, bgScale);
        g.translate(-WIDTH * 0.5, -HEIGHT * 0.5);
        renderHomeScreen(g, mx, my, unlocked, searchActive, searchQuery, iconHoverScale, gridApps, dockApps, app, animTime, false, null, 0.0f, 0.0f, null);
        g.setTransform(savedTx);

        int scrimA = MathHelper.clamp(Math.round(p * 118.0f), 0, 255);
        if (scrimA > 0) {
            g.setColor(new Color(0, 0, 0, scrimA));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }

        float curW = MathHelper.lerp(p, originSize, WIDTH);
        float curH = MathHelper.lerp(p, originSize, HEIGHT);
        float iconX = MathHelper.lerp(p, originX, 0.0f);
        float iconY = MathHelper.lerp(p, originY, 0.0f);
        float centerX = (WIDTH - curW) * 0.5f;
        float centerY = (HEIGHT - curH) * 0.5f;

        float dragMag = MathHelper.clamp((Math.abs(dragOffsetX) + Math.abs(dragOffsetY)) / 22.0f, 0.0f, 1.0f);
        float dragBlend = draggingAppClose ? 1.0f : smoothstep(0.18f, 0.58f, p) * dragMag;
        float curX = MathHelper.lerp(dragBlend, iconX, centerX) + dragOffsetX;
        float curY = MathHelper.lerp(dragBlend, iconY, centerY) + dragOffsetY;

        float baseCornerArc = 0.45f * originSize * (float) Math.pow(1.0f - p, 0.72);
        float dragCornerArc = Math.min(68.0f, (1.0f - p) * 145.0f + (draggingAppClose ? 18.0f : 0.0f));
        float cornerArc = Math.max(baseCornerArc, dragCornerArc * dragBlend);

        int shadowA = MathHelper.clamp(Math.round((float) Math.sin(p * Math.PI) * 95.0f + (draggingAppClose ? 28.0f : 0.0f)), 0, 125);
        if (shadowA > 2) {
            g.setColor(new Color(0, 0, 0, shadowA));
            g.fill(new RoundRectangle2D.Float(curX - 8.0f, curY - 4.0f, curW + 16.0f, curH + 18.0f, cornerArc + 12.0f, cornerArc + 12.0f));
        }

        Shape oldClip = g.getClip();
        RoundRectangle2D.Float windowClip = new RoundRectangle2D.Float(curX, curY, curW, curH, cornerArc, cornerArc);
        g.setClip(windowClip);

        Color startBg = appBgColors.getOrDefault(app, APP_BG);
        boolean lightApp = (app == PhoneApp.PHONE && !phoneAppState.isInVoiceCall())
                || app == PhoneApp.CONTACTS
                || app == PhoneApp.LIBRARY
                || app == PhoneApp.SHARE
                || app == PhoneApp.SETTINGS
                || app == PhoneApp.STORE
                || (app == PhoneApp.MESSAGES && messagesAppState.view != MessagesAppState.View.PHOTO_VIEWER)
                || (app == PhoneApp.VIDEO && !faceTimeAppState.isInCall());
        Color targetBg = app == PhoneApp.SETTINGS
                ? new Color(0xF2, 0xF2, 0xF7)
                : (lightApp ? Color.WHITE : ((app == PhoneApp.CLOCK || app == PhoneApp.CAMERA || app == PhoneApp.COMPASS || app == PhoneApp.MESSAGES || app == PhoneApp.MINETOK) ? Color.BLACK : APP_BG));
        float bgBlend = draggingAppClose ? 1.0f : smoothstep(0.28f, 0.72f, p);
        g.setColor(lerpColor(startBg, targetBg, bgBlend));
        g.fill(windowClip);

        float appContentAlpha = draggingAppClose ? 1.0f : smoothstep(0.32f, 0.76f, p);
        float iconAlpha = draggingAppClose ? 0.0f : (1.0f - smoothstep(0.28f, 0.68f, p));

        if (appContentAlpha > 0.01f) {
            Graphics2D ag = appBuffer.createGraphics();
            ag.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            ag.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            ag.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            ag.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
            renderActiveApp(ag, mx, my, app, phoneAppState, contactsAppState, faceTimeAppState, libraryAppState, shareAppState, messagesAppState, settingsAppState, storeAppState, mineTokAppState, subwayState, flappyState, ticTacToeState, slitherState, compassCopiedFlash, animTime, showingBack, phoneOnRight, draggingAppClose);
            ag.dispose();

            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, appContentAlpha));
            g.drawImage(
                    appBuffer,
                    Math.round(curX),
                    Math.round(curY),
                    Math.round(curW),
                    Math.round(curH),
                    null
            );
            g.setComposite(AlphaComposite.SrcOver);
        }

        if (iconAlpha > 0.01f) {
            BufferedImage iconImg = appIcons.get(app);
            if (iconImg != null) {
                float iconSide = curW + (curH - curW) * 0.55f;
                float ix = curX + (curW - iconSide) * 0.5f;
                float iy = curY + (curH - iconSide) * 0.5f;
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, iconAlpha));
                g.drawImage(
                        iconImg,
                        Math.round(ix),
                        Math.round(iy),
                        Math.round(iconSide),
                        Math.round(iconSide),
                        null
                );
                g.setComposite(AlphaComposite.SrcOver);
            }
        }

        g.setClip(oldClip);
    }

    private void renderHomeScreen(
            Graphics2D g,
            float mx,
            float my,
            boolean unlocked,
            boolean searchActive,
            String searchQuery,
            float[] iconHoverScale,
            List<PhoneApp> gridApps,
            List<PhoneApp> dockApps,
            PhoneApp hiddenApp,
            float animTime,
            boolean jiggleMode,
            PhoneApp draggedApp,
            float dragX,
            float dragY,
            PhoneApp confirmRemoveApp
    ) {
        g.setColor(HOME_DIM);
        g.fillRect(0, 0, WIDTH, HEIGHT);

        renderStatusBar(g, true);

        long nowNs = System.nanoTime();
        float homeDt = lastHomeAnimNanos == 0L
                ? 0.016f
                : Math.min(0.05f, Math.max(0.001f, (nowNs - lastHomeAnimNanos) / 1_000_000_000.0f));
        lastHomeAnimNanos = nowNs;
        float posLerp = Math.min(1.0f, homeDt * 18.0f);
        boolean anyMoving = false;

        PhoneConfig cfg = StrenthphoneClient.config();

        if (jiggleMode) {
            boolean doneHover = unlocked && confirmRemoveApp == null && draggedApp == null
                    && mx >= DONE_BTN_X - 4 && mx <= DONE_BTN_X + DONE_BTN_W + 4
                    && my >= DONE_BTN_Y - 4 && my <= DONE_BTN_Y + DONE_BTN_H + 4;
            RoundRectangle2D.Float donePill = new RoundRectangle2D.Float(DONE_BTN_X, DONE_BTN_Y, DONE_BTN_W, DONE_BTN_H, DONE_BTN_H, DONE_BTN_H);
            g.setColor(new Color(235, 240, 250, doneHover ? 112 : 76));
            g.fill(donePill);
            g.setColor(new Color(255, 255, 255, doneHover ? 130 : 88));
            g.draw(donePill);
            drawCenteredText(g, "Done", fontBold18, DONE_BTN_X + DONE_BTN_W * 0.5f, DONE_BTN_Y + 21.0f, Color.WHITE, true);
        }

        for (PhoneApp key : PhoneApp.values()) {
            if (!gridApps.contains(key) && !dockApps.contains(key)) {
                animatedIconPos.remove(key);
            }
        }

        for (int i = 0; i < gridApps.size(); i++) {
            PhoneApp app = gridApps.get(i);
            float targetX = gridSlotX(i);
            float targetY = gridSlotY(i);
            if (app == hiddenApp || app == draggedApp) {
                continue;
            }
            float[] pos = animatedIconPos.get(app);
            if (pos == null) {
                pos = new float[] {targetX, targetY};
                animatedIconPos.put(app, pos);
            } else {
                float dx = targetX - pos[0];
                float dy = targetY - pos[1];
                if (dx * dx + dy * dy > 0.25f) {
                    pos[0] += dx * posLerp;
                    pos[1] += dy * posLerp;
                    anyMoving = true;
                } else {
                    pos[0] = targetX;
                    pos[1] = targetY;
                }
            }
            boolean showMinus = jiggleMode && cfg != null && cfg.canUninstall(app);
            float sc = jiggleMode ? 1.0f : iconHoverScale[app.ordinal()];
            drawAppTile(g, app, pos[0], pos[1], GRID_ICON_SIZE, sc, true, jiggleMode, showMinus, animTime);
        }

        int searchW = 196;
        int searchH = 44;
        int searchX = (WIDTH - searchW) / 2;
        int searchY = 648;
        boolean searchHover = unlocked && !jiggleMode && mx >= searchX && mx <= searchX + searchW && my >= searchY && my <= searchY + searchH;
        g.setColor(new Color(18, 25, 38, jiggleMode ? 58 : (searchActive ? 162 : (searchHover ? 132 : 98))));
        g.fill(new RoundRectangle2D.Float(searchX, searchY, searchW, searchH, 44, 44));
        String searchLabel = searchActive
                ? (searchQuery.isEmpty() ? "|" : searchQuery + "_")
                : "Search";
        drawCenteredText(g, searchLabel, fontReg22, WIDTH * 0.5f, searchY + 29.0f, new Color(242, 245, 250, jiggleMode ? 135 : 255), false);

        g.setColor(DOCK_GLASS);
        g.fill(new RoundRectangle2D.Float(DOCK_X, DOCK_Y, DOCK_W, DOCK_H, 34, 34));

        int dockCount = dockApps.size();
        int dockIconSize = dockIconSize(dockCount);
        int dockTargetY = dockSlotY(dockCount);
        for (int i = 0; i < dockCount; i++) {
            PhoneApp app = dockApps.get(i);
            float targetX = dockSlotX(i, dockCount);
            float targetY = dockTargetY;
            if (app == hiddenApp || app == draggedApp) {
                continue;
            }
            float[] pos = animatedIconPos.get(app);
            if (pos == null) {
                pos = new float[] {targetX, targetY};
                animatedIconPos.put(app, pos);
            } else {
                float dx = targetX - pos[0];
                float dy = targetY - pos[1];
                if (dx * dx + dy * dy > 0.25f) {
                    pos[0] += dx * posLerp;
                    pos[1] += dy * posLerp;
                    anyMoving = true;
                } else {
                    pos[0] = targetX;
                    pos[1] = targetY;
                }
            }
            boolean showMinus = jiggleMode && cfg != null && cfg.canUninstall(app);
            float sc = jiggleMode ? 1.0f : iconHoverScale[app.ordinal()];
            drawAppTile(g, app, pos[0], pos[1], dockIconSize, sc, false, jiggleMode, showMinus, animTime);
        }

        if (jiggleMode && draggedApp != null) {
            int liftBase = GRID_ICON_SIZE;
            int drawSize = Math.round(liftBase * 1.14f);
            float cx = MathHelper.clamp(dragX, drawSize * 0.45f, WIDTH - drawSize * 0.45f);
            float cy = MathHelper.clamp(dragY, 56.0f, HEIGHT - 42.0f);
            animatedIconPos.put(draggedApp, new float[] {cx - liftBase * 0.5f, cy - liftBase * 0.5f});
            int dx = Math.round(cx - drawSize * 0.5f);
            int dy = Math.round(cy - drawSize * 0.5f);
            g.setColor(new Color(0, 0, 0, 54));
            g.fill(new RoundRectangle2D.Float(dx - 6.0f, dy + 9.0f, drawSize + 12.0f, drawSize + 12.0f, 34.0f, 34.0f));
            g.setColor(new Color(0, 0, 0, 76));
            g.fill(new RoundRectangle2D.Float(dx - 2.0f, dy + 5.0f, drawSize + 4.0f, drawSize + 4.0f, 28.0f, 28.0f));
            BufferedImage img = appIcons.get(draggedApp);
            if (img != null) {
                g.drawImage(img, dx, dy, drawSize, drawSize, null);
            }
            anyMoving = true;
        }

        homeReflowAnimating = anyMoving;

        boolean homeHover = unlocked && confirmRemoveApp == null && mx >= 110 && mx <= WIDTH - 110 && my >= HEIGHT - 56 && my <= HEIGHT;
        float hBarW = homeHover ? 202.0f : 178.0f;
        g.setColor(new Color(255, 255, 255, homeHover ? 255 : 218));
        g.fill(new RoundRectangle2D.Float((WIDTH - hBarW) * 0.5f, HEIGHT - 28, hBarW, 9, 9, 9));

        if (confirmRemoveApp != null) {
            renderRemoveAppSheet(g, mx, my, confirmRemoveApp);
        }
    }

    private void renderRemoveAppSheet(Graphics2D g, float mx, float my, PhoneApp app) {
        g.setColor(new Color(0, 0, 0, 118));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        g.setColor(new Color(0, 0, 0, 68));
        g.fill(new RoundRectangle2D.Float(REMOVE_CARD_X - 4.0f, REMOVE_CARD_Y + 6.0f, REMOVE_CARD_W + 8.0f, REMOVE_CARD_H + 8.0f, 32.0f, 32.0f));

        RoundRectangle2D.Float card = new RoundRectangle2D.Float(REMOVE_CARD_X, REMOVE_CARD_Y, REMOVE_CARD_W, REMOVE_CARD_H, 28.0f, 28.0f);
        g.setColor(new Color(244, 246, 250, 242));
        g.fill(card);

        Shape oldClip = g.getClip();
        g.setClip(card);

        boolean inButtons = my >= REMOVE_BTN_TOP && my <= REMOVE_BTN_BOTTOM;
        boolean cancelHover = inButtons && mx >= REMOVE_CARD_X && mx < REMOVE_BTN_SPLIT_X;
        boolean removeHover = inButtons && mx >= REMOVE_BTN_SPLIT_X && mx <= REMOVE_CARD_X + REMOVE_CARD_W;
        if (cancelHover) {
            g.setColor(new Color(0, 0, 0, 18));
            g.fillRect(REMOVE_CARD_X, REMOVE_BTN_TOP, REMOVE_BTN_SPLIT_X - REMOVE_CARD_X, REMOVE_BTN_BOTTOM - REMOVE_BTN_TOP);
        } else if (removeHover) {
            g.setColor(new Color(0, 0, 0, 18));
            g.fillRect(REMOVE_BTN_SPLIT_X, REMOVE_BTN_TOP, REMOVE_CARD_X + REMOVE_CARD_W - REMOVE_BTN_SPLIT_X, REMOVE_BTN_BOTTOM - REMOVE_BTN_TOP);
        }

        g.setFont(fontBold22);
        String title = ellipsize("Remove \"" + app.label() + "\"?", g.getFontMetrics(), REMOVE_CARD_W - 36);
        drawCenteredText(g, title, fontBold22, WIDTH * 0.5f, REMOVE_CARD_Y + 46.0f, new Color(0x11, 0x13, 0x18), false);
        drawCenteredText(g, "Removing from Home Screen will uninstall", fontReg16, WIDTH * 0.5f, REMOVE_CARD_Y + 84.0f, new Color(0x52, 0x58, 0x66), false);
        drawCenteredText(g, "this app. Reinstall anytime in App Store.", fontReg16, WIDTH * 0.5f, REMOVE_CARD_Y + 108.0f, new Color(0x52, 0x58, 0x66), false);

        g.setColor(new Color(0, 0, 0, 32));
        g.fillRect(REMOVE_CARD_X, REMOVE_BTN_TOP, REMOVE_CARD_W, 1);
        g.fillRect(REMOVE_BTN_SPLIT_X, REMOVE_BTN_TOP, 1, REMOVE_BTN_BOTTOM - REMOVE_BTN_TOP);

        float leftCx = (REMOVE_CARD_X + REMOVE_BTN_SPLIT_X) * 0.5f;
        float rightCx = (REMOVE_BTN_SPLIT_X + REMOVE_CARD_X + REMOVE_CARD_W) * 0.5f;
        float btnBaseY = REMOVE_BTN_TOP + 39.0f;
        drawCenteredText(g, "Cancel", fontReg22, leftCx, btnBaseY, new Color(0x00, 0x7A, 0xFF), false);
        drawCenteredText(g, "Remove App", fontBold22, rightCx, btnBaseY, new Color(0xFF, 0x3B, 0x30), false);

        g.setClip(oldClip);
        g.setColor(new Color(255, 255, 255, 190));
        g.draw(card);
    }

    private void captureAppSnapshot(PhoneApp app, AppSwitcherState switcherState) {
        if (app == null || switcherState == null) {
            return;
        }
        long now = System.nanoTime();
        BufferedImage existing = switcherState.snapshots.get(app);
        if (existing != null && now - switcherState.lastSnapshotNanos < 950_000_000L) {
            return;
        }
        switcherState.lastSnapshotNanos = now;
        int sw = Math.round(AppSwitcherRenderer.CARD_W);
        int sh = Math.round(AppSwitcherRenderer.CARD_H);
        BufferedImage snap = existing != null ? existing : new BufferedImage(sw, sh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = snap.createGraphics();
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        sg.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        sg.drawImage(buffer, 0, 0, sw, sh, null);
        sg.dispose();
        switcherState.snapshots.put(app, snap);
    }

    private void drawAppTile(
            Graphics2D g,
            PhoneApp app,
            float x,
            float y,
            int size,
            float scale,
            boolean showLabel,
            boolean jiggleMode,
            boolean showMinusBadge,
            float animTime
    ) {
        BufferedImage img = appIcons.get(app);
        float cx = x + size * 0.5f;
        float cy = y + size * 0.5f;
        int drawSize = Math.round(size * scale);
        int dx = Math.round(cx - drawSize * 0.5f);
        int dy = Math.round(cy - drawSize * 0.5f);

        AffineTransform savedTx = null;
        if (jiggleMode) {
            double phase = app.ordinal() * 1.47;
            double angle = Math.sin(animTime * 16.5 + phase) * Math.toRadians(2.4);
            double jitterX = Math.cos(animTime * 14.2 + app.ordinal() * 2.13) * 0.8;
            double jitterY = Math.sin(animTime * 15.3 + app.ordinal() * 1.91) * 0.8;
            savedTx = g.getTransform();
            g.translate(cx + jitterX, cy + jitterY);
            g.rotate(angle);
            g.translate(-cx, -cy);
        }

        if (img != null) {
            g.drawImage(img, dx, dy, drawSize, drawSize, null);
        }

        if (app.badgeCount() > 0) {
            int bx = Math.round(x) + size - 18;
            int by = Math.round(y) - 10;
            g.setColor(BADGE_RED);
            g.fill(new Ellipse2D.Float(bx, by, 34, 34));
            drawCenteredText(g, String.valueOf(app.badgeCount()), fontBold21, bx + 17.0f, by + 24.5f, Color.WHITE, false);
        }

        if (showMinusBadge) {
            int bx = Math.round(x) + MINUS_BADGE_OFFSET;
            int by = Math.round(y) + MINUS_BADGE_OFFSET;
            g.setColor(new Color(0, 0, 0, 56));
            g.fill(new Ellipse2D.Float(bx, by + 1.5f, MINUS_BADGE_SIZE, MINUS_BADGE_SIZE));
            g.setColor(new Color(30, 32, 38, 190));
            g.fill(new Ellipse2D.Float(bx + 5, by + 5, MINUS_BADGE_SIZE - 10, MINUS_BADGE_SIZE - 10));
            if (iconMinusBadge != null) {
                g.drawImage(iconMinusBadge, bx, by, null);
            }
        }

        if (savedTx != null) {
            g.setTransform(savedTx);
        }

        if (showLabel) {
            g.setFont(fontReg16);
            String label = ellipsize(app.label(), g.getFontMetrics(), MAX_LABEL_WIDTH);
            drawCenteredText(g, label, fontReg16, cx, y + size + 22.0f, Color.WHITE, true);
        }
    }

    private static String ellipsize(String text, FontMetrics fm, int maxWidth) {
        if (text == null || fm.stringWidth(text) <= maxWidth) {
            return text == null ? "" : text;
        }
        String ellipsis = fm.getFont().canDisplay('\u2026') ? "\u2026" : "...";
        int ellipsisW = fm.stringWidth(ellipsis);
        int avail = Math.max(0, maxWidth - ellipsisW);
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end)) > avail) {
            end--;
        }
        while (end > 0 && text.charAt(end - 1) == ' ') {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    private void renderActiveApp(
            Graphics2D g,
            float mx,
            float my,
            PhoneApp app,
            PhoneAppState phoneAppState,
            ContactsAppState contactsAppState,
            FaceTimeAppState faceTimeAppState,
            LibraryAppState libraryAppState,
            ShareAppState shareAppState,
            MessagesAppState messagesAppState,
            SettingsAppState settingsAppState,
            StoreAppState storeAppState,
            MineTokAppState mineTokAppState,
            SubwaySurfersState subwayState,
            FlappyBirdState flappyState,
            TicTacToeState ticTacToeState,
            MineSlitherState slitherState,
            boolean compassCopiedFlash,
            float animTime,
            boolean showingBack,
            boolean phoneOnRight,
            boolean draggingHomeBar
    ) {
        if (app == PhoneApp.PHONE) {
            phoneAppRenderer.render(g, mx, my, phoneAppState, animTime, draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.CONTACTS) {
            contactsAppRenderer.render(g, mx, my, contactsAppState, draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.VIDEO) {
            faceTimeAppRenderer.render(g, mx, my, faceTimeAppState, animTime, draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.CLOCK) {
            clockAppRenderer.render(g, mx, my, StrenthphoneClient.clockState(), draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.CAMERA) {
            cameraAppRenderer.render(g, mx, my, StrenthphoneClient.cameraState(), draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.LIBRARY) {
            libraryAppRenderer.render(g, mx, my, libraryAppState, draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.COMPASS) {
            compassAppRenderer.render(g, mx, my, compassCopiedFlash, draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.SHARE) {
            shareAppRenderer.render(g, mx, my, shareAppState, animTime, draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.MESSAGES) {
            messagesAppRenderer.render(g, mx, my, messagesAppState, animTime, draggingHomeBar, this::renderStatusBar);
            return;
        }
        if (app == PhoneApp.SETTINGS) {
            settingsAppRenderer.render(
                    g,
                    mx,
                    my,
                    settingsAppState,
                    draggingHomeBar,
                    this::renderStatusBar,
                    idx -> wallpaperThumbs[idx],
                    wallpaperStore
            );
            return;
        }
        if (app == PhoneApp.STORE) {
            appStoreRenderer.render(
                    g,
                    mx,
                    my,
                    storeAppState,
                    animTime,
                    draggingHomeBar,
                    this::renderStatusBar,
                    appIcons::get
            );
            return;
        }
        if (app == PhoneApp.MINETOK) {
            mineTokAppRenderer.render(
                    g,
                    mx,
                    my,
                    mineTokAppState,
                    animTime,
                    draggingHomeBar,
                    this::renderStatusBar
            );
            return;
        }
        if (app == PhoneApp.SUBWAY_SURFERS) {
            subwaySurfersRenderer.render(
                    g,
                    mx,
                    my,
                    subwayState,
                    animTime,
                    draggingHomeBar,
                    this::renderStatusBar
            );
            return;
        }
        if (app == PhoneApp.FLAPPY_CRAFT) {
            flappyBirdRenderer.render(
                    g,
                    mx,
                    my,
                    flappyState,
                    animTime,
                    draggingHomeBar,
                    this::renderStatusBar
            );
            return;
        }
        if (app == PhoneApp.MINE_SLITHER && slitherState != null) {
            Graphics2D landscape = (Graphics2D) g.create();
            landscape.translate(WIDTH, 0);
            landscape.rotate(Math.PI * 0.5);
            slitherRenderer.renderLandscape(landscape, my, WIDTH - mx, slitherState, animTime, draggingHomeBar);
            landscape.dispose();
            return;
        }
        if (app == PhoneApp.TIC_TAC_TOE) {
            ticTacToeRenderer.render(
                    g,
                    mx,
                    my,
                    ticTacToeState,
                    animTime,
                    draggingHomeBar,
                    this::renderStatusBar
            );
            return;
        }
        g.setColor(APP_BG);
        g.fillRect(0, 0, WIDTH, HEIGHT);
        renderStatusBar(g, true, false);

        g.setColor(APP_HEADER);
        g.fillRect(0, 56, WIDTH, 56);
        boolean backHover = mx >= 12 && mx <= 138 && my >= 56 && my <= 112;
        drawLeftText(g, "< Back", fontBold24, 22.0f, 92.0f, backHover ? new Color(0x64, 0xB5, 0xF6) : new Color(0x90, 0xCA, 0xF9));
        drawCenteredText(g, app.label(), fontBold26, WIDTH * 0.5f, 92.0f, Color.WHITE, false);

        BufferedImage img = appIcons.get(app);
        if (img != null) {
            g.drawImage(img, (WIDTH - 126) / 2, 256, 126, 126, null);
        }
        drawCenteredText(g, app.label() + " Module", fontBold28, WIDTH * 0.5f, 434.0f, Color.WHITE, false);
        drawCenteredText(g, "Ready for next build phase", fontReg22, WIDTH * 0.5f, 474.0f, new Color(0x90, 0xA0, 0xB8), false);

        boolean homeBarHover = draggingHomeBar || (mx >= 110 && mx <= WIDTH - 110 && my >= HEIGHT - 52 && my <= HEIGHT);
        float barW = homeBarHover ? 204.0f : 178.0f;
        float barH = draggingHomeBar ? 10.0f : 9.0f;
        g.setColor(new Color(255, 255, 255, homeBarHover ? 255 : 196));
        g.fill(new RoundRectangle2D.Float((WIDTH - barW) * 0.5f, HEIGHT - 28, barW, barH, barH, barH));
    }

    private void renderStatusBar(Graphics2D g, boolean showTimeLeft) {
        renderStatusBar(g, showTimeLeft, false);
    }

    private void renderStatusBar(Graphics2D g, boolean showTimeLeft, boolean darkContent) {
        if (showTimeLeft) {
            String timeStr = LocalTime.now().format(TIME_FMT);
            drawLeftText(g, timeStr, fontBold24, 32.0f, 40.0f, darkContent ? new Color(0x11, 0x13, 0x18) : Color.WHITE);
        }
        int iy = 22;
        boolean airplane = StrenthphoneClient.config() != null && StrenthphoneClient.config().isAirplaneMode();
        BufferedImage sig = darkContent ? iconSignalDark : iconSignal;
        BufferedImage wif = darkContent ? iconWifiDark : iconWifi;
        BufferedImage bat = darkContent ? iconBatteryDark : iconBattery;
        if (airplane && iconAirplaneStatus != null) {
            g.drawImage(iconAirplaneStatus, 360, iy, null);
        } else if (sig != null) {
            g.drawImage(sig, 356, iy, null);
        }
        if (wif != null) {
            g.drawImage(wif, 395, iy, null);
        }
        if (bat != null) {
            g.drawImage(bat, 434, iy, null);
        }
    }

    private static void drawSolidPixelClock(Graphics2D g, String text, float cx, float topY, int pxSize) {
        int spacing = pxSize;
        int totalCols = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            totalCols += (ch == ':') ? 2 : 6;
            if (i + 1 < text.length()) {
                totalCols += 1;
            }
        }
        int totalW = totalCols * pxSize;
        int x = Math.round(cx - totalW * 0.5f);
        int y = Math.round(topY);
        g.setColor(Color.WHITE);

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            String[] glyph;
            int wCols;
            if (ch == ':') {
                glyph = PIXEL_COLON;
                wCols = 2;
            } else if (ch >= '0' && ch <= '9') {
                glyph = PIXEL_DIGITS[ch - '0'];
                wCols = 6;
            } else {
                x += pxSize * 3;
                continue;
            }
            for (int r = 0; r < glyph.length; r++) {
                String row = glyph[r];
                for (int c = 0; c < row.length(); c++) {
                    if (row.charAt(c) == '1') {
                        g.fillRect(x + c * pxSize, y + r * pxSize, pxSize, pxSize);
                    }
                }
            }
            x += wCols * pxSize + spacing;
        }
    }

    private static void drawCenteredText(Graphics2D g, String text, Font font, float cx, float baselineY, Color color, boolean shadow) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        float x = cx - fm.stringWidth(text) * 0.5f;
        if (shadow) {
            g.setColor(new Color(0, 0, 0, Math.min(160, color.getAlpha())));
            g.drawString(text, x + 1.5f, baselineY + 1.5f);
        }
        g.setColor(color);
        g.drawString(text, x, baselineY);
    }

    private static void drawLeftText(Graphics2D g, String text, Font font, float x, float baselineY, Color color) {
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, x, baselineY);
    }

    public WallpaperStore wallpaperStore() {
        return wallpaperStore;
    }

    private static BufferedImage prescaleImage(BufferedImage src, int w, int h) {
        if (src == null) {
            return null;
        }
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    private static BufferedImage toIntArgb(BufferedImage src) {
        if (src == null) {
            return null;
        }
        if (src.getType() == BufferedImage.TYPE_INT_ARGB) {
            return src;
        }
        BufferedImage dst = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return dst;
    }

    private static BufferedImage createTintedCopy(BufferedImage src, Color tint) {
        if (src == null) {
            return null;
        }
        BufferedImage dst = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.setComposite(AlphaComposite.SrcIn);
        g.setColor(tint);
        g.fillRect(0, 0, src.getWidth(), src.getHeight());
        g.dispose();
        return dst;
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = MathHelper.clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    private static Color lerpColor(Color a, Color b, float t) {
        float k = MathHelper.clamp(t, 0.0f, 1.0f);
        int r = Math.round(a.getRed() + (b.getRed() - a.getRed()) * k);
        int gr = Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k);
        int bl = Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k);
        return new Color(r, gr, bl);
    }

    private static Color sampleIconBackdropColor(BufferedImage img) {
        if (img == null) {
            return APP_BG;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        int[][] probes = new int[][] {
                {w / 4, h / 6},
                {3 * w / 4, h / 6},
                {w / 4, 5 * h / 6},
                {3 * w / 4, 5 * h / 6},
                {w / 6, h / 2},
                {5 * w / 6, h / 2}
        };
        long sr = 0L;
        long sg = 0L;
        long sb = 0L;
        int count = 0;
        for (int[] pt : probes) {
            int argb = img.getRGB(pt[0], pt[1]);
            int a = (argb >>> 24) & 0xFF;
            if (a > 200) {
                sr += (argb >>> 16) & 0xFF;
                sg += (argb >>> 8) & 0xFF;
                sb += argb & 0xFF;
                count++;
            }
        }
        if (count == 0) {
            return APP_BG;
        }
        return new Color((int) (sr / count), (int) (sg / count), (int) (sb / count));
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static Font loadFont(String resourcePath) {
        try (InputStream is = PhoneScreenCanvas.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                return Font.createFont(Font.TRUETYPE_FONT, is);
            }
        } catch (Exception ignored) {
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 24);
    }

    private static BufferedImage loadImage(String resourcePath) {
        try (InputStream is = PhoneScreenCanvas.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                return ImageIO.read(is);
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
