package com.strenthphone.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.VoiceAudioEngine;
import com.strenthphone.audio.Microphone;
import com.strenthphone.config.PhoneConfig;
import com.strenthphone.phone.AppSwitcherState;
import com.strenthphone.phone.CameraAppState;
import com.strenthphone.phone.ClockAppState;
import com.strenthphone.phone.ContactsAppState;
import com.strenthphone.phone.FaceTimeAppState;
import com.strenthphone.phone.LibraryAppState;
import com.strenthphone.phone.MessagesAppState;
import com.strenthphone.phone.MessagesDataStore;
import com.strenthphone.phone.MineTokAppState;
import com.strenthphone.phone.PhoneAppState;
import com.strenthphone.phone.PhoneDataStore;
import com.strenthphone.phone.PhotoLibraryStore;
import com.strenthphone.phone.SettingsAppState;
import com.strenthphone.phone.ShareAppState;
import com.strenthphone.phone.StoreAppState;
import com.strenthphone.phone.FlappyBirdState;
import com.strenthphone.phone.SubwaySurfersState;
import com.strenthphone.phone.TicTacToeBot;
import com.strenthphone.phone.TicTacToeState;
import com.strenthphone.phone.MineSlitherState;
import com.strenthphone.phone.WallpaperStore;
import com.strenthphone.render.AppStoreRenderer;
import com.strenthphone.render.AppSwitcherRenderer;
import com.strenthphone.render.CameraAppRenderer;
import com.strenthphone.render.ClockAppRenderer;
import com.strenthphone.render.CompassAppRenderer;
import com.strenthphone.render.ContactsAppRenderer;
import com.strenthphone.render.FaceTimeAppRenderer;
import com.strenthphone.render.FirstPersonPhoneRenderer;
import com.strenthphone.render.LibraryAppRenderer;
import com.strenthphone.render.MessagesAppRenderer;
import com.strenthphone.render.MineTokAppRenderer;
import com.strenthphone.render.PhoneAppRenderer;
import com.strenthphone.render.PhoneScreenCanvas;
import com.strenthphone.render.SettingsAppRenderer;
import com.strenthphone.render.ShareAppRenderer;
import com.strenthphone.render.FlappyBirdRenderer;
import com.strenthphone.render.SubwaySurfersRenderer;
import com.strenthphone.render.TicTacToeRenderer;
import com.strenthphone.render.TwemojiRegistry;
import org.joml.Vector2f;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

public final class PhoneScreen extends Screen {
    private static final String[] DEV_LABELS = new String[] {
            "Yaw", "Pitch", "Roll", "Pos X", "Pos Y", "Pos Z", "Scale", "Arm X", "Arm Y", "Arm Z"
    };
    private static final float[] DEV_MIN = new float[] {
            -60.0f, -45.0f, -30.0f, -1.20f, -0.80f, -1.80f, 0.50f, -0.50f, -0.60f, -0.50f
    };
    private static final float[] DEV_MAX = new float[] {
            60.0f, 45.0f, 30.0f, 1.20f, 0.60f, -0.35f, 2.60f, 0.50f, 0.30f, 0.50f
    };
    private static final float[] DEV_STEP = new float[] {
            1.0f, 1.0f, 0.5f, 0.01f, 0.01f, 0.02f, 0.02f, 0.01f, 0.01f, 0.01f
    };

    private static PhoneScreen wallpaperDialogOwner;

    private boolean textInputFocused;
    private boolean unlocked;
    private float openProgress = 0.0f;
    private boolean closing = false;
    private boolean pinningToHud = false;
    private float unlockProgress;
    private float unlockTarget;
    private float unlockVelocity = 0.0f;

    private boolean draggingUnlock = false;
    private float unlockDragTarget = 0.0f;
    private float dragStartY = 0.0f;
    private float lastDragY = 0.0f;
    private float dragVelocityY = 0.0f;

    private boolean draggingAppClose = false;
    private boolean appDragMoved = false;
    private float appDragStartX = 0.0f;
    private float appDragStartY = 0.0f;
    private float appLastDragY = 0.0f;
    private float appDragVelocityY = 0.0f;
    private float appDragTargetProgress = 1.0f;
    private float appDragOffsetX = 0.0f;
    private float appDragOffsetY = 0.0f;
    private float appDragTargetOffsetX = 0.0f;
    private float appDragTargetOffsetY = 0.0f;

    private boolean rotatingPhone = false;
    private double rotateLastMouseX = 0.0;
    private boolean lastPhoneRight;
    private float inspectYaw;
    private float targetYaw;
    private float inspectPitch;
    private float inspectRoll;
    private float targetRoll;

    private boolean flashlightOn = false;
    private boolean searchActive = false;
    private String searchQuery = "";
    private PhoneApp activeApp = null;
    private final PhoneAppState phoneAppState = StrenthphoneClient.phoneAppState();
    private final ContactsAppState contactsAppState = new ContactsAppState();
    private final FaceTimeAppState faceTimeAppState = StrenthphoneClient.faceTimeAppState();
    private final LibraryAppState libraryAppState = new LibraryAppState();
    private final ShareAppState shareAppState = new ShareAppState();
    private final MessagesAppState messagesAppState = new MessagesAppState();
    private final SettingsAppState settingsAppState = new SettingsAppState();
    private final StoreAppState storeAppState = new StoreAppState();
    private final MineTokAppState mineTokAppState = StrenthphoneClient.mineTokAppState();
    private final SubwaySurfersState subwayState = StrenthphoneClient.subwayState();
    private final FlappyBirdState flappyState = StrenthphoneClient.flappyState();
    private final TicTacToeState ticTacToeState = StrenthphoneClient.ticTacToeAppState();
    private MineSlitherState slitherState;
    private float landscapeProgress;
    private boolean slitherMouseHeld;
    private boolean slitherSpaceHeld;

    private boolean subwaySwiping = false;
    private float subwaySwipeStartX = 0.0f;
    private float subwaySwipeStartY = 0.0f;
    private boolean subwaySwipeConsumed = false;
    private final AppSwitcherState switcherState = new AppSwitcherState();
    private float appOpenProgress = 0.0f;
    private float appOpenTarget = 0.0f;
    private float appOpenVelocity = 0.0f;
    private float appOriginX = 211.0f;
    private float appOriginY = 393.0f;
    private float appOriginSize = 90.0f;

    private int activeDevSlider = -1;
    private float printFlash = 0.0f;
    private float compassCopyFlash = 0.0f;

    private final float[] iconHoverScale = new float[PhoneApp.values().length];
    private static final boolean VULKAN_THROTTLE = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("polydium")
            || net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("vulkanmod");
    private static final long ACTIVE_UPLOAD_INTERVAL_NS = VULKAN_THROTTLE ? 33_000_000L : 20_000_000L;
    private static final long HOVER_UPLOAD_INTERVAL_NS = VULKAN_THROTTLE ? 66_000_000L : 45_000_000L;

    private long lastFrameNanos = System.nanoTime();
    private long lastUploadNanos = 0L;
    private float animTime = 0.0f;
    private boolean canvasDirty = true;
    private boolean hoverDirty = false;
    private int lastStateHash = 0;
    private int lastHoverHash = 0;

    private boolean jiggleMode = false;
    private boolean homePointerDown = false;
    private float homePressX = 0.0f;
    private float homePressY = 0.0f;
    private float homePressElapsed = 0.0f;
    private boolean homePressMoved = false;
    private PhoneApp homePressedApp = null;
    private boolean homePressedOnDock = false;
    private boolean homePressTriggeredJiggle = false;
    private PhoneApp draggedApp = null;
    private float dragCursorX = 0.0f;
    private float dragCursorY = 0.0f;
    private List<PhoneApp> jiggleHomeApps = null;
    private List<PhoneApp> jiggleDockApps = null;
    private PhoneApp confirmRemoveApp = null;

    public PhoneScreen() {
        super(Component.literal("Strenthphone"));
        PhoneConfig cfg = StrenthphoneClient.config();
        this.unlocked = cfg.isUnlockedOnOpen();
        this.unlockProgress = this.unlocked ? 1.0f : 0.0f;
        this.unlockTarget = this.unlockProgress;
        this.lastPhoneRight = isPhoneOnRight();
        PhoneDevState.syncDefaults(this.lastPhoneRight);
        this.targetYaw = PhoneDevState.yaw;
        this.inspectYaw = this.targetYaw;
        this.inspectPitch = PhoneDevState.pitch;
        this.targetRoll = PhoneDevState.roll;
        this.inspectRoll = this.targetRoll;
        for (int i = 0; i < iconHoverScale.length; i++) {
            iconHoverScale[i] = 1.0f;
        }
    }

    public PhoneScreen(PhoneApp initialApp) {
        this();
        if (initialApp != null) {
            this.unlocked = true;
            this.unlockProgress = 1.0f;
            this.unlockTarget = 1.0f;
            this.activeApp = initialApp;
            this.appOpenProgress = 1.0f;
            this.appOpenTarget = 1.0f;
        }
    }

    public void openCallApp(PhoneApp targetApp) {
        exitJiggleMode();
        this.unlocked = true;
        this.unlockProgress = 1.0f;
        this.unlockTarget = 1.0f;
        this.closing = false;
        this.searchActive = false;
        this.switcherState.open = false;
        this.switcherState.progress = 0.0f;
        this.switcherState.target = 0.0f;
        this.activeApp = targetApp;
        this.appOpenProgress = 1.0f;
        this.appOpenTarget = 1.0f;
        this.canvasDirty = true;
    }

    public void openMessagesChat(String peerUsername) {
        if (peerUsername == null || peerUsername.isEmpty()) {
            return;
        }
        StrenthphoneClient.voiceAudio().cancelRecording();
        exitJiggleMode();
        this.unlocked = true;
        this.unlockProgress = 1.0f;
        this.unlockTarget = 1.0f;
        this.closing = false;
        this.activeApp = PhoneApp.MESSAGES;
        this.appOpenProgress = 1.0f;
        this.appOpenTarget = 1.0f;
        this.messagesAppState.openChat(peerUsername, StrenthphoneClient.messages());
        StrenthphoneClient.relay().ackReadAsync(peerUsername);
        this.canvasDirty = true;
    }

    public boolean isViewingMessagesChatWith(String peerUsername) {
        return unlocked
                && activeApp == PhoneApp.MESSAGES
                && messagesAppState.view == MessagesAppState.View.CHAT
                && peerUsername != null
                && peerUsername.equalsIgnoreCase(messagesAppState.activePeer);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        setTextInputFocus(false);
        super.removed();
        slitherMouseHeld = false;
        slitherSpaceHeld = false;
        if (!pinningToHud && isSlitherOpen()) {
            closeActiveApp();
        }
        exitJiggleMode();
        if (!pinningToHud) {
            if (StrenthphoneClient.cameraState() != null) {
                StrenthphoneClient.cameraState().onScreenClosed();
            }
            if (StrenthphoneClient.voiceAudio() != null) {
                StrenthphoneClient.voiceAudio().cancelRecording();
                StrenthphoneClient.voiceAudio().stopPlayback();
            }
            Microphone.setListenEnabled(false);
        }
    }

    public void onResumeFromPin() {
        this.pinningToHud = false;
        this.lastFrameNanos = System.nanoTime();
        this.canvasDirty = true;
    }

    public void preparePinnedPickup() {
        this.pinningToHud = true;
        this.lastFrameNanos = System.nanoTime();
        this.canvasDirty = true;
    }

