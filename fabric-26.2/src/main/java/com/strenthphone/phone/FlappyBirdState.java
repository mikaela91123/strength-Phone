package com.strenthphone.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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

public final class FlappyBirdState {
    public static final float CANVAS_W = 512.0f;
    public static final float CANVAS_H = 876.0f;
    public static final float GROUND_Y = 736.0f;
    public static final float BIRD_X = 152.0f;
    public static final float BIRD_DRAW_W = 64.0f;
    public static final float BIRD_DRAW_H = 42.0f;
    public static final float BIRD_HIT_RADIUS = 16.0f;
    public static final float GRAVITY = 1680.0f;
    public static final float DYING_GRAVITY = 2350.0f;
    public static final float FLAP_VEL = -545.0f;
    public static final float MAX_FALL_VEL = 760.0f;
    public static final float PIPE_SPEED = 195.0f;
    public static final float PIPE_WIDTH = 84.0f;
    public static final float PIPE_SPACING = 270.0f;
    public static final float PIPE_GAP_START = 176.0f;
    public static final float PIPE_GAP_MIN = 158.0f;
    public static final float DEATH_INPUT_LOCK_DURATION = 0.65f;

    public enum Phase {
        READY,
        PLAYING,
        DYING,
        GAME_OVER
    }

    public static final class PipePair {
        public float x;
        public float gapTop;
        public float gapHeight;
        public boolean scored;

        public PipePair(float x, float gapTop, float gapHeight) {
            this.x = x;
            this.gapTop = gapTop;
            this.gapHeight = gapHeight;
            this.scored = false;
        }
    }

    private static final class AccountStats {
        int bestScore = 0;
        int gamesPlayed = 0;
        int totalScore = 0;
    }

    private static final class SavedStore {
        int schemaVersion = 1;
        Map<String, AccountStats> accounts = new LinkedHashMap<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path resolveSavePath() {
        try {
            FabricLoader loader = FabricLoader.getInstance();
            if (loader != null) {
                return loader.getConfigDir().resolve("strenthphone_flappy.json");
            }
        } catch (Throwable ignored) {
        }
        return Path.of(System.getProperty("strenthphone.flappy.save", "strenthphone_flappy.json"));
    }

    public Phase phase = Phase.READY;
    public String playerUsername = "Steve";

    public float birdY = 388.0f;
    public float birdVy = 0.0f;
    public float birdAngle = 0.0f;
    public float wingAnimTime = 0.0f;
    private float crestHoldTimer = 0.0f;

    public float readyTime = 0.0f;
    public float groundScroll = 0.0f;
    public float skyScroll = 0.0f;
    public float cityScroll = 0.0f;

    public int score = 0;
    public int bestScore = 0;
    public int gamesPlayed = 0;
    public int totalScore = 0;
    public boolean newBest = false;

    public float scorePopTimer = 0.0f;
    public float flashTimer = 0.0f;
    public float shakeTimer = 0.0f;
    public float deathInputLockTimer = 0.0f;
    public float gameOverTimer = 0.0f;

    public int themeIndex = 0;
    public int prevThemeIndex = 0;
    public float themeBlend = 1.0f;

    public final List<PipePair> pipes = new ArrayList<>();

    private float lastGapTop = 270.0f;
    private final Random rng = new Random();
    private int version = 1;
    private String loadedAccountKey = "";
    private boolean runRecorded = false;

    public FlappyBirdState() {
    }

    public boolean isDeathInputLocked() {
        return deathInputLockTimer > 0.0f;
    }

    public int wingFrameIndex() {
        if (phase == Phase.DYING || phase == Phase.GAME_OVER) {
            return 1;
        }
        if (phase == Phase.PLAYING && birdAngle > 46.0f) {
            return 1;
        }
        int step = (int) Math.floor(wingAnimTime * 11.5f) & 3;
        if (step == 0) {
            return 0;
        }
        if (step == 2) {
            return 2;
        }
        return 1;
    }

