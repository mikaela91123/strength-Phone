package com.strenthphone.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.strenthphone.StrenthphoneClient;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public final class SubwaySurfersState {
    public static final String CHASER_USERNAME = "judelow";
    public static final float LANE_SPACING = 2.55f;
    public static final float TRAIN_HEIGHT = 2.45f;
    public static final float GRAVITY = 40.5f;
    public static final float NORMAL_JUMP_VEL = 11.9f;
    public static final float SNEAKERS_JUMP_VEL = 16.8f;
    public static final float TRAIN_TOP_SNAP_MARGIN = 0.22f;
    public static final float JETPACK_FLY_HEIGHT = 6.4f;
    public static final float HORIZON_Z = 122.0f;
    public static final float INTRO_DURATION = 2.65f;
    public static final float SAVE_ME_DURATION = 8.0f;
    public static final float DEATH_INPUT_LOCK_DURATION = 0.75f;

    public enum Phase {
        TITLE,
        INTRO,
        PLAYING,
        PAUSED,
        SAVE_ME,
        GAME_OVER
    }

    public enum ObstacleKind {
        TRAIN_STATIC,
        TRAIN_MOVING,
        TRAIN_RAMP,
        BARRIER_LOW,
        BARRIER_HIGH
    }

    public enum PowerUpKind {
        MAGNET,
        SNEAKERS,
        HOVERBOARD,
        JETPACK,
        MULTIPLIER
    }

    public static final class Obstacle {
        public final ObstacleKind kind;
        public final int lane;
        public float zStart;
        public float length;
        public final int colorVariant;
        public boolean hitUsed = false;

        public Obstacle(ObstacleKind kind, int lane, float zStart, float length, int colorVariant) {
            this.kind = kind;
            this.lane = lane;
            this.zStart = zStart;
            this.length = length;
            this.colorVariant = colorVariant;
        }

        public float zEnd() {
            return zStart + length;
        }
    }

    public static final class Coin {
        public float x;
        public float y;
        public float z;
        public boolean collected = false;

        public Coin(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public static final class PowerUp {
        public final PowerUpKind kind;
        public final int lane;
        public float y;
        public float z;
        public boolean collected = false;

        public PowerUp(PowerUpKind kind, int lane, float y, float z) {
            this.kind = kind;
            this.lane = lane;
            this.y = y;
            this.z = z;
        }
    }

    private static final class AccountStats {
        int highScore = 0;
        int totalCoins = 0;
        int missionSet = 1;
        int baseMultiplier = 1;
        int mCoins = 0;
        int mJumps = 0;
        int mPowerups = 0;
    }

    private static final class SavedStore {
        int schemaVersion = 2;
        Map<String, AccountStats> accounts = new LinkedHashMap<>();
        Integer highScore;
        Integer totalCoins;
        Integer missionSet;
        Integer baseMultiplier;
        Integer mCoins;
        Integer mJumps;
        Integer mPowerups;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path resolveSavePath() {
        try {
            FabricLoader loader = FabricLoader.getInstance();
            if (loader != null) {
                return loader.getConfigDir().resolve("strenthphone_subway.json");
            }
        } catch (Throwable ignored) {
        }
        return Path.of(System.getProperty("strenthphone.subway.save", "strenthphone_subway.json"));
    }

    public Phase phase = Phase.TITLE;
    public boolean missionsOpen = false;
    public String runnerUsername = "Steve";
    public String chaserUsername = CHASER_USERNAME;

    public float titleTime = 0.0f;
    public float introTime = 0.0f;

    public float curveX = -0.00045f;
    public float curveY = -0.00055f;
    private float targetCurveX = -0.00045f;
    private float targetCurveY = -0.00055f;
    private float curveSwitchDist = 140.0f;

    public int targetLane = 0;
    private int prevLane = 0;
    public float laneX = 0.0f;
    public float laneTilt = 0.0f;
    public float playerY = 0.0f;
    public float playerVy = 0.0f;
    public float supportY = 0.0f;
    public boolean grounded = true;
    public float coyoteTimer = 0.0f;
    public float jumpBufferTimer = 0.0f;
    public float rollTimer = 0.0f;
    public float runCycle = 0.0f;

    public float speed = 18.0f;
    public float distance = 0.0f;
    private float scoreAccum = 0.0f;
    public int score = 0;
    public int runCoins = 0;
    public int highScore = 0;
    public int totalCoins = 0;
    public boolean newBest = false;

    public int missionSet = 1;
    public int baseMultiplier = 1;
    public int mCoins = 0;
    public int mJumps = 0;
    public int mPowerups = 0;

    public float chaserDist = 3.40f;
    public float chaserLaneX = 0.0f;
    public float chaserY = 0.0f;
    public float stumbleTimer = 0.0f;
    public float shakeTimer = 0.0f;
    public float invulnTimer = 0.0f;

    public float hoverboardTimer = 0.0f;
    public float hoverboardCooldown = 0.0f;
    public float magnetTimer = 0.0f;
    public float sneakersTimer = 0.0f;
    public float jetpackTimer = 0.0f;
    public float doubleMultTimer = 0.0f;
    public float slowMoTimer = 0.0f;

    public float saveMeTimer = 0.0f;
    public int saveMeCost = 100;
    public int savesUsedThisRun = 0;
    public float deathInputLockTimer = 0.0f;
    public float saveDenyTimer = 0.0f;

    public String bannerText = "";
    public float bannerTimer = 0.0f;

    public final List<Obstacle> obstacles = new ArrayList<>();
    public final List<Coin> coins = new ArrayList<>();
    public final List<PowerUp> powerUps = new ArrayList<>();

    private float nextSpawnZ = 42.0f;
    private float nextSkyCoinZ = 24.0f;
    private int lastSafeLane = 0;
    private long lastSpaceTapMs = 0L;
    private final Random rng = new Random();
    private int version = 1;
    private String loadedAccountKey = "";
    private boolean runCoinsBanked = false;
    private boolean introWhistlePlayed = false;

    public SubwaySurfersState() {
    }

    public int availableCoins() {
        return Math.max(0, totalCoins) + Math.max(0, runCoins);
    }

    public boolean canAffordSaveMe() {
        return savesUsedThisRun < 3 && availableCoins() >= saveMeCost;
    }

    public boolean isDeathInputLocked() {
        return deathInputLockTimer > 0.0f;
    }

    public int goalCoins() {
        return 40 * Math.max(1, missionSet);
    }

    public int goalJumps() {
        return 12 + 4 * Math.max(1, missionSet);
    }

    public int goalPowerups() {
        return 1 + Math.max(1, missionSet);
    }

    public int effectiveMultiplier() {
        int base = Math.max(1, Math.min(30, baseMultiplier));
        return doubleMultTimer > 0.0f ? base * 2 : base;
    }

    public void prepareForOpen(String localUsername) {
        loadAccountStats(localUsername, true);
        this.chaserUsername = CHASER_USERNAME;
        this.missionsOpen = false;
        preloadSkins();
        version++;
    }

    private void preloadSkins() {
        PlayerAvatarCache cache = StrenthphoneClient.avatars();
        if (cache != null) {
            cache.getFullSkin(runnerUsername);
            cache.getSmallAvatar(runnerUsername);
            cache.getFullSkin(CHASER_USERNAME);
            cache.getSmallAvatar(CHASER_USERNAME);
            cache.getLargeAvatar(CHASER_USERNAME);
        }
    }

    public void restartFromGameOver(String localUsername) {
        if (phase != Phase.GAME_OVER || deathInputLockTimer > 0.0f) {
            return;
        }
        startRun(localUsername);
    }

    public void startRun(String localUsername) {
        loadAccountStats(localUsername, false);
        this.chaserUsername = CHASER_USERNAME;
        this.missionsOpen = false;
        preloadSkins();
        this.phase = Phase.INTRO;
        this.introWhistlePlayed = false;
        this.introTime = 0.0f;
        this.targetLane = 0;
        this.prevLane = 0;
        this.lastSafeLane = 0;
        this.laneX = -0.65f;
        this.laneTilt = 0.0f;
        this.playerY = 0.0f;
        this.playerVy = 0.0f;
        this.supportY = 0.0f;
        this.grounded = true;
        this.coyoteTimer = 0.0f;
        this.jumpBufferTimer = 0.0f;
        this.rollTimer = 0.0f;
        this.runCycle = 0.0f;
        this.speed = 18.0f;
        this.distance = 0.0f;
        this.scoreAccum = 0.0f;
        this.score = 0;
        this.runCoins = 0;
        this.runCoinsBanked = false;
        this.newBest = false;
        this.chaserDist = 3.40f;
        this.chaserLaneX = 1.6f;
        this.chaserY = 0.0f;
        this.stumbleTimer = 0.0f;
        this.shakeTimer = 0.0f;
        this.invulnTimer = 0.0f;
        this.hoverboardTimer = 0.0f;
        this.hoverboardCooldown = 0.0f;
        this.magnetTimer = 0.0f;
        this.sneakersTimer = 0.0f;
        this.jetpackTimer = 0.0f;
        this.doubleMultTimer = 0.0f;
        this.slowMoTimer = 0.0f;
        this.saveMeTimer = 0.0f;
        this.saveMeCost = 100;
        this.savesUsedThisRun = 0;
        this.deathInputLockTimer = 0.0f;
        this.saveDenyTimer = 0.0f;
        this.curveX = -0.00045f;
        this.curveY = -0.00055f;
        this.targetCurveX = -0.00045f;
        this.targetCurveY = -0.00055f;
        this.curveSwitchDist = 140.0f;
        this.bannerText = "";
        this.bannerTimer = 0.0f;
        this.obstacles.clear();
        this.coins.clear();
        this.powerUps.clear();
        this.nextSpawnZ = 48.0f;
        this.nextSkyCoinZ = 24.0f;
        while (nextSpawnZ < HORIZON_Z) {
            spawnChunk();
        }
        version++;
    }

    public void togglePause() {
        if (phase == Phase.PLAYING) {
            phase = Phase.PAUSED;
            version++;
        } else if (phase == Phase.PAUSED) {
            phase = Phase.PLAYING;
            version++;
        }
    }

    public void moveLane(int delta) {
        if (phase != Phase.PLAYING) {
            return;
        }
        int next = Math.max(-1, Math.min(1, targetLane + delta));
        if (next == targetLane) {
            return;
        }
        if (jetpackTimer <= 0.0f && isBlockedBySideTrain(next)) {
            triggerStumble();
            laneX += delta * 0.42f;
            laneTilt = delta * 0.9f;
            return;
        }
        if (jetpackTimer <= 0.0f && grounded && playerY >= TRAIN_HEIGHT - 0.25f) {
            playerVy = Math.max(playerVy, 3.0f);
            grounded = false;
        }
        prevLane = targetLane;
        targetLane = next;
        laneTilt = delta;
    }

    public void jump() {
        if (phase != Phase.PLAYING || jetpackTimer > 0.0f) {
            return;
        }
        jumpBufferTimer = 0.14f;
    }

    public void onSpacePressed() {
        if (phase == Phase.TITLE) {
            if (!missionsOpen) {
                startRun(runnerUsername);
            }
            return;
        }
        if (phase == Phase.GAME_OVER) {
            restartFromGameOver(runnerUsername);
            return;
        }
        if (phase == Phase.SAVE_ME) {
            acceptSaveMe();
            return;
        }
        if (phase == Phase.INTRO) {
            finishIntroEarly();
            return;
        }
        if (phase != Phase.PLAYING) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastSpaceTapMs <= 280L) {
            activateHoverboard();
            lastSpaceTapMs = 0L;
        } else {
            lastSpaceTapMs = now;
            jump();
        }
    }

    private void finishIntroEarly() {
        this.phase = Phase.PLAYING;
        this.introTime = INTRO_DURATION;
        this.laneX = 0.0f;
        this.targetLane = 0;
        this.prevLane = 0;
        this.chaserLaneX = 0.0f;
        this.chaserDist = 3.40f;
        this.chaserY = 0.0f;
        this.bannerText = "RUN! @judelow heard SHARPLOW!";
        this.bannerTimer = 2.0f;
        version++;
    }

    public void rollOrFastFall() {
        if (phase != Phase.PLAYING || jetpackTimer > 0.0f) {
            return;
        }
        if (!grounded && playerY > 0.15f) {
            playerVy = -34.0f;
            rollTimer = 0.55f;
        } else {
            rollTimer = 0.65f;
        }
    }

    public void activateHoverboard() {
        if (phase != Phase.PLAYING || hoverboardTimer > 0.0f || hoverboardCooldown > 0.0f || jetpackTimer > 0.0f) {
            return;
        }
        hoverboardTimer = 12.0f;
        hoverboardCooldown = 18.0f;
        SubwaySoundEngine.playPowerUp();
        showBanner("Hoverboard Active!");
    }

    public void acceptSaveMe() {
        if (phase != Phase.SAVE_ME || deathInputLockTimer > 0.0f) {
            return;
        }
        if (!canAffordSaveMe()) {
            saveDenyTimer = 0.65f;
            SubwaySoundEngine.playHit();
            version++;
            return;
        }
        int remaining = saveMeCost;
        int fromRun = Math.min(runCoins, remaining);
        runCoins -= fromRun;
        remaining -= fromRun;
        totalCoins = Math.max(0, totalCoins - remaining);
        savesUsedThisRun++;
        obstacles.removeIf(o -> o.zStart < 28.0f && o.zEnd() > -4.0f);
        invulnTimer = 1.6f;
        stumbleTimer = 0.0f;
        rollTimer = 0.0f;
        slowMoTimer = 0.0f;
        jumpBufferTimer = 0.0f;
        saveDenyTimer = 0.0f;
        deathInputLockTimer = 0.0f;
        chaserDist = 3.2f;
        chaserY = 0.0f;
        playerY = 0.0f;
        playerVy = 0.0f;
        supportY = 0.0f;
        grounded = true;
        phase = Phase.PLAYING;
        saveStats();
        SubwaySoundEngine.playPowerUp();
        showBanner("SAVED! Keep running!");
        version++;
    }

    public void skipSaveMe() {
        if (phase != Phase.SAVE_ME || deathInputLockTimer > 0.0f) {
            return;
        }
        finalizeGameOver();
    }

    private void showBanner(String msg) {
        this.bannerText = msg;
        this.bannerTimer = 1.9f;
    }

    public boolean update(float dt) {
        float clampedDt = Math.min(0.05f, Math.max(0.0f, dt));
        if (phase == Phase.TITLE) {
            titleTime += clampedDt;
            return true;
        }
        if (phase == Phase.INTRO) {
            introTime += clampedDt;
            if (!introWhistlePlayed && introTime >= 0.62f) {
                introWhistlePlayed = true;
                SubwaySoundEngine.playWhistle();
            }
            if (introTime >= 1.28f) {
                float runT = Math.min(1.0f, (introTime - 1.28f) / (INTRO_DURATION - 1.28f));
                float runSpd = 16.0f + runT * 6.0f;
                distance += runSpd * clampedDt;
                runCycle += clampedDt * (runSpd * 0.44f);
                laneX += (0.0f - laneX) * (1.0f - (float) Math.exp(-8.0f * clampedDt));
                chaserLaneX += (0.0f - chaserLaneX) * (1.0f - (float) Math.exp(-5.5f * clampedDt));
                chaserDist = 3.40f;
                chaserY = 0.0f;
            }
            if (introTime >= INTRO_DURATION) {
                finishIntroEarly();
            }
            return true;
        }
        if (phase == Phase.SAVE_ME) {
            if (deathInputLockTimer > 0.0f) {
                deathInputLockTimer = Math.max(0.0f, deathInputLockTimer - clampedDt);
            }
            if (saveDenyTimer > 0.0f) {
                saveDenyTimer = Math.max(0.0f, saveDenyTimer - clampedDt);
            }
            if (shakeTimer > 0.0f) {
                shakeTimer = Math.max(0.0f, shakeTimer - clampedDt);
            }
            saveMeTimer = Math.max(0.0f, saveMeTimer - clampedDt);
            if (saveMeTimer <= 0.0f) {
                finalizeGameOver();
            }
            return true;
        }
        if (phase == Phase.GAME_OVER) {
            boolean animating = false;
            if (deathInputLockTimer > 0.0f) {
                deathInputLockTimer = Math.max(0.0f, deathInputLockTimer - clampedDt);
                animating = true;
            }
            if (shakeTimer > 0.0f) {
                shakeTimer = Math.max(0.0f, shakeTimer - clampedDt);
                animating = true;
            }
            return animating;
        }
        if (phase != Phase.PLAYING) {
            return false;
        }

        if (slowMoTimer > 0.0f) {
            slowMoTimer = Math.max(0.0f, slowMoTimer - clampedDt);
        }
        float timeScale = slowMoTimer > 0.0f ? 0.35f : 1.0f;
        float effDt = clampedDt * timeScale;

        speed = Math.min(38.0f, 18.0f + distance * 0.0055f);
        float effSpeed = jetpackTimer > 0.0f ? speed * 1.60f : speed;
        distance += effSpeed * effDt;
        scoreAccum += effSpeed * effectiveMultiplier() * 1.45f * effDt;
        score = Math.max(score, Math.round(scoreAccum));
        runCycle += effDt * (effSpeed * 0.44f);

        if (distance >= curveSwitchDist) {
            curveSwitchDist = distance + 150.0f + rng.nextFloat() * 90.0f;
            targetCurveX = (rng.nextFloat() * 2.0f - 1.0f) * 0.00075f;
            targetCurveY = -0.00018f - rng.nextFloat() * 0.00038f;
        }
        float curveLerp = 1.0f - (float) Math.exp(-0.9f * effDt);
        curveX += (targetCurveX - curveX) * curveLerp;
        curveY += (targetCurveY - curveY) * curveLerp;

        float targetX = targetLane * LANE_SPACING;
        float lerp = 1.0f - (float) Math.exp(-22.0f * clampedDt);
        laneX += (targetX - laneX) * lerp;
        laneX = Math.max(-LANE_SPACING, Math.min(LANE_SPACING, laneX));
        laneTilt *= (float) Math.exp(-12.5f * clampedDt);
        chaserLaneX += (laneX - chaserLaneX) * (1.0f - (float) Math.exp(-9.5f * clampedDt));

        if (rollTimer > 0.0f) {
            rollTimer = Math.max(0.0f, rollTimer - effDt);
        }
        if (stumbleTimer > 0.0f) {
            stumbleTimer = Math.max(0.0f, stumbleTimer - effDt);
        }
        if (shakeTimer > 0.0f) {
            shakeTimer = Math.max(0.0f, shakeTimer - clampedDt);
        }
        if (invulnTimer > 0.0f) {
            invulnTimer = Math.max(0.0f, invulnTimer - effDt);
        }
        if (hoverboardTimer > 0.0f) {
            hoverboardTimer = Math.max(0.0f, hoverboardTimer - effDt);
        }
        if (hoverboardCooldown > 0.0f && hoverboardTimer <= 0.0f) {
            hoverboardCooldown = Math.max(0.0f, hoverboardCooldown - effDt);
        }
        if (magnetTimer > 0.0f) {
            magnetTimer = Math.max(0.0f, magnetTimer - effDt);
        }
        if (sneakersTimer > 0.0f) {
            sneakersTimer = Math.max(0.0f, sneakersTimer - effDt);
        }
        if (doubleMultTimer > 0.0f) {
            doubleMultTimer = Math.max(0.0f, doubleMultTimer - effDt);
        }
        if (bannerTimer > 0.0f) {
            bannerTimer = Math.max(0.0f, bannerTimer - clampedDt);
        }

        boolean wasJetpack = jetpackTimer > 0.0f;
        if (jetpackTimer > 0.0f) {
            jetpackTimer = Math.max(0.0f, jetpackTimer - effDt);
            if (jetpackTimer <= 0.0f && wasJetpack) {
                obstacles.removeIf(o -> o.zStart < 24.0f && o.zEnd() > -2.0f);
                invulnTimer = Math.max(invulnTimer, 0.8f);
                showBanner("Landing!");
            }
        }

        float desiredChaserDist;
        if (stumbleTimer > 0.0f) {
            desiredChaserDist = 3.00f;
        } else if (distance < 65.0f) {
            desiredChaserDist = 3.40f + Math.max(0.0f, (distance - 30.0f) * 0.04f);
        } else {
            desiredChaserDist = 11.0f;
        }
        float chaserRate = stumbleTimer > 0.0f ? 6.5f : 2.4f;
        chaserDist += (desiredChaserDist - chaserDist) * (1.0f - (float) Math.exp(-chaserRate * effDt));
        float targetChaserY = computeChaserSupportHeight();
        chaserY += (targetChaserY - chaserY) * (1.0f - (float) Math.exp(-12.0f * effDt));

        float dz = effSpeed * effDt;
        nextSpawnZ -= dz;
        nextSkyCoinZ -= dz;
        for (Iterator<Obstacle> it = obstacles.iterator(); it.hasNext(); ) {
            Obstacle ob = it.next();
            float obDz = (ob.kind == ObstacleKind.TRAIN_MOVING && ob.zStart < 48.0f) ? dz * 1.32f : dz;
            ob.zStart -= obDz;
            if (ob.zEnd() < -12.0f) {
                it.remove();
            }
        }
        for (Iterator<Coin> it = coins.iterator(); it.hasNext(); ) {
            Coin c = it.next();
            c.z -= dz;
            if (c.collected || c.z < -8.0f) {
                it.remove();
            }
        }
        for (Iterator<PowerUp> it = powerUps.iterator(); it.hasNext(); ) {
            PowerUp p = it.next();
            p.z -= dz;
            if (p.collected || p.z < -8.0f) {
                it.remove();
            }
        }

        if (jetpackTimer > 0.0f && nextSkyCoinZ <= 36.0f) {
            int skyLane = rng.nextInt(3) - 1;
            addCoinLine(skyLane, JETPACK_FLY_HEIGHT, Math.max(46.0f, nextSkyCoinZ), 6, 3.0f);
            nextSkyCoinZ = Math.max(46.0f, nextSkyCoinZ) + 22.0f;
        }

        while (nextSpawnZ < HORIZON_Z) {
            spawnChunk();
        }

        if (jetpackTimer > 0.0f) {
            playerY += (JETPACK_FLY_HEIGHT - playerY) * (1.0f - (float) Math.exp(-7.5f * effDt));
            playerVy = 0.0f;
            supportY = 0.0f;
            grounded = false;
            rollTimer = 0.0f;
        } else {
            float floorY = computeSupportHeight();
            supportY = floorY;
            if (grounded) {
                coyoteTimer = 0.08f;
            } else {
                coyoteTimer = Math.max(0.0f, coyoteTimer - effDt);
            }
            if (jumpBufferTimer > 0.0f) {
                jumpBufferTimer = Math.max(0.0f, jumpBufferTimer - effDt);
                if (coyoteTimer > 0.0f) {
                    float jumpVel = sneakersTimer > 0.0f ? SNEAKERS_JUMP_VEL : NORMAL_JUMP_VEL;
                    playerVy = jumpVel;
                    grounded = false;
                    coyoteTimer = 0.0f;
                    jumpBufferTimer = 0.0f;
                    rollTimer = 0.0f;
                    SubwaySoundEngine.playJump();
                    recordMissionJump();
                }
            }

            if (!grounded || playerY > floorY + 0.02f) {
                playerVy -= GRAVITY * effDt;
                playerY += playerVy * effDt;
                float landingFloorY = computeSupportHeight();
                supportY = landingFloorY;
                if (playerY <= landingFloorY) {
                    playerY = landingFloorY;
                    playerVy = 0.0f;
                    grounded = true;
                } else {
                    grounded = false;
                }
            } else {
                playerY = floorY;
                playerVy = 0.0f;
                grounded = true;
            }
        }

        updateCoinsAndPowerUps(effDt);
        if (jetpackTimer <= 0.0f) {
            checkObstacleCollisions();
        }
        return true;
    }

    public float currentSupportY() {
        return supportY;
    }

    public boolean isChaserObscuredByTrain() {
        float cz = -chaserDist;
        for (Obstacle ob : obstacles) {
            if (Math.abs(ob.lane * LANE_SPACING - chaserLaneX) > 1.15f) {
                continue;
            }
            if (ob.kind == ObstacleKind.TRAIN_STATIC || ob.kind == ObstacleKind.TRAIN_MOVING) {
                if (ob.zStart <= cz + 0.75f && ob.zEnd() >= cz - 0.75f) {
                    if (chaserY < TRAIN_HEIGHT - 0.25f) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private float computeChaserSupportHeight() {
        float cz = -chaserDist;
        float support = 0.0f;
        for (Obstacle ob : obstacles) {
            if (Math.abs(ob.lane * LANE_SPACING - chaserLaneX) > 1.10f) {
                continue;
            }
            if (ob.zStart <= cz + 0.7f && ob.zEnd() >= cz - 0.7f) {
                if (ob.kind == ObstacleKind.TRAIN_STATIC || ob.kind == ObstacleKind.TRAIN_MOVING) {
                    if (chaserY >= TRAIN_HEIGHT - 0.40f || playerY >= TRAIN_HEIGHT - 0.25f) {
                        support = Math.max(support, TRAIN_HEIGHT);
                    }
                } else if (ob.kind == ObstacleKind.TRAIN_RAMP) {
                    float t = Math.max(0.0f, Math.min(1.0f, (cz + 0.75f - ob.zStart) / Math.max(1.0f, ob.length - 0.5f)));
                    support = Math.max(support, t * TRAIN_HEIGHT);
                }
            }
        }
        return support;
    }

    private float computeSupportHeight() {
        float support = 0.0f;
        for (Obstacle ob : obstacles) {
            if (Math.abs(ob.lane * LANE_SPACING - laneX) > 1.05f) {
                continue;
            }
            if (ob.zStart <= 0.7f && ob.zEnd() >= -0.7f) {
                if (ob.kind == ObstacleKind.TRAIN_STATIC || ob.kind == ObstacleKind.TRAIN_MOVING) {
                    boolean descendingOntoRoof = playerVy <= 0.0f && playerY >= TRAIN_HEIGHT - TRAIN_TOP_SNAP_MARGIN;
                    boolean alreadyOnRoof = playerY >= TRAIN_HEIGHT - 0.12f;
                    if (descendingOntoRoof || alreadyOnRoof) {
                        support = Math.max(support, TRAIN_HEIGHT);
                    }
                } else if (ob.kind == ObstacleKind.TRAIN_RAMP) {
                    float t = Math.max(0.0f, Math.min(1.0f, (0.75f - ob.zStart) / Math.max(1.0f, ob.length - 0.5f)));
                    support = Math.max(support, t * TRAIN_HEIGHT);
                }
            }
        }
        return support;
    }

    private boolean isBlockedBySideTrain(int nextLane) {
        if (playerY >= TRAIN_HEIGHT - TRAIN_TOP_SNAP_MARGIN) {
            return false;
        }
        for (Obstacle ob : obstacles) {
            if (ob.lane != nextLane) {
                continue;
            }
            if (ob.kind == ObstacleKind.TRAIN_STATIC || ob.kind == ObstacleKind.TRAIN_MOVING) {
                if (ob.zStart < 1.15f && ob.zEnd() > -0.95f) {
                    return true;
                }
            } else if (ob.kind == ObstacleKind.TRAIN_RAMP) {
                if (ob.zStart < 0.85f && ob.zEnd() > -0.65f) {
                    float t = Math.max(0.0f, Math.min(1.0f, (0.75f - ob.zStart) / Math.max(1.0f, ob.length - 0.5f)));
                    float rampH = t * TRAIN_HEIGHT;
                    if (rampH > 1.15f && playerY < rampH - 0.55f) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void checkObstacleCollisions() {
        if (invulnTimer > 0.0f) {
            return;
        }
        boolean rolling = rollTimer > 0.0f;
        for (Obstacle ob : obstacles) {
            if (ob.hitUsed) {
                continue;
            }
            float laneDelta = Math.abs(ob.lane * LANE_SPACING - laneX);
            if (laneDelta > 0.92f) {
                continue;
            }
            if (ob.zStart > 0.85f || ob.zEnd() < -0.65f) {
                continue;
            }
            switch (ob.kind) {
                case TRAIN_STATIC, TRAIN_MOVING -> {
                    if (playerY < TRAIN_HEIGHT - TRAIN_TOP_SNAP_MARGIN) {
                        boolean sideClip = ob.zStart < -0.35f && laneDelta > 0.35f && prevLane != ob.lane;
                        if (sideClip) {
                            targetLane = prevLane;
                            laneX = prevLane * LANE_SPACING + (ob.lane > prevLane ? 0.35f : -0.35f);
                            laneTilt = ob.lane > prevLane ? 0.85f : -0.85f;
                            triggerStumble();
                            return;
                        }
                        ob.hitUsed = true;
                        handleFatalHit();
                        return;
                    }
                }
                case BARRIER_LOW -> {
                    if (playerY < 1.05f) {
                        ob.hitUsed = true;
                        handleFatalHit();
                        return;
                    }
                }
                case BARRIER_HIGH -> {
                    if (!rolling && playerY < 2.15f) {
                        ob.hitUsed = true;
                        handleFatalHit();
                        return;
                    }
                }
                case TRAIN_RAMP -> {
                }
            }
        }
    }

    private void triggerStumble() {
        shakeTimer = 0.25f;
        SubwaySoundEngine.playHit();
        if (stumbleTimer > 0.0f) {
            handleFatalHit();
            return;
        }
        stumbleTimer = 6.5f;
        chaserDist = 3.00f;
        showBanner("judelow is right behind you!");
    }

    private void handleFatalHit() {
        SubwaySoundEngine.playHit();
        if (hoverboardTimer > 0.0f) {
            hoverboardTimer = 0.0f;
            stumbleTimer = 0.0f;
            invulnTimer = 1.15f;
            slowMoTimer = 0.45f;
            shakeTimer = 0.3f;
            obstacles.removeIf(o -> o.zStart < 24.0f && o.zEnd() > -2.0f);
            showBanner("Hoverboard Saved You!");
            return;
        }
        int cost = 100 * (1 << Math.min(3, savesUsedThisRun));
        if (savesUsedThisRun < 3) {
            this.saveMeCost = cost;
            this.saveMeTimer = SAVE_ME_DURATION;
            this.deathInputLockTimer = DEATH_INPUT_LOCK_DURATION;
            this.saveDenyTimer = 0.0f;
            this.phase = Phase.SAVE_ME;
            this.shakeTimer = 0.28f;
            this.chaserDist = 1.35f;
            version++;
            return;
        }
        finalizeGameOver();
    }

    private void finalizeGameOver() {
        phase = Phase.GAME_OVER;
        chaserDist = 1.35f;
        shakeTimer = 0.35f;
        deathInputLockTimer = DEATH_INPUT_LOCK_DURATION;
        saveDenyTimer = 0.0f;
        if (!runCoinsBanked) {
            totalCoins += Math.max(0, runCoins);
            runCoinsBanked = true;
        }
        if (score > highScore) {
            highScore = score;
            newBest = true;
        }
        saveStats();
        version++;
    }

    private void recordMissionCoin() {
        mCoins++;
        checkMissionCompletion();
    }

    private void recordMissionJump() {
        mJumps++;
        checkMissionCompletion();
    }

    private void recordMissionPowerup() {
        mPowerups++;
        checkMissionCompletion();
    }

    private void checkMissionCompletion() {
        if (mCoins >= goalCoins() && mJumps >= goalJumps() && mPowerups >= goalPowerups()) {
            baseMultiplier = Math.min(30, baseMultiplier + 1);
            missionSet++;
            mCoins = 0;
            mJumps = 0;
            mPowerups = 0;
            saveStats();
            showBanner("Mission Set Complete! x" + baseMultiplier);
        }
    }

    private void updateCoinsAndPowerUps(float dt) {
        float px = laneX;
        float py = playerY + (rollTimer > 0.0f ? 0.55f : 1.05f);
        for (Coin c : coins) {
            if (c.collected) {
                continue;
            }
            if (magnetTimer > 0.0f && c.z > -1.0f && c.z < 30.0f) {
                float pull = 1.0f - (float) Math.exp(-12.0f * dt);
                c.x += (px - c.x) * pull;
                c.y += (py - c.y) * pull;
                c.z += (0.0f - c.z) * pull;
            }
            float dx = c.x - px;
            float dy = c.y - py;
            float dz = c.z;
            if (dx * dx + dy * dy + dz * dz <= 1.80f * 1.80f) {
                c.collected = true;
                runCoins++;
                SubwaySoundEngine.playCoin();
                int add = 10 * effectiveMultiplier();
                scoreAccum += add;
                score = Math.max(score, Math.round(scoreAccum));
                recordMissionCoin();
            }
        }

        for (PowerUp p : powerUps) {
            if (p.collected) {
                continue;
            }
            float dx = p.lane * LANE_SPACING - px;
            float dy = p.y - py;
            float dz = p.z;
            if (dx * dx + dy * dy + dz * dz <= 1.90f * 1.90f) {
                p.collected = true;
                SubwaySoundEngine.playPowerUp();
                recordMissionPowerup();
                switch (p.kind) {
                    case MAGNET -> {
                        magnetTimer = 10.0f;
                        showBanner("Coin Magnet!");
                    }
                    case SNEAKERS -> {
                        sneakersTimer = 10.0f;
                        showBanner("Super Sneakers!");
                    }
                    case HOVERBOARD -> {
                        hoverboardTimer = 12.0f;
                        hoverboardCooldown = 0.0f;
                        showBanner("Hoverboard!");
                    }
                    case JETPACK -> {
                        jetpackTimer = 8.5f;
                        nextSkyCoinZ = 22.0f;
                        showBanner("Jetpack Boost!");
                    }
                    case MULTIPLIER -> {
                        doubleMultTimer = 12.0f;
                        showBanner("2x Score Multiplier!");
                    }
                }
            }
        }
    }

    private void spawnChunk() {
        float z = nextSpawnZ;
        int openLane;
        int shift = rng.nextInt(3) - 1;
        openLane = Math.max(-1, Math.min(1, lastSafeLane + shift));
        int otherA = openLane == -1 ? 0 : (openLane == 0 ? -1 : -1);
        int otherB = openLane == -1 ? 1 : (openLane == 0 ? 1 : 0);
        if (rng.nextBoolean()) {
            int tmp = otherA;
            otherA = otherB;
            otherB = tmp;
        }

        int pattern = rng.nextInt(7);
        if (pattern == 0) {
            float rampLen = 10.0f;
            float trainLen = 20.0f;
            int col = rng.nextInt(3);
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_RAMP, otherA, z, rampLen, col));
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherA, z + rampLen, trainLen, col));
            addCoinLine(otherA, TRAIN_HEIGHT + 0.75f, z + rampLen + 2.0f, 6, 2.8f);
            addCoinLine(openLane, 0.75f, z + 3.0f, 6, 3.0f);
            if (rng.nextBoolean()) {
                obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherB, z + 8.0f, 18.0f, rng.nextInt(3)));
            }
            nextSpawnZ = z + rampLen + trainLen + 14.0f;
        } else if (pattern == 1) {
            float lenA = 18.0f;
            float lenB = 18.0f;
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherA, z, lenA, rng.nextInt(3)));
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherB, z, lenB, rng.nextInt(3)));
            if (rng.nextInt(3) == 0) {
                obstacles.add(new Obstacle(ObstacleKind.BARRIER_LOW, openLane, z + 8.0f, 1.4f, 0));
                addCoinArc(openLane, z + 8.5f);
            } else {
                addCoinLine(openLane, 0.75f, z + 2.0f, 6, 2.8f);
            }
            nextSpawnZ = z + 32.0f;
        } else if (pattern == 2) {
            float len = 18.0f;
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_MOVING, otherA, z + 4.0f, len, rng.nextInt(3)));
            addCoinLine(openLane, 0.75f, z + 2.0f, 6, 2.8f);
            if (rng.nextBoolean()) {
                obstacles.add(new Obstacle(ObstacleKind.BARRIER_LOW, otherB, z + 6.0f, 1.4f, 0));
                addCoinArc(otherB, z + 6.5f);
            }
            nextSpawnZ = z + 38.0f;
        } else if (pattern == 3) {
            obstacles.add(new Obstacle(ObstacleKind.BARRIER_LOW, openLane, z + 4.0f, 1.4f, 0));
            addCoinArc(openLane, z + 4.5f);
            obstacles.add(new Obstacle(ObstacleKind.BARRIER_HIGH, otherA, z + 4.0f, 1.6f, 1));
            addCoinLine(otherA, 0.65f, z + 2.0f, 4, 2.2f);
            if (rng.nextBoolean()) {
                obstacles.add(new Obstacle(ObstacleKind.BARRIER_LOW, otherB, z + 4.0f, 1.4f, 0));
            }
            nextSpawnZ = z + 24.0f;
        } else if (pattern == 4) {
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherA, z, 16.0f, rng.nextInt(3)));
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherB, z + 15.0f, 16.0f, rng.nextInt(3)));
            addCoinLine(openLane, 0.75f, z + 2.0f, 8, 3.0f);
            nextSpawnZ = z + 42.0f;
        } else if (pattern == 5) {
            int col = rng.nextInt(3);
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_RAMP, otherA, z, 10.0f, col));
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherA, z + 10.0f, 15.0f, col));
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherA, z + 30.0f, 15.0f, (col + 1) % 3));
            addCoinLine(otherA, TRAIN_HEIGHT + 0.75f, z + 12.0f, 5, 2.5f);
            addCoinLine(otherA, TRAIN_HEIGHT + 0.75f, z + 32.0f, 5, 2.5f);
            addCoinLine(openLane, 0.75f, z + 4.0f, 7, 3.2f);
            nextSpawnZ = z + 56.0f;
        } else {
            obstacles.add(new Obstacle(ObstacleKind.BARRIER_HIGH, openLane, z + 5.0f, 1.6f, 1));
            addCoinLine(openLane, 0.65f, z + 2.0f, 5, 2.4f);
            obstacles.add(new Obstacle(ObstacleKind.TRAIN_STATIC, otherA, z + 2.0f, 18.0f, rng.nextInt(3)));
            nextSpawnZ = z + 32.0f;
        }

        lastSafeLane = openLane;

        if (rng.nextInt(4) == 0) {
            PowerUpKind pk = switch (rng.nextInt(5)) {
                case 0 -> PowerUpKind.MAGNET;
                case 1 -> PowerUpKind.SNEAKERS;
                case 2 -> PowerUpKind.HOVERBOARD;
                case 3 -> PowerUpKind.JETPACK;
                default -> PowerUpKind.MULTIPLIER;
            };
            powerUps.add(new PowerUp(pk, openLane, 1.15f, z + 6.0f));
        }
    }

    private void addCoinLine(int lane, float y, float startZ, int count, float step) {
        for (int i = 0; i < count; i++) {
            coins.add(new Coin(lane * LANE_SPACING, y, startZ + i * step));
        }
    }

    private void addCoinArc(int lane, float centerZ) {
        float[] offs = new float[] {-4.0f, -2.0f, 0.0f, 2.0f, 4.0f};
        float[] ys = new float[] {0.75f, 1.50f, 1.95f, 1.50f, 0.75f};
        for (int i = 0; i < offs.length; i++) {
            coins.add(new Coin(lane * LANE_SPACING, ys[i], centerZ + offs[i]));
        }
    }

    private static String normalizeAccountKey(String username) {
        if (username == null || username.isBlank()) {
            return "steve";
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean hasLegacyRootData(SavedStore s) {
        if (s == null) {
            return false;
        }
        return (s.highScore != null && s.highScore > 0)
            || (s.totalCoins != null && s.totalCoins > 0)
            || (s.missionSet != null && s.missionSet > 1)
            || (s.baseMultiplier != null && s.baseMultiplier > 1)
            || (s.mCoins != null && s.mCoins > 0)
            || (s.mJumps != null && s.mJumps > 0)
            || (s.mPowerups != null && s.mPowerups > 0);
    }

    private SavedStore readStoreFromDisk() {
        try {
            Path path = resolveSavePath();
            if (Files.exists(path)) {
                String raw = Files.readString(path, StandardCharsets.UTF_8);
                SavedStore store = GSON.fromJson(raw, SavedStore.class);
                if (store != null) {
                    if (store.accounts == null) {
                        store.accounts = new LinkedHashMap<>();
                    }
                    return store;
                }
            }
        } catch (Exception ignored) {
        }
        return new SavedStore();
    }

    private void applyAccountStats(AccountStats s) {
        if (s == null) {
            this.highScore = 0;
            this.totalCoins = 0;
            this.missionSet = 1;
            this.baseMultiplier = 1;
            this.mCoins = 0;
            this.mJumps = 0;
            this.mPowerups = 0;
            return;
        }
        this.highScore = Math.max(0, s.highScore);
        this.totalCoins = Math.max(0, s.totalCoins);
        this.missionSet = Math.max(1, s.missionSet);
        this.baseMultiplier = Math.max(1, Math.min(30, s.baseMultiplier));
        this.mCoins = Math.max(0, s.mCoins);
        this.mJumps = Math.max(0, s.mJumps);
        this.mPowerups = Math.max(0, s.mPowerups);
    }

    private void loadAccountStats(String username, boolean forceDiskReload) {
        String display = (username != null && !username.isBlank()) ? username.trim() : this.runnerUsername;
        if (display == null || display.isBlank()) {
            display = "Steve";
        }
        this.runnerUsername = display;
        String key = normalizeAccountKey(display);
        boolean accountChanged = !key.equals(this.loadedAccountKey);
        if (!accountChanged && !(forceDiskReload && (phase == Phase.TITLE || phase == Phase.GAME_OVER))) {
            return;
        }
        if (accountChanged && !this.loadedAccountKey.isEmpty() && phase != Phase.TITLE) {
            this.phase = Phase.TITLE;
            this.runCoins = 0;
            this.runCoinsBanked = false;
            this.score = 0;
            this.deathInputLockTimer = 0.0f;
            this.saveDenyTimer = 0.0f;
        }
        SavedStore store = readStoreFromDisk();
        AccountStats stats = store.accounts.get(key);
        boolean migrated = false;
        if (stats == null && store.accounts.isEmpty() && hasLegacyRootData(store)) {
            stats = new AccountStats();
            stats.highScore = store.highScore != null ? Math.max(0, store.highScore) : 0;
            stats.totalCoins = store.totalCoins != null ? Math.max(0, store.totalCoins) : 0;
            stats.missionSet = store.missionSet != null ? Math.max(1, store.missionSet) : 1;
            stats.baseMultiplier = store.baseMultiplier != null ? Math.max(1, Math.min(30, store.baseMultiplier)) : 1;
            stats.mCoins = store.mCoins != null ? Math.max(0, store.mCoins) : 0;
            stats.mJumps = store.mJumps != null ? Math.max(0, store.mJumps) : 0;
            stats.mPowerups = store.mPowerups != null ? Math.max(0, store.mPowerups) : 0;
            store.accounts.put(key, stats);
            store.highScore = null;
            store.totalCoins = null;
            store.missionSet = null;
            store.baseMultiplier = null;
            store.mCoins = null;
            store.mJumps = null;
            store.mPowerups = null;
            store.schemaVersion = 2;
            migrated = true;
        }
        applyAccountStats(stats);
        this.loadedAccountKey = key;
        if (migrated) {
            writeStoreToDisk(store);
        }
    }

    private void saveStats() {
        String key = this.loadedAccountKey.isEmpty() ? normalizeAccountKey(this.runnerUsername) : this.loadedAccountKey;
        this.loadedAccountKey = key;
        SavedStore store = readStoreFromDisk();
        AccountStats s = new AccountStats();
        s.highScore = Math.max(0, this.highScore);
        s.totalCoins = Math.max(0, this.totalCoins);
        s.missionSet = Math.max(1, this.missionSet);
        s.baseMultiplier = Math.max(1, Math.min(30, this.baseMultiplier));
        s.mCoins = Math.max(0, this.mCoins);
        s.mJumps = Math.max(0, this.mJumps);
        s.mPowerups = Math.max(0, this.mPowerups);
        store.schemaVersion = 2;
        store.highScore = null;
        store.totalCoins = null;
        store.missionSet = null;
        store.baseMultiplier = null;
        store.mCoins = null;
        store.mJumps = null;
        store.mPowerups = null;
        store.accounts.put(key, s);
        writeStoreToDisk(store);
    }

    private void writeStoreToDisk(SavedStore store) {
        try {
            Path path = resolveSavePath();
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, GSON.toJson(store), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + version;
        h = 31 * h + phase.ordinal();
        h = 31 * h + (missionsOpen ? 1 : 0);
        h = 31 * h + score;
        h = 31 * h + runCoins;
        h = 31 * h + totalCoins;
        h = 31 * h + highScore;
        h = 31 * h + Math.round(titleTime * 20.0f);
        h = 31 * h + Math.round(introTime * 30.0f);
        h = 31 * h + Math.round(saveMeTimer * 20.0f);
        h = 31 * h + Math.round(deathInputLockTimer * 20.0f);
        h = 31 * h + Math.round(saveDenyTimer * 30.0f);
        h = 31 * h + Math.round(jetpackTimer * 10.0f);
        h = 31 * h + Math.round(doubleMultTimer * 10.0f);
        h = 31 * h + Math.round(curveX * 100000.0f);
        h = 31 * h + Math.round(curveY * 100000.0f);
        h = 31 * h + Math.round(distance * 2.0f);
        h = 31 * h + Math.round(laneX * 10.0f);
        h = 31 * h + Math.round(playerY * 10.0f);
        return h;
    }
}
