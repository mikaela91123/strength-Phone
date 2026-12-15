package com.strenthphone.phone;

import com.strenthphone.StrenthphoneClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class CameraAppState {
    public static final float[] ZOOM_LEVELS = new float[] {0.75f, 1.0f, 1.85f};
    public static final String[] ZOOM_LABELS = new String[] {"0.5x", "1x", "2x"};

    private static final int PREVIEW_W = 320;
    private static final int PREVIEW_H = 310;
    private static final int CALL_W = 272;
    private static final int CALL_H = 468;
    private static final int RECORD_W = 480;
    private static final int RECORD_H = 464;
    private static final int MAX_RECORD_MS = 60_000;

    public static volatile boolean selfiePassActive = false;
    public static volatile boolean tripodPassActive = false;
    private static volatile boolean poseSelfieArmActive = false;

    private volatile boolean tripodPlaced = false;
    private volatile double tripodX = 0.0;
    private volatile double tripodY = 0.0;
    private volatile double tripodZ = 0.0;
    private volatile float tripodYaw = 0.0f;
    private volatile float tripodPitch = 0.0f;
    private volatile float tripodModelYaw = 0.0f;
    private volatile boolean tripodFrontFacing = true;
    private volatile boolean tripodForFaceTime = false;
    private volatile boolean tripodPreviewOpen = false;
    private volatile String tripodWorldKey = "";

    public boolean flashOn = false;
    public boolean gridOn = true;
    public boolean timer3s = false;
    public int zoomIndex = 1;
    public boolean selfieMode = false;
    public boolean videoMode = false;
    public boolean reachSliderOpen = false;
    public boolean draggingReachSlider = false;

    public float shutterFlashAlpha = 0.0f;
    public float shutterPressAnim = 0.0f;
    private long countdownEndMillis = 0L;

    private volatile boolean feedActive = false;
    private volatile boolean previewNeeded = false;
    private volatile boolean useSelfieFeed = false;
    private volatile boolean pendingFullPhoto = false;
    private volatile boolean recordingVideo = false;
    private volatile long recordingStartMillis = 0L;
    private volatile long lastRecordCaptureNanos = 0L;
    private volatile PhotoLibraryStore.ActiveVideoRecorder activeRecorder = null;

    private final BufferedImage previewBufA = new BufferedImage(PREVIEW_W, PREVIEW_H, BufferedImage.TYPE_INT_ARGB);
    private final BufferedImage previewBufB = new BufferedImage(PREVIEW_W, PREVIEW_H, BufferedImage.TYPE_INT_ARGB);
    private final int[] previewPxA = ((DataBufferInt) previewBufA.getRaster().getDataBuffer()).getData();
    private final int[] previewPxB = ((DataBufferInt) previewBufB.getRaster().getDataBuffer()).getData();
    private boolean writePreviewB = false;

    private final BufferedImage callBufA = new BufferedImage(CALL_W, CALL_H, BufferedImage.TYPE_INT_RGB);
    private final BufferedImage callBufB = new BufferedImage(CALL_W, CALL_H, BufferedImage.TYPE_INT_RGB);
    private final int[] callPxA = ((DataBufferInt) callBufA.getRaster().getDataBuffer()).getData();
    private final int[] callPxB = ((DataBufferInt) callBufB.getRaster().getDataBuffer()).getData();
    private boolean writeCallB = false;

    private final int[] recordPx = new int[RECORD_W * RECORD_H];

    private volatile BufferedImage previewFrame = null;
    private volatile BufferedImage callFrame = null;
    private final AtomicInteger previewVersion = new AtomicInteger(0);
    private final AtomicInteger callVersion = new AtomicInteger(0);
    private final AtomicBoolean previewInFlight = new AtomicBoolean(false);
    private final AtomicBoolean photoInFlight = new AtomicBoolean(false);
    private final ExecutorService cameraWorker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "strenthphone-camera");
        t.setDaemon(true);
        return t;
    });
    private long lastPreviewNanos = 0L;
    private float smoothedFrameDt = 0.008f;

    public static boolean shouldPoseSelfieArm() {
        return selfiePassActive;
    }

    public BufferedImage previewFrame() {
        return previewFrame;
    }

    public BufferedImage callFrame() {
        return callFrame;
    }

    public int previewVersion() {
        return previewVersion.get();
    }

    public int callVersion() {
        return callVersion.get();
    }

    public boolean isRecordingVideo() {
        return recordingVideo;
    }

    public boolean isTripodPlaced() {
        return tripodPlaced;
    }

    public double tripodX() {
        return tripodX;
    }

    public double tripodY() {
        return tripodY;
    }

    public double tripodZ() {
        return tripodZ;
    }

    public float tripodYaw() {
        return tripodYaw;
    }

    public float tripodPitch() {
        return tripodPitch;
    }

    public float tripodModelYaw() {
        return tripodModelYaw;
    }

    public boolean isTripodFrontFacing() {
        return tripodFrontFacing;
    }

    public boolean isTripodForFaceTime() {
        return tripodForFaceTime;
    }

    public boolean isTripodPreviewOpen() {
        return tripodPreviewOpen;
    }

    public void toggleTripodPreview(MinecraftClient mc) {
        if (!tripodPlaced) {
            return;
        }
        tripodPreviewOpen = !tripodPreviewOpen;
        if (StrenthphoneClient.config() != null) {
            StrenthphoneClient.config().setTripodPreview(tripodPreviewOpen);
        }
        if (mc != null && mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.55f, tripodPreviewOpen ? 1.45f : 1.05f);
        }
    }

    public boolean placeTripod(MinecraftClient mc, boolean forFaceTime) {
        if (mc == null || mc.player == null || mc.world == null) {
            return false;
        }
        Vec3d eye = mc.player.getEyePos();
        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        float pYaw = mc.player.getYaw();
        float pPitch = mc.player.getPitch();

        double tx;
        double ty;
        double tz;

        HitResult hr = mc.crosshairTarget;
        if (hr instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK
                && bhr.getPos().squaredDistanceTo(eye) <= 4.8 * 4.8) {
            Vec3d hp = bhr.getPos();
            if (bhr.getSide() == Direction.UP) {
                tx = hp.x;
                ty = hp.y;
                tz = hp.z;
            } else {
                double ox = hp.x + bhr.getSide().getOffsetX() * 0.28;
                double oz = hp.z + bhr.getSide().getOffsetZ() * 0.28;
                BlockHitResult down = mc.world.raycast(new RaycastContext(
                        new Vec3d(ox, hp.y + 0.35, oz),
                        new Vec3d(ox, hp.y - 3.0, oz),
                        RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE,
                        mc.player
                ));
                tx = ox;
                ty = down.getType() == HitResult.Type.BLOCK ? down.getPos().y : py;
                tz = oz;
            }
        } else {
            double rad = Math.toRadians(pYaw);
            double fx = -Math.sin(rad);
            double fz = Math.cos(rad);
            double gx = px + fx * 1.15;
            double gz = pz + fz * 1.15;
            BlockHitResult down = mc.world.raycast(new RaycastContext(
                    new Vec3d(gx, py + 0.9, gz),
                    new Vec3d(gx, py - 2.5, gz),
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    mc.player
            ));
            tx = gx;
            ty = down.getType() == HitResult.Type.BLOCK ? down.getPos().y : py;
            tz = gz;
        }

        boolean front = forFaceTime ? StrenthphoneClient.faceTimeAppState().frontCamera : this.selfieMode;
        this.tripodX = tx;
        this.tripodY = ty;
        this.tripodZ = tz;
        this.tripodFrontFacing = front;
        this.tripodForFaceTime = forFaceTime;

        if (front) {
            double dx = eye.x - tx;
            double dy = (eye.y - 0.15) - (ty + 0.36);
            double dz = eye.z - tz;
            double horiz = Math.sqrt(dx * dx + dz * dz);
            this.tripodYaw = horiz > 0.05 ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : (pYaw + 180.0f);
            this.tripodPitch = horiz > 0.05
                    ? MathHelper.clamp((float) Math.toDegrees(-Math.atan2(dy, horiz)), -38.0f, 30.0f)
                    : 0.0f;
            this.tripodModelYaw = this.tripodYaw;
        } else {
            this.tripodYaw = pYaw;
            this.tripodPitch = MathHelper.clamp(pPitch, -38.0f, 30.0f);
            this.tripodModelYaw = pYaw + 180.0f;
        }

        this.tripodWorldKey = mc.world.getRegistryKey().getValue().toString();
        this.tripodPreviewOpen = StrenthphoneClient.config() != null && StrenthphoneClient.config().isTripodPreview();
        this.tripodPlaced = true;
        this.reachSliderOpen = false;
        this.draggingReachSlider = false;
        this.lastPreviewNanos = 0L;
        mc.player.playSound(SoundEvents.BLOCK_STONE_PLACE, 0.7f, 1.35f);
        return true;
    }

    public void pickUpTripod(MinecraftClient mc, boolean keepRecording) {
        if (!tripodPlaced) {
            return;
        }
        tripodPlaced = false;
        tripodForFaceTime = false;
        lastPreviewNanos = 0L;
        if (!keepRecording) {
            stopVideoRecording(mc);
            countdownEndMillis = 0L;
        }
        if (mc != null && mc.player != null) {
            mc.player.playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.65f, 1.2f);
        }
    }

    public void tickTripod(MinecraftClient mc) {
        if (!tripodPlaced) {
            return;
        }
        if (mc == null || mc.world == null || mc.player == null) {
            pickUpTripod(mc, false);
            return;
        }
        String wk = mc.world.getRegistryKey().getValue().toString();
        if (!wk.equals(tripodWorldKey)) {
            pickUpTripod(mc, false);
            return;
        }
        double dx = mc.player.getX() - tripodX;
        double dy = mc.player.getY() - tripodY;
        double dz = mc.player.getZ() - tripodZ;
        if (dx * dx + dy * dy + dz * dz > 44.0 * 44.0) {
            pickUpTripod(mc, false);
            return;
        }
        if (tripodForFaceTime && !callCameraActive()) {
            pickUpTripod(mc, false);
            return;
        }
        update(mc, 0.05f, !tripodForFaceTime, tripodForFaceTime, tripodFrontFacing);
    }

    public int recordingElapsedSeconds() {
        if (!recordingVideo || recordingStartMillis <= 0L) {
            return 0;
        }
        return (int) Math.max(0L, (System.currentTimeMillis() - recordingStartMillis) / 1000L);
    }

    public int countdownSecondsLeft() {
        if (countdownEndMillis <= 0L) {
            return 0;
        }
        long rem = countdownEndMillis - System.currentTimeMillis();
        if (rem <= 0L) {
            return 0;
        }
        return (int) Math.ceil(rem / 1000.0);
    }

    public boolean isCountingDown() {
        return countdownEndMillis > 0L;
    }

    public void setSelfieMode(MinecraftClient mc, boolean selfie) {
        if (this.selfieMode != selfie) {
            this.selfieMode = selfie;
            this.lastPreviewNanos = 0L;
        }
    }

    public void setVideoMode(boolean video) {
        if (!recordingVideo && !isCountingDown()) {
            this.videoMode = video;
        }
    }

    public void onScreenClosed() {
        if (tripodPlaced) {
            reachSliderOpen = false;
            draggingReachSlider = false;
            return;
        }
        stopVideoRecording(null);
        feedActive = false;
        poseSelfieArmActive = false;
        countdownEndMillis = 0L;
        pendingFullPhoto = false;
        reachSliderOpen = false;
        draggingReachSlider = false;
    }

    public void triggerShutter(MinecraftClient mc) {
        if (videoMode) {
            toggleVideoRecording(mc);
            return;
        }
        if (isCountingDown() || photoInFlight.get()) {
            return;
        }
        shutterPressAnim = 1.0f;
        if (timer3s) {
            countdownEndMillis = System.currentTimeMillis() + 3000L;
            if (mc.player != null) {
                mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.7f, 1.5f);
            }
        } else {
            beginCleanPhotoCapture(mc);
        }
    }

    public void toggleVideoRecording(MinecraftClient mc) {
        if (recordingVideo) {
            stopVideoRecording(mc);
            return;
        }
        PhotoLibraryStore.ActiveVideoRecorder rec = StrenthphoneClient.photos().startVideoRecording();
        this.activeRecorder = rec;
        this.recordingStartMillis = System.currentTimeMillis();
        this.lastRecordCaptureNanos = 0L;
        this.recordingVideo = true;
        this.shutterPressAnim = 1.0f;
        if (mc != null && mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.7f, 1.65f);
        }
    }

    public void stopVideoRecording(MinecraftClient mc) {
        if (!recordingVideo) {
            return;
        }
        recordingVideo = false;
        PhotoLibraryStore.ActiveVideoRecorder rec = this.activeRecorder;
        this.activeRecorder = null;
        if (rec != null) {
            rec.finish();
        }
        if (mc != null && mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.7f, 1.15f);
        }
    }

    private void beginCleanPhotoCapture(MinecraftClient mc) {
        if (!photoInFlight.compareAndSet(false, true)) {
            return;
        }
        pendingFullPhoto = true;
        shutterFlashAlpha = flashOn ? 1.0f : 0.72f;
        if (mc.player != null) {
            mc.player.playSound(SoundEvents.BLOCK_DISPENSER_DISPENSE, 0.75f, 1.85f);
        }
    }

    public boolean update(MinecraftClient mc, float dt, boolean cameraOpen, boolean faceTimeLiveCam, boolean faceTimeFront) {
        smoothedFrameDt = smoothedFrameDt * 0.88f + dt * 0.12f;

        if (recordingVideo && (!cameraOpen || System.currentTimeMillis() - recordingStartMillis >= MAX_RECORD_MS)) {
            stopVideoRecording(mc);
        }

        boolean animating = recordingVideo;
        if (shutterFlashAlpha > 0.0f) {
            shutterFlashAlpha = Math.max(0.0f, shutterFlashAlpha - dt * 3.8f);
            animating = true;
        }
        if (shutterPressAnim > 0.0f) {
            shutterPressAnim = Math.max(0.0f, shutterPressAnim - dt * 6.5f);
            animating = true;
        }

        boolean callCam = callCameraActive();
        previewNeeded = cameraOpen || faceTimeLiveCam || tripodPreviewOpen;
        feedActive = cameraOpen || faceTimeLiveCam || callCam;
        if (!feedActive) {
            previewNeeded = false;
            poseSelfieArmActive = false;
            countdownEndMillis = 0L;
            return animating;
        }

        useSelfieFeed = cameraOpen ? selfieMode : (callCam ? StrenthphoneClient.faceTimeAppState().frontCamera : faceTimeFront);
        poseSelfieArmActive = useSelfieFeed;

        if (!videoMode && cameraOpen && countdownEndMillis > 0L) {
            animating = true;
            if (System.currentTimeMillis() >= countdownEndMillis) {
                countdownEndMillis = 0L;
                beginCleanPhotoCapture(mc);
            }
        }
        return animating;
    }

    private long captureIntervalNanos() {
        int quality = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getCameraQuality() : 1;
        if (quality == 0) {
            if (recordingVideo) {
                return smoothedFrameDt > 0.028f ? 110_000_000L : 84_000_000L;
            }
            if (callCameraActive()) {
                return smoothedFrameDt > 0.028f ? 145_000_000L : 100_000_000L;
            }
            return smoothedFrameDt > 0.028f ? 125_000_000L : 84_000_000L;
        }
        if (quality == 2) {
            if (recordingVideo) {
                return 58_000_000L;
            }
            if (callCameraActive()) {
                return smoothedFrameDt > 0.025f ? 70_000_000L : 52_000_000L;
            }
            if (smoothedFrameDt > 0.024f) {
                return 66_000_000L;
            }
            return 42_000_000L;
        }
        if (recordingVideo) {
            return smoothedFrameDt > 0.030f ? 96_000_000L : 64_000_000L;
        }
        if (callCameraActive()) {
            if (smoothedFrameDt > 0.033f) {
                return 150_000_000L;
            }
            return smoothedFrameDt > 0.022f ? 110_000_000L : 68_000_000L;
        }
        if (smoothedFrameDt > 0.033f) {
            return 135_000_000L;
        }
        if (smoothedFrameDt > 0.022f) {
            return 94_000_000L;
        }
        return 56_000_000L;
    }

    private boolean callCameraActive() {
        FaceTimeAppState call = StrenthphoneClient.faceTimeAppState();
        return call != null && call.callPhase == FaceTimeAppState.CallPhase.CONNECTED && call.cameraOn;
    }

    public boolean needsTripodPassNow() {
        if (!tripodPlaced) {
            return false;
        }
        if (pendingFullPhoto) {
            return true;
        }
        long now = System.nanoTime();
        return !previewInFlight.get() && (now - lastPreviewNanos >= captureIntervalNanos());
    }

    public boolean needsSelfiePassNow() {
        if (tripodPlaced) {
            return false;
        }
        if (callCameraActive() ? !StrenthphoneClient.faceTimeAppState().frontCamera : !feedActive || !useSelfieFeed) {
            return false;
        }
        if (pendingFullPhoto) {
            return true;
        }
        long now = System.nanoTime();
        return !previewInFlight.get() && (now - lastPreviewNanos >= captureIntervalNanos());
    }

    public boolean needsWorldCaptureNow() {
        if (tripodPlaced) {
            return false;
        }
        if (callCameraActive() ? StrenthphoneClient.faceTimeAppState().frontCamera : !feedActive || useSelfieFeed) {
            return false;
        }
        if (pendingFullPhoto) {
            return true;
        }
        long now = System.nanoTime();
        return !previewInFlight.get() && (now - lastPreviewNanos >= captureIntervalNanos());
    }

    public void onCleanWorldRendered(MinecraftClient mc, boolean isSelfiePass) {
        Framebuffer fb = mc.getFramebuffer();
        if (fb == null || fb.textureWidth <= 0 || fb.textureHeight <= 0) {
            if (pendingFullPhoto) {
                pendingFullPhoto = false;
                photoInFlight.set(false);
            }
            return;
        }

        float zoom = ZOOM_LEVELS[zoomIndex];
        boolean mirror = isSelfiePass;

        if (pendingFullPhoto) {
            pendingFullPhoto = false;
            try {
                ScreenshotRecorder.takeScreenshot(fb, 1, nativeImage -> cameraWorker.execute(() -> {
                    try (NativeImage img = nativeImage) {
                        BufferedImage photo = new BufferedImage(960, 960, BufferedImage.TYPE_INT_ARGB);
                        int[] dst = ((DataBufferInt) photo.getRaster().getDataBuffer()).getData();
                        copyCroppedBilinear(img, dst, 960, 960, zoom, mirror, true);
                        StrenthphoneClient.photos().savePhotoAsync(photo);
                    } catch (Exception ignored) {
                    } finally {
                        photoInFlight.set(false);
                    }
                }));
            } catch (Exception ignored) {
                photoInFlight.set(false);
            }
            return;
        }

        if (!previewInFlight.compareAndSet(false, true)) {
            return;
        }
        lastPreviewNanos = System.nanoTime();
        int quality = StrenthphoneClient.config() != null ? StrenthphoneClient.config().getCameraQuality() : 1;
        boolean captureCall = callCameraActive();
        boolean captureRec = recordingVideo;
        boolean capturePreview = previewNeeded || !captureCall;
        boolean fastSample = quality == 0 || (quality == 1 && smoothedFrameDt > 0.028f);
        int targetMinH = captureRec ? (quality == 0 ? 240 : RECORD_H) : (quality == 2 ? (captureCall ? CALL_H : PREVIEW_H) : 240);
        int downscale = pickSafeDownscale(fb.textureWidth, fb.textureHeight, targetMinH, quality);
        boolean usePrevB = writePreviewB;
        if (capturePreview) {
            writePreviewB = !writePreviewB;
        }
        BufferedImage targetPrevBuf = usePrevB ? previewBufB : previewBufA;
        int[] targetPrevPx = usePrevB ? previewPxB : previewPxA;

        boolean useCallB = writeCallB;
        if (captureCall) {
            writeCallB = !writeCallB;
        }
        BufferedImage targetCallBuf = useCallB ? callBufB : callBufA;
        int[] targetCallPx = useCallB ? callPxB : callPxA;
        long recordInterval = quality == 0 ? 84_000_000L : (quality == 1 ? 64_000_000L : 58_000_000L);

        try {
            ScreenshotRecorder.takeScreenshot(fb, downscale, nativeImage -> cameraWorker.execute(() -> {
                try (NativeImage img = nativeImage) {
                    if (capturePreview) {
                        if (fastSample) {
                            copyCroppedNearest(img, targetPrevPx, PREVIEW_W, PREVIEW_H, zoom, mirror, true);
                        } else {
                            copyCroppedBilinear(img, targetPrevPx, PREVIEW_W, PREVIEW_H, zoom, mirror, true);
                        }
                        previewFrame = targetPrevBuf;
                        previewVersion.incrementAndGet();
                    }

                    if (captureCall) {
                        if (fastSample) {
                            copyCroppedNearest(img, targetCallPx, CALL_W, CALL_H, 1.0f, mirror, false);
                        } else {
                            copyCroppedBilinear(img, targetCallPx, CALL_W, CALL_H, 1.0f, mirror, false);
                        }
                        callFrame = targetCallBuf;
                        callVersion.incrementAndGet();
                    }

                    if (captureRec && activeRecorder != null) {
                        long now = System.nanoTime();
                        if (lastRecordCaptureNanos == 0L || now - lastRecordCaptureNanos >= recordInterval) {
                            lastRecordCaptureNanos = now;
                            if (fastSample) {
                                copyCroppedNearest(img, recordPx, RECORD_W, RECORD_H, zoom, mirror, false);
                            } else {
                                copyCroppedBilinear(img, recordPx, RECORD_W, RECORD_H, zoom, mirror, false);
                            }
                            int elapsedMs = (int) Math.max(0L, System.currentTimeMillis() - recordingStartMillis);
                            activeRecorder.offerFrame(elapsedMs, RECORD_W, RECORD_H, recordPx);
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    previewInFlight.set(false);
                }
            }));
        } catch (Exception ignored) {
            previewInFlight.set(false);
        }
    }

    private static int pickSafeDownscale(int width, int height, int neededHeight, int quality) {
        int minH4 = quality == 0 ? 160 : (quality == 1 ? 240 : neededHeight);
        if (width % 4 == 0 && height % 4 == 0 && (height / 4) >= minH4) {
            return 4;
        }
        int minH2 = quality == 0 ? 180 : 240;
        if (width % 2 == 0 && height % 2 == 0 && (height / 2) >= minH2) {
            return 2;
        }
        return 1;
    }

    private static void copyCroppedNearest(
            NativeImage src,
            int[] dst,
            int outW,
            int outH,
            float zoom,
            boolean mirrorHorizontal,
            boolean withAlpha
    ) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        float targetAspect = (float) outW / (float) outH;
        float cropH = Math.min(sh, sh / Math.max(0.75f, zoom));
        float cropW = cropH * targetAspect;
        if (cropW > sw) {
            cropW = sw;
            cropH = cropW / targetAspect;
        }
        float sx0 = Math.max(0.0f, Math.min(sw - cropW, (sw - cropW) * 0.5f));
        float sy0 = Math.max(0.0f, Math.min(sh - cropH, (sh - cropH) * 0.5f));
        float scaleX = cropW / outW;
        float scaleY = cropH / outH;
        int maxX = sw - 1;
        int maxY = sh - 1;
        int alphaMask = withAlpha ? 0xFF000000 : 0;

        int[] xLut = new int[outW];
        for (int x = 0; x < outW; x++) {
            float fx = sx0 + (mirrorHorizontal ? (outW - 1 - x) : x) * scaleX;
            xLut[x] = Math.min(maxX, Math.max(0, (int) fx));
        }

        for (int y = 0; y < outH; y++) {
            int sy = Math.min(maxY, Math.max(0, (int) (sy0 + y * scaleY)));
            int row = y * outW;
            for (int x = 0; x < outW; x++) {
                dst[row + x] = alphaMask | (src.getColorArgb(xLut[x], sy) & 0x00FFFFFF);
            }
        }
    }

    private static void copyCroppedBilinear(
            NativeImage src,
            int[] dst,
            int outW,
            int outH,
            float zoom,
            boolean mirrorHorizontal,
            boolean withAlpha
    ) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        float targetAspect = (float) outW / (float) outH;
        float cropH = Math.min(sh, sh / Math.max(0.75f, zoom));
        float cropW = cropH * targetAspect;
        if (cropW > sw) {
            cropW = sw;
            cropH = cropW / targetAspect;
        }

        float sx0 = Math.max(0.0f, Math.min(sw - cropW, (sw - cropW) * 0.5f));
        float sy0 = Math.max(0.0f, Math.min(sh - cropH, (sh - cropH) * 0.5f));

        float scaleX = cropW / outW;
        float scaleY = cropH / outH;
        int maxX = sw - 1;
        int maxY = sh - 1;
        int alphaMask = withAlpha ? 0xFF000000 : 0;

        int[] x0Lut = new int[outW];
        int[] x1Lut = new int[outW];
        int[] wxLut = new int[outW];
        for (int x = 0; x < outW; x++) {
            float fx = sx0 + (mirrorHorizontal ? (outW - 1 - x) : x) * scaleX;
            int x0 = Math.min(maxX, Math.max(0, (int) fx));
            x0Lut[x] = x0;
            x1Lut[x] = Math.min(maxX, x0 + 1);
            wxLut[x] = Math.round((fx - x0) * 256.0f);
        }

        for (int y = 0; y < outH; y++) {
            float fy = sy0 + y * scaleY;
            int y0 = Math.min(maxY, Math.max(0, (int) fy));
            int y1 = Math.min(maxY, y0 + 1);
            int wy = Math.round((fy - y0) * 256.0f);
            int iwy = 256 - wy;
            int row = y * outW;

            for (int x = 0; x < outW; x++) {
                int x0 = x0Lut[x];
                int x1 = x1Lut[x];
                int wx = wxLut[x];
                int iwx = 256 - wx;

                int c00 = src.getColorArgb(x0, y0);
                int c10 = src.getColorArgb(x1, y0);
                int c01 = src.getColorArgb(x0, y1);
                int c11 = src.getColorArgb(x1, y1);

                int r = ((((c00 >> 16) & 0xFF) * iwx + ((c10 >> 16) & 0xFF) * wx) * iwy
                        + (((c01 >> 16) & 0xFF) * iwx + ((c11 >> 16) & 0xFF) * wx) * wy) >>> 16;
                int g = ((((c00 >> 8) & 0xFF) * iwx + ((c10 >> 8) & 0xFF) * wx) * iwy
                        + (((c01 >> 8) & 0xFF) * iwx + ((c11 >> 8) & 0xFF) * wx) * wy) >>> 16;
                int b = (((c00 & 0xFF) * iwx + (c10 & 0xFF) * wx) * iwy
                        + ((c01 & 0xFF) * iwx + (c11 & 0xFF) * wx) * wy) >>> 16;

                dst[row + x] = alphaMask | (r << 16) | (g << 8) | b;
            }
        }
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + (flashOn ? 1 : 0);
        h = 31 * h + (gridOn ? 1 : 0);
        h = 31 * h + (timer3s ? 1 : 0);
        h = 31 * h + zoomIndex;
        h = 31 * h + (selfieMode ? 1 : 0);
        h = 31 * h + (videoMode ? 1 : 0);
        h = 31 * h + (reachSliderOpen ? 1 : 0);
        h = 31 * h + (draggingReachSlider ? 1 : 0);
        h = 31 * h + (StrenthphoneClient.config() != null ? Math.round(StrenthphoneClient.config().getSelfieDistance() * 100.0f) : 100);
        h = 31 * h + (StrenthphoneClient.config() != null && StrenthphoneClient.config().isTripodPreview() ? 1 : 0);
        h = 31 * h + (recordingVideo ? 1 : 0);
        if (recordingVideo) {
            h = 31 * h + recordingElapsedSeconds();
        }
        h = 31 * h + countdownSecondsLeft();
        h = 31 * h + Math.round(shutterFlashAlpha * 100.0f);
        h = 31 * h + Math.round(shutterPressAnim * 100.0f);
        h = 31 * h + previewVersion.get();
        return h;
    }
}