    public int medalTier() {
        if (score >= 40) {
            return 4;
        }
        if (score >= 30) {
            return 3;
        }
        if (score >= 20) {
            return 2;
        }
        if (score >= 10) {
            return 1;
        }
        return 0;
    }

    public void prepareForOpen(String username) {
        ensureAccountLoaded(username);
        if (phase == Phase.PLAYING || phase == Phase.DYING) {
            return;
        }
        if (phase == Phase.READY && pipes.isEmpty()) {
            birdY = 388.0f;
            birdVy = 0.0f;
            birdAngle = 0.0f;
        }
        version++;
    }

    public void onFlapInput(String username) {
        ensureAccountLoaded(username);
        if (phase == Phase.READY) {
            startRun();
            return;
        }
        if (phase == Phase.PLAYING) {
            applyFlap();
            version++;
        }
    }

    public void restartFromGameOver(String username) {
        ensureAccountLoaded(username);
        if (phase != Phase.GAME_OVER || isDeathInputLocked()) {
            return;
        }
        resetToReady();
        FlappySoundEngine.playSwoosh();
        version++;
    }

    public void resetToReady() {
        phase = Phase.READY;
        pipes.clear();
        score = 0;
        newBest = false;
        runRecorded = false;
        birdY = 388.0f;
        birdVy = 0.0f;
        birdAngle = 0.0f;
        crestHoldTimer = 0.0f;
        readyTime = 0.0f;
        scorePopTimer = 0.0f;
        flashTimer = 0.0f;
        shakeTimer = 0.0f;
        deathInputLockTimer = 0.0f;
        gameOverTimer = 0.0f;
        prevThemeIndex = 0;
        themeIndex = 0;
        themeBlend = 1.0f;
        lastGapTop = 270.0f;
    }

    private void startRun() {
        pipes.clear();
        score = 0;
        newBest = false;
        runRecorded = false;
        scorePopTimer = 0.0f;
        flashTimer = 0.0f;
        shakeTimer = 0.0f;
        deathInputLockTimer = 0.0f;
        gameOverTimer = 0.0f;
        prevThemeIndex = 0;
        themeIndex = 0;
        themeBlend = 1.0f;
        lastGapTop = 260.0f;
        phase = Phase.PLAYING;
        spawnPipeAt(CANVAS_W + 170.0f);
        spawnPipeAt(CANVAS_W + 170.0f + PIPE_SPACING);
        applyFlap();
        version++;
    }

    private void applyFlap() {
        birdVy = FLAP_VEL;
        birdAngle = -26.0f;
        crestHoldTimer = 0.21f;
        wingAnimTime = 0.0f;
        FlappySoundEngine.playFlap();
    }