    public void renderPinnedTick(Minecraft mc) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameNanos) / 1_000_000_000.0f));
        lastFrameNanos = now;
        animTime += dt;
        if (compassCopyFlash > 0.0f) {
            compassCopyFlash = Math.max(0.0f, compassCopyFlash - dt);
        }

        boolean phoneRight = isPhoneOnRight();
        if (phoneRight != lastPhoneRight) {
            lastPhoneRight = phoneRight;
            PhoneDevState.syncDefaults(phoneRight);
            targetYaw = PhoneDevState.yaw;
            targetRoll = PhoneDevState.roll;
            inspectPitch = PhoneDevState.pitch;
        }

        updateAnimations(dt);
        StrenthphoneClient.relay().setActiveChatPeer(
                (unlocked && activeApp == PhoneApp.MESSAGES && messagesAppState.view == MessagesAppState.View.CHAT)
                        ? messagesAppState.activePeer
                        : null
        );

        boolean cameraOpen = unlocked && activeApp == PhoneApp.CAMERA && appOpenTarget > 0.5f;
        boolean faceTimeCamOpen = unlocked && activeApp == PhoneApp.VIDEO && appOpenTarget > 0.5f
                && faceTimeAppState.isInCall() && faceTimeAppState.cameraOn;
        boolean cameraAnimating = StrenthphoneClient.cameraState().update(
                mc,
                dt,
                cameraOpen,
                faceTimeCamOpen,
                faceTimeAppState.frontCamera
        );
        boolean libraryPlayback = false;
        if (unlocked && activeApp == PhoneApp.LIBRARY && libraryAppState.isViewingPhoto()) {
            List<PhotoLibraryStore.PhotoEntry> libList = StrenthphoneClient.photos().filteredMedia(libraryAppState.favoritesOnly);
            if (!libList.isEmpty() && libraryAppState.viewerIndex < libList.size()) {
                libraryPlayback = libraryAppState.updatePlayback(dt, libList.get(libraryAppState.viewerIndex));
            } else {
                StrenthphoneClient.videoAudio().stop();
            }
        } else if (unlocked && activeApp == PhoneApp.MINETOK && appOpenTarget > 0.5f) {
            mineTokAppState.syncAudio(true);
        } else {
            StrenthphoneClient.videoAudio().stop();
        }
        boolean storeAnimating = storeAppState.update(dt, StrenthphoneClient.config());
        boolean subwayAnimating = unlocked && activeApp == PhoneApp.SUBWAY_SURFERS && appOpenTarget > 0.5f && subwayState.update(dt);
        boolean flappyAnimating = unlocked && activeApp == PhoneApp.FLAPPY_CRAFT && appOpenTarget > 0.5f && flappyState.update(dt);
        boolean slitherAnimating = isSlitherOpen() && slitherState.update(dt, MineSlitherState.LANDSCAPE_W * 0.5f, MineSlitherState.LANDSCAPE_H * 0.5f, false);
        boolean tttAnimating = unlocked && activeApp == PhoneApp.TIC_TAC_TOE && appOpenTarget > 0.5f && ticTacToeState.update(dt);
        boolean switcherAnimating = switcherState.update(dt);

        float mx = -1000.0f;
        float my = -1000.0f;
        List<PhoneApp> gridApps = getFilteredGridApps();
        List<PhoneApp> dockApps = getDockApps();
        boolean iconsAnimating = updateIconHoverScales(mx, my, dt, gridApps, dockApps);

        boolean showingBack = Math.abs(normalizeAngle(targetYaw)) > 90.0f;
        boolean appTransitioning = activeApp != null && (
                draggingAppClose
                        || Math.abs(appOpenTarget - appOpenProgress) > 0.002f
                        || Math.abs(appOpenVelocity) > 0.008f
                        || Math.abs(appDragOffsetX) > 0.3f
                        || Math.abs(appDragOffsetY) > 0.3f
        );
        boolean unlockAnimating = draggingUnlock
                || Math.abs(unlockTarget - unlockProgress) > 0.002f
                || Math.abs(unlockVelocity) > 0.008f;
        int stateHash = computeScreenStateHash(showingBack, phoneRight);
        if (stateHash != lastStateHash || iconsAnimating || appTransitioning || unlockAnimating || cameraAnimating || libraryPlayback || storeAnimating || subwayAnimating || flappyAnimating || tttAnimating || slitherAnimating || switcherAnimating) {
            canvasDirty = true;
            lastStateHash = stateHash;
        }

        boolean lockScreenPulseActive = unlockProgress < 0.99f && !draggingUnlock;
        boolean voiceCallRinging = activeApp == PhoneApp.PHONE
                && phoneAppState.isInVoiceCall()
                && phoneAppState.isRingingPulse();
        boolean faceTimeRinging = activeApp == PhoneApp.VIDEO && faceTimeAppState.isRinging();
        boolean clockLive = activeApp == PhoneApp.CLOCK && StrenthphoneClient.clockState().needsFastTick();
        boolean shareRadarActive = activeApp == PhoneApp.SHARE
                && !shareAppState.isPickingPhoto()
                && shareAppState.visibility != ShareAppState.Visibility.OFF;
        boolean voiceLive = unlocked && activeApp == PhoneApp.MESSAGES
                && (StrenthphoneClient.voiceAudio().isRecording() || StrenthphoneClient.voiceAudio().isAnyPlaying());
        boolean mineTokLive = unlocked && activeApp == PhoneApp.MINETOK
                && mineTokAppState.isShowingVideoFeed() && !mineTokAppState.paused && mineTokAppState.currentVideo() != null;
        boolean jiggleLive = unlocked && activeApp == null && (jiggleMode || StrenthphoneClient.canvas().isHomeReflowAnimating());
        long minInterval = (canvasDirty || clockLive || mineTokLive || jiggleLive)
                ? ACTIVE_UPLOAD_INTERVAL_NS
                : ((lockScreenPulseActive || voiceCallRinging || faceTimeRinging || shareRadarActive || voiceLive) ? 66_000_000L : Long.MAX_VALUE);
        if (now - lastUploadNanos >= minInterval) {
            lastUploadNanos = now;
            canvasDirty = false;
            hoverDirty = false;
            StrenthphoneClient.canvas().renderAndUpload(
                    mc,
                    mx,
                    my,
                    unlockProgress,
                    unlocked,
                    draggingUnlock,
                    flashlightOn,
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
                    switcherState,
                    compassCopyFlash > 0.0f,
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
                    phoneRight,
                    jiggleMode,
                    draggedApp,
                    dragCursorX,
                    dragCursorY,
                    confirmRemoveApp
            );
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        setTextInputFocus(wantsTextInput());
        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameNanos) / 1_000_000_000.0f));
        lastFrameNanos = now;
        animTime += dt;
        if (compassCopyFlash > 0.0f) {
            compassCopyFlash = Math.max(0.0f, compassCopyFlash - dt);
        }

        boolean phoneRight = isPhoneOnRight();
        if (phoneRight != lastPhoneRight) {
            lastPhoneRight = phoneRight;
            PhoneDevState.syncDefaults(phoneRight);
            targetYaw = PhoneDevState.yaw;
            targetRoll = PhoneDevState.roll;
            inspectPitch = PhoneDevState.pitch;
        }
        if (PhoneDevState.customActive && !rotatingPhone) {
            targetYaw = PhoneDevState.yaw;
            inspectYaw = PhoneDevState.yaw;
            inspectPitch = PhoneDevState.pitch;
            targetRoll = PhoneDevState.roll;
            inspectRoll = PhoneDevState.roll;
        }
        if (printFlash > 0.0f) {
            printFlash = Math.max(0.0f, printFlash - dt);
        }
        if (compassCopyFlash > 0.0f) {
            compassCopyFlash = Math.max(0.0f, compassCopyFlash - dt);
        }

        updateAnimations(dt);
        StrenthphoneClient.relay().setActiveChatPeer(
                (unlocked && activeApp == PhoneApp.MESSAGES && messagesAppState.view == MessagesAppState.View.CHAT)
                        ? messagesAppState.activePeer
                        : null
        );

        boolean cameraOpen = unlocked && activeApp == PhoneApp.CAMERA && appOpenTarget > 0.5f;
        boolean faceTimeCamOpen = unlocked && activeApp == PhoneApp.VIDEO && appOpenTarget > 0.5f
                && faceTimeAppState.isInCall() && faceTimeAppState.cameraOn;
        boolean cameraAnimating = StrenthphoneClient.cameraState().update(
                Minecraft.getInstance(),
                dt,
                cameraOpen,
                faceTimeCamOpen,
                faceTimeAppState.frontCamera
        );
        boolean libraryPlayback = false;
        if (unlocked && activeApp == PhoneApp.LIBRARY && libraryAppState.isViewingPhoto()) {
            List<PhotoLibraryStore.PhotoEntry> libList = StrenthphoneClient.photos().filteredMedia(libraryAppState.favoritesOnly);
            if (!libList.isEmpty() && libraryAppState.viewerIndex < libList.size()) {
                libraryPlayback = libraryAppState.updatePlayback(dt, libList.get(libraryAppState.viewerIndex));
            } else {
                StrenthphoneClient.videoAudio().stop();
            }
        } else if (unlocked && activeApp == PhoneApp.MINETOK && appOpenTarget > 0.5f) {
            mineTokAppState.syncAudio(true);
        } else {
            StrenthphoneClient.videoAudio().stop();
        }
        boolean storeAnimating = storeAppState.update(dt, StrenthphoneClient.config());
        boolean subwayAnimating = unlocked && activeApp == PhoneApp.SUBWAY_SURFERS && appOpenTarget > 0.5f && subwayState.update(dt);
        boolean flappyAnimating = unlocked && activeApp == PhoneApp.FLAPPY_CRAFT && appOpenTarget > 0.5f && flappyState.update(dt);
        boolean tttAnimating = unlocked && activeApp == PhoneApp.TIC_TAC_TOE && appOpenTarget > 0.5f && ticTacToeState.update(dt);
        boolean switcherAnimating = switcherState.update(dt);

        Vector2f localMouse = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
        float mx = localMouse.x;
        float my = localMouse.y;
        boolean slitherAnimating = isSlitherOpen() && slitherState.update(dt, my, PhoneScreenCanvas.WIDTH - mx, slitherSpaceHeld || slitherMouseHeld);

        if (homePointerDown && !jiggleMode && !homePressMoved && !searchActive
                && unlocked && activeApp == null && appOpenProgress <= 0.01f
                && !switcherState.open && Math.abs(normalizeAngle(inspectYaw)) < 62.0f) {
            homePressElapsed += dt;
            if (homePressElapsed >= 0.42f) {
                enterJiggleMode();
                homePressTriggeredJiggle = true;
                if (homePressedApp != null) {
                    startDraggingApp(homePressedApp, isInsideScreen(mx, my) ? mx : homePressX, isInsideScreen(mx, my) ? my : homePressY);
                }
                canvasDirty = true;
            }
        }
        if (jiggleMode && draggedApp != null && isInsideScreen(mx, my)) {
            dragCursorX = mx;
            dragCursorY = my;
            updateDraggedAppSlot(mx, my);
        }

        List<PhoneApp> gridApps = getFilteredGridApps();
        List<PhoneApp> dockApps = getDockApps();
        boolean iconsAnimating = updateIconHoverScales(mx, my, dt, gridApps, dockApps);

        boolean showingBack = Math.abs(normalizeAngle(targetYaw)) > 90.0f;
        boolean appTransitioning = activeApp != null && (
                draggingAppClose
                        || Math.abs(appOpenTarget - appOpenProgress) > 0.002f
                        || Math.abs(appOpenVelocity) > 0.008f
                        || Math.abs(appDragOffsetX) > 0.3f
                        || Math.abs(appDragOffsetY) > 0.3f
        );
        boolean unlockAnimating = draggingUnlock
                || Math.abs(unlockTarget - unlockProgress) > 0.002f
                || Math.abs(unlockVelocity) > 0.008f;
        int stateHash = computeScreenStateHash(showingBack, phoneRight);
        if (stateHash != lastStateHash || iconsAnimating || appTransitioning || unlockAnimating || cameraAnimating || libraryPlayback || storeAnimating || subwayAnimating || flappyAnimating || tttAnimating || slitherAnimating || switcherAnimating) {
            canvasDirty = true;
            lastStateHash = stateHash;
        }
        int hoverHash = computeHoverHash(mx, my);
        if (hoverHash != lastHoverHash) {
            hoverDirty = true;
            lastHoverHash = hoverHash;
        }

        boolean lockScreenPulseActive = unlockProgress < 0.99f && !draggingUnlock;
        boolean voiceCallRinging = activeApp == PhoneApp.PHONE
                && phoneAppState.isInVoiceCall()
                && phoneAppState.isRingingPulse();
        boolean faceTimeRinging = activeApp == PhoneApp.VIDEO && faceTimeAppState.isRinging();
        boolean clockLive = activeApp == PhoneApp.CLOCK && StrenthphoneClient.clockState().needsFastTick();
        boolean shareRadarActive = activeApp == PhoneApp.SHARE
                && !shareAppState.isPickingPhoto()
                && shareAppState.visibility != ShareAppState.Visibility.OFF;
        boolean voiceLive = unlocked && activeApp == PhoneApp.MESSAGES
                && (StrenthphoneClient.voiceAudio().isRecording() || StrenthphoneClient.voiceAudio().isAnyPlaying());
        boolean mineTokLive = unlocked && activeApp == PhoneApp.MINETOK
                && mineTokAppState.isShowingVideoFeed() && !mineTokAppState.paused && mineTokAppState.currentVideo() != null;
        boolean jiggleLive = unlocked && activeApp == null && (jiggleMode || StrenthphoneClient.canvas().isHomeReflowAnimating());
        long minInterval = (canvasDirty || clockLive || mineTokLive || jiggleLive)
                ? ACTIVE_UPLOAD_INTERVAL_NS
                : (hoverDirty
                        ? HOVER_UPLOAD_INTERVAL_NS
                        : ((lockScreenPulseActive || voiceCallRinging || faceTimeRinging || shareRadarActive || voiceLive) ? 66_000_000L : Long.MAX_VALUE));
        if (now - lastUploadNanos >= minInterval) {
            lastUploadNanos = now;
            canvasDirty = false;
            hoverDirty = false;
            StrenthphoneClient.canvas().renderAndUpload(
                    Minecraft.getInstance(),
                    mx,
                    my,
                    unlockProgress,
                    unlocked,
                    draggingUnlock,
                    flashlightOn,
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
                    switcherState,
                    compassCopyFlash > 0.0f,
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
                    phoneRight,
                    jiggleMode,
                    draggedApp,
                    dragCursorX,
                    dragCursorY,
                    confirmRemoveApp
            );
        }

        if (PhoneDevState.panelOpen) {
            renderDevPanel(context, mouseX, mouseY, phoneRight);
        }
        if (StrenthphoneClient.notificationOverlay() != null) {
            StrenthphoneClient.notificationOverlay().render(context, mouseX, mouseY, true);
        }
    }

    public boolean isSlitherOpen() {
        return activeApp == PhoneApp.MINE_SLITHER && appOpenTarget > 0.5f && !closing;
    }

    public float landscapePose() {
        return landscapeProgress * landscapeProgress * (3.0f - 2.0f * landscapeProgress);
    }

    private void closeSlither() {
        slitherMouseHeld = false;
        slitherSpaceHeld = false;
        slitherState.onClose();
    }

    private void updateAnimations(float dt) {
        float step = dt / 0.35f;
        landscapeProgress = isSlitherOpen() ? Math.min(1.0f, landscapeProgress + step) : Math.max(0.0f, landscapeProgress - step);
        if (closing) {
            openProgress = Math.max(0.0f, openProgress - dt * 6.0f);
            if (openProgress <= 0.01f) {
                super.onClose();
            }
        } else {
            openProgress = Math.min(1.0f, openProgress + dt * 5.2f);
        }

        if (draggingUnlock) {
            unlockProgress += (unlockDragTarget - unlockProgress) * Math.min(1.0f, dt * 15.0f);
            unlockVelocity = 0.0f;
        } else {
            boolean openingLock = unlockTarget > 0.5f;
            float response = openingLock ? 0.48f : 0.44f;
            float dampingFraction = openingLock ? 0.90f : 0.76f;
            float omega = (float) (2.0 * Math.PI / response);
            float stiffness = omega * omega;
            float damping = 2.0f * dampingFraction * omega;

            int steps = dt > 0.018f ? 2 : 1;
            float subDt = dt / steps;
            for (int s = 0; s < steps; s++) {
                float accel = stiffness * (unlockTarget - unlockProgress) - damping * unlockVelocity;
                unlockVelocity += accel * subDt;
                unlockProgress += unlockVelocity * subDt;
            }
            if (unlockProgress < 0.0f) {
                unlockProgress = 0.0f;
                if (unlockVelocity < 0.0f) {
                    unlockVelocity = -unlockVelocity * 0.25f;
                }
            } else if (unlockProgress > 1.0f) {
                unlockProgress = 1.0f;
                unlockVelocity = 0.0f;
            }

            if (Math.abs(unlockTarget - unlockProgress) < 0.002f && Math.abs(unlockVelocity) < 0.008f) {
                unlockProgress = unlockTarget;
                unlockVelocity = 0.0f;
            }
            unlocked = unlockTarget > 0.5f && unlockProgress > 0.96f;
        }

        if (!rotatingPhone) {
            inspectYaw += (targetYaw - inspectYaw) * Math.min(1.0f, dt * 10.0f);
        }
        inspectRoll += (targetRoll - inspectRoll) * Math.min(1.0f, dt * 10.0f);

        if (activeApp != null) {
            if (unlocked && appOpenTarget > 0.5f && (switcherState.recentApps.isEmpty() || switcherState.recentApps.get(0) != activeApp)) {
                switcherState.touchApp(activeApp);
            }
            if (draggingAppClose) {
                float follow = Math.min(1.0f, dt * 20.0f);
                appOpenProgress += (appDragTargetProgress - appOpenProgress) * follow;
                appDragOffsetX += (appDragTargetOffsetX - appDragOffsetX) * follow;
                appDragOffsetY += (appDragTargetOffsetY - appDragOffsetY) * follow;
                appOpenVelocity = 0.0f;
            } else {
                boolean opening = appOpenTarget > 0.5f;
                float response = opening ? 0.36f : 0.32f;
                float dampingFraction = opening ? 0.88f : 0.90f;
                float omega = (float) (2.0 * Math.PI / response);
                float stiffness = omega * omega;
                float damping = 2.0f * dampingFraction * omega;

                int steps = dt > 0.018f ? 2 : 1;
                float subDt = dt / steps;
                for (int s = 0; s < steps; s++) {
                    float accel = stiffness * (appOpenTarget - appOpenProgress) - damping * appOpenVelocity;
                    appOpenVelocity += accel * subDt;
                    appOpenProgress += appOpenVelocity * subDt;
                }
                appOpenProgress = Mth.clamp(appOpenProgress, 0.0f, 1.0f);

                float decay = Math.min(1.0f, dt * 11.5f);
                appDragOffsetX += (0.0f - appDragOffsetX) * decay;
                appDragOffsetY += (0.0f - appDragOffsetY) * decay;
                if (Math.abs(appDragOffsetX) < 0.25f) {
                    appDragOffsetX = 0.0f;
                }
                if (Math.abs(appDragOffsetY) < 0.25f) {
                    appDragOffsetY = 0.0f;
                }

                if (Math.abs(appOpenTarget - appOpenProgress) < 0.002f
                        && Math.abs(appOpenVelocity) < 0.008f
                        && appDragOffsetX == 0.0f
                        && appDragOffsetY == 0.0f) {
                    appOpenProgress = appOpenTarget;
                    appOpenVelocity = 0.0f;
                    if (appOpenTarget < 0.5f) {
                        activeApp = null;
                    }
                }
            }
        }
    }

    private void launchApp(PhoneApp app, float ox, float oy, float oSize) {
        if (activeApp == app && appOpenTarget > 0.5f) {
            return;
        }
        switcherState.touchApp(app);
        switcherState.open = false;
        switcherState.progress = 0.0f;
        switcherState.target = 0.0f;
        draggingAppClose = false;
        appDragOffsetX = 0.0f;
        appDragOffsetY = 0.0f;
        appDragTargetOffsetX = 0.0f;
        appDragTargetOffsetY = 0.0f;
        if (isSlitherOpen()) {
            closeSlither();
        }
        activeApp = app;
        if (app == PhoneApp.MINE_SLITHER) {
            if (slitherState == null) {
                slitherState = new MineSlitherState();
            }
            slitherState.prepareForOpen(ContactsAppRenderer.localPlayerName());
        }
        if (app == PhoneApp.CONTACTS || app == PhoneApp.MESSAGES || app == PhoneApp.VIDEO) {
            StrenthphoneClient.relay().refreshFriendsAsync();
        }
        if (app == PhoneApp.MINETOK) {
            if (mineTokAppState.feed.isEmpty() && !mineTokAppState.loadingFeed) {
                mineTokAppState.reloadFeed();
            } else {
                mineTokAppState.resetPlaybackForCurrent();
            }
        }
        if (app == PhoneApp.SUBWAY_SURFERS) {
            subwayState.prepareForOpen(ContactsAppRenderer.localPlayerName());
        }
        if (app == PhoneApp.FLAPPY_CRAFT) {
            flappyState.prepareForOpen(ContactsAppRenderer.localPlayerName());
        }
        if (app == PhoneApp.TIC_TAC_TOE) {
            ticTacToeState.prepareForOpen(ContactsAppRenderer.localPlayerName());
        }
        appOriginX = ox;
        appOriginY = oy;
        appOriginSize = oSize;
        appOpenTarget = 1.0f;
        appOpenVelocity = Math.max(appOpenVelocity, 1.8f);
        canvasDirty = true;
    }

    private void closeActiveApp() {
        if (activeApp == null) {
            return;
        }
        if (isSlitherOpen()) {
            closeSlither();
        }
        if (activeApp == PhoneApp.SETTINGS) {
            settingsAppState.resetToMain();
        }
        if (activeApp == PhoneApp.STORE) {
            storeAppState.resetToHome();
        }
        if (activeApp == PhoneApp.MINETOK) {
            mineTokAppState.syncAudio(false);
        }
        if (activeApp == PhoneApp.SUBWAY_SURFERS && subwayState.phase == SubwaySurfersState.Phase.PLAYING) {
            subwayState.togglePause();
        }
        if (activeApp == PhoneApp.FLAPPY_CRAFT && (flappyState.phase == FlappyBirdState.Phase.PLAYING || flappyState.phase == FlappyBirdState.Phase.DYING)) {
            flappyState.resetToReady();
        }
        resolveAppSlotBounds(activeApp);
        appOpenTarget = 0.0f;
        canvasDirty = true;
    }

    private void resolveAppSlotBounds(PhoneApp app) {
        List<PhoneApp> gridApps = getFilteredGridApps();
        for (int i = 0; i < gridApps.size(); i++) {
            if (gridApps.get(i) == app) {
                appOriginX = PhoneScreenCanvas.gridSlotX(i);
                appOriginY = PhoneScreenCanvas.gridSlotY(i);
                appOriginSize = PhoneScreenCanvas.GRID_ICON_SIZE;
                return;
            }
        }
        List<PhoneApp> dockApps = getDockApps();
        int dockCount = dockApps.size();
        for (int i = 0; i < dockCount; i++) {
            if (dockApps.get(i) == app) {
                appOriginX = PhoneScreenCanvas.dockSlotX(i, dockCount);
                appOriginY = PhoneScreenCanvas.dockSlotY(dockCount);
                appOriginSize = PhoneScreenCanvas.dockIconSize(dockCount);
                return;
            }
        }
        appOriginX = (PhoneScreenCanvas.WIDTH - 90.0f) * 0.5f;
        appOriginY = (PhoneScreenCanvas.HEIGHT - 90.0f) * 0.5f;
        appOriginSize = 90.0f;
    }

    private boolean updateIconHoverScales(float mx, float my, float dt, List<PhoneApp> gridApps, List<PhoneApp> dockApps) {
        boolean changed = false;
        boolean onHome = unlocked && !jiggleMode && (activeApp == null || appOpenTarget < 0.5f) && Math.abs(normalizeAngle(inspectYaw)) < 62.0f;
        for (int i = 0; i < gridApps.size(); i++) {
            PhoneApp app = gridApps.get(i);
            int ix = PhoneScreenCanvas.gridSlotX(i);
            int iy = PhoneScreenCanvas.gridSlotY(i);
            boolean hover = onHome && mx >= ix - 6 && mx <= ix + PhoneScreenCanvas.GRID_ICON_SIZE + 6 && my >= iy - 6 && my <= iy + PhoneScreenCanvas.GRID_ICON_SIZE + 26;
            int idx = app.ordinal();
            float target = hover ? 1.09f : 1.0f;
            float diff = target - iconHoverScale[idx];
            if (Math.abs(diff) > 0.001f) {
                iconHoverScale[idx] += diff * Math.min(1.0f, dt * 16.0f);
                changed = true;
            } else {
                iconHoverScale[idx] = target;
            }
        }
        int dockCount = dockApps.size();
        int dockSize = PhoneScreenCanvas.dockIconSize(dockCount);
        int dockY = PhoneScreenCanvas.dockSlotY(dockCount);
        for (int i = 0; i < dockCount; i++) {
            PhoneApp app = dockApps.get(i);
            int ix = PhoneScreenCanvas.dockSlotX(i, dockCount);
            boolean hover = onHome && mx >= ix - 6 && mx <= ix + dockSize + 6 && my >= dockY - 6 && my <= dockY + dockSize + 6;
            int idx = app.ordinal();
            float target = hover ? 1.09f : 1.0f;
            float diff = target - iconHoverScale[idx];
            if (Math.abs(diff) > 0.001f) {
                iconHoverScale[idx] += diff * Math.min(1.0f, dt * 16.0f);
                changed = true;
            } else {
                iconHoverScale[idx] = target;
            }
        }
        return changed;
    }

    private int computeHoverHash(float mx, float my) {
        if (mx < 0.0f || mx > PhoneScreenCanvas.WIDTH || my < 0.0f || my > PhoneScreenCanvas.HEIGHT) {
            return 0;
        }
        int hoverMask = 1;
        if (unlockProgress < 0.99f) {
            int slideUp = Math.round(unlockProgress * PhoneScreenCanvas.HEIGHT);
            if (distSq(mx, my + slideUp, 92, 748) <= 46 * 46) {
                hoverMask |= 2;
            }
            if (distSq(mx, my + slideUp, PhoneScreenCanvas.WIDTH - 92, 748) <= 46 * 46) {
                hoverMask |= 4;
            }
            return hoverMask;
        }
        if (activeApp == null) {
            if (confirmRemoveApp != null) {
                if (my >= PhoneScreenCanvas.REMOVE_BTN_TOP && my <= PhoneScreenCanvas.REMOVE_BTN_BOTTOM) {
                    if (mx >= PhoneScreenCanvas.REMOVE_CARD_X && mx < PhoneScreenCanvas.REMOVE_BTN_SPLIT_X) {
                        hoverMask |= 128;
                    } else if (mx >= PhoneScreenCanvas.REMOVE_BTN_SPLIT_X && mx <= PhoneScreenCanvas.REMOVE_CARD_X + PhoneScreenCanvas.REMOVE_CARD_W) {
                        hoverMask |= 256;
                    }
                }
                return hoverMask;
            }
            if (jiggleMode) {
                if (mx >= PhoneScreenCanvas.DONE_BTN_X - 4 && mx <= PhoneScreenCanvas.DONE_BTN_X + PhoneScreenCanvas.DONE_BTN_W + 4
                        && my >= PhoneScreenCanvas.DONE_BTN_Y - 4 && my <= PhoneScreenCanvas.DONE_BTN_Y + PhoneScreenCanvas.DONE_BTN_H + 4) {
                    hoverMask |= 512;
                }
            }
            int searchX = (PhoneScreenCanvas.WIDTH - 196) / 2;
            if (mx >= searchX && mx <= searchX + 196 && my >= 648 && my <= 692) {
                hoverMask |= 8;
            }
            if (mx >= 110 && mx <= PhoneScreenCanvas.WIDTH - 110 && my >= PhoneScreenCanvas.HEIGHT - 56 && my <= PhoneScreenCanvas.HEIGHT) {
                hoverMask |= 16;
            }
            if (switcherState.open) {
                hoverMask = (hoverMask << 6) ^ (Math.round(mx / 28.0f) * 31 + Math.round(my / 28.0f));
            }
            return hoverMask;
        }
        if (mx >= 12 && mx <= 138 && my >= 56 && my <= 112) {
            hoverMask |= 32;
        }
        if (mx >= 110 && mx <= PhoneScreenCanvas.WIDTH - 110 && my >= PhoneScreenCanvas.HEIGHT - 52 && my <= PhoneScreenCanvas.HEIGHT) {
            hoverMask |= 64;
        }
        return (hoverMask << 6) ^ (Math.round(mx / 28.0f) * 31 + Math.round(my / 28.0f));
    }

    private int computeScreenStateHash(boolean showingBack, boolean phoneRight) {
        PhoneConfig cfg = StrenthphoneClient.config();
        int h = 17;
        h = 31 * h + cfg.getWallpaperIndex();
        h = 31 * h + (cfg.isCustomWallpaperSelected() ? 1 : 0);
        h = 31 * h + StrenthphoneClient.canvas().wallpaperStore().revision();
        h = 31 * h + cfg.getCaseColor();
        h = 31 * h + (cfg.isAirplaneMode() ? 1 : 0);
        h = 31 * h + (cfg.isMinecraftFont() ? 1 : 0);
        h = 31 * h + Math.round(cfg.getBrightness() * 100.0f);
        h = 31 * h + (unlocked ? 1 : 0);
        h = 31 * h + (draggingUnlock ? 1 : 0);
        h = 31 * h + (flashlightOn ? 1 : 0);
        h = 31 * h + (searchActive ? 1 : 0);
        h = 31 * h + (showingBack ? 1 : 0);
        h = 31 * h + (phoneRight ? 1 : 0);
        h = 31 * h + searchQuery.hashCode();
        h = 31 * h + (activeApp == null ? -1 : activeApp.ordinal());
        h = 31 * h + (draggingAppClose ? 1 : 0);
        h = 31 * h + Math.round(appOpenProgress * 1000.0f);
        h = 31 * h + Math.round(appDragOffsetX * 10.0f);
        h = 31 * h + Math.round(appDragOffsetY * 10.0f);
        h = 31 * h + Math.round(unlockProgress * 500.0f);
        h = 31 * h + switcherState.stateHash();
        long nowSec = System.currentTimeMillis() / 1000L;
        h = 31 * h + (int) (activeApp == PhoneApp.CLOCK ? nowSec : (nowSec / 15L));

        if (unlockProgress >= 0.99f && activeApp == null) {
            h = 31 * h + StrenthphoneClient.messages().totalUnreadCount();
            h = 31 * h + StrenthphoneClient.phoneData().incomingRequestCount();
            h = 31 * h + StrenthphoneClient.relay().connectionStatus().hashCode();
            h = 31 * h + (jiggleMode ? 1 : 0);
            h = 31 * h + (draggedApp == null ? -1 : draggedApp.ordinal());
            h = 31 * h + (confirmRemoveApp == null ? -1 : confirmRemoveApp.ordinal());
            h = 31 * h + getFilteredGridApps().hashCode();
            h = 31 * h + getDockApps().hashCode();
        } else if (unlockProgress >= 0.99f) {
            if (activeApp == PhoneApp.PHONE) {
                h = 31 * h + phoneAppState.stateHash();
                h = 31 * h + StrenthphoneClient.avatars().version();
                h = 31 * h + StrenthphoneClient.phoneData().recents().size();
                h = 31 * h + StrenthphoneClient.phoneData().contacts().size();
            } else if (activeApp == PhoneApp.CONTACTS) {
                PhoneDataStore store = StrenthphoneClient.phoneData();
                h = 31 * h + contactsAppState.stateHash();
                h = 31 * h + StrenthphoneClient.avatars().version();
                h = 31 * h + store.contacts().size();
                h = 31 * h + store.friendRequests().size();
                h = 31 * h + store.blockedPlayers().size();
                h = 31 * h + (store.isAllowFriendRequests() ? 1 : 0);
            } else if (activeApp == PhoneApp.VIDEO) {
                PhoneDataStore store = StrenthphoneClient.phoneData();
                h = 31 * h + store.contacts().hashCode();
                h = 31 * h + faceTimeAppState.stateHash();
                h = 31 * h + StrenthphoneClient.relay().mediaRevision();
                h = 31 * h + StrenthphoneClient.avatars().version();
                h = 31 * h + StrenthphoneClient.cameraState().previewVersion();
                h = 31 * h + store.faceTimeRecents().size();
                if (faceTimeAppState.isGroupCall()) {
                    h = 31 * h + (int) (System.currentTimeMillis() / 160L);
                }
            } else if (activeApp == PhoneApp.CLOCK) {
                h = 31 * h + StrenthphoneClient.clockState().stateHash();
            } else if (activeApp == PhoneApp.CAMERA) {
                h = 31 * h + StrenthphoneClient.cameraState().stateHash();
                h = 31 * h + StrenthphoneClient.photos().version();
            } else if (activeApp == PhoneApp.LIBRARY) {
                h = 31 * h + libraryAppState.stateHash();
                h = 31 * h + StrenthphoneClient.photos().version();
            } else if (activeApp == PhoneApp.SETTINGS) {
                h = 31 * h + settingsAppState.stateHash(cfg);
                h = 31 * h + (StrenthphoneClient.canvas().wallpaperStore().isImporting() ? 1 : 0);
                if (settingsAppState.page == SettingsAppState.Page.WALLPAPER_GALLERY) {
                    h = 31 * h + StrenthphoneClient.photos().version();
                }
                if (isViewingMic()) {
                    h = 31 * h + Microphone.level + Microphone.status.hashCode();
                }
                h = 31 * h + StrenthphoneClient.avatars().version();
                h = 31 * h + StrenthphoneClient.relay().connectionStatus().hashCode();
            } else if (activeApp == PhoneApp.STORE) {
                h = 31 * h + storeAppState.stateHash(cfg);
                h = 31 * h + StrenthphoneClient.avatars().version();
                if (storeAppState.searchFocused) {
                    h = 31 * h + (int) (animTime * 2.0f);
                }
            } else if (activeApp == PhoneApp.MINETOK) {
                h = 31 * h + mineTokAppState.stateHash();
                h = 31 * h + StrenthphoneClient.avatars().version();
                h = 31 * h + StrenthphoneClient.photos().version();
                if (mineTokAppState.isShowingVideoFeed() && !mineTokAppState.paused && mineTokAppState.currentVideo() != null) {
                    h = 31 * h + (int) (System.currentTimeMillis() / 75L);
                }
                if (mineTokAppState.searchFocused || mineTokAppState.commentFocused || mineTokAppState.captionFocused) {
                    h = 31 * h + (int) (animTime * 2.0f);
                }
            } else if (activeApp == PhoneApp.SUBWAY_SURFERS) {
                h = 31 * h + subwayState.stateHash();
                h = 31 * h + StrenthphoneClient.avatars().version();
            } else if (activeApp == PhoneApp.FLAPPY_CRAFT) {
                h = 31 * h + flappyState.stateHash();
            } else if (activeApp == PhoneApp.TIC_TAC_TOE) {
                h = 31 * h + ticTacToeState.stateHash();
                h = 31 * h + StrenthphoneClient.avatars().version();
            } else if (activeApp == PhoneApp.COMPASS) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    h = 31 * h + Math.round(mc.player.getYRot() * 2.0f);
                    h = 31 * h + Math.round(mc.player.getXRot() * 2.0f);
                    h = 31 * h + mc.player.getBlockX();
                    h = 31 * h + mc.player.getBlockY();
                    h = 31 * h + mc.player.getBlockZ();
                }
                h = 31 * h + (compassCopyFlash > 0.0f ? 1 : 0);
            } else if (activeApp == PhoneApp.SHARE) {
                h = 31 * h + shareAppState.stateHash(Minecraft.getInstance(), StrenthphoneClient.phoneData());
                h = 31 * h + StrenthphoneClient.avatars().version();
                h = 31 * h + StrenthphoneClient.photos().version();
            } else if (activeApp == PhoneApp.MESSAGES) {
                MessagesDataStore msgStore = StrenthphoneClient.messages();
                h = 31 * h + StrenthphoneClient.phoneData().contacts().hashCode();
                h = 31 * h + messagesAppState.stateHash(msgStore);
                h = 31 * h + StrenthphoneClient.avatars().version();
                h = 31 * h + StrenthphoneClient.photos().version();
                VoiceAudioEngine voice = StrenthphoneClient.voiceAudio();
                if (voice != null && (voice.isRecording() || voice.isAnyPlaying())) {
                    h = 31 * h + (int) (System.currentTimeMillis() / 100L);
                }
                if (messagesAppState.inputFocused || messagesAppState.searchFocused || messagesAppState.emojiSearchFocused || messagesAppState.groupNameFocused) {
                    h = 31 * h + (int) (animTime * 2.0f);
                }
            }
        }
        return h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (PhoneDevState.panelOpen && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (handleDevPanelClick(click.x(), click.y(), isPhoneOnRight())) {
                return true;
            }
        }
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && StrenthphoneClient.notificationOverlay() != null) {
            if (StrenthphoneClient.notificationOverlay().handleClick(click.x(), click.y())) {
                return true;
            }
        }
        if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            rotatingPhone = true;
            rotateLastMouseX = click.x();
            return true;
        }
        if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(click, doubled);
        }

        boolean phoneRight = isPhoneOnRight();
        if (Math.abs(normalizeAngle(inspectYaw)) >= 62.0f) {
            targetYaw = defaultYaw(phoneRight);
            return true;
        }

        Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
        float mx = local.x;
        float my = local.y;

        if (!isInsideScreen(mx, my)) {
            return super.mouseClicked(click, doubled);
        }

        if (!unlocked) {
            if (distSq(mx, my, 92, 748) <= 46 * 46) {
                flashlightOn = !flashlightOn;
                return true;
            }
            if (distSq(mx, my, PhoneScreenCanvas.WIDTH - 92, 748) <= 46 * 46) {
                unlockTarget = 1.0f;
                unlocked = true;
                appOpenProgress = 0.0f;
                appOpenVelocity = 0.0f;
                launchApp(PhoneApp.CAMERA, PhoneScreenCanvas.WIDTH - 92 - 40, 748 - 40, 80.0f);
                return true;
            }
            if (my >= 500.0f) {
                draggingUnlock = true;
                dragStartY = my;
                lastDragY = my;
                dragVelocityY = 0.0f;
                unlockDragTarget = unlockProgress;
                return true;
            }
            return true;
        }

        if (activeApp != null && appOpenTarget > 0.5f) {
            boolean landscape = isSlitherOpen();
            float touchX = landscape ? my : mx;
            float touchY = landscape ? PhoneScreenCanvas.WIDTH - mx : my;
            boolean homeBar = landscape
                    ? touchY >= MineSlitherState.LANDSCAPE_H - 32 && Math.abs(touchX - MineSlitherState.LANDSCAPE_W * 0.5f) <= 124
                    : my >= PhoneScreenCanvas.HEIGHT - 52.0f;
            if (homeBar) {
                switcherState.lastSnapshotNanos = 0L;
                draggingAppClose = true;
                appDragMoved = false;
                appDragStartX = touchX;
                appDragStartY = touchY;
                appLastDragY = touchY;
                appDragVelocityY = 0.0f;
                appDragTargetProgress = appOpenProgress;
                appDragTargetOffsetX = 0.0f;
                appDragTargetOffsetY = 0.0f;
                resolveAppSlotBounds(activeApp);
                canvasDirty = true;
                return true;
            }
            if (landscape) {
                slitherMouseHeld = slitherState.phase == MineSlitherState.Phase.PLAYING;
                slitherState.onLandscapeClick(touchX, touchY);
                return true;
            }
            return handleActiveAppClick(mx, my);
        }

        if (switcherState.open && switcherState.progress > 0.25f) {
            return handleSwitcherMouseDown(mx, my);
        }

        if (activeApp == null && appOpenProgress <= 0.01f) {
            if (confirmRemoveApp != null) {
                return handleRemoveSheetClick(mx, my);
            }
            if (jiggleMode && my >= PhoneScreenCanvas.HEIGHT - 58.0f) {
                exitJiggleMode();
                return true;
            }
            if (!jiggleMode && !switcherState.recentApps.isEmpty() && my >= PhoneScreenCanvas.HEIGHT - 58.0f) {
                switcherState.open = true;
                switcherState.draggingFromHome = true;
                switcherState.dragTargetProgress = 0.08f;
                switcherState.dragStartY = my;
                switcherState.lastDragY = my;
                switcherState.scrollOffset = 0.0f;
                switcherState.targetScroll = 0.0f;
                searchActive = false;
                canvasDirty = true;
                return true;
            }
        }

        return handleHomeClick(mx, my);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        if (activeDevSlider >= 0 && PhoneDevState.panelOpen && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            updateDevSliderFromMouse(activeDevSlider, click.x(), isPhoneOnRight());
            return true;
        }
        if (rotatingPhone && click.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            double dx = click.x() - rotateLastMouseX;
            rotateLastMouseX = click.x();
            inspectYaw += (float) (dx * 0.65);
            targetYaw = inspectYaw;
            return true;
        }
        if (activeApp == PhoneApp.SUBWAY_SURFERS && subwaySwiping && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            if (!subwaySwipeConsumed && isInsideScreen(local.x, local.y)) {
                float dx = local.x - subwaySwipeStartX;
                float dy = local.y - subwaySwipeStartY;
                if (dx * dx + dy * dy >= 24.0f * 24.0f) {
                    subwaySwipeConsumed = true;
                    if (Math.abs(dx) > Math.abs(dy)) {
                        subwayState.moveLane(dx > 0.0f ? 1 : -1);
                    } else if (dy < 0.0f) {
                        subwayState.jump();
                    } else {
                        subwayState.rollOrFastFall();
                    }
                    canvasDirty = true;
                }
            }
            return true;
        }
        if (settingsAppState.draggingBrightness && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            updateBrightnessFromCanvasX(local.x);
            canvasDirty = true;
            return true;
        }
        if (settingsAppState.draggingMicGain && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            updateMicGainFromCanvasX(local.x, false);
            canvasDirty = true;
            return true;
        }
        if (settingsAppState.draggingCallVolume && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            updateCallVolumeFromCanvasX(local.x, false);
            canvasDirty = true;
            return true;
        }
        if (settingsAppState.draggingNotifScale && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            updateNotificationScaleFromCanvasX(local.x, false, false);
            canvasDirty = true;
            return true;
        }
        CameraAppState draggingCam = StrenthphoneClient.cameraState();
        if (draggingCam != null && draggingCam.draggingReachSlider && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            updateSelfieDistanceFromCanvasX(local.x, false);
            canvasDirty = true;
            return true;
        }
        if (draggingUnlock && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            float currentY = local.y;
            dragVelocityY = dragVelocityY * 0.45f + (currentY - lastDragY) * 0.55f;
            lastDragY = currentY;
            float draggedUp = Math.max(0.0f, dragStartY - currentY);
            float raw = Mth.clamp(draggedUp / 540.0f, 0.0f, 1.0f);
            unlockDragTarget = (float) Math.pow(raw, 1.15);
            return true;
        }
        if (switcherState.draggingFromHome && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            float draggedUp = Math.max(0.0f, switcherState.dragStartY - local.y);
            switcherState.dragTargetProgress = Mth.clamp(draggedUp / 260.0f, 0.0f, 1.0f);
            switcherState.lastDragY = local.y;
            canvasDirty = true;
            return true;
        }
        if (switcherState.draggingDeck && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            float dx = local.x - switcherState.dragStartX;
            float dy = local.y - switcherState.dragStartY;
            if (!switcherState.dragMoved && (Math.abs(dx) > 9.0f || Math.abs(dy) > 9.0f)) {
                switcherState.dragMoved = true;
            }
            if (!switcherState.dragDecided && switcherState.dragMoved) {
                switcherState.dragDecided = true;
                switcherState.draggingCardUp = switcherState.draggingCardIndex >= 0
                        && dy < 0.0f
                        && Math.abs(dy) >= Math.abs(dx) * 1.1f;
            }
            if (switcherState.draggingCardUp) {
                switcherState.cardOffsetY = Math.min(28.0f, dy);
            } else if (switcherState.dragMoved) {
                switcherState.scrollOffset = Mth.clamp(switcherState.dragStartScroll + dx, -40.0f, switcherState.maxScroll() + 40.0f);
                switcherState.targetScroll = switcherState.scrollOffset;
            }
            canvasDirty = true;
            return true;
        }
        if (homePointerDown && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            if (jiggleMode && draggedApp != null) {
                if (isInsideScreen(local.x, local.y)) {
                    dragCursorX = local.x;
                    dragCursorY = local.y;
                    updateDraggedAppSlot(local.x, local.y);
                    canvasDirty = true;
                }
                return true;
            }
            if (!jiggleMode && distSq(local.x, local.y, homePressX, homePressY) >= 12.0f * 12.0f) {
                homePressMoved = true;
            }
            return true;
        }
        if (draggingAppClose && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(click.x(), click.y(), this.width, this.height);
            float currentX = isSlitherOpen() ? local.y : local.x;
            float currentY = isSlitherOpen() ? PhoneScreenCanvas.WIDTH - local.x : local.y;
            appDragVelocityY = appDragVelocityY * 0.45f + (currentY - appLastDragY) * 0.55f;
            appLastDragY = currentY;
            float draggedUp = Math.max(0.0f, appDragStartY - currentY);
            if (draggedUp > 8.0f) {
                appDragMoved = true;
            }
            float dragT = Mth.clamp(draggedUp / 420.0f, 0.0f, 1.0f);
            float weighted = (float) Math.pow(dragT, 1.08);
            appDragTargetProgress = 1.0f - weighted * 0.56f;
            appDragTargetOffsetX = Mth.clamp((currentX - appDragStartX) * 0.36f, -95.0f, 95.0f);
            appDragTargetOffsetY = -draggedUp * 0.28f;
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            slitherMouseHeld = false;
        }
        if (activeDevSlider >= 0 && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            activeDevSlider = -1;
            return true;
        }
        if (rotatingPhone && click.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            rotatingPhone = false;
            if (Math.abs(normalizeAngle(inspectYaw)) < 55.0f) {
                targetYaw = PhoneDevState.customActive ? PhoneDevState.yaw : defaultYaw(isPhoneOnRight());
            }
            return true;
        }
        if (subwaySwiping && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            subwaySwiping = false;
            subwaySwipeConsumed = false;
            return true;
        }
        if (settingsAppState.draggingBrightness && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            settingsAppState.draggingBrightness = false;
            canvasDirty = true;
            return true;
        }
        if (settingsAppState.draggingMicGain && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            settingsAppState.draggingMicGain = false;
            StrenthphoneClient.config().save();
            canvasDirty = true;
            return true;
        }
        if (settingsAppState.draggingCallVolume && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            settingsAppState.draggingCallVolume = false;
            StrenthphoneClient.config().save();
            canvasDirty = true;
            return true;
        }
        if (settingsAppState.draggingNotifScale && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            settingsAppState.draggingNotifScale = false;
            StrenthphoneClient.config().save();
            canvasDirty = true;
            return true;
        }
        CameraAppState releasedCam = StrenthphoneClient.cameraState();
        if (releasedCam != null && releasedCam.draggingReachSlider && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            releasedCam.draggingReachSlider = false;
            StrenthphoneClient.config().save();
            canvasDirty = true;
            return true;
        }
        if (switcherState.draggingFromHome && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            switcherState.draggingFromHome = false;
            if (!switcherState.recentApps.isEmpty() && switcherState.progress >= 0.34f) {
                switcherState.openNow();
            } else {
                switcherState.close();
            }
            canvasDirty = true;
            return true;
        }
        if (switcherState.draggingDeck && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            switcherState.draggingDeck = false;
            int idx = switcherState.draggingCardIndex;
            if (!switcherState.dragMoved) {
                if (idx >= 0 && idx < switcherState.recentApps.size()) {
                    launchFromSwitcher(idx);
                } else {
                    switcherState.close();
                }
            } else if (switcherState.draggingCardUp) {
                if (switcherState.cardOffsetY <= -125.0f && idx >= 0) {
                    killBackgroundApp(idx);
                } else {
                    switcherState.draggingCardUp = false;
                    switcherState.draggingCardIndex = -1;
                }
            } else {
                float clamped = Mth.clamp(switcherState.scrollOffset, 0.0f, switcherState.maxScroll());
                switcherState.targetScroll = Math.round(clamped / AppSwitcherState.CARD_STEP) * AppSwitcherState.CARD_STEP;
                switcherState.draggingCardIndex = -1;
            }
            canvasDirty = true;
            return true;
        }
        if (draggingUnlock && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            draggingUnlock = false;
            unlockVelocity = Mth.clamp(-dragVelocityY / 280.0f, -1.8f, 2.8f);
            if (unlockProgress >= 0.45f || (unlockProgress >= 0.24f && dragVelocityY < -24.0f)) {
                unlockTarget = 1.0f;
                unlocked = true;
            } else {
                unlockTarget = 0.0f;
                unlocked = false;
            }
            return true;
        }
        if (homePointerDown && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            PhoneApp pressed = homePressedApp;
            boolean moved = homePressMoved;
            boolean triggered = homePressTriggeredJiggle;
            PhoneApp releasedDrag = draggedApp;
            homePointerDown = false;
            homePressElapsed = 0.0f;
            homePressMoved = false;
            homePressedApp = null;
            homePressedOnDock = false;
            homePressTriggeredJiggle = false;
            if (jiggleMode) {
                if (releasedDrag != null) {
                    draggedApp = null;
                    if (jiggleHomeApps != null && jiggleDockApps != null) {
                        StrenthphoneClient.config().saveAppLayout(jiggleHomeApps, jiggleDockApps);
                    }
                    canvasDirty = true;
                }
                return true;
            }
            if (!triggered && !moved && pressed != null) {
                launchHomeAppFromSlot(pressed);
            }
            return true;
        }
        if (draggingAppClose && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            draggingAppClose = false;
            float dragT = Mth.clamp((1.0f - appOpenProgress) / 0.56f, 0.0f, 1.0f);
            if (dragT >= 0.32f || (dragT >= 0.12f && appDragVelocityY < -18.0f)) {
                if (isSlitherOpen()) {
                    closeSlither();
                }
                appOpenTarget = 0.0f;
                appOpenVelocity = -Math.max(2.0f, Math.min(4.6f, Math.abs(appDragVelocityY) * 0.07f));
                targetYaw = PhoneDevState.customActive ? PhoneDevState.yaw : defaultYaw(isPhoneOnRight());
            } else if (!appDragMoved) {
                appOpenTarget = 1.0f;
                appOpenProgress = 0.945f;
                appOpenVelocity = -1.1f;
                appDragOffsetY = -18.0f;
            } else {
                appOpenTarget = 1.0f;
                appOpenVelocity = 1.5f;
            }
            canvasDirty = true;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (unlocked && appOpenTarget > 0.5f && activeApp == PhoneApp.SETTINGS
                && settingsAppState.page == SettingsAppState.Page.WALLPAPER_GALLERY) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
            if (isInsideScreen(local.x, local.y)) {
                int max = SettingsAppRenderer.maxWallpaperGalleryScroll(StrenthphoneClient.photos().photos().size());
                settingsAppState.wallpaperGalleryScroll = Mth.clamp(
                        settingsAppState.wallpaperGalleryScroll - (float) verticalAmount * 55, 0, max);
                canvasDirty = true;
                return true;
            }
        }
        if (unlocked && switcherState.open && switcherState.progress > 0.3f && activeApp == null) {
            Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
            if (isInsideScreen(local.x, local.y)) {
                switcherState.targetScroll = Mth.clamp(
                        switcherState.targetScroll - (float) verticalAmount * AppSwitcherState.CARD_STEP * 0.6f,
                        0.0f,
                        switcherState.maxScroll()
                );
                canvasDirty = true;
                return true;
            }
        }
        if (unlocked && appOpenTarget > 0.5f) {
            if (activeApp == PhoneApp.PHONE && !phoneAppState.isInVoiceCall()) {
                Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
                if (isInsideScreen(local.x, local.y)) {
                    PhoneDataStore store = StrenthphoneClient.phoneData();
                    int count = phoneAppState.activeTab == PhoneAppState.Tab.RECENTS
                            ? phoneAppState.filteredRecents(store).size()
                            : phoneAppState.filteredContacts(store).size();
                    int listTop = phoneAppState.searchOpen ? PhoneAppRenderer.LIST_TOP_SEARCH : PhoneAppRenderer.LIST_TOP_DEFAULT;
                    float visibleH = PhoneAppRenderer.TAB_BAR_Y - listTop;
                    float contentH = count * PhoneAppRenderer.ROW_HEIGHT + 28.0f;
                    float maxScroll = Math.max(0.0f, contentH - visibleH);
                    phoneAppState.scrollOffset = Mth.clamp(phoneAppState.scrollOffset - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    canvasDirty = true;
                    return true;
                }
            } else if (activeApp == PhoneApp.CONTACTS && (contactsAppState.view == ContactsAppState.View.LIST
                    || contactsAppState.view == ContactsAppState.View.MY_CARD)) {
                Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
                if (isInsideScreen(local.x, local.y)) {
                    PhoneDataStore store = StrenthphoneClient.phoneData();
                    float visibleH = PhoneScreenCanvas.HEIGHT - ContactsAppRenderer.LIST_TOP - 36.0f;
                    float contentH = ContactsAppRenderer.computeListContentHeight(contactsAppState, store);
                    float maxScroll = contactsAppState.view == ContactsAppState.View.MY_CARD
                            ? ContactsAppRenderer.maxBlockedScroll(store.blockedPlayers().size()) : Math.max(0.0f, contentH - visibleH);
                    contactsAppState.scrollOffset = Mth.clamp(contactsAppState.scrollOffset - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    canvasDirty = true;
                    return true;
                }
            } else if (activeApp == PhoneApp.VIDEO && !faceTimeAppState.isInCall()) {
                Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
                if (isInsideScreen(local.x, local.y)) {
                    int count = faceTimeAppState.showFriends ? StrenthphoneClient.phoneData().contacts().size() : StrenthphoneClient.phoneData().faceTimeRecents().size();
                    float visibleH = PhoneScreenCanvas.HEIGHT - FaceTimeAppRenderer.LIST_TOP - 36.0f;
                    float contentH = count * FaceTimeAppRenderer.ROW_HEIGHT + 24.0f;
                    float maxScroll = Math.max(0.0f, contentH - visibleH);
                    faceTimeAppState.scrollOffset = Mth.clamp(faceTimeAppState.scrollOffset - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    canvasDirty = true;
                    return true;
                }
            } else if (activeApp == PhoneApp.LIBRARY && !libraryAppState.isViewingPhoto()) {
                Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
                if (isInsideScreen(local.x, local.y)) {
                    int count = StrenthphoneClient.photos().filteredPhotos(libraryAppState.favoritesOnly).size();
                    int rows = (count + 2) / 3;
                    float visibleH = (libraryAppState.selectMode ? LibraryAppRenderer.VIEW_BAR_Y - 10 : PhoneScreenCanvas.HEIGHT - 36) - LibraryAppRenderer.GRID_TOP;
                    float contentH = rows * (LibraryAppRenderer.TILE_SIZE + LibraryAppRenderer.TILE_GAP) + 20.0f;
                    float maxScroll = Math.max(0.0f, contentH - visibleH);
                    libraryAppState.scrollOffset = Mth.clamp(libraryAppState.scrollOffset - (float) verticalAmount * 48.0f, 0.0f, maxScroll);
                    canvasDirty = true;
                    return true;
                }
            } else if (activeApp == PhoneApp.SHARE) {
                Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
                if (isInsideScreen(local.x, local.y)) {
                    if (shareAppState.isPickingPhoto()) {
                        int count = StrenthphoneClient.photos().photos().size();
                        int rows = (count + 2) / 3;
                        float visibleH = PhoneScreenCanvas.HEIGHT - ShareAppRenderer.PICKER_GRID_TOP - 36.0f;
                        float contentH = rows * (ShareAppRenderer.PICKER_TILE + ShareAppRenderer.PICKER_GAP) + 20.0f;
                        float maxScroll = Math.max(0.0f, contentH - visibleH);
                        shareAppState.pickerScrollOffset = Mth.clamp(shareAppState.pickerScrollOffset - (float) verticalAmount * 48.0f, 0.0f, maxScroll);
                    } else {
                        int count = shareAppState.scanNearbyPlayers(Minecraft.getInstance(), StrenthphoneClient.phoneData()).size();
                        float visibleH = PhoneScreenCanvas.HEIGHT - ShareAppRenderer.LIST_TOP - 38.0f;
                        float contentH = count * ShareAppRenderer.ROW_HEIGHT + 24.0f;
                        float maxScroll = Math.max(0.0f, contentH - visibleH);
                        shareAppState.scrollOffset = Mth.clamp(shareAppState.scrollOffset - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    }
                    canvasDirty = true;
                    return true;
                }
            } else if (activeApp == PhoneApp.MESSAGES) {
                Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
                if (isInsideScreen(local.x, local.y)) {
                    if (messagesAppState.view == MessagesAppState.View.INBOX) {
                        int count = messagesAppState.filteredThreads(StrenthphoneClient.messages()).size();
                        float visibleH = PhoneScreenCanvas.HEIGHT - MessagesAppRenderer.INBOX_LIST_TOP - 36.0f;
                        float contentH = count * MessagesAppRenderer.INBOX_ROW_H + 24.0f;
                        float maxScroll = Math.max(0.0f, contentH - visibleH);
                        messagesAppState.inboxScroll = Mth.clamp(messagesAppState.inboxScroll - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    } else if (messagesAppState.view == MessagesAppState.View.COMPOSE_PICKER) {
                        int count = StrenthphoneClient.phoneData().contacts().size();
                        float visibleH = PhoneScreenCanvas.HEIGHT - MessagesAppRenderer.COMPOSE_LIST_TOP - 36.0f;
                        float contentH = count * MessagesAppRenderer.COMPOSE_ROW_H + 24.0f;
                        float maxScroll = Math.max(0.0f, contentH - visibleH);
                        messagesAppState.pickerScroll = Mth.clamp(messagesAppState.pickerScroll - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    } else if (messagesAppState.view == MessagesAppState.View.NEW_GROUP) {
                        int count = StrenthphoneClient.phoneData().contacts().size();
                        float visibleH = PhoneScreenCanvas.HEIGHT - MessagesAppRenderer.NEW_GROUP_LIST_TOP - 36.0f;
                        float contentH = count * MessagesAppRenderer.NEW_GROUP_ROW_H + 24.0f;
                        float maxScroll = Math.max(0.0f, contentH - visibleH);
                        messagesAppState.pickerScroll = Mth.clamp(messagesAppState.pickerScroll - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    } else if (messagesAppState.view == MessagesAppState.View.GROUP_INFO) {
                        messagesAppState.groupInfoScroll = Mth.clamp(messagesAppState.groupInfoScroll - (float) verticalAmount * 42.0f, 0.0f, 520.0f);
                    } else if (messagesAppState.view == MessagesAppState.View.CHAT) {
                        if (messagesAppState.emojiDrawerOpen && local.y >= MessagesAppRenderer.EMOJI_GRID_TOP) {
                            int count = TwemojiRegistry.get().entriesFor(
                                    messagesAppState.emojiCategory,
                                    messagesAppState.emojiSearchQuery,
                                    StrenthphoneClient.messages().recentEmojis()
                            ).size();
                            int rows = (count + MessagesAppRenderer.EMOJI_COLS - 1) / MessagesAppRenderer.EMOJI_COLS;
                            float visibleH = MessagesAppRenderer.EMOJI_GRID_BOTTOM - MessagesAppRenderer.EMOJI_GRID_TOP;
                            float contentH = rows * MessagesAppRenderer.EMOJI_CELL + 12.0f;
                            float maxScroll = Math.max(0.0f, contentH - visibleH);
                            messagesAppState.emojiScroll = Mth.clamp(messagesAppState.emojiScroll - (float) verticalAmount * 44.0f, 0.0f, maxScroll);
                        } else {
                            float visibleH = MessagesAppRenderer.chatBottom(messagesAppState) - MessagesAppRenderer.CHAT_TOP - 28.0f;
                            float maxScroll = Math.max(0.0f, messagesAppState.measuredChatHeight - visibleH);
                            messagesAppState.chatScroll = Mth.clamp(messagesAppState.chatScroll + (float) verticalAmount * 44.0f, 0.0f, maxScroll);
                        }
                    } else if (messagesAppState.view == MessagesAppState.View.PHOTO_PICKER) {
                        int count = StrenthphoneClient.photos().photos().size();
                        int rows = (count + 2) / 3;
                        float visibleH = PhoneScreenCanvas.HEIGHT - MessagesAppRenderer.PICKER_GRID_TOP - 36.0f;
                        float contentH = rows * (MessagesAppRenderer.PICKER_TILE + MessagesAppRenderer.PICKER_GAP) + 20.0f;
                        float maxScroll = Math.max(0.0f, contentH - visibleH);
                        messagesAppState.pickerScroll = Mth.clamp(messagesAppState.pickerScroll - (float) verticalAmount * 48.0f, 0.0f, maxScroll);
                    }
                    canvasDirty = true;
                    return true;
                }
            } else if (activeApp == PhoneApp.STORE && storeAppState.detailApp == null) {
                Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
                if (isInsideScreen(local.x, local.y)) {
                    int count = (switch (storeAppState.activeTab) {
                        case SEARCH -> storeAppState.filteredListings();
                        case GAMES -> StoreAppState.GAME_APPS;
                        default -> StoreAppState.SYSTEM_APPS;
                    }).size();
                    int lTop = AppStoreRenderer.listTop(storeAppState);
                    float visibleH = AppStoreRenderer.TAB_BAR_Y - lTop - 6.0f;
                    float contentH = count * AppStoreRenderer.ROW_H + 16.0f;
                    float maxScroll = Math.max(0.0f, contentH - visibleH);
                    storeAppState.scrollOffset = Mth.clamp(storeAppState.scrollOffset - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    canvasDirty = true;
                    return true;
                }
            } else if (activeApp == PhoneApp.MINETOK) {
                Vector2f local = FirstPersonPhoneRenderer.raycastMouseToCanvas(mouseX, mouseY, this.width, this.height);
                if (isInsideScreen(local.x, local.y)) {
                    if (mineTokAppState.commentsOpen) {
                        float maxScroll = Math.max(0.0f, mineTokAppState.comments.size() * 76.0f - 360.0f);
                        mineTokAppState.commentsScroll = Mth.clamp(mineTokAppState.commentsScroll - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    } else if (mineTokAppState.shareOpen) {
                        int cnt = StrenthphoneClient.phoneData().contacts().size();
                        float maxScroll = Math.max(0.0f, cnt * MineTokAppRenderer.SHARE_ROW_H - 340.0f);
                        mineTokAppState.shareScroll = Mth.clamp(mineTokAppState.shareScroll - (float) verticalAmount * 42.0f, 0.0f, maxScroll);
                    } else if (mineTokAppState.createOpen && mineTokAppState.selectedUploadVideo == null) {
                        int vids = 0;
                        for (PhotoLibraryStore.PhotoEntry e : StrenthphoneClient.photos().allMedia()) {
                            if (e.video()) {
                                vids++;
                            }
                        }
                        int rows = (vids + 2) / 3;
                        float maxScroll = Math.max(0.0f, rows * 200.0f - 600.0f);
                        mineTokAppState.createPickerScroll = Mth.clamp(mineTokAppState.createPickerScroll - (float) verticalAmount * 48.0f, 0.0f, maxScroll);
                    } else if (mineTokAppState.bottomTab == MineTokAppState.BottomTab.PROFILE && !mineTokAppState.watchingProfileFeed) {
                        int vids = mineTokAppState.profile != null && mineTokAppState.profile.videos != null ? mineTokAppState.profile.videos.size() : 0;
                        int rows = (vids + 2) / 3;
                        float maxScroll = Math.max(0.0f, rows * 215.0f - 440.0f);
                        mineTokAppState.profileScroll = Mth.clamp(mineTokAppState.profileScroll - (float) verticalAmount * 48.0f, 0.0f, maxScroll);
                    } else if (mineTokAppState.isShowingVideoFeed()) {
                        if (verticalAmount < 0.0) {
                            mineTokAppState.stepVideo(1);
                        } else if (verticalAmount > 0.0) {
                            mineTokAppState.stepVideo(-1);
                        }
                    }
                    canvasDirty = true;
                    return true;
                }
                if (activeApp == PhoneApp.TIC_TAC_TOE && ticTacToeState.screen == TicTacToeState.Screen.FRIEND_LIST) {
                    ticTacToeState.scrollFriends((float) (-verticalAmount * 42.0), TicTacToeRenderer.FRIEND_LIST_BOTTOM - TicTacToeRenderer.FRIEND_LIST_TOP);
                    canvasDirty = true;
                    return true;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private boolean handleHomeClick(float mx, float my) {
        if (confirmRemoveApp != null) {
            return handleRemoveSheetClick(mx, my);
        }
        if (jiggleMode) {
            if (mx >= PhoneScreenCanvas.DONE_BTN_X - 6 && mx <= PhoneScreenCanvas.DONE_BTN_X + PhoneScreenCanvas.DONE_BTN_W + 6
                    && my >= PhoneScreenCanvas.DONE_BTN_Y - 6 && my <= PhoneScreenCanvas.DONE_BTN_Y + PhoneScreenCanvas.DONE_BTN_H + 6) {
                exitJiggleMode();
                return true;
            }
            PhoneConfig cfg = StrenthphoneClient.config();
            List<PhoneApp> gridApps = getFilteredGridApps();
            for (int i = 0; i < gridApps.size(); i++) {
                PhoneApp app = gridApps.get(i);
                if (!cfg.canUninstall(app)) {
                    continue;
                }
                int ix = PhoneScreenCanvas.gridSlotX(i);
                int iy = PhoneScreenCanvas.gridSlotY(i);
                float bcx = ix + PhoneScreenCanvas.MINUS_BADGE_OFFSET + PhoneScreenCanvas.MINUS_BADGE_SIZE * 0.5f;
                float bcy = iy + PhoneScreenCanvas.MINUS_BADGE_OFFSET + PhoneScreenCanvas.MINUS_BADGE_SIZE * 0.5f;
                if (distSq(mx, my, bcx, bcy) <= 18.0f * 18.0f) {
                    confirmRemoveApp = app;
                    canvasDirty = true;
                    return true;
                }
            }
            List<PhoneApp> dockApps = getDockApps();
            int dockCount = dockApps.size();
            int dockY = PhoneScreenCanvas.dockSlotY(dockCount);
            for (int i = 0; i < dockCount; i++) {
                PhoneApp app = dockApps.get(i);
                if (!cfg.canUninstall(app)) {
                    continue;
                }
                int ix = PhoneScreenCanvas.dockSlotX(i, dockCount);
                float bcx = ix + PhoneScreenCanvas.MINUS_BADGE_OFFSET + PhoneScreenCanvas.MINUS_BADGE_SIZE * 0.5f;
                float bcy = dockY + PhoneScreenCanvas.MINUS_BADGE_OFFSET + PhoneScreenCanvas.MINUS_BADGE_SIZE * 0.5f;
                if (distSq(mx, my, bcx, bcy) <= 18.0f * 18.0f) {
                    confirmRemoveApp = app;
                    canvasDirty = true;
                    return true;
                }
            }
            for (int i = 0; i < gridApps.size(); i++) {
                int ix = PhoneScreenCanvas.gridSlotX(i);
                int iy = PhoneScreenCanvas.gridSlotY(i);
                if (mx >= ix - 6 && mx <= ix + PhoneScreenCanvas.GRID_ICON_SIZE + 6 && my >= iy - 6 && my <= iy + PhoneScreenCanvas.GRID_ICON_SIZE + 26) {
                    PhoneApp app = gridApps.get(i);
                    homePointerDown = true;
                    homePressX = mx;
                    homePressY = my;
                    homePressMoved = false;
                    homePressedApp = app;
                    homePressedOnDock = false;
                    startDraggingApp(app, mx, my);
                    canvasDirty = true;
                    return true;
                }
            }
            int dockSize = PhoneScreenCanvas.dockIconSize(dockCount);
            for (int i = 0; i < dockCount; i++) {
                int ix = PhoneScreenCanvas.dockSlotX(i, dockCount);
                if (mx >= ix - 6 && mx <= ix + dockSize + 6 && my >= dockY - 6 && my <= dockY + dockSize + 6) {
                    PhoneApp app = dockApps.get(i);
                    homePointerDown = true;
                    homePressX = mx;
                    homePressY = my;
                    homePressMoved = false;
                    homePressedApp = app;
                    homePressedOnDock = true;
                    startDraggingApp(app, mx, my);
                    canvasDirty = true;
                    return true;
                }
            }
            exitJiggleMode();
            return true;
        }

        int searchX = (PhoneScreenCanvas.WIDTH - 196) / 2;
        if (mx >= searchX && mx <= searchX + 196 && my >= 648 && my <= 692) {
            searchActive = !searchActive;
            if (!searchActive) {
                searchQuery = "";
            }
            canvasDirty = true;
            return true;
        }

        boolean wasSearchActive = searchActive;
        searchActive = false;

        PhoneApp hitApp = null;
        boolean hitDock = false;
        List<PhoneApp> gridApps = getFilteredGridApps();
        for (int i = 0; i < gridApps.size(); i++) {
            int ix = PhoneScreenCanvas.gridSlotX(i);
            int iy = PhoneScreenCanvas.gridSlotY(i);
            if (mx >= ix - 6 && mx <= ix + PhoneScreenCanvas.GRID_ICON_SIZE + 6 && my >= iy - 6 && my <= iy + PhoneScreenCanvas.GRID_ICON_SIZE + 26) {
                hitApp = gridApps.get(i);
                break;
            }
        }
        if (hitApp == null) {
            List<PhoneApp> dockApps = getDockApps();
            int dockCount = dockApps.size();
            int dockSize = PhoneScreenCanvas.dockIconSize(dockCount);
            int dockY = PhoneScreenCanvas.dockSlotY(dockCount);
            for (int i = 0; i < dockCount; i++) {
                int ix = PhoneScreenCanvas.dockSlotX(i, dockCount);
                if (mx >= ix - 6 && mx <= ix + dockSize + 6 && my >= dockY - 6 && my <= dockY + dockSize + 6) {
                    hitApp = dockApps.get(i);
                    hitDock = true;
                    break;
                }
            }
        }

        if (wasSearchActive) {
            if (hitApp != null) {
                launchHomeAppFromSlot(hitApp);
            }
            return true;
        }

        homePointerDown = true;
        homePressX = mx;
        homePressY = my;
        homePressElapsed = 0.0f;
        homePressMoved = false;
        homePressedApp = hitApp;
        homePressedOnDock = hitDock;
        homePressTriggeredJiggle = false;
        dragCursorX = mx;
        dragCursorY = my;
        return true;
    }

    private void launchHomeAppFromSlot(PhoneApp app) {
        List<PhoneApp> gridApps = getFilteredGridApps();
        for (int i = 0; i < gridApps.size(); i++) {
            if (gridApps.get(i) == app) {
                int ix = PhoneScreenCanvas.gridSlotX(i);
                int iy = PhoneScreenCanvas.gridSlotY(i);
                float sc = iconHoverScale[app.ordinal()];
                float base = PhoneScreenCanvas.GRID_ICON_SIZE;
                float sz = base * sc;
                float ox = ix + (base - sz) * 0.5f;
                float oy = iy + (base - sz) * 0.5f;
                appOpenProgress = 0.0f;
                appOpenVelocity = 0.0f;
                launchApp(app, ox, oy, sz);
                return;
            }
        }
        List<PhoneApp> dockApps = getDockApps();
        int dockCount = dockApps.size();
        int dockSize = PhoneScreenCanvas.dockIconSize(dockCount);
        int dockY = PhoneScreenCanvas.dockSlotY(dockCount);
        for (int i = 0; i < dockCount; i++) {
            if (dockApps.get(i) == app) {
                int ix = PhoneScreenCanvas.dockSlotX(i, dockCount);
                float sc = iconHoverScale[app.ordinal()];
                float sz = dockSize * sc;
                float ox = ix + (dockSize - sz) * 0.5f;
                float oy = dockY + (dockSize - sz) * 0.5f;
                appOpenProgress = 0.0f;
                appOpenVelocity = 0.0f;
                launchApp(app, ox, oy, sz);
                return;
            }
        }
    }

    private void enterJiggleMode() {
        if (jiggleMode) {
            return;
        }
        PhoneConfig cfg = StrenthphoneClient.config();
        searchActive = false;
        searchQuery = "";
        jiggleHomeApps = new ArrayList<>(cfg.resolveHomeApps());
        jiggleDockApps = new ArrayList<>(cfg.resolveDockApps());
        jiggleMode = true;
        confirmRemoveApp = null;
        canvasDirty = true;
    }

    private void exitJiggleMode() {
        if (!jiggleMode && confirmRemoveApp == null && draggedApp == null) {
            return;
        }
        if (jiggleHomeApps != null && jiggleDockApps != null) {
            StrenthphoneClient.config().saveAppLayout(jiggleHomeApps, jiggleDockApps);
        }
        jiggleMode = false;
        draggedApp = null;
        confirmRemoveApp = null;
        homePointerDown = false;
        homePressElapsed = 0.0f;
        homePressMoved = false;
        homePressedApp = null;
        homePressedOnDock = false;
        homePressTriggeredJiggle = false;
        jiggleHomeApps = null;
        jiggleDockApps = null;
        canvasDirty = true;
    }

    private void startDraggingApp(PhoneApp app, float mx, float my) {
        draggedApp = app;
        dragCursorX = mx;
        dragCursorY = my;
    }

    private void updateDraggedAppSlot(float mx, float my) {
        if (draggedApp == null || jiggleHomeApps == null || jiggleDockApps == null) {
            return;
        }
        boolean inDock = jiggleDockApps.contains(draggedApp);
        boolean overDock = my >= 690.0f;

        if (overDock) {
            if (!inDock && jiggleDockApps.size() >= 4) {
                return;
            }
            if (inDock) {
                int currentIdx = jiggleDockApps.indexOf(draggedApp);
                int bestIdx = findNearestDockSlot(mx, jiggleDockApps.size());
                if (currentIdx >= 0 && bestIdx != currentIdx) {
                    jiggleDockApps.remove(currentIdx);
                    jiggleDockApps.add(bestIdx, draggedApp);
                    canvasDirty = true;
                }
            } else {
                jiggleHomeApps.remove(draggedApp);
                int newCount = jiggleDockApps.size() + 1;
                int bestIdx = Math.max(0, Math.min(jiggleDockApps.size(), findNearestDockSlot(mx, newCount)));
                jiggleDockApps.add(bestIdx, draggedApp);
                canvasDirty = true;
            }
            return;
        }

        if (inDock) {
            if (jiggleDockApps.size() <= 1) {
                return;
            }
            jiggleDockApps.remove(draggedApp);
            int targetIdx = Math.max(0, Math.min(jiggleHomeApps.size(), findNearestGridSlot(mx, my, jiggleHomeApps.size() + 1)));
            jiggleHomeApps.add(targetIdx, draggedApp);
            canvasDirty = true;
        } else {
            int currentIdx = jiggleHomeApps.indexOf(draggedApp);
            int targetIdx = findNearestGridSlot(mx, my, jiggleHomeApps.size());
            if (currentIdx >= 0 && targetIdx != currentIdx) {
                jiggleHomeApps.remove(currentIdx);
                jiggleHomeApps.add(targetIdx, draggedApp);
                canvasDirty = true;
            }
        }
    }

    private static int findNearestGridSlot(float mx, float my, int count) {
        if (count <= 1) {
            return 0;
        }
        float halfIcon = PhoneScreenCanvas.GRID_ICON_SIZE * 0.5f;
        int col = Math.max(0, Math.min(3, Math.round((mx - (PhoneScreenCanvas.GRID_START_X + halfIcon)) / PhoneScreenCanvas.GRID_STEP_X)));
        int maxRow = Math.max(0, (count - 1) / 4);
        int row = Math.max(0, Math.min(maxRow, Math.round((my - (PhoneScreenCanvas.GRID_START_Y + halfIcon)) / PhoneScreenCanvas.GRID_STEP_Y)));
        return Math.max(0, Math.min(count - 1, row * 4 + col));
    }

    private static int findNearestDockSlot(float mx, int count) {
        if (count <= 1) {
            return 0;
        }
        int sz = PhoneScreenCanvas.dockIconSize(count);
        int bestIdx = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            float cx = PhoneScreenCanvas.dockSlotX(i, count) + sz * 0.5f;
            float d = Math.abs(mx - cx);
            if (d < bestDist) {
                bestDist = d;
                bestIdx = i;
            }
        }
        return bestIdx;
    }

    private boolean handleRemoveSheetClick(float mx, float my) {
        PhoneApp target = confirmRemoveApp;
        if (target == null) {
            return true;
        }
        boolean inButtons = my >= PhoneScreenCanvas.REMOVE_BTN_TOP && my <= PhoneScreenCanvas.REMOVE_BTN_BOTTOM;
        if (inButtons && mx >= PhoneScreenCanvas.REMOVE_BTN_SPLIT_X && mx <= PhoneScreenCanvas.REMOVE_CARD_X + PhoneScreenCanvas.REMOVE_CARD_W) {
            PhoneConfig cfg = StrenthphoneClient.config();
            cfg.setAppInstalled(target, false);
            if (jiggleHomeApps != null) {
                jiggleHomeApps.remove(target);
            }
            if (jiggleDockApps != null) {
                jiggleDockApps.remove(target);
            }
            if (jiggleDockApps == null || jiggleDockApps.isEmpty()) {
                jiggleDockApps = new ArrayList<>(cfg.resolveDockApps());
                jiggleHomeApps = new ArrayList<>(cfg.resolveHomeApps());
            } else {
                cfg.saveAppLayout(jiggleHomeApps, jiggleDockApps);
            }
            confirmRemoveApp = null;
            canvasDirty = true;
            return true;
        }
        if (inButtons && mx >= PhoneScreenCanvas.REMOVE_CARD_X && mx < PhoneScreenCanvas.REMOVE_BTN_SPLIT_X) {
            confirmRemoveApp = null;
            canvasDirty = true;
            return true;
        }
        boolean outsideCard = mx < PhoneScreenCanvas.REMOVE_CARD_X
                || mx > PhoneScreenCanvas.REMOVE_CARD_X + PhoneScreenCanvas.REMOVE_CARD_W
                || my < PhoneScreenCanvas.REMOVE_CARD_Y
                || my > PhoneScreenCanvas.REMOVE_CARD_Y + PhoneScreenCanvas.REMOVE_CARD_H;
        if (outsideCard) {
            confirmRemoveApp = null;
            canvasDirty = true;
        }
        return true;
    }

    private boolean handleActiveAppClick(float mx, float my) {
        int iw = PhoneScreenCanvas.WIDTH;
        int ih = PhoneScreenCanvas.HEIGHT;
        boolean phoneRight = isPhoneOnRight();

        if (activeApp == PhoneApp.PHONE) {
            return handlePhoneAppClick(mx, my);
        }
        if (activeApp == PhoneApp.CONTACTS) {
            return handleContactsAppClick(mx, my);
        }
        if (activeApp == PhoneApp.VIDEO) {
            return handleFaceTimeAppClick(mx, my);
        }
        if (activeApp == PhoneApp.CLOCK) {
            return handleClockAppClick(mx, my);
        }
        if (activeApp == PhoneApp.CAMERA) {
            return handleCameraAppClick(mx, my);
        }
        if (activeApp == PhoneApp.LIBRARY) {
            return handleLibraryAppClick(mx, my);
        }
        if (activeApp == PhoneApp.COMPASS) {
            return handleCompassAppClick(mx, my);
        }
        if (activeApp == PhoneApp.SHARE) {
            return handleShareAppClick(mx, my);
        }
        if (activeApp == PhoneApp.MESSAGES) {
            return handleMessagesAppClick(mx, my);
        }
        if (activeApp == PhoneApp.SETTINGS) {
            return handleSettingsAppClick(mx, my);
        }
        if (activeApp == PhoneApp.STORE) {
            return handleStoreAppClick(mx, my);
        }
        if (activeApp == PhoneApp.MINETOK) {
            return handleMineTokAppClick(mx, my);
        }
        if (activeApp == PhoneApp.SUBWAY_SURFERS) {
            return handleSubwayAppClick(mx, my);
        }
        if (activeApp == PhoneApp.FLAPPY_CRAFT) {
            return handleFlappyAppClick(mx, my);
        }
        if (activeApp == PhoneApp.TIC_TAC_TOE) {
            return handleTicTacToeAppClick(mx, my);
        }

        if (mx >= 12 && mx <= 138 && my >= 56 && my <= 112) {
            closeActiveApp();
            targetYaw = PhoneDevState.customActive ? PhoneDevState.yaw : defaultYaw(phoneRight);
            return true;
        }
        return true;
    }

    private void updateBrightnessFromCanvasX(float mx) {
        float norm = Mth.clamp((mx - SettingsAppRenderer.SLIDER_X) / (float) SettingsAppRenderer.SLIDER_W, 0.0f, 1.0f);
        StrenthphoneClient.config().setBrightness(0.25f + norm * 0.75f);
    }

    private void updateMicGainFromCanvasX(float mx, boolean persist) {
        float norm = Mth.clamp((mx - SettingsAppRenderer.SLIDER_X) / (float) SettingsAppRenderer.SLIDER_W, 0.0f, 1.0f);
        float gain = PhoneConfig.MIN_MIC_GAIN + norm * (PhoneConfig.MAX_MIC_GAIN - PhoneConfig.MIN_MIC_GAIN);
        if (Math.abs(gain - 1.0f) < 0.04f) {
            gain = 1.0f;
        }
        if (persist) {
            StrenthphoneClient.config().setMicGain(gain);
        } else {
            StrenthphoneClient.config().setMicGainLive(gain);
        }
    }

    private void updateCallVolumeFromCanvasX(float mx, boolean persist) {
        float norm = Mth.clamp((mx - SettingsAppRenderer.SLIDER_X) / (float) SettingsAppRenderer.SLIDER_W, 0.0f, 1.0f);
        float vol = PhoneConfig.MIN_CALL_VOLUME + norm * (PhoneConfig.MAX_CALL_VOLUME - PhoneConfig.MIN_CALL_VOLUME);
        if (Math.abs(vol - 1.0f) < 0.04f) {
            vol = 1.0f;
        }
        if (persist) {
            StrenthphoneClient.config().setCallVolume(vol);
        } else {
            StrenthphoneClient.config().setCallVolumeLive(vol);
        }
    }

    private void updateNotificationScaleFromCanvasX(float mx, boolean persist, boolean replayAnimation) {
        float norm = Mth.clamp((mx - SettingsAppRenderer.SLIDER_X) / (float) SettingsAppRenderer.SLIDER_W, 0.0f, 1.0f);
        float scale = PhoneConfig.MIN_NOTIFICATION_SCALE + norm * (PhoneConfig.MAX_NOTIFICATION_SCALE - PhoneConfig.MIN_NOTIFICATION_SCALE);
        if (Math.abs(scale - 1.0f) < 0.03f) {
            scale = 1.0f;
        }
        if (persist) {
            StrenthphoneClient.config().setNotificationScale(scale);
        } else {
            StrenthphoneClient.config().setNotificationScaleLive(scale);
        }
        if (StrenthphoneClient.notifications() != null) {
            StrenthphoneClient.notifications().pushTestNotification(replayAnimation);
        }
    }

    private void updateSelfieDistanceFromCanvasX(float mx, boolean persist) {
        float norm = Mth.clamp((mx - CameraAppRenderer.REACH_SLIDER_X) / (float) CameraAppRenderer.REACH_SLIDER_W, 0.0f, 1.0f);
        float value = PhoneConfig.MIN_SELFIE_DISTANCE + norm * (PhoneConfig.MAX_SELFIE_DISTANCE - PhoneConfig.MIN_SELFIE_DISTANCE);
        if (persist) {
            StrenthphoneClient.config().setSelfieDistance(value);
        } else {
            StrenthphoneClient.config().setSelfieDistanceLive(value);
        }
    }

    public boolean isViewingMic() {
        return unlocked && !closing && activeApp == PhoneApp.SETTINGS && settingsAppState.page == SettingsAppState.Page.MIC;
    }

    public boolean isInShareDiscovery() {
        return unlocked && !closing && activeApp == PhoneApp.SHARE && shareAppState.visibility == ShareAppState.Visibility.FRIENDS_ONLY;
    }

    private boolean handleSettingsAppClick(float mx, float my) {
        PhoneConfig cfg = StrenthphoneClient.config();

        if (settingsAppState.wallpaperSources) {
            settingsAppState.wallpaperSources = false;
            float row = my - SettingsAppRenderer.WP_SOURCE_Y;
            if (mx >= SettingsAppRenderer.WP_START_X && mx < SettingsAppRenderer.WP_START_X + SettingsAppRenderer.WP_SOURCE_W
                    && row >= 0 && row < SettingsAppRenderer.WP_SOURCE_ROW_H * 2) {
                if (row < SettingsAppRenderer.WP_SOURCE_ROW_H) {
                    settingsAppState.open(SettingsAppState.Page.WALLPAPER_GALLERY);
                } else {
                    chooseWallpaperFile();
                }
            }
            canvasDirty = true;
            return true;
        }

        if (settingsAppState.page == SettingsAppState.Page.MAIN) {
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.PROFILE_Y && my <= SettingsAppRenderer.PROFILE_Y + SettingsAppRenderer.PROFILE_H) {
                activeApp = PhoneApp.CONTACTS;
                contactsAppState.openMyCard();
                canvasDirty = true;
                return true;
            }
            int r0 = SettingsAppRenderer.MAIN_GROUP_Y;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= r0 && my < r0 + SettingsAppRenderer.MAIN_ROW_H) {
                cfg.setAirplaneMode(!cfg.isAirplaneMode());
                StrenthphoneClient.relay().updatePrivacyAsync(cfg.isAirplaneMode(), StrenthphoneClient.phoneData().isAllowFriendRequests());
                canvasDirty = true;
                return true;
            }
            int r1 = r0 + SettingsAppRenderer.MAIN_ROW_H;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= r1 && my < r1 + SettingsAppRenderer.MAIN_ROW_H) {
                settingsAppState.open(SettingsAppState.Page.GENERAL);
                canvasDirty = true;
                return true;
            }
            int micY = r0 + SettingsAppRenderer.MAIN_ROW_H * 3;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= micY && my < micY + SettingsAppRenderer.MAIN_ROW_H) {
                settingsAppState.open(SettingsAppState.Page.MIC);
                canvasDirty = true;
                return true;
            }
            int notifY = r0 + SettingsAppRenderer.MAIN_ROW_H * 4;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= notifY && my < notifY + SettingsAppRenderer.MAIN_ROW_H) {
                settingsAppState.open(SettingsAppState.Page.NOTIFICATIONS);
                canvasDirty = true;
                return true;
            }
            int r2 = r0 + SettingsAppRenderer.MAIN_ROW_H * 2;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= r2 && my < r2 + SettingsAppRenderer.MAIN_ROW_H) {
                settingsAppState.open(SettingsAppState.Page.DISPLAY);
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (mx >= SettingsAppRenderer.BACK_X && mx <= SettingsAppRenderer.BACK_X + SettingsAppRenderer.BACK_W
                && my >= SettingsAppRenderer.BACK_Y && my <= SettingsAppRenderer.BACK_Y + SettingsAppRenderer.BACK_H) {
            settingsAppState.back();
            canvasDirty = true;
            return true;
        }

        if (settingsAppState.page == SettingsAppState.Page.MIC) {
            if (my >= 160 && my <= 232
                    && mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W) {
                List<String> devices = Microphone.devices();
                boolean wasListening = Microphone.listenEnabled;
                Microphone.monitor(false);
                cfg.setMicrophone(devices.get((devices.indexOf(cfg.microphone()) + 1) % devices.size()));
                if (wasListening) {
                    Microphone.setListenEnabled(true);
                }
                canvasDirty = true;
                return true;
            }
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.MIC_GAIN_CARD_Y && my <= SettingsAppRenderer.MIC_GAIN_CARD_Y + SettingsAppRenderer.MIC_GAIN_CARD_H) {
                settingsAppState.draggingMicGain = true;
                updateMicGainFromCanvasX(mx, false);
                canvasDirty = true;
                return true;
            }
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.MIC_LISTEN_CARD_Y && my < SettingsAppRenderer.MIC_LISTEN_CARD_Y + SettingsAppRenderer.MIC_LISTEN_ROW_H) {
                Microphone.setListenEnabled(!Microphone.listenEnabled);
                canvasDirty = true;
                return true;
            }
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.CALL_VOL_CARD_Y && my <= SettingsAppRenderer.CALL_VOL_CARD_Y + SettingsAppRenderer.CALL_VOL_CARD_H) {
                settingsAppState.draggingCallVolume = true;
                updateCallVolumeFromCanvasX(mx, false);
                canvasDirty = true;
                return true;
            }
            return true;
        }
        if (settingsAppState.page == SettingsAppState.Page.GENERAL) {
            int f0 = SettingsAppRenderer.GEN_FONT_CARD_Y;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= f0 && my < f0 + SettingsAppRenderer.GEN_FONT_ROW_H) {
                cfg.setMinecraftFont(false);
                canvasDirty = true;
                return true;
            }
            int f1 = f0 + SettingsAppRenderer.GEN_FONT_ROW_H;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= f1 && my < f1 + SettingsAppRenderer.GEN_FONT_ROW_H) {
                cfg.setMinecraftFont(true);
                canvasDirty = true;
                return true;
            }
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.GEN_WP_CARD_Y && my < SettingsAppRenderer.GEN_WP_CARD_Y + SettingsAppRenderer.GEN_WP_ROW_H) {
                settingsAppState.open(SettingsAppState.Page.WALLPAPER);
                canvasDirty = true;
                return true;
            }
            for (int i = 0; i < PhoneConfig.CASE_PRESETS.length; i++) {
                float cx = SettingsAppRenderer.caseSwatchCenterX(i);
                float cy = SettingsAppRenderer.GEN_COLOR_CY;
                if (distSq(mx, my, cx, cy) <= 28 * 28) {
                    cfg.setCaseColor(PhoneConfig.CASE_PRESETS[i].rgb());
                    canvasDirty = true;
                    return true;
                }
            }
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.GEN_CAM_CARD_Y && my < SettingsAppRenderer.GEN_CAM_CARD_Y + SettingsAppRenderer.GEN_CAM_ROW_H) {
                cfg.setShowUsingItemInSelfie(!cfg.isShowUsingItemInSelfie());
                canvasDirty = true;
                return true;
            }
            int camR1 = SettingsAppRenderer.GEN_CAM_CARD_Y + SettingsAppRenderer.GEN_CAM_ROW_H;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= camR1 && my < camR1 + SettingsAppRenderer.GEN_CAM_ROW_H) {
                cfg.setTripodPreview(!cfg.isTripodPreview());
                canvasDirty = true;
                return true;
            }
            int camR2 = SettingsAppRenderer.GEN_CAM_CARD_Y + SettingsAppRenderer.GEN_CAM_ROW_H * 2;
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= camR2 && my < camR2 + SettingsAppRenderer.GEN_CAM_ROW_H) {
                cfg.cycleCameraQuality();
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (settingsAppState.page == SettingsAppState.Page.WALLPAPER) {
            WallpaperStore wallpapers = StrenthphoneClient.canvas().wallpaperStore();
            if (wallpapers.isImporting()) {
                return true;
            }
            int size = SettingsAppRenderer.WP_ACTION_H;
            if (distSq(mx, my, SettingsAppRenderer.WP_START_X + size / 2f, SettingsAppRenderer.WP_ACTION_Y + size / 2f)
                    <= size * size / 4f) {
                settingsAppState.wallpaperSources = true;
                settingsAppState.wallpaperFeedback = "";
                canvasDirty = true;
                return true;
            }
            if (wallpapers.custom() != null && my >= SettingsAppRenderer.WP_ACTION_Y && my < SettingsAppRenderer.WP_ACTION_Y + size
                    && mx >= SettingsAppRenderer.WP_CUSTOM_X && mx < SettingsAppRenderer.WP_CUSTOM_X + SettingsAppRenderer.WP_CARD_W) {
                cfg.selectCustomWallpaper();
                settingsAppState.wallpaperFeedback = "";
                canvasDirty = true;
                return true;
            }
            PhoneConfig.WallpaperPreset[] presets = PhoneConfig.WALLPAPER_PRESETS;
            for (int i = 0; i < presets.length; i++) {
                int col = i % 2;
                int row = i / 2;
                int x = SettingsAppRenderer.WP_START_X + col * (SettingsAppRenderer.WP_CARD_W + SettingsAppRenderer.WP_GAP_X);
                int y = SettingsAppRenderer.WP_START_Y + row * (SettingsAppRenderer.WP_CARD_H + SettingsAppRenderer.WP_GAP_Y);
                if (mx >= x && mx <= x + SettingsAppRenderer.WP_CARD_W && my >= y && my <= y + SettingsAppRenderer.WP_CARD_H) {
                    cfg.setWallpaperIndex(i);
                    settingsAppState.wallpaperFeedback = "";
                    canvasDirty = true;
                    return true;
                }
            }
            return true;
        }

        if (settingsAppState.page == SettingsAppState.Page.WALLPAPER_GALLERY) {
            PhotoLibraryStore.PhotoEntry[] photos = StrenthphoneClient.photos().photos().toArray(PhotoLibraryStore.PhotoEntry[]::new);
            int index = SettingsAppRenderer.wallpaperGalleryIndex(mx, my, settingsAppState.wallpaperGalleryScroll, photos.length);
            if (index >= 0 && !StrenthphoneClient.canvas().wallpaperStore().isImporting()) {
                Path photo = photos[index].path();
                importWallpaper(() -> photo);
            }
            return true;
        }

        if (settingsAppState.page == SettingsAppState.Page.DISPLAY) {
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.SLIDER_CARD_Y && my <= SettingsAppRenderer.SLIDER_CARD_Y + SettingsAppRenderer.SLIDER_CARD_H) {
                settingsAppState.draggingBrightness = true;
                updateBrightnessFromCanvasX(mx);
                canvasDirty = true;
                return true;
            }
        }
        if (settingsAppState.page == SettingsAppState.Page.NOTIFICATIONS) {
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.NOTIF_TOGGLE_CARD_Y && my < SettingsAppRenderer.NOTIF_TOGGLE_CARD_Y + SettingsAppRenderer.NOTIF_TOGGLE_ROW_H) {
                cfg.setNotificationsEnabled(!cfg.isNotificationsEnabled());
                if (!cfg.isNotificationsEnabled() && StrenthphoneClient.notifications() != null) {
                    StrenthphoneClient.notifications().clearMessageToast();
                }
                canvasDirty = true;
                return true;
            }
            if (mx >= SettingsAppRenderer.CARD_X && mx <= SettingsAppRenderer.CARD_X + SettingsAppRenderer.CARD_W
                    && my >= SettingsAppRenderer.NOTIF_SIZE_CARD_Y && my <= SettingsAppRenderer.NOTIF_SIZE_CARD_Y + SettingsAppRenderer.NOTIF_SIZE_CARD_H) {
                settingsAppState.draggingNotifScale = true;
                updateNotificationScaleFromCanvasX(mx, false, true);
                canvasDirty = true;
                return true;
            }
            return true;
        }
        return true;
    }

    private void importWallpaper(Supplier<Path> pick) {
        settingsAppState.wallpaperFeedback = "";
        canvasDirty = true;
        StrenthphoneClient.canvas().wallpaperStore().importPhoto(Minecraft.getInstance(), pick, imported -> {
            if (imported) {
                StrenthphoneClient.config().selectCustomWallpaper();
                if (settingsAppState.page == SettingsAppState.Page.WALLPAPER_GALLERY) {
                    settingsAppState.open(SettingsAppState.Page.WALLPAPER);
                }
            } else {
                settingsAppState.wallpaperFeedback = "Couldn't open that image. Try a JPG or PNG.";
            }
            canvasDirty = true;
        });
    }

    private void chooseWallpaperFile() {
        if (wallpaperDialogOwner != null || StrenthphoneClient.canvas().wallpaperStore().isImporting()) {
            return;
        }
        wallpaperDialogOwner = this;
        SDLDialog.SDL_ShowOpenFileDialog(WallpaperDialog.CALLBACK, 0L, minecraft.getWindow().handle(),
                WallpaperDialog.FILTERS, (String) null, false);
    }

    private static final class WallpaperDialog {
        private static final SDL_DialogFileFilter.Buffer FILTERS = SDL_DialogFileFilter.create(1)
                .name(MemoryUtil.memUTF8("PNG or JPEG images"))
                .pattern(MemoryUtil.memUTF8("png;jpg;jpeg;PNG;JPG;JPEG"));

        private static final SDL_DialogFileCallback CALLBACK = SDL_DialogFileCallback.create((userData, files, filter) -> {
            long firstFile = files == 0L ? 0L : MemoryUtil.memGetAddress(files);
            String file = firstFile == 0L ? null : MemoryUtil.memUTF8(firstFile);
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                PhoneScreen owner = wallpaperDialogOwner;
                wallpaperDialogOwner = null;
                if (file != null) {
                    owner.importWallpaper(() -> Path.of(file));
                } else if (files == 0L) {
                    owner.settingsAppState.wallpaperFeedback = "Couldn't open the file picker.";
                    owner.canvasDirty = true;
                }
            });
        });
    }

    private boolean handlePhoneAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        PhoneDataStore store = StrenthphoneClient.phoneData();

        if (phoneAppState.isInVoiceCall()) {
            if (distSq(mx, my, 166, 576) <= 44 * 44) {
                phoneAppState.callMuted = !phoneAppState.callMuted;
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, w - 166, 576) <= 44 * 44) {
                phoneAppState.callSpeaker = !phoneAppState.callSpeaker;
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, w * 0.5f, 738) <= 46 * 46) {
                phoneAppState.endVoiceCall();
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (mx >= PhoneAppRenderer.EDIT_X && mx <= PhoneAppRenderer.EDIT_X + PhoneAppRenderer.EDIT_W
                && my >= PhoneAppRenderer.EDIT_Y && my <= PhoneAppRenderer.EDIT_Y + PhoneAppRenderer.EDIT_H) {
            phoneAppState.editMode = !phoneAppState.editMode;
            canvasDirty = true;
            return true;
        }

        if (my >= PhoneAppRenderer.TAB_BAR_Y && my <= PhoneAppRenderer.TAB_BAR_Y + PhoneAppRenderer.TAB_BAR_H) {
            if (mx >= PhoneAppRenderer.PILL_X && mx <= PhoneAppRenderer.PILL_X + PhoneAppRenderer.PILL_W) {
                float mid = PhoneAppRenderer.PILL_X + PhoneAppRenderer.PILL_W * 0.5f;
                phoneAppState.switchTab(mx < mid ? PhoneAppState.Tab.RECENTS : PhoneAppState.Tab.CONTACTS);
                canvasDirty = true;
                return true;
            }
            float searchCx = PhoneAppRenderer.SEARCH_BTN_X + PhoneAppRenderer.SEARCH_BTN_SIZE * 0.5f;
            float searchCy = PhoneAppRenderer.TAB_BAR_Y + PhoneAppRenderer.SEARCH_BTN_SIZE * 0.5f;
            if (distSq(mx, my, searchCx, searchCy) <= 40 * 40) {
                phoneAppState.searchOpen = !phoneAppState.searchOpen;
                if (!phoneAppState.searchOpen) {
                    phoneAppState.searchQuery = "";
                }
                phoneAppState.scrollOffset = 0.0f;
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (phoneAppState.searchOpen && my >= 122 && my <= 166 && mx >= 24 && mx <= w - 24) {
            if (mx >= w - 72) {
                if (!phoneAppState.searchQuery.isEmpty()) {
                    phoneAppState.searchQuery = "";
                } else {
                    phoneAppState.searchOpen = false;
                }
                phoneAppState.scrollOffset = 0.0f;
                canvasDirty = true;
            }
            return true;
        }

        int listTop = phoneAppState.searchOpen ? PhoneAppRenderer.LIST_TOP_SEARCH : PhoneAppRenderer.LIST_TOP_DEFAULT;
        if (my >= listTop && my < PhoneAppRenderer.TAB_BAR_Y) {
            int idx = (int) Math.floor((my - listTop + phoneAppState.scrollOffset) / PhoneAppRenderer.ROW_HEIGHT);
            if (phoneAppState.activeTab == PhoneAppState.Tab.RECENTS) {
                List<PhoneDataStore.CallEntry> recents = phoneAppState.filteredRecents(store);
                if (idx >= 0 && idx < recents.size()) {
                    PhoneDataStore.CallEntry entry = recents.get(idx);
                    if (phoneAppState.editMode) {
                        if (mx <= 76) {
                            store.removeRecentById(entry.id());
                            canvasDirty = true;
                        }
                    } else {
                        phoneAppState.startVoiceCall(entry.username(), store);
                        canvasDirty = true;
                    }
                }
            } else {
                List<PhoneDataStore.MutualContact> contacts = phoneAppState.filteredContacts(store);
                if (idx >= 0 && idx < contacts.size()) {
                    PhoneDataStore.MutualContact contact = contacts.get(idx);
                    if (phoneAppState.editMode) {
                        if (mx <= 76) {
                            StrenthphoneClient.relay().removeFriendAsync(contact.username());
                            canvasDirty = true;
                        }
                    } else {
                        phoneAppState.startVoiceCall(contact.username(), store);
                        canvasDirty = true;
                    }
                }
            }
        }
        return true;
    }

    private boolean handleContactsAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        PhoneDataStore store = StrenthphoneClient.phoneData();

        if (contactsAppState.view == ContactsAppState.View.ADD_REQUEST) {
            if (distSq(mx, my, ContactsAppRenderer.BACK_X + 22, ContactsAppRenderer.BACK_Y + 22) <= 26 * 26) {
                contactsAppState.backToList();
                canvasDirty = true;
                return true;
            }
            if (mx >= 32 && mx <= w - 32 && my >= 432 && my <= 490) {
                submitFriendRequest(store);
                return true;
            }
            return true;
        }

        if (contactsAppState.view == ContactsAppState.View.MY_CARD) {
            if (distSq(mx, my, ContactsAppRenderer.BACK_X + 22, ContactsAppRenderer.BACK_Y + 22) <= 26 * 26) {
                contactsAppState.backToList();
                canvasDirty = true;
                return true;
            }
            if (mx >= 24 && mx <= w - 24 && my >= 356 && my <= 452) {
                store.setAllowFriendRequests(!store.isAllowFriendRequests());
                StrenthphoneClient.relay().updatePrivacyAsync(StrenthphoneClient.config().isAirplaneMode(), store.isAllowFriendRequests());
                canvasDirty = true;
                return true;
            }
            List<String> blocked = store.blockedPlayers();
            int top = ContactsAppRenderer.BLOCKED_TOP;
            int bottom = top + ContactsAppRenderer.BLOCKED_VISIBLE_H;
            if (my >= top && my < bottom && mx >= w - 134 && mx <= w - 42) {
                float scroll = Math.min(contactsAppState.scrollOffset, ContactsAppRenderer.maxBlockedScroll(blocked.size()));
                float offset = my - top + Math.round(scroll);
                int i = (int) offset / ContactsAppRenderer.BLOCKED_ROW_H;
                float rowY = offset - i * ContactsAppRenderer.BLOCKED_ROW_H;
                if (i < blocked.size() && rowY >= 15 && rowY <= 49) {
                    StrenthphoneClient.relay().unblockPlayerAsync(blocked.get(i));
                    canvasDirty = true;
                }
            }
            return true;
        }

        if (contactsAppState.view == ContactsAppState.View.DETAIL) {
            if (distSq(mx, my, ContactsAppRenderer.BACK_X + 22, ContactsAppRenderer.BACK_Y + 22) <= 26 * 26) {
                contactsAppState.backToList();
                canvasDirty = true;
                return true;
            }
            String friend = contactsAppState.selectedFriend;
            if (store.findContact(friend) == null) {
                contactsAppState.backToList();
                return true;
            }
            int btnY = 354;
            int btnH = 88;
            int gap = 14;
            int btnW = (w - 48 - gap * 2) / 3;
            if (my >= btnY && my <= btnY + btnH) {
                if (mx >= 24 && mx <= 24 + btnW) {
                    activeApp = PhoneApp.MESSAGES;
                    messagesAppState.openChat(friend, StrenthphoneClient.messages());
                    StrenthphoneClient.relay().ackReadAsync(friend);
                    canvasDirty = true;
                    return true;
                }
                int callX = 24 + btnW + gap;
                if (mx >= callX && mx <= callX + btnW) {
                    activeApp = PhoneApp.PHONE;
                    phoneAppState.startVoiceCall(friend, store);
                    canvasDirty = true;
                    return true;
                }
                int vidX = 24 + (btnW + gap) * 2;
                if (mx >= vidX && mx <= vidX + btnW) {
                    activeApp = PhoneApp.VIDEO;
                    faceTimeAppState.startCall(friend);
                    canvasDirty = true;
                    return true;
                }
            }
            if (mx >= 24 && mx <= w - 24 && my >= 604 && my < 662) {
                StrenthphoneClient.relay().removeFriendAsync(friend);
                contactsAppState.backToList();
                canvasDirty = true;
                return true;
            }
            if (mx >= 24 && mx <= w - 24 && my >= 662 && my <= 720) {
                StrenthphoneClient.relay().blockPlayerAsync(friend);
                contactsAppState.backToList();
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (distSq(mx, my, ContactsAppRenderer.PLUS_X + 22, ContactsAppRenderer.PLUS_Y + 22) <= 26 * 26) {
            contactsAppState.openAddRequest();
            canvasDirty = true;
            return true;
        }

        if (mx >= ContactsAppRenderer.SEARCH_X && mx <= ContactsAppRenderer.SEARCH_X + ContactsAppRenderer.SEARCH_W
                && my >= ContactsAppRenderer.SEARCH_Y && my <= ContactsAppRenderer.SEARCH_Y + ContactsAppRenderer.SEARCH_H) {
            if (!contactsAppState.searchQuery.isEmpty() && mx >= ContactsAppRenderer.SEARCH_X + ContactsAppRenderer.SEARCH_W - 44) {
                contactsAppState.searchQuery = "";
                contactsAppState.scrollOffset = 0.0f;
            } else {
                contactsAppState.searchFocused = true;
            }
            canvasDirty = true;
            return true;
        }
        contactsAppState.searchFocused = false;

        if (my < ContactsAppRenderer.LIST_TOP || my >= PhoneScreenCanvas.HEIGHT - 34) {
            return true;
        }

        float curY = ContactsAppRenderer.LIST_TOP - contactsAppState.scrollOffset;
        if (my >= curY && my < curY + ContactsAppRenderer.MY_CARD_H) {
            contactsAppState.openMyCard();
            canvasDirty = true;
            return true;
        }
        curY += ContactsAppRenderer.MY_CARD_H;

        List<PhoneDataStore.FriendRequest> requests = store.friendRequests();
        if (!requests.isEmpty() && contactsAppState.searchQuery.trim().isEmpty()) {
            curY += ContactsAppRenderer.REQ_HEADER_H;
            for (int i = 0; i < requests.size(); i++) {
                PhoneDataStore.FriendRequest req = requests.get(i);
                if (my >= curY && my < curY + ContactsAppRenderer.REQ_ROW_H) {
                    if (req.incoming()) {
                        if (mx >= w - 150 && mx <= w - 64) {
                            StrenthphoneClient.relay().respondFriendRequestAsync(req.username(), true);
                            canvasDirty = true;
                            return true;
                        }
                        if (mx >= w - 60 && mx <= w - 16) {
                            store.declineOrCancelRequest(req.username());
                            StrenthphoneClient.relay().respondFriendRequestAsync(req.username(), false);
                            canvasDirty = true;
                            return true;
                        }
                    } else if (mx >= w - 112 && mx <= w - 20) {
                        StrenthphoneClient.relay().removeFriendAsync(req.username());
                        canvasDirty = true;
                        return true;
                    }
                    return true;
                }
                curY += ContactsAppRenderer.REQ_ROW_H;
            }
        }

        List<PhoneDataStore.MutualContact> friends = contactsAppState.filteredContacts(store);
        char lastLetter = 0;
        for (int i = 0; i < friends.size(); i++) {
            PhoneDataStore.MutualContact c = friends.get(i);
            char letter = c.username().isEmpty() ? '#' : Character.toUpperCase(c.username().charAt(0));
            if (letter != lastLetter) {
                lastLetter = letter;
                curY += ContactsAppRenderer.LETTER_H;
            }
            if (my >= curY && my < curY + ContactsAppRenderer.FRIEND_ROW_H) {
                contactsAppState.openDetail(c.username());
                canvasDirty = true;
                return true;
            }
            curY += ContactsAppRenderer.FRIEND_ROW_H;
        }
        return true;
    }

    private void submitFriendRequest(PhoneDataStore store) {
        String target = contactsAppState.addUsernameInput == null ? "" : contactsAppState.addUsernameInput.trim();
        String error = store.friendRequestError(target, ContactsAppRenderer.localPlayerName());
        contactsAppState.addFeedbackSuccess = false;
        contactsAppState.addFeedback = error == null ? "Sending request..." : error;
        if (error == null) {
            StrenthphoneClient.relay().sendFriendRequestAsync(target, (success, feedback) -> {
                if (!contactsAppState.addUsernameInput.trim().equals(target)) {
                    return;
                }
                contactsAppState.addFeedback = feedback;
                contactsAppState.addFeedbackSuccess = success;
                if (success) {
                    contactsAppState.addUsernameInput = "";
                }
                canvasDirty = true;
            });
        }
        canvasDirty = true;
    }

    private boolean handleFaceTimeAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        PhoneDataStore store = StrenthphoneClient.phoneData();

        if (faceTimeAppState.isInCall()) {
            if (faceTimeAppState.isGroupCall()) {
                if (mx >= FaceTimeAppRenderer.GROUP_LEAVE_X
                        && mx <= FaceTimeAppRenderer.GROUP_LEAVE_X + FaceTimeAppRenderer.GROUP_LEAVE_W
                        && my >= FaceTimeAppRenderer.GROUP_LEAVE_Y
                        && my <= FaceTimeAppRenderer.GROUP_LEAVE_Y + FaceTimeAppRenderer.GROUP_LEAVE_H) {
                    faceTimeAppState.endCall(store);
                    canvasDirty = true;
                    return true;
                }
                for (int i = 0; i < FaceTimeAppRenderer.GROUP_CTRL_XS.length; i++) {
                    if (distSq(mx, my, FaceTimeAppRenderer.GROUP_CTRL_XS[i], FaceTimeAppRenderer.GROUP_CTRL_CY) <= 28 * 28) {
                        switch (i) {
                            case 0 -> {
                                String gid = faceTimeAppState.activeGroupId;
                                activeApp = PhoneApp.MESSAGES;
                                if (gid != null && !gid.isEmpty()) {
                                    messagesAppState.openGroupChat(gid, StrenthphoneClient.messages());
                                }
                            }
                            case 1 -> faceTimeAppState.speaker = !faceTimeAppState.speaker;
                            case 2 -> faceTimeAppState.muted = !faceTimeAppState.muted;
                            case 3 -> faceTimeAppState.cameraOn = !faceTimeAppState.cameraOn;
                            case 4 -> {
                                if (faceTimeAppState.pinnedPeerUuid != null) {
                                    faceTimeAppState.pinnedPeerUuid = null;
                                } else {
                                    faceTimeAppState.frontCamera = !faceTimeAppState.frontCamera;
                                }
                            }
                            default -> {
                            }
                        }
                        canvasDirty = true;
                        return true;
                    }
                }
                FaceTimeAppRenderer ftRenderer = StrenthphoneClient.canvas().faceTimeAppRenderer();
                if (ftRenderer.hitPipFlip(mx, my)) {
                    faceTimeAppState.frontCamera = !faceTimeAppState.frontCamera;
                    canvasDirty = true;
                    return true;
                }
                for (FaceTimeAppRenderer.GroupTileHitbox tb : ftRenderer.groupTileHitboxes()) {
                    if (mx >= tb.x() && mx <= tb.x() + tb.w() && my >= tb.y() && my <= tb.y() + tb.h()) {
                        faceTimeAppState.togglePin(tb.peerKey());
                        canvasDirty = true;
                        return true;
                    }
                }
                return true;
            }
            for (int i = 0; i < FaceTimeAppRenderer.ACTION_XS.length; i++) {
                if (distSq(mx, my, FaceTimeAppRenderer.ACTION_XS[i], FaceTimeAppRenderer.ACTION_CY) <= 36 * 36) {
                    switch (i) {
                        case 0 -> faceTimeAppState.muted = !faceTimeAppState.muted;
                        case 1 -> faceTimeAppState.speaker = !faceTimeAppState.speaker;
                        case 2 -> faceTimeAppState.cameraOn = !faceTimeAppState.cameraOn;
                        case 3 -> faceTimeAppState.frontCamera = !faceTimeAppState.frontCamera;
                        case 4 -> {
                            String peer = faceTimeAppState.activeCallUser;
                            activeApp = PhoneApp.MESSAGES;
                            if (peer != null && !peer.isEmpty()) {
                                messagesAppState.openChat(peer, StrenthphoneClient.messages());
                                StrenthphoneClient.relay().ackReadAsync(peer);
                            }
                        }
                        default -> {
                        }
                    }
                    canvasDirty = true;
                    return true;
                }
            }
            if (distSq(mx, my, w * 0.5f, FaceTimeAppRenderer.END_CY) <= 46 * 46) {
                faceTimeAppState.endCall(store);
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (my >= 154 && my < FaceTimeAppRenderer.LIST_TOP && mx >= 16 && mx < 280) {
            faceTimeAppState.showFriends = mx < 145;
            faceTimeAppState.scrollOffset = 0;
            canvasDirty = true;
            return true;
        }
        if (my >= FaceTimeAppRenderer.LIST_TOP && my < PhoneScreenCanvas.HEIGHT - 36) {
            int idx = (int) Math.floor((my - FaceTimeAppRenderer.LIST_TOP + faceTimeAppState.scrollOffset) / FaceTimeAppRenderer.ROW_HEIGHT);
            List<PhoneDataStore.FaceTimeEntry> list = store.faceTimeRecents();
            int count = faceTimeAppState.showFriends ? store.contacts().size() : list.size();
            if (idx >= 0 && idx < count) {
                String username = faceTimeAppState.showFriends ? store.contacts().get(idx).username() : list.get(idx).username();
                if (mx >= FaceTimeAppRenderer.INFO_CX - 22 && mx <= FaceTimeAppRenderer.INFO_CX + 22) {
                    activeApp = PhoneApp.CONTACTS;
                    contactsAppState.openDetail(username);
                    canvasDirty = true;
                    return true;
                }
                faceTimeAppState.startCall(username);
                canvasDirty = true;
                return true;
            }
        }
        return true;
    }

    private boolean handleClockAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        ClockAppState state = StrenthphoneClient.clockState();

        if (my >= ClockAppRenderer.TAB_Y && my <= ClockAppRenderer.TAB_Y + ClockAppRenderer.TAB_H
                && mx >= ClockAppRenderer.TAB_X && mx <= ClockAppRenderer.TAB_X + ClockAppRenderer.TAB_W) {
            float slotW = (ClockAppRenderer.TAB_W - 16.0f) / 4.0f;
            int idx = Mth.clamp((int) ((mx - (ClockAppRenderer.TAB_X + 8.0f)) / slotW), 0, 3);
            state.activeTab = ClockAppState.Tab.values()[idx];
            state.alarmsEditMode = false;
            canvasDirty = true;
            return true;
        }

        if (state.activeTab == ClockAppState.Tab.ALARMS) {
            if (mx >= 16 && mx <= 96 && my >= 58 && my <= 102) {
                state.alarmsEditMode = !state.alarmsEditMode;
                canvasDirty = true;
                return true;
            }
            if (mx >= w - 66 && mx <= w - 16 && my >= 58 && my <= 102) {
                state.addQuickAlarm();
                canvasDirty = true;
                return true;
            }
            int startY = 160;
            int rowH = 104;
            for (int i = 0; i < state.alarms.size(); i++) {
                int ry = startY + i * rowH;
                if (my >= ry && my < ry + rowH) {
                    if (state.alarmsEditMode) {
                        if (mx <= 72) {
                            state.alarms.remove(i);
                            canvasDirty = true;
                        }
                    } else if (mx >= w - 104) {
                        state.alarms.get(i).enabled = !state.alarms.get(i).enabled;
                        canvasDirty = true;
                    }
                    return true;
                }
            }
            return true;
        }

        if (state.activeTab == ClockAppState.Tab.STOPWATCH) {
            if (distSq(mx, my, ClockAppRenderer.SW_LEFT_CX, ClockAppRenderer.SW_BTN_CY) <= 46 * 46) {
                state.lapOrResetStopwatch();
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, ClockAppRenderer.SW_RIGHT_CX, ClockAppRenderer.SW_BTN_CY) <= 46 * 46) {
                state.toggleStopwatch();
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (state.activeTab == ClockAppState.Tab.TIMER) {
            if (distSq(mx, my, ClockAppRenderer.SW_LEFT_CX, ClockAppRenderer.TIMER_BTN_CY) <= 46 * 46) {
                state.cancelTimer();
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, ClockAppRenderer.SW_RIGHT_CX, ClockAppRenderer.TIMER_BTN_CY) <= 46 * 46) {
                state.startOrToggleTimer();
                canvasDirty = true;
                return true;
            }
            if (!state.isTimerActive()) {
                int[] xs = new int[] {104, 256, 408};
                for (int i = 0; i < 3; i++) {
                    int cx = xs[i];
                    if (mx >= cx - 44 && mx <= cx + 44) {
                        if (my >= 174 && my <= 220) {
                            state.adjustTimer(i == 0 ? 1 : 0, i == 1 ? 1 : 0, i == 2 ? 5 : 0);
                            canvasDirty = true;
                            return true;
                        }
                        if (my >= 324 && my <= 370) {
                            state.adjustTimer(i == 0 ? -1 : 0, i == 1 ? -1 : 0, i == 2 ? -5 : 0);
                            canvasDirty = true;
                            return true;
                        }
                    }
                }
                int[] presets = new int[] {1, 3, 5, 10, 15};
                int pillW = 82;
                int pillGap = 12;
                int startX = (w - (presets.length * pillW + (presets.length - 1) * pillGap)) / 2;
                if (my >= 420 && my <= 464) {
                    for (int i = 0; i < presets.length; i++) {
                        int px = startX + i * (pillW + pillGap);
                        if (mx >= px && mx <= px + pillW) {
                            state.setTimerPresetMinutes(presets[i]);
                            canvasDirty = true;
                            return true;
                        }
                    }
                }
            }
        }
        return true;
    }

    private boolean handleCameraAppClick(float mx, float my) {
        Minecraft mc = Minecraft.getInstance();
        CameraAppState cam = StrenthphoneClient.cameraState();

        if (distSq(mx, my, CameraAppRenderer.FLASH_CX, CameraAppRenderer.TOP_CY) <= 24 * 24) {
            cam.flashOn = !cam.flashOn;
            canvasDirty = true;
            return true;
        }
        if (distSq(mx, my, CameraAppRenderer.REACH_CX, CameraAppRenderer.TOP_CY) <= 24 * 24) {
            cam.reachSliderOpen = !cam.reachSliderOpen;
            if (cam.reachSliderOpen && !cam.selfieMode) {
                cam.setSelfieMode(mc, true);
            }
            canvasDirty = true;
            return true;
        }
        if (distSq(mx, my, CameraAppRenderer.GRID_CX, CameraAppRenderer.TOP_CY) <= 24 * 24 && !cam.isRecordingVideo()) {
            cam.gridOn = !cam.gridOn;
            canvasDirty = true;
            return true;
        }
        if (distSq(mx, my, CameraAppRenderer.PREVIEW_CX, CameraAppRenderer.TOP_CY) <= 22 * 22) {
            PhoneConfig cfg = StrenthphoneClient.config();
            if (cfg != null) {
                cfg.setTripodPreview(!cfg.isTripodPreview());
            }
            canvasDirty = true;
            return true;
        }
        if (distSq(mx, my, CameraAppRenderer.TRIPOD_CX, CameraAppRenderer.TOP_CY) <= 22 * 22) {
            if (cam.placeTripod(mc, false)) {
                StrenthphoneClient.enterTripodMode(mc);
            }
            return true;
        }
        if (distSq(mx, my, CameraAppRenderer.TIMER_CX, CameraAppRenderer.TOP_CY) <= 28 * 28 && !cam.videoMode && !cam.isRecordingVideo()) {
            cam.timer3s = !cam.timer3s;
            canvasDirty = true;
            return true;
        }

        if (cam.reachSliderOpen
                && mx >= CameraAppRenderer.REACH_PANEL_X && mx <= CameraAppRenderer.REACH_PANEL_X + CameraAppRenderer.REACH_PANEL_W
                && my >= CameraAppRenderer.REACH_PANEL_Y && my <= CameraAppRenderer.REACH_PANEL_Y + CameraAppRenderer.REACH_PANEL_H) {
            cam.draggingReachSlider = true;
            updateSelfieDistanceFromCanvasX(mx, false);
            canvasDirty = true;
            return true;
        }

        for (int i = 0; i < CameraAppRenderer.ZOOM_XS.length; i++) {
            if (distSq(mx, my, CameraAppRenderer.ZOOM_XS[i], CameraAppRenderer.ZOOM_CY) <= 24 * 24) {
                cam.zoomIndex = i;
                canvasDirty = true;
                return true;
            }
        }

        if (my >= CameraAppRenderer.MODE_Y - 22 && my <= CameraAppRenderer.MODE_Y + 14 && !cam.isRecordingVideo()) {
            if (Math.abs(mx - CameraAppRenderer.PHOTO_MODE_CX) <= 46) {
                cam.setVideoMode(false);
                canvasDirty = true;
                return true;
            }
            if (Math.abs(mx - CameraAppRenderer.VIDEO_MODE_CX) <= 46) {
                cam.setVideoMode(true);
                canvasDirty = true;
                return true;
            }
        }

        if (distSq(mx, my, CameraAppRenderer.THUMB_CX, CameraAppRenderer.SHUTTER_CY) <= 34 * 34) {
            if (cam.isRecordingVideo()) {
                cam.stopVideoRecording(mc);
            }
            activeApp = PhoneApp.LIBRARY;
            canvasDirty = true;
            return true;
        }

        if (distSq(mx, my, CameraAppRenderer.SHUTTER_CX, CameraAppRenderer.SHUTTER_CY) <= 45 * 45) {
            cam.triggerShutter(mc);
            canvasDirty = true;
            return true;
        }

        if (distSq(mx, my, CameraAppRenderer.FLIP_CX, CameraAppRenderer.SHUTTER_CY) <= 32 * 32) {
            cam.setSelfieMode(mc, !cam.selfieMode);
            canvasDirty = true;
            return true;
        }
        return true;
    }

    private boolean handleLibraryAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        PhotoLibraryStore store = StrenthphoneClient.photos();
        List<PhotoLibraryStore.PhotoEntry> list = store.filteredPhotos(libraryAppState.favoritesOnly);

        if (libraryAppState.isViewingPhoto()) {
            if (distSq(mx, my, LibraryAppRenderer.BACK_X + 22, LibraryAppRenderer.BACK_Y + 22) <= 26 * 26) {
                libraryAppState.closeViewer();
                canvasDirty = true;
                return true;
            }
            if (list.isEmpty()) {
                libraryAppState.closeViewer();
                return true;
            }
            int idx = Math.max(0, Math.min(list.size() - 1, libraryAppState.viewerIndex));
            PhotoLibraryStore.PhotoEntry current = list.get(idx);

            int navCy = 132 + 566 / 2;
            if (idx > 0 && distSq(mx, my, 36, navCy) <= 28 * 28) {
                libraryAppState.openViewer(idx - 1);
                canvasDirty = true;
                return true;
            }
            if (idx + 1 < list.size() && distSq(mx, my, w - 36, navCy) <= 28 * 28) {
                libraryAppState.openViewer(idx + 1);
                canvasDirty = true;
                return true;
            }

            if (current.video()
                    && mx >= LibraryAppRenderer.SCRUB_X && mx <= LibraryAppRenderer.SCRUB_X + LibraryAppRenderer.SCRUB_W
                    && my >= LibraryAppRenderer.SCRUB_Y - 6 && my <= LibraryAppRenderer.SCRUB_Y + LibraryAppRenderer.SCRUB_H + 6) {
                if (mx < LibraryAppRenderer.SCRUB_TRACK_X - 8) {
                    libraryAppState.toggleVideoPlaying();
                } else {
                    float t = Mth.clamp((mx - LibraryAppRenderer.SCRUB_TRACK_X) / (float) LibraryAppRenderer.SCRUB_TRACK_W, 0.0f, 1.0f);
                    int targetMs = Math.round(t * current.durationMs());
                    libraryAppState.seekVideo(targetMs, current.durationMs());
                    store.getVideoPlaybackFrame(current, targetMs);
                }
                canvasDirty = true;
                return true;
            }

            if (current.video() && my >= 132 && my < LibraryAppRenderer.SCRUB_Y - 6) {
                libraryAppState.toggleVideoPlaying();
                canvasDirty = true;
                return true;
            }

            int barCy = LibraryAppRenderer.VIEW_BAR_Y + LibraryAppRenderer.VIEW_BAR_H / 2;
            if (distSq(mx, my, LibraryAppRenderer.SHARE_CX, barCy) <= 30 * 30) {
                libraryAppState.showToast(current.video() ? "Video saved in strenthphone/photos" : "Saved locally Â· Ready to share");
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, LibraryAppRenderer.FAV_CX, barCy) <= 30 * 30) {
                store.toggleFavorite(current.fileName());
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, LibraryAppRenderer.DEL_CX, barCy) <= 30 * 30) {
                store.deletePhoto(current);
                if (list.size() <= 1) {
                    libraryAppState.closeViewer();
                } else if (idx >= list.size() - 1) {
                    libraryAppState.viewerIndex = Math.max(0, list.size() - 2);
                }
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (!list.isEmpty()
                && mx >= LibraryAppRenderer.SELECT_X && mx <= LibraryAppRenderer.SELECT_X + LibraryAppRenderer.SELECT_W
                && my >= LibraryAppRenderer.SELECT_Y && my <= LibraryAppRenderer.SELECT_Y + LibraryAppRenderer.SELECT_H) {
            libraryAppState.toggleSelectMode();
            canvasDirty = true;
            return true;
        }

        if (mx >= LibraryAppRenderer.SEG_X && mx <= LibraryAppRenderer.SEG_X + LibraryAppRenderer.SEG_W
                && my >= LibraryAppRenderer.SEG_Y && my <= LibraryAppRenderer.SEG_Y + LibraryAppRenderer.SEG_H) {
            boolean wantFav = mx >= LibraryAppRenderer.SEG_X + LibraryAppRenderer.SEG_W * 0.5f;
            if (libraryAppState.favoritesOnly != wantFav) {
                libraryAppState.favoritesOnly = wantFav;
                libraryAppState.scrollOffset = 0.0f;
                libraryAppState.selectMode = false;
                libraryAppState.selectedFiles.clear();
                canvasDirty = true;
            }
            return true;
        }

        if (list.isEmpty()) {
            if (!libraryAppState.favoritesOnly) {
                int bx = (w - 210) / 2;
                if (mx >= bx && mx <= bx + 210 && my >= 514 && my <= 562) {
                    activeApp = PhoneApp.CAMERA;
                    canvasDirty = true;
                }
            }
            return true;
        }

        if (libraryAppState.selectMode && my >= LibraryAppRenderer.VIEW_BAR_Y && my <= LibraryAppRenderer.VIEW_BAR_Y + LibraryAppRenderer.VIEW_BAR_H) {
            if (!libraryAppState.selectedFiles.isEmpty() && distSq(mx, my, w - 68, LibraryAppRenderer.VIEW_BAR_Y + LibraryAppRenderer.VIEW_BAR_H * 0.5f) <= 32 * 32) {
                store.deletePhotosByName(libraryAppState.selectedFiles);
                libraryAppState.selectedFiles.clear();
                libraryAppState.selectMode = false;
                canvasDirty = true;
            }
            return true;
        }

        int clipBottom = libraryAppState.selectMode ? (LibraryAppRenderer.VIEW_BAR_Y - 10) : (PhoneScreenCanvas.HEIGHT - 36);
        if (my >= LibraryAppRenderer.GRID_TOP && my < clipBottom) {
            int col = (int) (mx / (LibraryAppRenderer.TILE_SIZE + LibraryAppRenderer.TILE_GAP));
            int row = (int) ((my - LibraryAppRenderer.GRID_TOP + libraryAppState.scrollOffset) / (LibraryAppRenderer.TILE_SIZE + LibraryAppRenderer.TILE_GAP));
            if (col >= 0 && col < 3 && row >= 0) {
                int idx = row * 3 + col;
                if (idx >= 0 && idx < list.size()) {
                    if (libraryAppState.selectMode) {
                        libraryAppState.toggleSelection(list.get(idx).fileName());
                    } else {
                        libraryAppState.openViewer(idx);
                    }
                    canvasDirty = true;
                }
            }
        }
        return true;
    }

    private boolean handleCompassAppClick(float mx, float my) {
        if (mx >= CompassAppRenderer.COPY_X && mx <= CompassAppRenderer.COPY_X + CompassAppRenderer.COPY_W
                && my >= CompassAppRenderer.COPY_Y && my <= CompassAppRenderer.COPY_Y + CompassAppRenderer.COPY_H) {
            Minecraft mc = Minecraft.getInstance();
            String coords = CompassAppRenderer.currentCoordsString();
            if (mc.keyboardHandler != null) {
                mc.keyboardHandler.setClipboard(coords);
            }
            compassCopyFlash = 1.6f;
            canvasDirty = true;
        }
        return true;
    }

    private boolean handleShareAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;

        if (shareAppState.isPickingPhoto()) {
            if (distSq(mx, my, ShareAppRenderer.PICKER_BACK_X + 22, ShareAppRenderer.PICKER_BACK_Y + 22) <= 26 * 26) {
                shareAppState.closePhotoPicker();
                canvasDirty = true;
                return true;
            }
            if (my >= ShareAppRenderer.PICKER_GRID_TOP && my < h - 36) {
                int col = (int) (mx / (ShareAppRenderer.PICKER_TILE + ShareAppRenderer.PICKER_GAP));
                int row = (int) ((my - ShareAppRenderer.PICKER_GRID_TOP + shareAppState.pickerScrollOffset) / (ShareAppRenderer.PICKER_TILE + ShareAppRenderer.PICKER_GAP));
                List<PhotoLibraryStore.PhotoEntry> photos = StrenthphoneClient.photos().photos();
                if (col >= 0 && col < 3 && row >= 0) {
                    int idx = row * 3 + col;
                    if (idx >= 0 && idx < photos.size()) {
                        String target = shareAppState.photoPickerTarget;
                        PhotoLibraryStore.PhotoEntry chosen = photos.get(idx);
                        shareAppState.closePhotoPicker();
                        shareAppState.showToast("Encrypting & sending to " + target + "...");
                        String msgId = StrenthphoneClient.messages().sendPhotoMessage(target, chosen.fileName());
                        StrenthphoneClient.relay().sendPhotoMessageAsync(target, msgId, chosen.path(), "", toast -> {
                            shareAppState.showToast(toast);
                            canvasDirty = true;
                        });
                        canvasDirty = true;
                    }
                }
            }
            return true;
        }

        if (mx >= ShareAppRenderer.SEG_X && mx <= ShareAppRenderer.SEG_X + ShareAppRenderer.SEG_W
                && my >= ShareAppRenderer.SEG_Y && my <= ShareAppRenderer.SEG_Y + ShareAppRenderer.SEG_H) {
            float slotW = (ShareAppRenderer.SEG_W - 6.0f) / 2.0f;
            int idx = Mth.clamp((int) ((mx - (ShareAppRenderer.SEG_X + 3.0f)) / slotW), 0, 1);
            ShareAppState.Visibility nextVis = ShareAppState.Visibility.values()[idx];
            if (shareAppState.visibility != nextVis) {
                shareAppState.visibility = nextVis;
                shareAppState.scrollOffset = 0.0f;
                canvasDirty = true;
            }
            return true;
        }

        if (my >= ShareAppRenderer.LIST_TOP && my < h - 38) {
            Minecraft mc = Minecraft.getInstance();
            PhoneDataStore store = StrenthphoneClient.phoneData();
            List<ShareAppState.NearbyPlayer> nearby = shareAppState.scanNearbyPlayers(mc, store);
            int idx = (int) Math.floor((my - ShareAppRenderer.LIST_TOP + shareAppState.scrollOffset) / ShareAppRenderer.ROW_HEIGHT);
            if (idx >= 0 && idx < nearby.size()) {
                int btnW = 126;
                int btnH = 38;
                int btnX = w - 24 - btnW;
                int rowY = Math.round(ShareAppRenderer.LIST_TOP + idx * ShareAppRenderer.ROW_HEIGHT - shareAppState.scrollOffset);
                int btnY = rowY + (ShareAppRenderer.ROW_HEIGHT - btnH) / 2;
                if (mx >= btnX && mx <= btnX + btnW && my >= btnY && my <= btnY + btnH) {
                    ShareAppState.NearbyPlayer p = nearby.get(idx);
                    if (p.mutualFriend()) {
                        shareAppState.openPhotoPicker(p.username());
                        canvasDirty = true;
                    } else if (!p.requestPending()) {
                        String error = store.friendRequestError(p.username(), ContactsAppRenderer.localPlayerName());
                        shareAppState.showToast(error == null ? "Sending request..." : error);
                        if (error == null) {
                            StrenthphoneClient.relay().sendFriendRequestAsync(p.username(), (success, toast) -> {
                                shareAppState.showToast(toast);
                                canvasDirty = true;
                            });
                        }
                        canvasDirty = true;
                    }
                }
            }
        }
        return true;
    }

    private boolean handleSwitcherMouseDown(float mx, float my) {
        if (my >= PhoneScreenCanvas.HEIGHT - 56.0f) {
            switcherState.close();
            canvasDirty = true;
            return true;
        }
        int hitIdx = AppSwitcherRenderer.hitTestCard(mx, my, switcherState);
        if (hitIdx < 0) {
            if (!switcherState.recentApps.isEmpty() && my >= 120.0f && my <= 740.0f) {
                switcherState.draggingDeck = true;
                switcherState.dragDecided = false;
                switcherState.draggingCardUp = false;
                switcherState.draggingCardIndex = -1;
                switcherState.dragStartX = mx;
                switcherState.dragStartY = my;
                switcherState.lastDragY = my;
                switcherState.dragStartScroll = switcherState.scrollOffset;
                switcherState.dragMoved = false;
            } else {
                switcherState.close();
                canvasDirty = true;
            }
            return true;
        }
        AppSwitcherRenderer.CardBounds cb = AppSwitcherRenderer.computeCardBounds(hitIdx, switcherState);
        if (AppSwitcherRenderer.isCloseButtonHit(mx, my, cb)) {
            killBackgroundApp(hitIdx);
            canvasDirty = true;
            return true;
        }
        switcherState.draggingDeck = true;
        switcherState.dragDecided = false;
        switcherState.draggingCardUp = false;
        switcherState.draggingCardIndex = hitIdx;
        switcherState.dragStartX = mx;
        switcherState.dragStartY = my;
        switcherState.lastDragY = my;
        switcherState.dragStartScroll = switcherState.scrollOffset;
        switcherState.dragMoved = false;
        return true;
    }

    private void launchFromSwitcher(int idx) {
        if (idx < 0 || idx >= switcherState.recentApps.size()) {
            return;
        }
        PhoneApp target = switcherState.recentApps.get(idx);
        AppSwitcherRenderer.CardBounds cb = AppSwitcherRenderer.computeCardBounds(idx, switcherState);
        float ox = cb != null ? cb.x() : 104.0f;
        float oy = cb != null ? cb.y() : 178.0f;
        float osz = cb != null ? cb.w() : 304.0f;
        appOpenProgress = 0.58f;
        appOpenVelocity = 1.6f;
        launchApp(target, ox, oy, osz);
    }

    private void killBackgroundApp(int index) {
        if (index < 0 || index >= switcherState.recentApps.size()) {
            return;
        }
        PhoneApp killed = switcherState.recentApps.get(index);
        switcherState.killAppAt(index);
        switch (killed) {
            case PHONE -> {
                phoneAppState.endVoiceCall();
                phoneAppState.searchOpen = false;
                phoneAppState.searchQuery = "";
                phoneAppState.editMode = false;
                phoneAppState.scrollOffset = 0.0f;
            }
            case CONTACTS -> {
                contactsAppState.backToList();
                contactsAppState.searchQuery = "";
                contactsAppState.searchFocused = false;
                contactsAppState.scrollOffset = 0.0f;
            }
            case VIDEO -> {
                faceTimeAppState.endCall(StrenthphoneClient.phoneData());
                faceTimeAppState.scrollOffset = 0.0f;
            }
            case CLOCK -> {
                ClockAppState clock = StrenthphoneClient.clockState();
                clock.alarmsEditMode = false;
                clock.cancelTimer();
            }
            case CAMERA -> StrenthphoneClient.cameraState().onScreenClosed();
            case LIBRARY -> {
                libraryAppState.closeViewer();
                libraryAppState.selectMode = false;
                libraryAppState.selectedFiles.clear();
                libraryAppState.scrollOffset = 0.0f;
            }
            case SHARE -> {
                shareAppState.closePhotoPicker();
                shareAppState.scrollOffset = 0.0f;
            }
            case MESSAGES -> {
                messagesAppState.backToInbox();
                messagesAppState.draftText = "";
                messagesAppState.searchQuery = "";
                messagesAppState.inboxScroll = 0.0f;
            }
            case SETTINGS -> settingsAppState.resetToMain();
            case STORE -> {
                storeAppState.resetToHome();
                storeAppState.downloadingApp = null;
            }
            default -> {
            }
        }
    }

    private boolean handleMessagesAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        int h = PhoneScreenCanvas.HEIGHT;
        MessagesDataStore msgStore = StrenthphoneClient.messages();
        PhoneDataStore phoneStore = StrenthphoneClient.phoneData();

        if (messagesAppState.view == MessagesAppState.View.PHOTO_VIEWER) {
            if (distSq(mx, my, MessagesAppRenderer.PICKER_BACK_X + 22, MessagesAppRenderer.PICKER_BACK_Y + 22) <= 26 * 26) {
                messagesAppState.closePhotoViewer();
                canvasDirty = true;
            }
            return true;
        }

        if (messagesAppState.view == MessagesAppState.View.PHOTO_PICKER) {
            boolean canMsg = messagesAppState.isActiveGroup()
                    ? (msgStore.findGroupThread(messagesAppState.activeGroupId()) != null)
                    : (phoneStore.findContact(messagesAppState.activePeer) != null);
            if (!canMsg) {
                messagesAppState.closePhotoPicker();
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, MessagesAppRenderer.PICKER_BACK_X + 22, MessagesAppRenderer.PICKER_BACK_Y + 22) <= 26 * 26) {
                messagesAppState.closePhotoPicker();
                canvasDirty = true;
                return true;
            }
            if (my >= MessagesAppRenderer.PICKER_GRID_TOP && my < h - 36) {
                int col = (int) (mx / (MessagesAppRenderer.PICKER_TILE + MessagesAppRenderer.PICKER_GAP));
                int row = (int) ((my - MessagesAppRenderer.PICKER_GRID_TOP + messagesAppState.pickerScroll) / (MessagesAppRenderer.PICKER_TILE + MessagesAppRenderer.PICKER_GAP));
                List<PhotoLibraryStore.PhotoEntry> photos = StrenthphoneClient.photos().photos();
                if (col >= 0 && col < 3 && row >= 0) {
                    int idx = row * 3 + col;
                    if (idx >= 0 && idx < photos.size() && messagesAppState.activePeer != null) {
                        PhotoLibraryStore.PhotoEntry chosen = photos.get(idx);
                        if (messagesAppState.isActiveGroup()) {
                            String gid = messagesAppState.activeGroupId();
                            String selfName = ContactsAppRenderer.localPlayerName();
                            String msgId = msgStore.sendGroupPhotoMessage(gid, chosen.fileName(), selfName);
                            StrenthphoneClient.relay().sendGroupPhotoMessageAsync(gid, msgId, chosen.path(), "", null);
                        } else {
                            String msgId = msgStore.sendPhotoMessage(messagesAppState.activePeer, chosen.fileName());
                            StrenthphoneClient.relay().sendPhotoMessageAsync(messagesAppState.activePeer, msgId, chosen.path(), "", null);
                        }
                        messagesAppState.closePhotoPicker();
                        messagesAppState.chatScroll = 0.0f;
                        canvasDirty = true;
                    }
                }
            }
            return true;
        }

        if (messagesAppState.view == MessagesAppState.View.NEW_GROUP) {
            if (mx >= 14 && mx <= 104 && my >= 58 && my <= 104) {
                messagesAppState.backToInbox();
                canvasDirty = true;
                return true;
            }
            if (mx >= w - 104 && mx <= w - 12 && my >= 58 && my <= 104) {
                if (!messagesAppState.selectedGroupFriends.isEmpty() && !messagesAppState.groupBusy) {
                    messagesAppState.groupBusy = true;
                    messagesAppState.groupActionError = "";
                    List<String> members = new ArrayList<>(messagesAppState.selectedGroupFriends);
                    String gName = messagesAppState.groupNameDraft;
                    StrenthphoneClient.relay().createGroupAsync(gName, members, (ok, result) -> {
                        messagesAppState.groupBusy = false;
                        if (ok && result != null && !result.isEmpty()) {
                            messagesAppState.openGroupChat(result, StrenthphoneClient.messages());
                        } else if (ok) {
                            messagesAppState.backToInbox();
                        } else {
                            messagesAppState.groupActionError = result == null ? "Failed to create group" : result;
                        }
                        canvasDirty = true;
                    });
                    canvasDirty = true;
                }
                return true;
            }
            if (mx >= MessagesAppRenderer.GROUP_NAME_X
                    && mx <= MessagesAppRenderer.GROUP_NAME_X + MessagesAppRenderer.GROUP_NAME_W
                    && my >= MessagesAppRenderer.GROUP_NAME_Y
                    && my <= MessagesAppRenderer.GROUP_NAME_Y + MessagesAppRenderer.GROUP_NAME_H) {
                messagesAppState.groupNameFocused = true;
                canvasDirty = true;
                return true;
            }
            messagesAppState.groupNameFocused = false;
            if (my >= MessagesAppRenderer.NEW_GROUP_LIST_TOP && my < h - 36) {
                int idx = (int) Math.floor((my - MessagesAppRenderer.NEW_GROUP_LIST_TOP + messagesAppState.pickerScroll) / MessagesAppRenderer.NEW_GROUP_ROW_H);
                List<PhoneDataStore.MutualContact> friends = phoneStore.contacts();
                if (idx >= 0 && idx < friends.size()) {
                    messagesAppState.toggleSelectedFriend(friends.get(idx).username());
                    messagesAppState.groupActionError = "";
                    canvasDirty = true;
                }
            }
            return true;
        }

        if (messagesAppState.view == MessagesAppState.View.GROUP_INFO) {
            if (mx >= 10 && mx <= 112 && my >= 58 && my <= 104) {
                messagesAppState.closeGroupInfo();
                canvasDirty = true;
                return true;
            }
            String gid = messagesAppState.activeGroupId();
            MessagesDataStore.ConversationThread gThread = gid != null ? msgStore.findGroupThread(gid) : null;
            if (gThread == null) {
                messagesAppState.backToInbox();
                canvasDirty = true;
                return true;
            }
            if (mx >= MessagesAppRenderer.GROUP_INFO_AUDIO_X
                    && mx <= MessagesAppRenderer.GROUP_INFO_AUDIO_X + MessagesAppRenderer.GROUP_INFO_BTN_W
                    && my >= MessagesAppRenderer.GROUP_INFO_CALL_Y
                    && my <= MessagesAppRenderer.GROUP_INFO_CALL_Y + MessagesAppRenderer.GROUP_INFO_CALL_H) {
                activeApp = PhoneApp.VIDEO;
                faceTimeAppState.startGroupCall(gid, gThread.displayName(), false);
                canvasDirty = true;
                return true;
            }
            if (mx >= MessagesAppRenderer.GROUP_INFO_VIDEO_X
                    && mx <= MessagesAppRenderer.GROUP_INFO_VIDEO_X + MessagesAppRenderer.GROUP_INFO_BTN_W
                    && my >= MessagesAppRenderer.GROUP_INFO_CALL_Y
                    && my <= MessagesAppRenderer.GROUP_INFO_CALL_Y + MessagesAppRenderer.GROUP_INFO_CALL_H) {
                activeApp = PhoneApp.VIDEO;
                faceTimeAppState.startGroupCall(gid, gThread.displayName(), true);
                canvasDirty = true;
                return true;
            }
            if (my >= MessagesAppRenderer.GROUP_INFO_LIST_TOP && my < h - 36) {
                int curY = Math.round(MessagesAppRenderer.GROUP_INFO_LIST_TOP + 8 - messagesAppState.groupInfoScroll);
                if (messagesAppState.addingGroupMembers) {
                    List<PhoneDataStore.MutualContact> candidates = new ArrayList<>();
                    for (PhoneDataStore.MutualContact f : phoneStore.contacts()) {
                        boolean already = false;
                        for (String existing : gThread.memberUsernames) {
                            if (existing != null && existing.equalsIgnoreCase(f.username())) {
                                already = true;
                                break;
                            }
                        }
                        if (!already) {
                            candidates.add(f);
                        }
                    }
                    curY += 24;
                    int cardH = Math.max(64, candidates.size() * 62);
                    if (my >= curY && my < curY + cardH && !candidates.isEmpty()) {
                        int idx = (int) ((my - curY) / 62);
                        if (idx >= 0 && idx < candidates.size()) {
                            String toAdd = candidates.get(idx).username();
                            StrenthphoneClient.relay().addGroupMembersAsync(gid, List.of(toAdd), (ok, msg) -> {
                                canvasDirty = true;
                            });
                            canvasDirty = true;
                            return true;
                        }
                    }
                    curY += cardH + 16;
                    if (mx >= 24 && mx <= w - 24 && my >= curY && my <= curY + 52) {
                        messagesAppState.addingGroupMembers = false;
                        canvasDirty = true;
                        return true;
                    }
                } else {
                    curY += 24;
                    int memberCount = gThread.memberUsernames.size();
                    int rows = memberCount + (memberCount < 12 ? 1 : 0);
                    int cardH = rows * 58;
                    if (memberCount < 12) {
                        int addY = curY + memberCount * 58;
                        if (mx >= 24 && mx <= w - 24 && my >= addY && my <= addY + 58) {
                            messagesAppState.addingGroupMembers = true;
                            messagesAppState.groupInfoScroll = 0.0f;
                            canvasDirty = true;
                            return true;
                        }
                    }
                    curY += cardH + 22;
                    if (mx >= 24 && mx <= w - 24 && my >= curY && my <= curY + 54) {
                        StrenthphoneClient.relay().leaveGroupAsync(gid, () -> {
                            messagesAppState.backToInbox();
                            canvasDirty = true;
                        });
                        canvasDirty = true;
                        return true;
                    }
                }
            }
            return true;
        }

        if (messagesAppState.view == MessagesAppState.View.COMPOSE_PICKER) {
            if (mx >= w - 96 && mx <= w - 16 && my >= 62 && my <= 104) {
                messagesAppState.backToInbox();
                canvasDirty = true;
                return true;
            }
            if (my >= MessagesAppRenderer.COMPOSE_LIST_TOP && my < h - 36) {
                int idx = (int) Math.floor((my - MessagesAppRenderer.COMPOSE_LIST_TOP + messagesAppState.pickerScroll) / MessagesAppRenderer.COMPOSE_ROW_H);
                List<PhoneDataStore.MutualContact> friends = phoneStore.contacts();
                if (idx >= 0 && idx < friends.size()) {
                    String friendName = friends.get(idx).username();
                    messagesAppState.openChat(friendName, msgStore);
                    StrenthphoneClient.relay().ackReadAsync(friendName);
                    canvasDirty = true;
                }
            }
            return true;
        }

        if (messagesAppState.view == MessagesAppState.View.CHAT) {
            String peer = messagesAppState.activePeer;
            int cBottom = MessagesAppRenderer.chatBottom(messagesAppState);
            int cy = MessagesAppRenderer.composeCenterY(messagesAppState);
            int inputY = MessagesAppRenderer.inputTopY(messagesAppState);
            VoiceAudioEngine voice = StrenthphoneClient.voiceAudio();
            boolean recordingHere = voice != null && voice.isRecordingFor(peer);

            if (mx >= MessagesAppRenderer.CHAT_BACK_X && mx <= MessagesAppRenderer.CHAT_BACK_X + MessagesAppRenderer.CHAT_BACK_W
                    && my >= MessagesAppRenderer.CHAT_BACK_Y && my <= MessagesAppRenderer.CHAT_BACK_Y + MessagesAppRenderer.CHAT_BACK_H) {
                if (voice != null) {
                    voice.cancelRecording();
                }
                messagesAppState.backToInbox();
                canvasDirty = true;
                return true;
            }
            boolean isGroup = messagesAppState.isActiveGroup();
            String activeGid = messagesAppState.activeGroupId();
            MessagesDataStore.ConversationThread activeGroupThread = isGroup ? msgStore.findGroupThread(activeGid) : null;
            boolean canMessage = isGroup ? (activeGroupThread != null) : (phoneStore.findContact(peer) != null);
            if (canMessage) {
                if (mx >= 168 && mx <= 344 && my >= 58 && my <= 138) {
                    if (voice != null) {
                        voice.cancelRecording();
                    }
                    if (isGroup) {
                        messagesAppState.openGroupInfo();
                    } else {
                        activeApp = PhoneApp.CONTACTS;
                        contactsAppState.openDetail(peer);
                    }
                    canvasDirty = true;
                    return true;
                }
                if (distSq(mx, my, MessagesAppRenderer.CHAT_VIDEO_CX, MessagesAppRenderer.CHAT_CALL_CY) <= 22 * 22) {
                    if (voice != null) {
                        voice.cancelRecording();
                    }
                    activeApp = PhoneApp.VIDEO;
                    if (isGroup) {
                        faceTimeAppState.startGroupCall(activeGid, activeGroupThread.displayName(), true);
                    } else {
                        faceTimeAppState.startCall(peer);
                    }
                    canvasDirty = true;
                    return true;
                }
                if (distSq(mx, my, MessagesAppRenderer.CHAT_PHONE_CX, MessagesAppRenderer.CHAT_CALL_CY) <= 22 * 22) {
                    if (voice != null) {
                        voice.cancelRecording();
                    }
                    if (isGroup) {
                        activeApp = PhoneApp.VIDEO;
                        faceTimeAppState.startGroupCall(activeGid, activeGroupThread.displayName(), false);
                    } else {
                        activeApp = PhoneApp.PHONE;
                        phoneAppState.startVoiceCall(peer, phoneStore);
                    }
                    canvasDirty = true;
                    return true;
                }
                if (recordingHere) {
                    if (distSq(mx, my, MessagesAppRenderer.PLUS_CX, cy) <= 19 * 19) {
                        voice.cancelRecording();
                        canvasDirty = true;
                        return true;
                    }
                    if (distSq(mx, my, MessagesAppRenderer.SEND_CX, cy) <= 21 * 21) {
                        voice.stopAndSave();
                        messagesAppState.chatScroll = 0.0f;
                        canvasDirty = true;
                        return true;
                    }
                    return true;
                }
                if (distSq(mx, my, MessagesAppRenderer.PLUS_CX, cy) <= 19 * 19) {
                    messagesAppState.openPhotoPicker();
                    canvasDirty = true;
                    return true;
                }
                if (distSq(mx, my, MessagesAppRenderer.EMOJI_BTN_CX, cy) <= 19 * 19) {
                    messagesAppState.toggleEmojiDrawer();
                    canvasDirty = true;
                    return true;
                }
                if (distSq(mx, my, MessagesAppRenderer.SEND_CX, cy) <= 20 * 20) {
                    if (!messagesAppState.draftText.trim().isEmpty()) {
                        String text = messagesAppState.draftText.trim();
                        if (isGroup) {
                            String msgId = msgStore.sendGroupTextMessage(activeGid, text, ContactsAppRenderer.localPlayerName());
                            StrenthphoneClient.relay().sendGroupTextMessageAsync(activeGid, msgId, text);
                        } else {
                            String msgId = msgStore.sendTextMessage(peer, text);
                            StrenthphoneClient.relay().sendTextMessageAsync(peer, msgId, text);
                        }
                        messagesAppState.draftText = "";
                        messagesAppState.chatScroll = 0.0f;
                        canvasDirty = true;
                    } else if (voice != null) {
                        voice.clearError();
                        voice.startRecording(peer);
                        messagesAppState.inputFocused = false;
                        messagesAppState.emojiSearchFocused = false;
                        canvasDirty = true;
                    }
                    return true;
                }
                if (mx >= MessagesAppRenderer.INPUT_X && mx <= MessagesAppRenderer.INPUT_X + MessagesAppRenderer.INPUT_W
                        && my >= inputY && my <= inputY + MessagesAppRenderer.INPUT_H) {
                    if (voice != null) {
                        voice.clearError();
                    }
                    messagesAppState.inputFocused = true;
                    messagesAppState.emojiSearchFocused = false;
                    canvasDirty = true;
                    return true;
                }

                if (messagesAppState.emojiDrawerOpen && my >= MessagesAppRenderer.EMOJI_DRAWER_TOP) {
                    messagesAppState.inputFocused = false;
                    if (mx >= MessagesAppRenderer.EMOJI_SEARCH_X && mx <= MessagesAppRenderer.EMOJI_SEARCH_X + MessagesAppRenderer.EMOJI_SEARCH_W
                            && my >= MessagesAppRenderer.EMOJI_SEARCH_Y && my <= MessagesAppRenderer.EMOJI_SEARCH_Y + MessagesAppRenderer.EMOJI_SEARCH_H) {
                        if (!messagesAppState.emojiSearchQuery.isEmpty() && mx >= MessagesAppRenderer.EMOJI_SEARCH_X + MessagesAppRenderer.EMOJI_SEARCH_W - 36) {
                            messagesAppState.emojiSearchQuery = "";
                            messagesAppState.emojiScroll = 0.0f;
                        } else {
                            messagesAppState.emojiSearchFocused = true;
                        }
                        canvasDirty = true;
                        return true;
                    }
                    messagesAppState.emojiSearchFocused = false;

                    if (my >= MessagesAppRenderer.EMOJI_TAB_Y && my <= MessagesAppRenderer.EMOJI_TAB_Y + MessagesAppRenderer.EMOJI_TAB_H) {
                        TwemojiRegistry.Category[] cats = TwemojiRegistry.Category.values();
                        float tabW = (float) (w - 32) / cats.length;
                        int idx = Mth.clamp((int) ((mx - 16.0f) / tabW), 0, cats.length - 1);
                        messagesAppState.emojiCategory = cats[idx];
                        messagesAppState.emojiSearchQuery = "";
                        messagesAppState.emojiScroll = 0.0f;
                        canvasDirty = true;
                        return true;
                    }

                    if (my >= MessagesAppRenderer.EMOJI_GRID_TOP && my < MessagesAppRenderer.EMOJI_GRID_BOTTOM) {
                        int col = (int) ((mx - MessagesAppRenderer.EMOJI_GRID_X) / MessagesAppRenderer.EMOJI_CELL);
                        int row = (int) ((my - MessagesAppRenderer.EMOJI_GRID_TOP + messagesAppState.emojiScroll) / MessagesAppRenderer.EMOJI_CELL);
                        List<TwemojiRegistry.EmojiEntry> emojis = TwemojiRegistry.get().entriesFor(
                                messagesAppState.emojiCategory,
                                messagesAppState.emojiSearchQuery,
                                msgStore.recentEmojis()
                        );
                        if (col >= 0 && col < MessagesAppRenderer.EMOJI_COLS && row >= 0) {
                            int idx = row * MessagesAppRenderer.EMOJI_COLS + col;
                            if (idx >= 0 && idx < emojis.size()) {
                                TwemojiRegistry.EmojiEntry picked = emojis.get(idx);
                                if (messagesAppState.draftText.length() + picked.chars().length() <= 240) {
                                    messagesAppState.draftText += picked.chars();
                                }
                                msgStore.recordRecentEmoji(picked.chars());
                                canvasDirty = true;
                            }
                        }
                    }
                    return true;
                }
            }

            messagesAppState.inputFocused = false;
            messagesAppState.emojiSearchFocused = false;
            if (my >= MessagesAppRenderer.CHAT_TOP && my < cBottom) {
                for (MessagesAppRenderer.VoiceBubbleHitbox vb : StrenthphoneClient.canvas().messagesAppRenderer().voiceHitboxes()) {
                    if (mx >= vb.x() && mx <= vb.x() + vb.w() && my >= vb.y() && my <= vb.y() + vb.h()) {
                        StrenthphoneClient.voiceAudio().togglePlay(vb.msgId(), vb.fileName(), vb.durationMs());
                        canvasDirty = true;
                        return true;
                    }
                }
                for (MessagesAppRenderer.PhotoBubbleHitbox hb : StrenthphoneClient.canvas().messagesAppRenderer().photoHitboxes()) {
                    if (mx >= hb.x() && mx <= hb.x() + hb.w() && my >= hb.y() && my <= hb.y() + hb.h()) {
                        messagesAppState.openPhotoViewer(hb.fileName(), hb.sender());
                        canvasDirty = true;
                        return true;
                    }
                }
                if (messagesAppState.emojiDrawerOpen) {
                    messagesAppState.closeEmojiDrawer();
                }
            }
            canvasDirty = true;
            return true;
        }

        if (mx >= MessagesAppRenderer.EDIT_X && mx <= MessagesAppRenderer.EDIT_X + MessagesAppRenderer.EDIT_W
                && my >= MessagesAppRenderer.EDIT_Y && my <= MessagesAppRenderer.EDIT_Y + MessagesAppRenderer.EDIT_H) {
            messagesAppState.editMode = !messagesAppState.editMode;
            canvasDirty = true;
            return true;
        }
        if (distSq(mx, my, MessagesAppRenderer.NEW_GROUP_X + 21, MessagesAppRenderer.NEW_GROUP_Y + 21) <= 25 * 25) {
            messagesAppState.openNewGroup();
            canvasDirty = true;
            return true;
        }
        if (distSq(mx, my, MessagesAppRenderer.COMPOSE_X + 21, MessagesAppRenderer.COMPOSE_Y + 21) <= 25 * 25) {
            messagesAppState.openComposePicker();
            canvasDirty = true;
            return true;
        }
        if (mx >= MessagesAppRenderer.SEARCH_X && mx <= MessagesAppRenderer.SEARCH_X + MessagesAppRenderer.SEARCH_W
                && my >= MessagesAppRenderer.SEARCH_Y && my <= MessagesAppRenderer.SEARCH_Y + MessagesAppRenderer.SEARCH_H) {
            if (!messagesAppState.searchQuery.isEmpty() && mx >= MessagesAppRenderer.SEARCH_X + MessagesAppRenderer.SEARCH_W - 40) {
                messagesAppState.searchQuery = "";
                messagesAppState.inboxScroll = 0.0f;
            } else {
                messagesAppState.searchFocused = true;
            }
            canvasDirty = true;
            return true;
        }
        messagesAppState.searchFocused = false;

        if (my >= MessagesAppRenderer.INBOX_LIST_TOP && my < h - 36) {
            List<MessagesDataStore.ConversationThread> threads = messagesAppState.filteredThreads(msgStore);
            int idx = (int) Math.floor((my - MessagesAppRenderer.INBOX_LIST_TOP + messagesAppState.inboxScroll) / MessagesAppRenderer.INBOX_ROW_H);
            if (idx >= 0 && idx < threads.size()) {
                MessagesDataStore.ConversationThread t = threads.get(idx);
                if (messagesAppState.editMode) {
                    if (mx <= 64) {
                        if (t.isGroupThread()) {
                            StrenthphoneClient.relay().leaveGroupAsync(t.groupId, () -> canvasDirty = true);
                        } else {
                            msgStore.deleteThread(t.username);
                        }
                        canvasDirty = true;
                    }
                } else {
                    messagesAppState.openChat(t.username, msgStore);
                    if (!t.isGroupThread()) {
                        StrenthphoneClient.relay().ackReadAsync(t.username);
                    }
                    canvasDirty = true;
                }
            }
        }
        return true;
    }

    private void triggerStoreAppAction(PhoneApp target) {
        PhoneConfig cfg = StrenthphoneClient.config();
        if (cfg.isAppInstalled(target)) {
            resolveAppSlotBounds(target);
            launchApp(target, appOriginX, appOriginY, appOriginSize);
            appOpenProgress = 0.72f;
            appOpenTarget = 1.0f;
            appOpenVelocity = 1.5f;
            storeAppState.resetToHome();
            canvasDirty = true;
            return;
        }
        storeAppState.startDownload(target);
        canvasDirty = true;
    }

    private boolean handleStoreAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        PhoneConfig cfg = StrenthphoneClient.config();

        if (storeAppState.detailApp != null) {
            PhoneApp app = storeAppState.detailApp;
            if (distSq(mx, my, AppStoreRenderer.DETAIL_BACK_X + 21, AppStoreRenderer.DETAIL_BACK_Y + 21) <= 25 * 25) {
                storeAppState.closeDetail();
                canvasDirty = true;
                return true;
            }
            if (mx >= AppStoreRenderer.DETAIL_ACTION_X && mx <= AppStoreRenderer.DETAIL_ACTION_X + AppStoreRenderer.DETAIL_ACTION_W
                    && my >= AppStoreRenderer.DETAIL_ACTION_Y && my <= AppStoreRenderer.DETAIL_ACTION_Y + AppStoreRenderer.DETAIL_ACTION_H) {
                if (!storeAppState.isDownloading(app)) {
                    triggerStoreAppAction(app);
                }
                return true;
            }
            if (cfg.isAppInstalled(app) && cfg.canUninstall(app)
                    && mx >= AppStoreRenderer.DETAIL_REMOVE_X && mx <= AppStoreRenderer.DETAIL_REMOVE_X + AppStoreRenderer.DETAIL_REMOVE_W
                    && my >= AppStoreRenderer.DETAIL_ACTION_Y && my <= AppStoreRenderer.DETAIL_ACTION_Y + AppStoreRenderer.DETAIL_ACTION_H) {
                cfg.setAppInstalled(app, false);
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (my >= AppStoreRenderer.TAB_BAR_Y && my <= AppStoreRenderer.TAB_BAR_Y + AppStoreRenderer.TAB_BAR_H) {
            if (mx >= AppStoreRenderer.PILL_X && mx <= AppStoreRenderer.PILL_X + AppStoreRenderer.PILL_W) {
                float slotW = (AppStoreRenderer.PILL_W - 12.0f) / 3.0f;
                int idx = Mth.clamp((int) ((mx - (AppStoreRenderer.PILL_X + 6.0f)) / slotW), 0, 2);
                StoreAppState.Tab[] tabs = new StoreAppState.Tab[] {StoreAppState.Tab.TODAY, StoreAppState.Tab.GAMES, StoreAppState.Tab.APPS};
                storeAppState.switchTab(tabs[idx]);
                canvasDirty = true;
                return true;
            }
            float sCx = AppStoreRenderer.SEARCH_BTN_X + AppStoreRenderer.SEARCH_BTN_SIZE * 0.5f;
            float sCy = AppStoreRenderer.TAB_BAR_Y + AppStoreRenderer.SEARCH_BTN_SIZE * 0.5f;
            if (distSq(mx, my, sCx, sCy) <= 36 * 36) {
                storeAppState.switchTab(StoreAppState.Tab.SEARCH);
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (storeAppState.activeTab == StoreAppState.Tab.SEARCH) {
            if (mx >= AppStoreRenderer.SEARCH_X && mx <= AppStoreRenderer.SEARCH_X + AppStoreRenderer.SEARCH_W
                    && my >= AppStoreRenderer.SEARCH_Y && my <= AppStoreRenderer.SEARCH_Y + AppStoreRenderer.SEARCH_H) {
                if (!storeAppState.searchQuery.isEmpty() && mx >= AppStoreRenderer.SEARCH_X + AppStoreRenderer.SEARCH_W - 40) {
                    storeAppState.searchQuery = "";
                    storeAppState.scrollOffset = 0.0f;
                } else {
                    storeAppState.searchFocused = true;
                }
                canvasDirty = true;
                return true;
            }
            storeAppState.searchFocused = false;
        } else if (mx >= AppStoreRenderer.HERO_X && mx <= AppStoreRenderer.HERO_X + AppStoreRenderer.HERO_W
                && my >= AppStoreRenderer.HERO_Y && my <= AppStoreRenderer.HERO_Y + AppStoreRenderer.HERO_H) {
            PhoneApp featured = switch (storeAppState.activeTab) {
                case TODAY -> PhoneApp.CAMERA;
                case GAMES -> PhoneApp.SUBWAY_SURFERS;
                default -> PhoneApp.MESSAGES;
            };
            int pillX = AppStoreRenderer.HERO_X + 22;
            int pillY = AppStoreRenderer.HERO_Y + AppStoreRenderer.HERO_H - 52;
            if (mx >= pillX && mx <= pillX + 92 && my >= pillY && my <= pillY + 32) {
                triggerStoreAppAction(featured);
            } else {
                storeAppState.openDetail(featured);
                canvasDirty = true;
            }
            return true;
        }

        int lTop = AppStoreRenderer.listTop(storeAppState);
        if (my >= lTop && my < AppStoreRenderer.TAB_BAR_Y - 6) {
            List<StoreAppState.StoreListing> items = switch (storeAppState.activeTab) {
                case SEARCH -> storeAppState.filteredListings();
                case GAMES -> StoreAppState.GAME_APPS;
                default -> StoreAppState.SYSTEM_APPS;
            };
            int idx = (int) Math.floor((my - lTop + storeAppState.scrollOffset) / AppStoreRenderer.ROW_H);
            if (idx >= 0 && idx < items.size()) {
                PhoneApp target = items.get(idx).app();
                if (mx >= w - 106 && mx <= w - 18) {
                    if (!storeAppState.isDownloading(target)) {
                        triggerStoreAppAction(target);
                    }
                } else {
                    storeAppState.openDetail(target);
                    canvasDirty = true;
                }
            }
        }
        return true;
    }

    private boolean handleMineTokAppClick(float mx, float my) {
        int w = PhoneScreenCanvas.WIDTH;
        MineTokAppRenderer renderer = StrenthphoneClient.canvas().mineTokAppRenderer();

        if (mineTokAppState.createOpen) {
            if (my >= 50 && my <= 102) {
                if (mx <= 116) {
                    mineTokAppState.closeCreate();
                    canvasDirty = true;
                    return true;
                }
                if (mx >= w - 96 && mineTokAppState.selectedUploadVideo != null && !mineTokAppState.uploading) {
                    submitMineTokUpload();
                    return true;
                }
            }
            if (mx >= MineTokAppRenderer.CREATE_REC_X && mx <= MineTokAppRenderer.CREATE_REC_X + MineTokAppRenderer.CREATE_REC_W
                    && my >= MineTokAppRenderer.CREATE_REC_Y && my <= MineTokAppRenderer.CREATE_REC_Y + MineTokAppRenderer.CREATE_REC_H) {
                mineTokAppState.closeCreate();
                StrenthphoneClient.cameraState().setVideoMode(true);
                launchApp(PhoneApp.CAMERA, appOriginX, appOriginY, appOriginSize);
                return true;
            }
            if (mineTokAppState.selectedUploadVideo == null) {
                if (renderer != null) {
                    for (MineTokAppRenderer.UploadVideoHitbox hb : renderer.uploadVideoHitboxes()) {
                        if (mx >= hb.x() && mx <= hb.x() + hb.w() && my >= hb.y() && my <= hb.y() + hb.h()) {
                            mineTokAppState.selectedUploadVideo = hb.entry();
                            mineTokAppState.uploadStatus = "";
                            mineTokAppState.captionFocused = true;
                            canvasDirty = true;
                            return true;
                        }
                    }
                }
            } else {
                if (mx >= 164 && mx <= 310 && my >= 300 && my <= 344) {
                    mineTokAppState.selectedUploadVideo = null;
                    mineTokAppState.captionFocused = false;
                    mineTokAppState.uploadStatus = "";
                    canvasDirty = true;
                    return true;
                }
                if (mx >= MineTokAppRenderer.CREATE_CAPTION_X && mx <= MineTokAppRenderer.CREATE_CAPTION_X + MineTokAppRenderer.CREATE_CAPTION_W
                        && my >= MineTokAppRenderer.CREATE_CAPTION_Y && my <= MineTokAppRenderer.CREATE_CAPTION_Y + MineTokAppRenderer.CREATE_CAPTION_H) {
                    mineTokAppState.captionFocused = true;
                    canvasDirty = true;
                    return true;
                }
                mineTokAppState.captionFocused = false;
                if (mx >= MineTokAppRenderer.CREATE_POST_X && mx <= MineTokAppRenderer.CREATE_POST_X + MineTokAppRenderer.CREATE_POST_W
                        && my >= MineTokAppRenderer.CREATE_POST_Y && my <= MineTokAppRenderer.CREATE_POST_Y + MineTokAppRenderer.CREATE_POST_H
                        && !mineTokAppState.uploading) {
                    submitMineTokUpload();
                    return true;
                }
            }
            canvasDirty = true;
            return true;
        }

        if (mineTokAppState.commentsOpen) {
            if (my < MineTokAppRenderer.COMMENTS_SHEET_Y
                    || (my <= MineTokAppRenderer.COMMENTS_SHEET_Y + 52 && mx >= 446)) {
                mineTokAppState.commentsOpen = false;
                mineTokAppState.commentFocused = false;
                canvasDirty = true;
                return true;
            }
            if (renderer != null) {
                for (MineTokAppRenderer.CommentDeleteHitbox hb : renderer.commentDeleteHitboxes()) {
                    if (mx >= hb.x() && mx <= hb.x() + hb.w() && my >= hb.y() && my <= hb.y() + hb.h()) {
                        String cid = hb.commentId();
                        StrenthphoneClient.relay().deleteMineTokCommentAsync(cid, ok -> {
                            if (ok) {
                                mineTokAppState.comments.removeIf(c -> c.id().equals(cid));
                                MineTokAppState.VideoPost cur = mineTokAppState.currentVideo();
                                if (cur != null && cur.commentsCount > 0) {
                                    cur.commentsCount--;
                                }
                                mineTokAppState.showToast("Comment deleted");
                                canvasDirty = true;
                            } else {
                                mineTokAppState.commentError = "Could not delete comment";
                                mineTokAppState.bumpVersion();
                            }
                        });
                        return true;
                    }
                }
            }
            if (mx >= MineTokAppRenderer.COMMENTS_INPUT_X && mx <= MineTokAppRenderer.COMMENTS_INPUT_X + MineTokAppRenderer.COMMENTS_INPUT_W
                    && my >= MineTokAppRenderer.COMMENTS_INPUT_Y - 4 && my <= MineTokAppRenderer.COMMENTS_INPUT_Y + MineTokAppRenderer.COMMENTS_INPUT_H + 4) {
                mineTokAppState.commentFocused = true;
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, MineTokAppRenderer.COMMENTS_SEND_CX, MineTokAppRenderer.COMMENTS_SEND_CY) <= 26 * 26) {
                submitMineTokComment();
                return true;
            }
            mineTokAppState.commentFocused = false;
            canvasDirty = true;
            return true;
        }

        if (mineTokAppState.shareOpen) {
            if (my < MineTokAppRenderer.SHARE_SHEET_Y
                    || (my <= MineTokAppRenderer.SHARE_SHEET_Y + 54 && mx >= 446)) {
                mineTokAppState.shareOpen = false;
                canvasDirty = true;
                return true;
            }
            if (renderer != null) {
                MineTokAppState.VideoPost v = mineTokAppState.currentVideo();
                for (MineTokAppRenderer.ShareFriendHitbox hb : renderer.shareFriendHitboxes()) {
                    if (mx >= hb.x() && mx <= hb.x() + hb.w() && my >= hb.y() && my <= hb.y() + hb.h()) {
                        if (v != null) {
                            String cap = v.caption == null || v.caption.isBlank() ? "a new clip" : v.caption;
                            String msgText = "Check out @" + v.authorUsername + "'s MineTok: " + cap;
                            String msgId = StrenthphoneClient.messages().sendTextMessage(hb.username(), msgText);
                            if (msgId != null) {
                                StrenthphoneClient.relay().sendTextMessageAsync(hb.username(), msgId, msgText);
                            }
                            mineTokAppState.shareOpen = false;
                            mineTokAppState.showToast("Shared with " + hb.username() + "!");
                            canvasDirty = true;
                        }
                        return true;
                    }
                }
            }
            return true;
        }

        if (my >= MineTokAppRenderer.TAB_BAR_Y && my < PhoneScreenCanvas.HEIGHT - 24) {
            int slot = Mth.clamp((int) (mx / (w / 5.0f)), 0, 4);
            switch (slot) {
                case 0 -> mineTokAppState.openFeedTab(MineTokAppState.BottomTab.HOME);
                case 1 -> mineTokAppState.openFeedTab(MineTokAppState.BottomTab.FRIENDS);
                case 2 -> mineTokAppState.openCreate();
                case 3 -> mineTokAppState.openFeedTab(MineTokAppState.BottomTab.SAVED);
                case 4 -> mineTokAppState.openFeedTab(MineTokAppState.BottomTab.PROFILE);
                default -> {
                }
            }
            canvasDirty = true;
            return true;
        }

        if (mineTokAppState.bottomTab == MineTokAppState.BottomTab.PROFILE && !mineTokAppState.watchingProfileFeed) {
            MineTokAppState.ProfileData p = mineTokAppState.profile;
            if (p != null && !p.isSelf && mx <= 84 && my >= 52 && my <= 104) {
                mineTokAppState.openFeedTab(MineTokAppState.BottomTab.HOME);
                canvasDirty = true;
                return true;
            }
            if (p != null && !p.isSelf
                    && mx >= MineTokAppRenderer.PROFILE_FOLLOW_X && mx <= MineTokAppRenderer.PROFILE_FOLLOW_X + MineTokAppRenderer.PROFILE_FOLLOW_W
                    && my >= MineTokAppRenderer.PROFILE_FOLLOW_Y && my <= MineTokAppRenderer.PROFILE_FOLLOW_Y + MineTokAppRenderer.PROFILE_FOLLOW_H) {
                p.isFollowing = !p.isFollowing;
                p.followersCount = Math.max(0, p.followersCount + (p.isFollowing ? 1 : -1));
                mineTokAppState.bumpVersion();
                StrenthphoneClient.relay().toggleMineTokFollowAsync(p.uuid, (following, count) -> {
                    p.isFollowing = following;
                    p.followersCount = count;
                    mineTokAppState.bumpVersion();
                    canvasDirty = true;
                });
                canvasDirty = true;
                return true;
            }
            if (renderer != null) {
                for (MineTokAppRenderer.ProfileDeleteHitbox hb : renderer.profileDeleteHitboxes()) {
                    if (mx >= hb.x() && mx <= hb.x() + hb.w() && my >= hb.y() && my <= hb.y() + hb.h()) {
                        deleteMineTokVideo(hb.videoId());
                        return true;
                    }
                }
                for (MineTokAppRenderer.ProfileVideoHitbox hb : renderer.profileVideoHitboxes()) {
                    if (mx >= hb.x() && mx <= hb.x() + hb.w() && my >= hb.y() && my <= hb.y() + hb.h()) {
                        mineTokAppState.openProfileVideo(hb.index());
                        canvasDirty = true;
                        return true;
                    }
                }
            }
            return true;
        }

        if (mineTokAppState.searchOpen
                && mx >= MineTokAppRenderer.SEARCH_BAR_X && mx <= MineTokAppRenderer.SEARCH_BAR_X + MineTokAppRenderer.SEARCH_BAR_W
                && my >= MineTokAppRenderer.SEARCH_BAR_Y && my <= MineTokAppRenderer.SEARCH_BAR_Y + MineTokAppRenderer.SEARCH_BAR_H) {
            if (mx >= MineTokAppRenderer.SEARCH_BAR_X + MineTokAppRenderer.SEARCH_BAR_W - 40) {
                mineTokAppState.searchQuery = "";
                mineTokAppState.searchOpen = false;
                mineTokAppState.searchFocused = false;
                mineTokAppState.reloadFeed();
            } else {
                mineTokAppState.searchFocused = true;
            }
            canvasDirty = true;
            return true;
        }
        mineTokAppState.searchFocused = false;

        if (my >= 50 && my <= 100) {
            if (mx <= 76) {
                if (mineTokAppState.watchingProfileFeed) {
                    mineTokAppState.watchingProfileFeed = false;
                } else {
                    mineTokAppState.muted = !mineTokAppState.muted;
                    mineTokAppState.showToast(mineTokAppState.muted ? "Muted" : "Sound on");
                }
                canvasDirty = true;
                return true;
            }
            if (mx >= w - 76) {
                mineTokAppState.searchOpen = !mineTokAppState.searchOpen;
                mineTokAppState.searchFocused = mineTokAppState.searchOpen;
                if (!mineTokAppState.searchOpen && !mineTokAppState.searchQuery.isEmpty()) {
                    mineTokAppState.searchQuery = "";
                    mineTokAppState.reloadFeed();
                }
                canvasDirty = true;
                return true;
            }
            if (!mineTokAppState.watchingProfileFeed && mineTokAppState.bottomTab == MineTokAppState.BottomTab.HOME) {
                if (mx >= 134 && mx <= 252) {
                    mineTokAppState.switchHomeFeed(MineTokAppState.HomeFeed.FOLLOWING);
                    canvasDirty = true;
                    return true;
                }
                if (mx >= 254 && mx <= 378) {
                    if (mineTokAppState.homeFeed == MineTokAppState.HomeFeed.FOR_YOU) {
                        mineTokAppState.reloadFeed();
                    } else {
                        mineTokAppState.switchHomeFeed(MineTokAppState.HomeFeed.FOR_YOU);
                    }
                    canvasDirty = true;
                    return true;
                }
            }
            return true;
        }

        MineTokAppState.VideoPost v = mineTokAppState.currentVideo();
        if (v == null) {
            if (!mineTokAppState.loadingFeed) {
                mineTokAppState.reloadFeed();
                canvasDirty = true;
            }
            return true;
        }

        if (mx >= 430) {
            if (!v.isOwner && !v.following && distSq(mx, my, MineTokAppRenderer.ACTION_CX, MineTokAppRenderer.FOLLOW_BADGE_CY) <= 18 * 18) {
                v.following = true;
                mineTokAppState.showToast("Followed @" + v.authorUsername);
                StrenthphoneClient.relay().toggleMineTokFollowAsync(v.authorUuid, (following, count) -> {
                    for (MineTokAppState.VideoPost p : mineTokAppState.feed) {
                        if (v.authorUuid.equals(p.authorUuid)) {
                            p.following = following;
                        }
                    }
                    mineTokAppState.bumpVersion();
                    canvasDirty = true;
                });
                canvasDirty = true;
                return true;
            }
            if (distSq(mx, my, MineTokAppRenderer.ACTION_CX, MineTokAppRenderer.AVATAR_CY) <= 28 * 28) {
                mineTokAppState.openProfile(v.isOwner ? null : v.authorUuid);
                canvasDirty = true;
                return true;
            }
            if (Math.abs(my - MineTokAppRenderer.LIKE_CY) <= 32) {
                v.liked = !v.liked;
                v.likesCount = Math.max(0, v.likesCount + (v.liked ? 1 : -1));
                mineTokAppState.bumpVersion();
                StrenthphoneClient.relay().toggleMineTokLikeAsync(v.id, (liked, count) -> {
                    v.liked = liked;
                    v.likesCount = count;
                    mineTokAppState.bumpVersion();
                    canvasDirty = true;
                });
                canvasDirty = true;
                return true;
            }
            if (Math.abs(my - MineTokAppRenderer.COMMENT_CY) <= 32) {
                mineTokAppState.openComments();
                canvasDirty = true;
                return true;
            }
            if (Math.abs(my - MineTokAppRenderer.BOOKMARK_CY) <= 32) {
                v.bookmarked = !v.bookmarked;
                v.bookmarksCount = Math.max(0, v.bookmarksCount + (v.bookmarked ? 1 : -1));
                mineTokAppState.showToast(v.bookmarked ? "Saved to Bookmarks" : "Removed from Saved");
                StrenthphoneClient.relay().toggleMineTokBookmarkAsync(v.id, (saved, count) -> {
                    v.bookmarked = saved;
                    v.bookmarksCount = count;
                    mineTokAppState.bumpVersion();
                    canvasDirty = true;
                });
                canvasDirty = true;
                return true;
            }
            if (Math.abs(my - MineTokAppRenderer.SHARE_CY) <= 30) {
                mineTokAppState.shareOpen = true;
                mineTokAppState.shareScroll = 0.0f;
                mineTokAppState.bumpVersion();
                canvasDirty = true;
                return true;
            }
            if (Math.abs(my - MineTokAppRenderer.MORE_CY) <= 24) {
                if (v.isOwner) {
                    deleteMineTokVideo(v.id);
                } else {
                    StrenthphoneClient.relay().reportMineTokVideoAsync(v.id, ok -> {
                        mineTokAppState.showToast(ok ? "Video reported" : "Already reported");
                        canvasDirty = true;
                    });
                }
                return true;
            }
            return true;
        }

        if (my >= 644 && my <= 678 && mx <= 320) {
            mineTokAppState.openProfile(v.isOwner ? null : v.authorUuid);
            canvasDirty = true;
            return true;
        }

        mineTokAppState.togglePause();
        canvasDirty = true;
        return true;
    }

    private void submitMineTokComment() {
        MineTokAppState.VideoPost v = mineTokAppState.currentVideo();
        String text = mineTokAppState.commentDraft.trim();
        if (v == null || text.isEmpty() || mineTokAppState.postingComment) {
            return;
        }
        mineTokAppState.postingComment = true;
        mineTokAppState.commentError = "";
        mineTokAppState.bumpVersion();
        StrenthphoneClient.relay().postMineTokCommentAsync(v.id, text, (ok, item, err) -> {
            mineTokAppState.postingComment = false;
            if (ok && item != null) {
                mineTokAppState.comments.add(0, item);
                v.commentsCount++;
                mineTokAppState.commentDraft = "";
                mineTokAppState.commentError = "";
                mineTokAppState.commentsScroll = 0.0f;
            } else {
                mineTokAppState.commentError = err != null && !err.isEmpty() ? err : "Failed to post comment";
            }
            mineTokAppState.bumpVersion();
            canvasDirty = true;
        });
    }

    private void submitMineTokUpload() {
        PhotoLibraryStore.PhotoEntry sel = mineTokAppState.selectedUploadVideo;
        if (sel == null || mineTokAppState.uploading) {
            return;
        }
        mineTokAppState.uploading = true;
        mineTokAppState.captionFocused = false;
        mineTokAppState.uploadStatus = "Compressing & uploading...";
        mineTokAppState.bumpVersion();
        canvasDirty = true;
        StrenthphoneClient.relay().uploadMineTokVideoAsync(sel.path(), mineTokAppState.captionDraft, (ok, msg) -> {
            mineTokAppState.uploading = false;
            if (ok) {
                mineTokAppState.closeCreate();
                mineTokAppState.openFeedTab(MineTokAppState.BottomTab.HOME);
                mineTokAppState.showToast("Posted to MineTok!");
            } else {
                mineTokAppState.uploadStatus = msg != null && !msg.isEmpty() ? msg : "Upload failed";
                mineTokAppState.bumpVersion();
            }
            canvasDirty = true;
        });
    }

    private void deleteMineTokVideo(String videoId) {
        if (videoId == null || videoId.isEmpty()) {
            return;
        }
        StrenthphoneClient.relay().deleteMineTokVideoAsync(videoId, ok -> {
            if (ok) {
                mineTokAppState.feed.removeIf(p -> videoId.equals(p.id));
                if (mineTokAppState.profile != null && mineTokAppState.profile.videos != null) {
                    mineTokAppState.profile.videos.removeIf(p -> videoId.equals(p.id));
                }
                if (mineTokAppState.activeIndex >= mineTokAppState.feed.size()) {
                    mineTokAppState.activeIndex = Math.max(0, mineTokAppState.feed.size() - 1);
                }
                if (mineTokAppState.watchingProfileFeed && mineTokAppState.feed.isEmpty()) {
                    mineTokAppState.watchingProfileFeed = false;
                }
                mineTokAppState.resetPlaybackForCurrent();
                mineTokAppState.showToast("Video deleted");
            } else {
                mineTokAppState.showToast("Could not delete video");
            }
            canvasDirty = true;
        });
    }

    private boolean handleSubwayAppClick(float mx, float my) {
        if (subwayState.phase == SubwaySurfersState.Phase.TITLE) {
            if (subwayState.missionsOpen) {
                boolean onClose = distSq(mx, my, SubwaySurfersRenderer.MISSIONS_CLOSE_CX, SubwaySurfersRenderer.MISSIONS_CLOSE_CY) <= 24 * 24;
                boolean outsideCard = mx < 52 || mx > PhoneScreenCanvas.WIDTH - 52 || my < 186 || my > 618;
                if (onClose || outsideCard) {
                    subwayState.missionsOpen = false;
                    canvasDirty = true;
                }
                return true;
            }
            if (mx >= SubwaySurfersRenderer.MISSIONS_BTN_X && mx <= SubwaySurfersRenderer.MISSIONS_BTN_X + SubwaySurfersRenderer.MISSIONS_BTN_W + 6
                    && my >= SubwaySurfersRenderer.MISSIONS_BTN_Y - 4 && my <= SubwaySurfersRenderer.MISSIONS_BTN_Y + SubwaySurfersRenderer.MISSIONS_BTN_H + 6) {
                subwayState.missionsOpen = true;
                canvasDirty = true;
                return true;
            }
            if (my >= 120 && my < PhoneScreenCanvas.HEIGHT - 36) {
                subwayState.startRun(ContactsAppRenderer.localPlayerName());
                canvasDirty = true;
            }
            return true;
        }
        if (subwayState.phase == SubwaySurfersState.Phase.GAME_OVER) {
            if (!subwayState.isDeathInputLocked()
                    && mx >= SubwaySurfersRenderer.PLAY_BTN_X && mx <= SubwaySurfersRenderer.PLAY_BTN_X + SubwaySurfersRenderer.PLAY_BTN_W
                    && my >= SubwaySurfersRenderer.PLAY_BTN_Y && my <= SubwaySurfersRenderer.PLAY_BTN_Y + SubwaySurfersRenderer.PLAY_BTN_H) {
                subwayState.restartFromGameOver(ContactsAppRenderer.localPlayerName());
                canvasDirty = true;
            }
            return true;
        }
        if (subwayState.phase == SubwaySurfersState.Phase.INTRO) {
            return true;
        }
        if (subwayState.phase == SubwaySurfersState.Phase.SAVE_ME) {
            if (!subwayState.isDeathInputLocked()) {
                if (mx >= SubwaySurfersRenderer.SAVE_BTN_X && mx <= SubwaySurfersRenderer.SAVE_BTN_X + SubwaySurfersRenderer.SAVE_BTN_W
                        && my >= SubwaySurfersRenderer.SAVE_BTN_Y && my <= SubwaySurfersRenderer.SAVE_BTN_Y + SubwaySurfersRenderer.SAVE_BTN_H) {
                    subwayState.acceptSaveMe();
                    canvasDirty = true;
                    return true;
                }
                if (mx >= SubwaySurfersRenderer.SKIP_BTN_X && mx <= SubwaySurfersRenderer.SKIP_BTN_X + SubwaySurfersRenderer.SKIP_BTN_W
                        && my >= SubwaySurfersRenderer.SKIP_BTN_Y && my <= SubwaySurfersRenderer.SKIP_BTN_Y + SubwaySurfersRenderer.SKIP_BTN_H) {
                    subwayState.skipSaveMe();
                    canvasDirty = true;
                    return true;
                }
            }
            return true;
        }
        if (subwayState.phase == SubwaySurfersState.Phase.PAUSED) {
            if (mx >= SubwaySurfersRenderer.PLAY_BTN_X && mx <= SubwaySurfersRenderer.PLAY_BTN_X + SubwaySurfersRenderer.PLAY_BTN_W
                    && my >= SubwaySurfersRenderer.PLAY_BTN_Y && my <= SubwaySurfersRenderer.PLAY_BTN_Y + SubwaySurfersRenderer.PLAY_BTN_H
                    || distSq(mx, my, SubwaySurfersRenderer.PAUSE_CX, SubwaySurfersRenderer.PAUSE_CY) <= 26 * 26) {
                subwayState.togglePause();
                canvasDirty = true;
            }
            return true;
        }
        if (distSq(mx, my, SubwaySurfersRenderer.PAUSE_CX, SubwaySurfersRenderer.PAUSE_CY) <= 26 * 26) {
            subwayState.togglePause();
            canvasDirty = true;
            return true;
        }
        float hCx = SubwaySurfersRenderer.HOVER_BTN_X + SubwaySurfersRenderer.HOVER_BTN_SIZE * 0.5f;
        float hCy = SubwaySurfersRenderer.HOVER_BTN_Y + SubwaySurfersRenderer.HOVER_BTN_SIZE * 0.5f;
        if (distSq(mx, my, hCx, hCy) <= 36 * 36) {
            subwayState.activateHoverboard();
            canvasDirty = true;
            return true;
        }
        subwaySwiping = true;
        subwaySwipeStartX = mx;
        subwaySwipeStartY = my;
        subwaySwipeConsumed = false;
        return true;
    }

    private boolean handleFlappyAppClick(float mx, float my) {
        if (flappyState.phase == FlappyBirdState.Phase.READY || flappyState.phase == FlappyBirdState.Phase.PLAYING) {
            if (my < PhoneScreenCanvas.HEIGHT - 36) {
                flappyState.onFlapInput(ContactsAppRenderer.localPlayerName());
                canvasDirty = true;
            }
            return true;
        }
        if (flappyState.phase == FlappyBirdState.Phase.GAME_OVER) {
            if (!flappyState.isDeathInputLocked()
                    && mx >= FlappyBirdRenderer.PLAY_BTN_X && mx <= FlappyBirdRenderer.PLAY_BTN_X + FlappyBirdRenderer.PLAY_BTN_W
                    && my >= FlappyBirdRenderer.PLAY_BTN_Y && my <= FlappyBirdRenderer.PLAY_BTN_Y + FlappyBirdRenderer.PLAY_BTN_H) {
                flappyState.restartFromGameOver(ContactsAppRenderer.localPlayerName());
                canvasDirty = true;
            }
            return true;
        }
        return true;
    }

    private boolean handleTicTacToeAppClick(float mx, float my) {
        if (ticTacToeState.screen == TicTacToeState.Screen.MENU) {
            if (mx >= TicTacToeRenderer.BTN_FRIEND_X && mx <= TicTacToeRenderer.BTN_FRIEND_X + TicTacToeRenderer.BTN_FRIEND_W
                    && my >= TicTacToeRenderer.BTN_FRIEND_Y && my <= TicTacToeRenderer.BTN_FRIEND_Y + TicTacToeRenderer.BTN_FRIEND_H) {
                ticTacToeState.openFriendList(ContactsAppRenderer.localPlayerName());
                canvasDirty = true;
                return true;
            }
            if (mx >= TicTacToeRenderer.DIFF_BAR_X && mx <= TicTacToeRenderer.DIFF_BAR_X + TicTacToeRenderer.DIFF_BAR_W
                    && my >= TicTacToeRenderer.DIFF_BAR_Y && my <= TicTacToeRenderer.DIFF_BAR_Y + TicTacToeRenderer.DIFF_BAR_H) {
                float segW = TicTacToeRenderer.DIFF_BAR_W / 3.0f;
                int idx = Math.max(0, Math.min(2, (int) ((mx - TicTacToeRenderer.DIFF_BAR_X) / segW)));
                ticTacToeState.setDifficulty(TicTacToeBot.Difficulty.values()[idx]);
                canvasDirty = true;
                return true;
            }
            if (mx >= TicTacToeRenderer.BTN_BOT_X && mx <= TicTacToeRenderer.BTN_BOT_X + TicTacToeRenderer.BTN_BOT_W
                    && my >= TicTacToeRenderer.BTN_BOT_Y && my <= TicTacToeRenderer.BTN_BOT_Y + TicTacToeRenderer.BTN_BOT_H) {
                ticTacToeState.startBotMatch(ContactsAppRenderer.localPlayerName());
                canvasDirty = true;
                return true;
            }
            return true;
        }

        if (mx >= TicTacToeRenderer.BACK_X - 4 && mx <= TicTacToeRenderer.BACK_X + TicTacToeRenderer.BACK_SIZE + 4
                && my >= TicTacToeRenderer.BACK_Y - 4 && my <= TicTacToeRenderer.BACK_Y + TicTacToeRenderer.BACK_SIZE + 4) {
            ticTacToeState.leaveToMenu();
            canvasDirty = true;
            return true;
        }

        if (ticTacToeState.screen == TicTacToeState.Screen.FRIEND_LIST) {
            if (ticTacToeState.pendingInviteId != null) {
                if (mx >= TicTacToeRenderer.CANCEL_INVITE_X && mx <= TicTacToeRenderer.CANCEL_INVITE_X + TicTacToeRenderer.CANCEL_INVITE_W
                        && my >= TicTacToeRenderer.CANCEL_INVITE_Y && my <= TicTacToeRenderer.CANCEL_INVITE_Y + TicTacToeRenderer.CANCEL_INVITE_H) {
                    ticTacToeState.cancelPendingInvite();
                    canvasDirty = true;
                }
                return true;
            }
            if (my >= TicTacToeRenderer.FRIEND_LIST_TOP && my <= TicTacToeRenderer.FRIEND_LIST_BOTTOM) {
                List<TicTacToeState.OnlineFriend> friends = ticTacToeState.onlineFriends;
                for (int i = 0; i < friends.size(); i++) {
                    int rowY = Math.round(TicTacToeRenderer.FRIEND_LIST_TOP + i * TicTacToeRenderer.FRIEND_ROW_H - ticTacToeState.friendListScroll);
                    int cardY = rowY + 4;
                    int cardH = TicTacToeRenderer.FRIEND_ROW_H - 10;
                    int btnY = cardY + (cardH - TicTacToeRenderer.INVITE_BTN_H) / 2;
                    if (mx >= TicTacToeRenderer.INVITE_BTN_X && mx <= TicTacToeRenderer.INVITE_BTN_X + TicTacToeRenderer.INVITE_BTN_W
                            && my >= btnY && my <= btnY + TicTacToeRenderer.INVITE_BTN_H) {
                        ticTacToeState.inviteFriend(friends.get(i));
                        canvasDirty = true;
                        return true;
                    }
                }
            }
            return true;
        }

        if (ticTacToeState.screen == TicTacToeState.Screen.PLAYING) {
            if (ticTacToeState.peerLeft) {
                if (mx >= TicTacToeRenderer.REMATCH_X && mx <= TicTacToeRenderer.REMATCH_X + TicTacToeRenderer.REMATCH_FULL_W
                        && my >= TicTacToeRenderer.REMATCH_Y && my <= TicTacToeRenderer.REMATCH_Y + TicTacToeRenderer.REMATCH_H) {
                    ticTacToeState.leaveToMenu();
                    canvasDirty = true;
                }
                return true;
            }
            if (ticTacToeState.winner != 0) {
                if (mx >= TicTacToeRenderer.REMATCH_X && mx <= TicTacToeRenderer.REMATCH_X + TicTacToeRenderer.REMATCH_W
                        && my >= TicTacToeRenderer.REMATCH_Y && my <= TicTacToeRenderer.REMATCH_Y + TicTacToeRenderer.REMATCH_H) {
                    ticTacToeState.clickRematch();
                    canvasDirty = true;
                    return true;
                }
                if (mx >= TicTacToeRenderer.MENU_BTN_X && mx <= TicTacToeRenderer.MENU_BTN_X + TicTacToeRenderer.MENU_BTN_W
                        && my >= TicTacToeRenderer.MENU_BTN_Y && my <= TicTacToeRenderer.MENU_BTN_Y + TicTacToeRenderer.MENU_BTN_H) {
                    ticTacToeState.leaveToMenu();
                    canvasDirty = true;
                    return true;
                }
                return true;
            }
            int pad = 12;
            int gap = 10;
            int tileSize = (TicTacToeRenderer.BOARD_SIZE - pad * 2 - gap * 2) / 3;
            for (int i = 0; i < 9; i++) {
                int col = i % 3;
                int row = i / 3;
                int tx = TicTacToeRenderer.BOARD_X + pad + col * (tileSize + gap);
                int ty = TicTacToeRenderer.BOARD_Y + pad + row * (tileSize + gap);
                if (mx >= tx && mx <= tx + tileSize && my >= ty && my <= ty + tileSize) {
                    ticTacToeState.clickCell(i);
                    canvasDirty = true;
                    return true;
                }
            }
        }
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent input) {
        if (input.key() == InputConstants.KEY_SPACE && slitherSpaceHeld) {
            slitherSpaceHeld = false;
            return true;
        }
        return super.keyReleased(input);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (isSlitherOpen() && input.key() == InputConstants.KEY_ESCAPE) {
            closeActiveApp();
            return true;
        }
        if (isSlitherOpen() && input.key() == InputConstants.KEY_SPACE) {
            if (!slitherSpaceHeld) {
                slitherState.onSpacePressed();
            }
            slitherSpaceHeld = true;
            return true;
        }
        if (input.key() == InputConstants.KEY_F7) {
            PhoneDevState.panelOpen = !PhoneDevState.panelOpen;
            if (PhoneDevState.panelOpen) {
                PhoneDevState.syncDefaults(isPhoneOnRight());
            }
            return true;
        }
        if (input.key() == InputConstants.KEY_ESCAPE) {
            if (activeApp == PhoneApp.PHONE && phoneAppState.searchOpen) {
                phoneAppState.searchOpen = false;
                phoneAppState.searchQuery = "";
                canvasDirty = true;
                return true;
            }
            if (activeApp == PhoneApp.CONTACTS && contactsAppState.view != ContactsAppState.View.LIST) {
                contactsAppState.backToList();
                canvasDirty = true;
                return true;
            }
            if (activeApp == PhoneApp.CONTACTS && contactsAppState.searchFocused) {
                contactsAppState.searchFocused = false;
                canvasDirty = true;
                return true;
            }
            if (activeApp == PhoneApp.LIBRARY && libraryAppState.isViewingPhoto()) {
                libraryAppState.closeViewer();
                canvasDirty = true;
                return true;
            }
            if (activeApp == PhoneApp.SHARE && shareAppState.isPickingPhoto()) {
                shareAppState.closePhotoPicker();
                canvasDirty = true;
                return true;
            }
            if (activeApp == PhoneApp.MESSAGES) {
                if (messagesAppState.view == MessagesAppState.View.PHOTO_VIEWER) {
                    messagesAppState.closePhotoViewer();
                    canvasDirty = true;
                    return true;
                }
                if (messagesAppState.view == MessagesAppState.View.PHOTO_PICKER) {
                    messagesAppState.closePhotoPicker();
                    canvasDirty = true;
                    return true;
                }
                if (messagesAppState.view == MessagesAppState.View.CHAT && StrenthphoneClient.voiceAudio().isRecording()) {
                    StrenthphoneClient.voiceAudio().cancelRecording();
                    canvasDirty = true;
                    return true;
                }
                if (messagesAppState.view == MessagesAppState.View.CHAT && messagesAppState.emojiDrawerOpen) {
                    messagesAppState.closeEmojiDrawer();
                    canvasDirty = true;
                    return true;
                }
                if (messagesAppState.view == MessagesAppState.View.GROUP_INFO) {
                    messagesAppState.closeGroupInfo();
                    canvasDirty = true;
                    return true;
                }
                if (messagesAppState.view == MessagesAppState.View.COMPOSE_PICKER
                        || messagesAppState.view == MessagesAppState.View.NEW_GROUP
                        || messagesAppState.view == MessagesAppState.View.CHAT) {
                    messagesAppState.backToInbox();
                    canvasDirty = true;
                    return true;
                }
                if (messagesAppState.searchFocused) {
                    messagesAppState.searchFocused = false;
                    canvasDirty = true;
                    return true;
                }
            }
            if (activeApp == PhoneApp.SETTINGS && settingsAppState.back()) {
                canvasDirty = true;
                return true;
            }
            if (activeApp == PhoneApp.STORE) {
                if (storeAppState.detailApp != null) {
                    storeAppState.closeDetail();
                    canvasDirty = true;
                    return true;
                }
                if (storeAppState.searchFocused) {
                    storeAppState.searchFocused = false;
                    canvasDirty = true;
                    return true;
                }
            }
            if (activeApp == PhoneApp.MINETOK) {
                if (mineTokAppState.createOpen) {
                    mineTokAppState.closeCreate();
                    canvasDirty = true;
                    return true;
                }
                if (mineTokAppState.commentsOpen) {
                    mineTokAppState.commentsOpen = false;
                    mineTokAppState.commentFocused = false;
                    canvasDirty = true;
                    return true;
                }
                if (mineTokAppState.shareOpen) {
                    mineTokAppState.shareOpen = false;
                    canvasDirty = true;
                    return true;
                }
                if (mineTokAppState.searchOpen) {
                    mineTokAppState.searchOpen = false;
                    mineTokAppState.searchFocused = false;
                    mineTokAppState.searchQuery = "";
                    mineTokAppState.reloadFeed();
                    canvasDirty = true;
                    return true;
                }
                if (mineTokAppState.watchingProfileFeed) {
                    mineTokAppState.watchingProfileFeed = false;
                    canvasDirty = true;
                    return true;
                }
            }
            if (activeApp == PhoneApp.SUBWAY_SURFERS) {
                if (subwayState.phase == SubwaySurfersState.Phase.TITLE && subwayState.missionsOpen) {
                    subwayState.missionsOpen = false;
                    canvasDirty = true;
                    return true;
                }
                if (subwayState.phase == SubwaySurfersState.Phase.SAVE_ME) {
                    if (!subwayState.isDeathInputLocked()) {
                        subwayState.skipSaveMe();
                        canvasDirty = true;
                    }
                    return true;
                }
                if (subwayState.phase == SubwaySurfersState.Phase.PLAYING || subwayState.phase == SubwaySurfersState.Phase.PAUSED) {
                    subwayState.togglePause();
                    canvasDirty = true;
                    return true;
                }
            }
            if (activeApp == null && confirmRemoveApp != null) {
                confirmRemoveApp = null;
                canvasDirty = true;
                return true;
            }
            if (activeApp == null && jiggleMode) {
                exitJiggleMode();
                return true;
            }
            if (activeApp == null && switcherState.open) {
                switcherState.close();
                canvasDirty = true;
                return true;
            }
            beginClose();
            return true;
        }
        if (unlocked && activeApp == PhoneApp.LIBRARY && libraryAppState.isViewingPhoto()) {
            List<PhotoLibraryStore.PhotoEntry> list = StrenthphoneClient.photos().filteredMedia(libraryAppState.favoritesOnly);
            if (input.key() == InputConstants.KEY_LEFT && libraryAppState.viewerIndex > 0) {
                libraryAppState.openViewer(libraryAppState.viewerIndex - 1);
                canvasDirty = true;
                return true;
            }
            if (input.key() == InputConstants.KEY_RIGHT && libraryAppState.viewerIndex + 1 < list.size()) {
                libraryAppState.openViewer(libraryAppState.viewerIndex + 1);
                canvasDirty = true;
                return true;
            }
        }
        if (unlocked && activeApp == PhoneApp.CONTACTS && contactsAppState.view == ContactsAppState.View.ADD_REQUEST) {
            if (input.key() == InputConstants.KEY_BACKSPACE && !contactsAppState.addUsernameInput.isEmpty()) {
                contactsAppState.addUsernameInput = contactsAppState.addUsernameInput.substring(0, contactsAppState.addUsernameInput.length() - 1);
                contactsAppState.addFeedback = "";
                canvasDirty = true;
                return true;
            }
            if (input.key() == InputConstants.KEY_RETURN) {
                submitFriendRequest(StrenthphoneClient.phoneData());
                return true;
            }
            return true;
        }
        if (unlocked && activeApp == PhoneApp.CONTACTS && contactsAppState.view == ContactsAppState.View.LIST && contactsAppState.searchFocused) {
            if (input.key() == InputConstants.KEY_BACKSPACE && !contactsAppState.searchQuery.isEmpty()) {
                contactsAppState.searchQuery = contactsAppState.searchQuery.substring(0, contactsAppState.searchQuery.length() - 1);
                contactsAppState.scrollOffset = 0.0f;
                canvasDirty = true;
                return true;
            }
            if (input.key() == InputConstants.KEY_RETURN) {
                contactsAppState.searchFocused = false;
                canvasDirty = true;
                return true;
            }
            return true;
        }
        if (unlocked && activeApp == PhoneApp.PHONE && phoneAppState.searchOpen && !phoneAppState.isInVoiceCall()) {
            if (input.key() == InputConstants.KEY_BACKSPACE && !phoneAppState.searchQuery.isEmpty()) {
                phoneAppState.searchQuery = phoneAppState.searchQuery.substring(0, phoneAppState.searchQuery.length() - 1);
                phoneAppState.scrollOffset = 0.0f;
                canvasDirty = true;
                return true;
            }
            if (input.key() == InputConstants.KEY_RETURN) {
                phoneAppState.searchOpen = false;
                canvasDirty = true;
                return true;
            }
            return true;
        }
        if (unlocked && activeApp == PhoneApp.MESSAGES) {
            if (messagesAppState.view == MessagesAppState.View.NEW_GROUP && messagesAppState.groupNameFocused) {
                if (input.key() == InputConstants.KEY_BACKSPACE && !messagesAppState.groupNameDraft.isEmpty()) {
                    messagesAppState.groupNameDraft = messagesAppState.groupNameDraft.substring(0, messagesAppState.groupNameDraft.length() - 1);
                    canvasDirty = true;
                    return true;
                }
                if (input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER) {
                    messagesAppState.groupNameFocused = false;
                    canvasDirty = true;
                    return true;
                }
                return true;
            }
            boolean isGroup = messagesAppState.isActiveGroup();
            boolean canMessage = isGroup
                    ? (StrenthphoneClient.messages().findGroupThread(messagesAppState.activeGroupId()) != null)
                    : (StrenthphoneClient.phoneData().findContact(messagesAppState.activePeer) != null);
            if (canMessage && messagesAppState.view == MessagesAppState.View.CHAT && messagesAppState.emojiDrawerOpen && messagesAppState.emojiSearchFocused) {
                if (input.key() == InputConstants.KEY_BACKSPACE && !messagesAppState.emojiSearchQuery.isEmpty()) {
                    messagesAppState.emojiSearchQuery = messagesAppState.emojiSearchQuery.substring(0, messagesAppState.emojiSearchQuery.length() - 1);
                    messagesAppState.emojiScroll = 0.0f;
                    canvasDirty = true;
                    return true;
                }
                if (input.key() == InputConstants.KEY_RETURN) {
                    messagesAppState.emojiSearchFocused = false;
                    canvasDirty = true;
                    return true;
                }
                return true;
            }
            if (messagesAppState.view == MessagesAppState.View.CHAT && (messagesAppState.inputFocused || messagesAppState.emojiDrawerOpen) && canMessage) {
                if (input.key() == InputConstants.KEY_BACKSPACE && !messagesAppState.draftText.isEmpty()) {
                    messagesAppState.draftText = deleteLastCodePoint(messagesAppState.draftText);
                    canvasDirty = true;
                    return true;
                }
                if ((input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER)
                        && messagesAppState.activePeer != null
                        && !messagesAppState.draftText.trim().isEmpty()) {
                    String peer = messagesAppState.activePeer;
                    String text = messagesAppState.draftText.trim();
                    if (isGroup) {
                        String gid = messagesAppState.activeGroupId();
                        String msgId = StrenthphoneClient.messages().sendGroupTextMessage(gid, text, ContactsAppRenderer.localPlayerName());
                        StrenthphoneClient.relay().sendGroupTextMessageAsync(gid, msgId, text);
                    } else {
                        String msgId = StrenthphoneClient.messages().sendTextMessage(peer, text);
                        StrenthphoneClient.relay().sendTextMessageAsync(peer, msgId, text);
                    }
                    messagesAppState.draftText = "";
                    messagesAppState.chatScroll = 0.0f;
                    canvasDirty = true;
                    return true;
                }
                if (messagesAppState.inputFocused) {
                    return true;
                }
            }
            if (messagesAppState.view == MessagesAppState.View.INBOX && messagesAppState.searchFocused) {
                if (input.key() == InputConstants.KEY_BACKSPACE && !messagesAppState.searchQuery.isEmpty()) {
                    messagesAppState.searchQuery = messagesAppState.searchQuery.substring(0, messagesAppState.searchQuery.length() - 1);
                    messagesAppState.inboxScroll = 0.0f;
                    canvasDirty = true;
                    return true;
                }
                if (input.key() == InputConstants.KEY_RETURN) {
                    messagesAppState.searchFocused = false;
                    canvasDirty = true;
                    return true;
                }
                return true;
            }
        }
        if (unlocked && activeApp == PhoneApp.STORE && storeAppState.activeTab == StoreAppState.Tab.SEARCH && storeAppState.searchFocused) {
            if (input.key() == InputConstants.KEY_BACKSPACE && !storeAppState.searchQuery.isEmpty()) {
                storeAppState.searchQuery = storeAppState.searchQuery.substring(0, storeAppState.searchQuery.length() - 1);
                storeAppState.scrollOffset = 0.0f;
                canvasDirty = true;
                return true;
            }
            if (input.key() == InputConstants.KEY_RETURN) {
                storeAppState.searchFocused = false;
                canvasDirty = true;
                return true;
            }
            return true;
        }
        if (unlocked && activeApp == PhoneApp.MINETOK) {
            if (mineTokAppState.createOpen && mineTokAppState.captionFocused) {
                if (input.key() == InputConstants.KEY_BACKSPACE && !mineTokAppState.captionDraft.isEmpty()) {
                    mineTokAppState.captionDraft = mineTokAppState.captionDraft.substring(0, mineTokAppState.captionDraft.length() - 1);
                    canvasDirty = true;
                    return true;
                }
                if (input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER) {
                    mineTokAppState.captionFocused = false;
                    canvasDirty = true;
                    return true;
                }
                return true;
            }
            if (mineTokAppState.commentsOpen && mineTokAppState.commentFocused) {
                if (input.key() == InputConstants.KEY_BACKSPACE && !mineTokAppState.commentDraft.isEmpty()) {
                    mineTokAppState.commentDraft = mineTokAppState.commentDraft.substring(0, mineTokAppState.commentDraft.length() - 1);
                    mineTokAppState.commentError = "";
                    canvasDirty = true;
                    return true;
                }
                if (input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER) {
                    submitMineTokComment();
                    canvasDirty = true;
                    return true;
                }
                return true;
            }
            if (mineTokAppState.searchOpen && mineTokAppState.searchFocused) {
                if (input.key() == InputConstants.KEY_BACKSPACE && !mineTokAppState.searchQuery.isEmpty()) {
                    mineTokAppState.searchQuery = mineTokAppState.searchQuery.substring(0, mineTokAppState.searchQuery.length() - 1);
                    canvasDirty = true;
                    return true;
                }
                if (input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER) {
                    mineTokAppState.searchFocused = false;
                    mineTokAppState.reloadFeed();
                    canvasDirty = true;
                    return true;
                }
                return true;
            }
            if (mineTokAppState.isShowingVideoFeed() && !mineTokAppState.commentsOpen && !mineTokAppState.shareOpen) {
                if (input.key() == InputConstants.KEY_DOWN) {
                    mineTokAppState.stepVideo(1);
                    canvasDirty = true;
                    return true;
                }
                if (input.key() == InputConstants.KEY_UP) {
                    mineTokAppState.stepVideo(-1);
                    canvasDirty = true;
                    return true;
                }
                if (input.key() == InputConstants.KEY_SPACE) {
                    mineTokAppState.togglePause();
                    canvasDirty = true;
                    return true;
                }
            }
        }
        if (unlocked && activeApp == PhoneApp.SUBWAY_SURFERS) {
            int k = input.key();
            if (subwayState.phase == SubwaySurfersState.Phase.SAVE_ME) {
                if (!subwayState.isDeathInputLocked() && (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER || k == InputConstants.KEY_SPACE)) {
                    subwayState.acceptSaveMe();
                    canvasDirty = true;
                }
                return true;
            }
            if (subwayState.phase == SubwaySurfersState.Phase.GAME_OVER) {
                if (!subwayState.isDeathInputLocked() && (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER || k == InputConstants.KEY_SPACE)) {
                    subwayState.restartFromGameOver(ContactsAppRenderer.localPlayerName());
                    canvasDirty = true;
                }
                return true;
            }
            if (k == InputConstants.KEY_A || k == InputConstants.KEY_LEFT) {
                subwayState.moveLane(-1);
                canvasDirty = true;
                return true;
            }
            if (k == InputConstants.KEY_D || k == InputConstants.KEY_RIGHT) {
                subwayState.moveLane(1);
                canvasDirty = true;
                return true;
            }
            if (k == InputConstants.KEY_W || k == InputConstants.KEY_UP) {
                if (subwayState.phase == SubwaySurfersState.Phase.TITLE && !subwayState.missionsOpen) {
                    subwayState.startRun(ContactsAppRenderer.localPlayerName());
                } else {
                    subwayState.jump();
                }
                canvasDirty = true;
                return true;
            }
            if (k == InputConstants.KEY_S || k == InputConstants.KEY_DOWN) {
                subwayState.rollOrFastFall();
                canvasDirty = true;
                return true;
            }
            if (k == InputConstants.KEY_SPACE) {
                if (subwayState.phase == SubwaySurfersState.Phase.TITLE && !subwayState.missionsOpen) {
                    subwayState.startRun(ContactsAppRenderer.localPlayerName());
                } else {
                    subwayState.onSpacePressed();
                }
                canvasDirty = true;
                return true;
            }
            if (k == InputConstants.KEY_LSHIFT || k == InputConstants.KEY_RSHIFT) {
                subwayState.activateHoverboard();
                canvasDirty = true;
                return true;
            }
        }
        if (unlocked && activeApp == PhoneApp.FLAPPY_CRAFT) {
            int k = input.key();
            if (flappyState.phase == FlappyBirdState.Phase.GAME_OVER) {
                if (!flappyState.isDeathInputLocked() && (k == InputConstants.KEY_SPACE || k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER)) {
                    flappyState.restartFromGameOver(ContactsAppRenderer.localPlayerName());
                    canvasDirty = true;
                }
                return true;
            }
            if (k == InputConstants.KEY_SPACE || k == InputConstants.KEY_W || k == InputConstants.KEY_UP) {
                flappyState.onFlapInput(ContactsAppRenderer.localPlayerName());
                canvasDirty = true;
                return true;
            }
        }
        if (searchActive && unlocked && activeApp == null) {
            if (input.key() == InputConstants.KEY_BACKSPACE && !searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                return true;
            }
            if (input.key() == InputConstants.KEY_RETURN) {
                searchActive = false;
                return true;
            }
        } else if (StrenthphoneClient.answerCallKey().matches(input)
                && (StrenthphoneClient.notifications().acceptIncomingCall(Minecraft.getInstance())
                || StrenthphoneClient.notifications().acceptGameInvite(Minecraft.getInstance()))) {
            return true;
        } else if (StrenthphoneClient.declineCallKey().matches(input)
                && (StrenthphoneClient.notifications().declineIncomingCall()
                || StrenthphoneClient.notifications().declineGameInvite())) {
            return true;
        } else if (StrenthphoneClient.toggleMouseLockKey().matches(input)) {
            pinningToHud = true;
            StrenthphoneClient.pinPhone(this);
            Minecraft.getInstance().gui.setScreen(null);
            return true;
        } else if (StrenthphoneClient.openPhoneKey().matches(input)) {
            if (activeApp == null && switcherState.open) {
                switcherState.close();
                canvasDirty = true;
                return true;
            }
            beginClose();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharacterEvent input) {
        if (unlocked && activeApp == PhoneApp.CONTACTS && contactsAppState.view == ContactsAppState.View.ADD_REQUEST
                && input.isAllowedChatCharacter() && contactsAppState.addUsernameInput.length() < 16) {
            String s = input.codepointAsString();
            if (s.matches("[A-Za-z0-9_]+")) {
                contactsAppState.addUsernameInput += s;
                contactsAppState.addFeedback = "";
                canvasDirty = true;
            }
            return true;
        }
        if (unlocked && activeApp == PhoneApp.CONTACTS && contactsAppState.view == ContactsAppState.View.LIST
                && contactsAppState.searchFocused && input.isAllowedChatCharacter() && contactsAppState.searchQuery.length() < 16) {
            contactsAppState.searchQuery += input.codepointAsString();
            contactsAppState.scrollOffset = 0.0f;
            canvasDirty = true;
            return true;
        }
        if (unlocked && activeApp == PhoneApp.PHONE && phoneAppState.searchOpen && !phoneAppState.isInVoiceCall()
                && input.isAllowedChatCharacter() && phoneAppState.searchQuery.length() < 16) {
            phoneAppState.searchQuery += input.codepointAsString();
            phoneAppState.scrollOffset = 0.0f;
            canvasDirty = true;
            return true;
        }
        if (unlocked && activeApp == PhoneApp.MESSAGES) {
            if (messagesAppState.view == MessagesAppState.View.NEW_GROUP && messagesAppState.groupNameFocused
                    && input.isAllowedChatCharacter() && messagesAppState.groupNameDraft.length() < 32) {
                messagesAppState.groupNameDraft += input.codepointAsString();
                canvasDirty = true;
                return true;
            }
            boolean canMessage = messagesAppState.isActiveGroup()
                    ? (StrenthphoneClient.messages().findGroupThread(messagesAppState.activeGroupId()) != null)
                    : (StrenthphoneClient.phoneData().findContact(messagesAppState.activePeer) != null);
            if (canMessage && messagesAppState.view == MessagesAppState.View.CHAT && messagesAppState.emojiDrawerOpen && messagesAppState.emojiSearchFocused
                    && input.isAllowedChatCharacter() && messagesAppState.emojiSearchQuery.length() < 24) {
                messagesAppState.emojiSearchQuery += input.codepointAsString();
                messagesAppState.emojiScroll = 0.0f;
                canvasDirty = true;
                return true;
            }
            if (canMessage && messagesAppState.view == MessagesAppState.View.CHAT && messagesAppState.inputFocused
                    && input.isAllowedChatCharacter() && messagesAppState.draftText.length() < 240) {
                messagesAppState.draftText += input.codepointAsString();
                canvasDirty = true;
                return true;
            }
            if (messagesAppState.view == MessagesAppState.View.INBOX && messagesAppState.searchFocused
                    && input.isAllowedChatCharacter() && messagesAppState.searchQuery.length() < 24) {
                messagesAppState.searchQuery += input.codepointAsString();
                messagesAppState.inboxScroll = 0.0f;
                canvasDirty = true;
                return true;
            }
        }
        if (unlocked && activeApp == PhoneApp.STORE && storeAppState.activeTab == StoreAppState.Tab.SEARCH && storeAppState.searchFocused
                && input.isAllowedChatCharacter() && storeAppState.searchQuery.length() < 24) {
            storeAppState.searchQuery += input.codepointAsString();
            storeAppState.scrollOffset = 0.0f;
            canvasDirty = true;
            return true;
        }
        if (unlocked && activeApp == PhoneApp.MINETOK && input.isAllowedChatCharacter()) {
            if (mineTokAppState.createOpen && mineTokAppState.captionFocused && mineTokAppState.captionDraft.length() < 120) {
                mineTokAppState.captionDraft += input.codepointAsString();
                canvasDirty = true;
                return true;
            }
            if (mineTokAppState.commentsOpen && mineTokAppState.commentFocused && mineTokAppState.commentDraft.length() < 200) {
                mineTokAppState.commentDraft += input.codepointAsString();
                mineTokAppState.commentError = "";
                canvasDirty = true;
                return true;
            }
            if (mineTokAppState.searchOpen && mineTokAppState.searchFocused && mineTokAppState.searchQuery.length() < 32) {
                mineTokAppState.searchQuery += input.codepointAsString();
                canvasDirty = true;
                return true;
            }
        }
        if (searchActive && unlocked && activeApp == null && input.isAllowedChatCharacter() && searchQuery.length() < 12) {
            searchQuery += input.codepointAsString();
            return true;
        }
        return super.charTyped(input);
    }

    private boolean wantsTextInput() {
        if (!unlocked || closing) {
            return false;
        }
        if (activeApp == null) {
            return searchActive;
        }
        return switch (activeApp) {
            case CONTACTS -> contactsAppState.view == ContactsAppState.View.ADD_REQUEST
                    || contactsAppState.view == ContactsAppState.View.LIST && contactsAppState.searchFocused;
            case PHONE -> phoneAppState.searchOpen && !phoneAppState.isInVoiceCall();
            case MESSAGES -> switch (messagesAppState.view) {
                case INBOX -> messagesAppState.searchFocused;
                case NEW_GROUP -> messagesAppState.groupNameFocused;
                case CHAT -> messagesAppState.inputFocused || messagesAppState.emojiDrawerOpen && messagesAppState.emojiSearchFocused;
                default -> false;
            };
            case STORE -> storeAppState.activeTab == StoreAppState.Tab.SEARCH && storeAppState.searchFocused;
            case MINETOK -> (mineTokAppState.createOpen && mineTokAppState.captionFocused)
                    || (mineTokAppState.commentsOpen && mineTokAppState.commentFocused)
                    || (mineTokAppState.searchOpen && mineTokAppState.searchFocused);
            default -> false;
        };
    }

    private void setTextInputFocus(boolean focused) {
        if (textInputFocused != focused) {
            textInputFocused = focused;
            minecraft.onTextInputFocusChange(this, focused);
        }
    }

    public float getEasedOpenProgress() {
        return easeOutCubic(openProgress);
    }

    public float getActiveYaw() {
        return inspectYaw;
    }

    public float getActivePitch() {
        return inspectPitch;
    }

    public float getActiveRoll() {
        return inspectRoll;
    }

    public boolean isOffhandArmActive() {
        return getOffhandArmProgress() > 0.02f;
    }

    public float getOffhandArmProgress() {
        float easedOpen = easeOutCubic(openProgress);
        float baseYaw = PhoneDevState.customActive ? PhoneDevState.yaw : defaultYaw(isPhoneOnRight());
        float yawDelta = Math.abs(normalizeAngle(inspectYaw - baseYaw));
        float spinVis = yawDelta <= 16.0f
                ? 1.0f
                : Mth.clamp(1.0f - (yawDelta - 16.0f) / 9.0f, 0.0f, 1.0f);
        return easedOpen * spinVis;
    }

    public void beginClose() {
        exitJiggleMode();
        if (isSlitherOpen()) {
            closeActiveApp();
        }
        closing = true;
    }

    private int devPanelX(boolean phoneRight) {
        return phoneRight ? 12 : Math.max(12, this.width - 196);
    }

    private int devPanelY() {
        return Math.max(8, (this.height - 256) / 2);
    }

    private float getDevValue(int idx) {
        return switch (idx) {
            case 0 -> PhoneDevState.yaw;
            case 1 -> PhoneDevState.pitch;
            case 2 -> PhoneDevState.roll;
            case 3 -> PhoneDevState.posX;
            case 4 -> PhoneDevState.posY;
            case 5 -> PhoneDevState.posZ;
            case 6 -> PhoneDevState.scale;
            case 7 -> PhoneDevState.armX;
            case 8 -> PhoneDevState.armY;
            default -> PhoneDevState.armZ;
        };
    }

    private void setDevValue(int idx, float value) {
        float clamped = Mth.clamp(value, DEV_MIN[idx], DEV_MAX[idx]);
        PhoneDevState.customActive = true;
        switch (idx) {
            case 0 -> PhoneDevState.yaw = clamped;
            case 1 -> PhoneDevState.pitch = clamped;
            case 2 -> PhoneDevState.roll = clamped;
            case 3 -> PhoneDevState.posX = clamped;
            case 4 -> PhoneDevState.posY = clamped;
            case 5 -> PhoneDevState.posZ = clamped;
            case 6 -> PhoneDevState.scale = clamped;
            case 7 -> PhoneDevState.armX = clamped;
            case 8 -> PhoneDevState.armY = clamped;
            default -> PhoneDevState.armZ = clamped;
        }
    }

    private void renderDevPanel(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean phoneRight) {
        int px = devPanelX(phoneRight);
        int py = devPanelY();
        int pw = 184;
        int ph = 256;

        context.fill(px, py, px + pw, py + ph, 0xDF10141D);
        context.fill(px + 6, py + 19, px + pw - 6, py + 20, 0xFF283244);
        context.text(this.font, "3D Dev Transform (F7)", px + 8, py + 6, 0xFF80D8FF);

        for (int i = 0; i < DEV_LABELS.length; i++) {
            int ry = py + 24 + i * 20;
            float val = getDevValue(i);
            String valStr = i < 3 ? String.format(Locale.US, "%.1f", val) : String.format(Locale.US, "%.3f", val);
            context.text(this.font, DEV_LABELS[i], px + 8, ry + 1, 0xFFD6DEEC, false);
            int vw = this.font.width(valStr);
            context.text(this.font, valStr, px + pw - 8 - vw, ry + 1, 0xFF80CBC4, false);

            int minusX = px + 8;
            int barX = px + 22;
            int barW = pw - 44;
            int plusX = px + pw - 20;
            int barY = ry + 11;

            boolean minusHover = mouseX >= minusX && mouseX <= minusX + 12 && mouseY >= barY - 3 && mouseY <= barY + 7;
            boolean plusHover = mouseX >= plusX && mouseX <= plusX + 12 && mouseY >= barY - 3 && mouseY <= barY + 7;
            context.fill(minusX, barY - 2, minusX + 12, barY + 6, minusHover ? 0xFF394964 : 0xFF232C3D);
            context.fill(plusX, barY - 2, plusX + 12, barY + 6, plusHover ? 0xFF394964 : 0xFF232C3D);
            context.text(this.font, "-", minusX + 4, barY - 2, 0xFFFFFFFF, false);
            context.text(this.font, "+", plusX + 3, barY - 2, 0xFFFFFFFF, false);

            context.fill(barX, barY, barX + barW, barY + 4, 0xFF232B3B);
            float t = (val - DEV_MIN[i]) / (DEV_MAX[i] - DEV_MIN[i]);
            int fillW = Math.round(barW * Mth.clamp(t, 0.0f, 1.0f));
            context.fill(barX, barY, barX + fillW, barY + 4, 0xFF42A5F5);
            context.fill(barX + fillW - 2, barY - 2, barX + fillW + 2, barY + 6, 0xFFFFFFFF);
        }

        int btnY = py + ph - 24;
        int btnW = (pw - 22) / 2;
        boolean printHover = mouseX >= px + 8 && mouseX <= px + 8 + btnW && mouseY >= btnY && mouseY <= btnY + 18;
        boolean resetHover = mouseX >= px + 14 + btnW && mouseX <= px + pw - 8 && mouseY >= btnY && mouseY <= btnY + 18;
        int printBg = printFlash > 0.0f ? 0xFF2E7D32 : (printHover ? 0xFF1E88E5 : 0xFF1565C0);
        int resetBg = resetHover ? 0xFF5D2A32 : 0xFF421F25;
        context.fill(px + 8, btnY, px + 8 + btnW, btnY + 18, printBg);
        context.fill(px + 14 + btnW, btnY, px + pw - 8, btnY + 18, resetBg);

        String pTxt = printFlash > 0.0f ? "Copied!" : "Print";
        int pwTxt = this.font.width(pTxt);
        int rwTxt = this.font.width("Reset");
        context.text(this.font, pTxt, px + 8 + (btnW - pwTxt) / 2, btnY + 5, 0xFFFFFFFF);
        context.text(this.font, "Reset", px + 14 + btnW + (btnW - rwTxt) / 2, btnY + 5, 0xFFFFCDD2);
    }

    private boolean handleDevPanelClick(double mouseX, double mouseY, boolean phoneRight) {
        int px = devPanelX(phoneRight);
        int py = devPanelY();
        int pw = 184;
        int ph = 256;
        if (mouseX < px || mouseX > px + pw || mouseY < py || mouseY > py + ph) {
            return false;
        }

        for (int i = 0; i < DEV_LABELS.length; i++) {
            int ry = py + 24 + i * 20;
            int barY = ry + 11;
            int minusX = px + 8;
            int barX = px + 22;
            int barW = pw - 44;
            int plusX = px + pw - 20;
            if (mouseY >= barY - 4 && mouseY <= barY + 8) {
                if (mouseX >= minusX && mouseX <= minusX + 12) {
                    setDevValue(i, getDevValue(i) - DEV_STEP[i]);
                    return true;
                }
                if (mouseX >= plusX && mouseX <= plusX + 12) {
                    setDevValue(i, getDevValue(i) + DEV_STEP[i]);
                    return true;
                }
                if (mouseX >= barX - 2 && mouseX <= barX + barW + 2) {
                    activeDevSlider = i;
                    updateDevSliderFromMouse(i, mouseX, phoneRight);
                    return true;
                }
            }
        }

        int btnY = py + ph - 24;
        int btnW = (pw - 22) / 2;
        if (mouseY >= btnY && mouseY <= btnY + 18) {
            if (mouseX >= px + 8 && mouseX <= px + 8 + btnW) {
                String report = PhoneDevState.formatReport();
                StrenthphoneClient.LOGGER.info("[Strenthphone Dev] {}", report);
                Minecraft mc = Minecraft.getInstance();
                if (mc.keyboardHandler != null) {
                    mc.keyboardHandler.setClipboard(report);
                }
                if (mc.gui != null) {
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[Strenthphone] " + report));
                }
                printFlash = 1.6f;
                return true;
            }
            if (mouseX >= px + 14 + btnW && mouseX <= px + pw - 8) {
                PhoneDevState.reset(phoneRight);
                targetYaw = PhoneDevState.yaw;
                inspectYaw = PhoneDevState.yaw;
                inspectPitch = PhoneDevState.pitch;
                targetRoll = PhoneDevState.roll;
                inspectRoll = PhoneDevState.roll;
                return true;
            }
        }
        return true;
    }

    private void updateDevSliderFromMouse(int idx, double mouseX, boolean phoneRight) {
        int px = devPanelX(phoneRight);
        int barX = px + 22;
        int barW = 184 - 44;
        float t = Mth.clamp((float) ((mouseX - barX) / barW), 0.0f, 1.0f);
        setDevValue(idx, DEV_MIN[idx] + t * (DEV_MAX[idx] - DEV_MIN[idx]));
    }

    private static boolean isPhoneOnRight() {
        Minecraft mc = Minecraft.getInstance();
        return mc.options != null && mc.options.mainHand().get() == HumanoidArm.LEFT;
    }

    private static float defaultYaw(boolean phoneRight) {
        return phoneRight ? -18.0f : 18.0f;
    }

    private static float normalizeAngle(float degrees) {
        return ((degrees % 360.0f) + 540.0f) % 360.0f - 180.0f;
    }

    private static boolean isInsideScreen(float mx, float my) {
        return mx >= 0.0f && mx <= PhoneScreenCanvas.WIDTH && my >= 0.0f && my <= PhoneScreenCanvas.HEIGHT;
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - Mth.clamp(t, 0.0f, 1.0f);
        return 1.0f - inv * inv * inv;
    }

    private static String deleteLastCodePoint(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        int end = s.length();
        int prev = Character.offsetByCodePoints(s, end, -1);
        return s.substring(0, prev);
    }

    private List<PhoneApp> getFilteredGridApps() {
        if (jiggleMode && jiggleHomeApps != null) {
            return jiggleHomeApps;
        }
        List<PhoneApp> ordered = StrenthphoneClient.config().resolveHomeApps();
        String q = searchQuery.trim().toLowerCase(Locale.ENGLISH);
        if (q.isEmpty()) {
            return ordered;
        }
        List<PhoneApp> list = new ArrayList<>();
        for (PhoneApp app : ordered) {
            if (app.label().toLowerCase(Locale.ENGLISH).contains(q)) {
                list.add(app);
            }
        }
        return list;
    }

    private List<PhoneApp> getDockApps() {
        if (jiggleMode && jiggleDockApps != null) {
            return jiggleDockApps;
        }
        return StrenthphoneClient.config().resolveDockApps();
    }
}