    public boolean update(float rawDt) {
        float dt = Math.max(0.001f, Math.min(0.05f, rawDt));

        if (flashTimer > 0.0f) {
            flashTimer = Math.max(0.0f, flashTimer - dt);
        }
        if (shakeTimer > 0.0f) {
            shakeTimer = Math.max(0.0f, shakeTimer - dt);
        }
        if (scorePopTimer > 0.0f) {
            scorePopTimer = Math.max(0.0f, scorePopTimer - dt);
        }
        if (deathInputLockTimer > 0.0f) {
            deathInputLockTimer = Math.max(0.0f, deathInputLockTimer - dt);
        }
        if (themeBlend < 1.0f) {
            themeBlend = Math.min(1.0f, themeBlend + dt * 0.85f);
        }

        if (phase == Phase.READY) {
            readyTime += dt;
            wingAnimTime += dt * 0.85f;
            birdY = 388.0f + (float) Math.sin(readyTime * 5.2f) * 12.0f;
            birdAngle = (float) Math.cos(readyTime * 5.2f) * 4.0f;
            groundScroll = (groundScroll + PIPE_SPEED * dt) % 96.0f;
            skyScroll = (skyScroll + 16.0f * dt) % CANVAS_W;
            cityScroll = (cityScroll + 36.0f * dt) % CANVAS_W;
            version++;
            return true;
        }

        if (phase == Phase.PLAYING) {
            wingAnimTime += dt * 1.25f;
            groundScroll = (groundScroll + PIPE_SPEED * dt) % 96.0f;
            skyScroll = (skyScroll + 18.0f * dt) % CANVAS_W;
            cityScroll = (cityScroll + 42.0f * dt) % CANVAS_W;

            birdVy = Math.min(MAX_FALL_VEL, birdVy + GRAVITY * dt);
            birdY += birdVy * dt;
            if (birdY < 64.0f) {
                birdY = 64.0f;
                if (birdVy < 0.0f) {
                    birdVy = 0.0f;
                }
            }

            if (crestHoldTimer > 0.0f) {
                crestHoldTimer = Math.max(0.0f, crestHoldTimer - dt);
                birdAngle = -26.0f;
            } else if (birdVy > 60.0f) {
                float rotRate = 250.0f + birdVy * 0.42f;
                birdAngle = Math.min(88.0f, birdAngle + rotRate * dt);
            } else {
                birdAngle = Math.min(0.0f, birdAngle + 90.0f * dt);
            }

            updatePipes(dt);
            checkScoring();
            checkCollisions();
            version++;
            return true;
        }

        if (phase == Phase.DYING) {
            birdVy = Math.min(MAX_FALL_VEL * 1.25f, birdVy + DYING_GRAVITY * dt);
            birdY += birdVy * dt;
            birdAngle = Math.min(88.0f, birdAngle + 420.0f * dt);
            float floorStopY = GROUND_Y - 19.0f;
            if (birdY >= floorStopY) {
                birdY = floorStopY;
                birdVy = 0.0f;
                birdAngle = 88.0f;
                enterGameOver();
            }
            version++;
            return true;
        }

        if (phase == Phase.GAME_OVER) {
            boolean anim = gameOverTimer < 1.2f || flashTimer > 0.0f || shakeTimer > 0.0f || deathInputLockTimer > 0.0f;
            gameOverTimer += dt;
            if (anim) {
                version++;
            }
            return anim;
        }

        return false;
    }

    private void updatePipes(float dt) {
        Iterator<PipePair> it = pipes.iterator();
        float rightmostX = -999.0f;
        while (it.hasNext()) {
            PipePair p = it.next();
            p.x -= PIPE_SPEED * dt;
            if (p.x + PIPE_WIDTH < -36.0f) {
                it.remove();
                continue;
            }
            if (p.x > rightmostX) {
                rightmostX = p.x;
            }
        }
        if (pipes.isEmpty()) {
            spawnPipeAt(CANVAS_W + 90.0f);
        } else if (rightmostX <= CANVAS_W + 40.0f) {
            spawnPipeAt(rightmostX + PIPE_SPACING);
        }
    }

    private void spawnPipeAt(float x) {
        float gap = currentPipeGap();
        float minTop = 128.0f;
        float maxTop = GROUND_Y - 134.0f - gap;
        float lo = Math.max(minTop, lastGapTop - 165.0f);
        float hi = Math.min(maxTop, lastGapTop + 165.0f);
        float gapTop = lo + rng.nextFloat() * Math.max(1.0f, hi - lo);
        lastGapTop = gapTop;
        pipes.add(new PipePair(x, gapTop, gap));
    }

    private float currentPipeGap() {
        if (score <= 5) {
            return PIPE_GAP_START;
        }
        float tightened = PIPE_GAP_START - (score - 5) * 0.9f;
        return Math.max(PIPE_GAP_MIN, tightened);
    }

    private void checkScoring() {
        for (int i = 0; i < pipes.size(); i++) {
            PipePair p = pipes.get(i);
            if (!p.scored && p.x + PIPE_WIDTH * 0.5f < BIRD_X) {
                p.scored = true;
                score++;
                scorePopTimer = 0.28f;
                int nextTheme = (score / 15) % 3;
                if (nextTheme != themeIndex) {
                    prevThemeIndex = themeIndex;
                    themeIndex = nextTheme;
                    themeBlend = 0.0f;
                }
                FlappySoundEngine.playPoint();
            }
        }
    }

    private void checkCollisions() {
        if (birdY + 19.0f >= GROUND_Y) {
            birdY = GROUND_Y - 19.0f;
            birdVy = 0.0f;
            triggerDeath(true);
            return;
        }
        for (int i = 0; i < pipes.size(); i++) {
            PipePair p = pipes.get(i);
            if (circleIntersectsRect(BIRD_X, birdY, BIRD_HIT_RADIUS, p.x, -260.0f, PIPE_WIDTH, p.gapTop + 260.0f)
                    || circleIntersectsRect(BIRD_X, birdY, BIRD_HIT_RADIUS, p.x, p.gapTop + p.gapHeight, PIPE_WIDTH, GROUND_Y - (p.gapTop + p.gapHeight))) {
                triggerDeath(false);
                return;
            }
        }
    }

    private static boolean circleIntersectsRect(float cx, float cy, float r, float rx, float ry, float rw, float rh) {
        float closestX = Math.max(rx, Math.min(cx, rx + rw));
        float closestY = Math.max(ry, Math.min(cy, ry + rh));
        float dx = cx - closestX;
        float dy = cy - closestY;
        return dx * dx + dy * dy < r * r;
    }

    private void triggerDeath(boolean hitGround) {
        flashTimer = 0.28f;
        shakeTimer = 0.26f;
        FlappySoundEngine.playHit();
        recordRunStats();
        if (hitGround) {
            enterGameOver();
        } else {
            phase = Phase.DYING;
            birdVy = Math.max(140.0f, birdVy);
        }
    }

    private void enterGameOver() {
        phase = Phase.GAME_OVER;
        deathInputLockTimer = DEATH_INPUT_LOCK_DURATION;
        gameOverTimer = 0.0f;
    }

    private void recordRunStats() {
        if (runRecorded) {
            return;
        }
        runRecorded = true;
        gamesPlayed++;
        totalScore += score;
        if (score > bestScore) {
            bestScore = score;
            newBest = true;
        }
        saveAccountStats();
    }

    private static String normalizeAccountKey(String username) {
        if (username == null || username.isBlank()) {
            return "steve";
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private void ensureAccountLoaded(String username) {
        String display = (username == null || username.isBlank()) ? "Steve" : username.trim();
        String key = normalizeAccountKey(display);
        playerUsername = display;
        if (key.equals(loadedAccountKey)) {
            return;
        }
        loadedAccountKey = key;
        SavedStore store = readStore();
        AccountStats stats = store.accounts.get(key);
        if (stats != null) {
            bestScore = Math.max(0, stats.bestScore);
            gamesPlayed = Math.max(0, stats.gamesPlayed);
            totalScore = Math.max(0, stats.totalScore);
        } else {
            bestScore = 0;
            gamesPlayed = 0;
            totalScore = 0;
        }
    }

    private SavedStore readStore() {
        Path path = resolveSavePath();
        if (!Files.exists(path)) {
            return new SavedStore();
        }
        try {
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            SavedStore loaded = GSON.fromJson(raw, SavedStore.class);
            if (loaded == null) {
                return new SavedStore();
            }
            if (loaded.accounts == null) {
                loaded.accounts = new LinkedHashMap<>();
            }
            return loaded;
        } catch (Throwable ignored) {
            return new SavedStore();
        }
    }

    private void saveAccountStats() {
        String key = loadedAccountKey.isEmpty() ? normalizeAccountKey(playerUsername) : loadedAccountKey;
        loadedAccountKey = key;
        SavedStore store = readStore();
        AccountStats stats = new AccountStats();
        stats.bestScore = Math.max(0, bestScore);
        stats.gamesPlayed = Math.max(0, gamesPlayed);
        stats.totalScore = Math.max(0, totalScore);
        store.accounts.put(key, stats);
        try {
            Path path = resolveSavePath();
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, GSON.toJson(store), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    public int stateHash() {
        int h = version;
        h = 31 * h + phase.ordinal();
        h = 31 * h + score;
        h = 31 * h + bestScore;
        h = 31 * h + Math.round(birdY * 2.0f);
        h = 31 * h + Math.round(groundScroll);
        return h;
    }
}
