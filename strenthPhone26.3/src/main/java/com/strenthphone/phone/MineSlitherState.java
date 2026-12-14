package com.strenthphone.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicReference;

public final class MineSlitherState {
    public static final int LANDSCAPE_W = 876;
    public static final int LANDSCAPE_H = 512;
    public static final float ARENA_RADIUS = 2000.0f;
    public static final float DEATH_INPUT_LOCK_DURATION = 0.65f;

    public static final int SKIN_COUNT = 6;
    public static final String[] SKIN_NAMES = {
            "Neon Cyan",
            "Emerald",
            "Lava Blaze",
            "Rainbow",
            "Royal Purple",
            "Solar Gold"
    };

    public static final int TITLE_CARD_X = 228;
    public static final int TITLE_CARD_Y = 50;
    public static final int TITLE_CARD_W = 420;
    public static final int TITLE_CARD_H = 396;
    public static final int SWATCH_CENTER_Y = 268;
    public static final int SWATCH_RADIUS = 22;
    public static final int SWATCH_SPACING = 58;
    public static final int SWATCH_FIRST_CX = 293;
    public static final int TITLE_PLAY_X = 308;
    public static final int TITLE_PLAY_Y = 360;
    public static final int TITLE_PLAY_W = 260;
    public static final int TITLE_PLAY_H = 56;

    public static final int GO_CARD_X = 248;
    public static final int GO_CARD_Y = 76;
    public static final int GO_CARD_W = 380;
    public static final int GO_CARD_H = 342;
    public static final int GO_PLAY_X = 308;
    public static final int GO_PLAY_Y = 336;
    public static final int GO_PLAY_W = 260;
    public static final int GO_PLAY_H = 54;

    private static final float BASE_SPEED = 205.0f;
    private static final float PLAYER_BOOST_SPEED = 420.0f;
    private static final float BOT_BOOST_SPEED = 365.0f;
    private static final float START_MASS = 16.0f;
    private static final float MIN_BOOST_MASS = 16.0f;
    private static final float BOOST_MASS_DRAIN = 10.5f;
    private static final int LOCAL_BOT_COUNT = 7;
    private static final int AMBIENT_FOOD_TARGET = 260;
    private static final int MAX_TOTAL_FOOD = 560;
    private static final int ORB_COLOR_COUNT = 8;

    private static final String[] BOT_NAMES = {
            "CreeperCoil",
            "EnderViper",
            "WardenWorm",
            "BlazeTail",
            "SlimeSlide",
            "PhantomFang",
            "GolemScale",
            "NetherFang",
            "AxolotlLoop",
            "AllayGlow",
            "StriderDash",
            "PiglinGold",
            "ShulkerPop",
            "BreezeTwist",
            "WitherSlink",
            "GhastGlide"
    };

    public enum Phase {
        TITLE,
        PLAYING,
        GAME_OVER
    }

    public static final class RenderSnake {
        public String id;
        public String name;
        public int skin;
        public boolean boosting;
        public boolean invulnerable;
        public boolean isLocal;
        public float radius;
        public float angle;
        public float[] points = new float[0];
        public int pointCount;
    }

    public static final class RenderFood {
        public int id;
        public float x;
        public float y;
        public int value;
        public int colorIndex;
    }

    public static final class LeaderboardEntry {
        public final String name;
        public final int length;
        public final boolean isLocal;

        public LeaderboardEntry(String name, int length, boolean isLocal) {
            this.name = name;
            this.length = length;
            this.isLocal = isLocal;
        }
    }

    public static final class MinimapDot {
        public final float nx;
        public final float ny;
        public final boolean isLocal;

        public MinimapDot(float nx, float ny, boolean isLocal) {
            this.nx = nx;
            this.ny = ny;
            this.isLocal = isLocal;
        }
    }

    private static final class LocalSnake {
        String id;
        String name;
        int skin;
        boolean isBot;
        boolean alive;
        float x;
        float y;
        float angle;
        float targetAngle;
        boolean boosting;
        float mass;
        float radius;
        float invulnTimer;
        float boostDropAccum;
        String killer = "";
        float botDecisionTimer;
        float botWanderAngle;
        float botBoostTimer;
        float botAggression;
        int botRole;
        float respawnTimer;
        final List<float[]> path = new ArrayList<>();
    }

    private static final class LocalFood {
        int id;
        float x;
        float y;
        int val;
        int col;
        boolean loot;
    }

    private static final class ServerSnapshot {
        String youId = "";
        boolean youAlive;
        int youLen;
        int youRank;
        int totalSnakes;
        float youX;
        float youY;
        float youAngle;
        String killer = "";
        boolean youInvuln;
        final List<RenderSnake> snakes = new ArrayList<>();
        final List<RenderFood> foods = new ArrayList<>();
        final List<LeaderboardEntry> leaderboard = new ArrayList<>();
        final List<MinimapDot> minimap = new ArrayList<>();
    }

    private static final class AccountStats {
        int bestLength = 0;
        int gamesPlayed = 0;
        int selectedSkin = 0;
    }

    private static final class SavedStore {
        int schemaVersion = 1;
        Map<String, AccountStats> accounts = new LinkedHashMap<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public Phase phase = Phase.TITLE;
    public String playerUsername = "Steve";
    public int selectedSkin = 0;

    public int currentLength = 16;
    public int bestLength = 0;
    public int gamesPlayed = 0;
    public int playerRank = 1;
    public int totalSnakes = LOCAL_BOT_COUNT;
    public boolean newBest = false;
    public String killedBy = "";

    public float cameraX = 0.0f;
    public float cameraY = 0.0f;
    public float cameraZoom = 1.0f;
    public float deathInputLockTimer = 0.0f;
    public float gameOverTimer = 0.0f;
    public float flashTimer = 0.0f;
    public float shakeTimer = 0.0f;
    public float animClock = 0.0f;
    public boolean playerBoosting = false;

    public final List<RenderSnake> renderSnakes = new ArrayList<>();
    public final List<RenderFood> renderFoods = new ArrayList<>();
    public final List<LeaderboardEntry> leaderboard = new ArrayList<>();
    public final List<MinimapDot> minimapDots = new ArrayList<>();

    private final List<LocalSnake> localSnakes = new ArrayList<>();
    private final List<LocalFood> localFoods = new ArrayList<>();
    private final Map<String, RenderSnake> interpSnakes = new HashMap<>();
    private final Random rng = new Random();
    private int nextLocalFoodId = 1;
    private boolean localWorldReady = false;

    private volatile boolean onlineMode = false;
    private volatile boolean onlineConnected = false;
    private volatile boolean onlineConnecting = false;
    private volatile boolean onlineSawAlive = false;
    private volatile WebSocket activeWs = null;
    private volatile long wsGeneration = 0L;
    private final AtomicReference<ServerSnapshot> latestSnapshot = new AtomicReference<>(null);
    private static final HttpClient WS_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    private String customWsBaseUrl = null;
    private String customAccessToken = null;
    private float targetAngle = 0.0f;
    private float inputSendAccum = 0.0f;
    private boolean prevBoosting = false;
    private int lastOnlineLen = 16;
    private String loadedAccountKey = "";
    private boolean runRecorded = false;
    private int version = 1;

    public MineSlitherState() {
        initLocalWorld(false);
    }

    public void setConnectionEndpoint(String wsBaseUrl, String accessToken) {
        this.customWsBaseUrl = wsBaseUrl;
        this.customAccessToken = accessToken;
    }

    public boolean isOnline() {
        return onlineMode && onlineConnected;
    }

    public String statusBadgeText() {
        if (onlineMode && onlineConnected) {
            return "Online \u00B7 " + Math.max(1, totalSnakes) + " snakes";
        }
        return "Offline \u00B7 Bots";
    }

    public boolean isDeathInputLocked() {
        return deathInputLockTimer > 0.0f;
    }

    public void prepareForOpen(String localUsername) {
        ensureAccountLoaded(localUsername);
        if (!localWorldReady) {
            initLocalWorld(false);
        }
        if (phase != Phase.PLAYING) {
            phase = Phase.TITLE;
            deathInputLockTimer = 0.0f;
            gameOverTimer = 0.0f;
            flashTimer = 0.0f;
            shakeTimer = 0.0f;
        }
        version++;
    }

    public void onClose() {
        closeWebSocket(true);
        onlineMode = false;
        onlineConnected = false;
        onlineConnecting = false;
        onlineSawAlive = false;
        playerBoosting = false;
        prevBoosting = false;
        phase = Phase.TITLE;
        deathInputLockTimer = 0.0f;
        gameOverTimer = 0.0f;
        initLocalWorld(false);
        version++;
    }

    public void startGame(String localUsername) {
        ensureAccountLoaded(localUsername);
        saveAccountStats();
        phase = Phase.PLAYING;
        currentLength = (int) START_MASS;
        lastOnlineLen = currentLength;
        newBest = false;
        killedBy = "";
        runRecorded = false;
        deathInputLockTimer = 0.0f;
        gameOverTimer = 0.0f;
        flashTimer = 0.0f;
        shakeTimer = 0.0f;
        playerBoosting = false;
        prevBoosting = false;
        inputSendAccum = 0.0f;
        onlineSawAlive = false;
        latestSnapshot.set(null);
        interpSnakes.clear();

        initLocalWorld(true);
        attemptOnlineJoin();
        version++;
    }

    public boolean onLandscapeClick(float lx, float ly) {
        if (phase == Phase.TITLE) {
            for (int i = 0; i < SKIN_COUNT; i++) {
                float cx = SWATCH_FIRST_CX + i * SWATCH_SPACING;
                float dx = lx - cx;
                float dy = ly - SWATCH_CENTER_Y;
                if (dx * dx + dy * dy <= (SWATCH_RADIUS + 5) * (SWATCH_RADIUS + 5)) {
                    selectedSkin = i;
                    saveAccountStats();
                    SlitherSoundEngine.playEat();
                    version++;
                    return true;
                }
            }
            if (lx >= TITLE_PLAY_X && lx <= TITLE_PLAY_X + TITLE_PLAY_W
                    && ly >= TITLE_PLAY_Y && ly <= TITLE_PLAY_Y + TITLE_PLAY_H) {
                startGame(playerUsername);
                return true;
            }
            return false;
        }
        if (phase == Phase.GAME_OVER) {
            if (isDeathInputLocked()) {
                return false;
            }
            if (lx >= GO_PLAY_X && lx <= GO_PLAY_X + GO_PLAY_W
                    && ly >= GO_PLAY_Y && ly <= GO_PLAY_Y + GO_PLAY_H) {
                startGame(playerUsername);
                return true;
            }
            return false;
        }
        return false;
    }

    public void onSpacePressed() {
        if (phase == Phase.TITLE) {
            startGame(playerUsername);
        } else if (phase == Phase.GAME_OVER && !isDeathInputLocked()) {
            startGame(playerUsername);
        }
    }

    public boolean update(float rawDt, float lx, float ly, boolean boostHeld) {
        float dt = Math.max(0.001f, Math.min(0.05f, rawDt));
        animClock += dt;

        if (flashTimer > 0.0f) {
            flashTimer = Math.max(0.0f, flashTimer - dt);
        }
        if (shakeTimer > 0.0f) {
            shakeTimer = Math.max(0.0f, shakeTimer - dt);
        }
        if (deathInputLockTimer > 0.0f) {
            deathInputLockTimer = Math.max(0.0f, deathInputLockTimer - dt);
        }

        if (phase == Phase.PLAYING) {
            float dx = lx - LANDSCAPE_W * 0.5f;
            float dy = ly - LANDSCAPE_H * 0.5f;
            if (dx * dx + dy * dy > 16.0f) {
                targetAngle = (float) Math.atan2(dy, dx);
            }
            boolean wantBoost = boostHeld && currentLength > (int) MIN_BOOST_MASS;
            if (wantBoost && !prevBoosting) {
                SlitherSoundEngine.playBoost();
            }
            prevBoosting = wantBoost;
            playerBoosting = wantBoost;
        } else {
            playerBoosting = false;
            prevBoosting = false;
        }

        if (phase == Phase.GAME_OVER) {
            gameOverTimer += dt;
        }

        if (onlineMode && onlineConnected) {
            if (phase == Phase.PLAYING) {
                inputSendAccum += dt;
                if (inputSendAccum >= 0.055f) {
                    inputSendAccum = 0.0f;
                    sendWsInput(targetAngle, playerBoosting);
                }
            }
            ServerSnapshot snap = latestSnapshot.get();
            if (snap != null) {
                applyOnlineSnapshot(snap, dt);
            } else {
                stepLocalSimulation(dt);
                rebuildLocalRenderView();
            }
        } else {
            stepLocalSimulation(dt);
            rebuildLocalRenderView();
        }

        float targetZoom = phase == Phase.TITLE
                ? 0.86f
                : Math.max(0.62f, 1.0f - (float) (Math.log1p(Math.max(0, currentLength - 16) * 0.016) * 0.21));
        cameraZoom += (targetZoom - cameraZoom) * Math.min(1.0f, dt * 4.2f);
        version++;
        return true;
    }

    private void attemptOnlineJoin() {
        if (onlineConnected && activeWs != null && !activeWs.isOutputClosed()) {
            onlineMode = true;
            sendWsJoin(selectedSkin);
            return;
        }
        String wsBase = resolveWsBaseUrl();
        String token = resolveAccessToken();
        if (wsBase == null || wsBase.isBlank() || token == null || token.isBlank()) {
            onlineMode = false;
            onlineConnected = false;
            onlineConnecting = false;
            return;
        }

        closeWebSocket(false);
        final long gen = ++wsGeneration;
        onlineConnecting = true;
        onlineConnected = false;
        onlineMode = false;

        try {
            String url = wsBase + "/v1/slither/ws";
            WS_CLIENT.newWebSocketBuilder()
                    .header("Authorization", "Bearer " + token)
                    .connectTimeout(Duration.ofSeconds(4))
                    .buildAsync(URI.create(url), new SlitherWsListener(gen))
                    .whenComplete((ws, err) -> {
                        if (gen != wsGeneration) {
                            if (ws != null) {
                                try {
                                    ws.abort();
                                } catch (Throwable ignored) {
                                }
                            }
                            return;
                        }
                        if (err != null || ws == null) {
                            onlineConnecting = false;
                            onlineConnected = false;
                            onlineMode = false;
                            return;
                        }
                        activeWs = ws;
                        onlineConnecting = false;
                        onlineConnected = true;
                        onlineMode = true;
                        if (phase == Phase.PLAYING) {
                            sendWsJoin(selectedSkin);
                        }
                    });
        } catch (Throwable ignored) {
            onlineConnecting = false;
            onlineConnected = false;
            onlineMode = false;
        }
    }

    private void sendWsJoin(int skin) {
        WebSocket ws = activeWs;
        if (ws == null || ws.isOutputClosed()) {
            return;
        }
        try {
            ws.sendText("{\"t\":\"join\",\"skin\":" + skin + "}", true);
        } catch (Throwable ignored) {
        }
    }

    private void sendWsInput(float angle, boolean boost) {
        WebSocket ws = activeWs;
        if (ws == null || ws.isOutputClosed()) {
            return;
        }
        try {
            float rounded = Math.round(angle * 1000.0f) / 1000.0f;
            ws.sendText("{\"t\":\"in\",\"a\":" + rounded + ",\"b\":" + boost + "}", true);
        } catch (Throwable ignored) {
        }
    }

    private void closeWebSocket(boolean sendLeave) {
        wsGeneration++;
        WebSocket ws = activeWs;
        activeWs = null;
        if (ws != null) {
            try {
                if (sendLeave && !ws.isOutputClosed()) {
                    ws.sendText("{\"t\":\"leave\"}", true);
                }
            } catch (Throwable ignored) {
            }
            try {
                ws.sendClose(WebSocket.NORMAL_CLOSURE, "closed");
            } catch (Throwable ignored) {
                try {
                    ws.abort();
                } catch (Throwable ignored2) {
                }
            }
        }
    }

    private final class SlitherWsListener implements WebSocket.Listener {
        private final long gen;
        private final StringBuilder buf = new StringBuilder(4096);

        SlitherWsListener(long gen) {
            this.gen = gen;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            if (gen != wsGeneration) {
                return null;
            }
            buf.append(data);
            if (last) {
                String msg = buf.toString();
                buf.setLength(0);
                ServerSnapshot parsed = parseSnapshot(msg);
                if (parsed != null) {
                    latestSnapshot.set(parsed);
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            if (gen == wsGeneration) {
                onlineConnected = false;
                onlineMode = false;
                onlineConnecting = false;
                activeWs = null;
            }
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            if (gen == wsGeneration) {
                onlineConnected = false;
                onlineMode = false;
                onlineConnecting = false;
                activeWs = null;
            }
        }
    }

    private static ServerSnapshot parseSnapshot(String raw) {
        try {
            JsonElement rootEl = JsonParser.parseString(raw);
            if (rootEl == null || !rootEl.isJsonObject()) {
                return null;
            }
            JsonObject obj = rootEl.getAsJsonObject();
            if (!obj.has("t") || !"s".equals(obj.get("t").getAsString())) {
                return null;
            }
            ServerSnapshot snap = new ServerSnapshot();
            if (obj.has("you") && obj.get("you").isJsonObject()) {
                JsonObject you = obj.getAsJsonObject("you");
                snap.youId = str(you, "id", "");
                snap.youAlive = bool(you, "alive", false);
                snap.youLen = integer(you, "len", 16);
                snap.youRank = integer(you, "rank", 1);
                snap.totalSnakes = integer(you, "total", 1);
                snap.youX = flt(you, "x", 0.0f);
                snap.youY = flt(you, "y", 0.0f);
                snap.youAngle = flt(you, "a", 0.0f);
                snap.killer = str(you, "killer", "");
                snap.youInvuln = bool(you, "inv", false);
            }
            if (obj.has("snakes") && obj.get("snakes").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("snakes")) {
                    if (!el.isJsonObject()) {
                        continue;
                    }
                    JsonObject so = el.getAsJsonObject();
                    RenderSnake rs = new RenderSnake();
                    rs.id = str(so, "id", "");
                    rs.name = str(so, "n", "Snake");
                    rs.skin = Math.floorMod(integer(so, "sk", 0), SKIN_COUNT);
                    rs.boosting = bool(so, "b", false);
                    rs.invulnerable = bool(so, "inv", false);
                    rs.radius = flt(so, "r", 14.0f);
                    rs.angle = flt(so, "a", 0.0f);
                    rs.isLocal = rs.id.equals(snap.youId);
                    if (so.has("p") && so.get("p").isJsonArray()) {
                        JsonArray pa = so.getAsJsonArray("p");
                        int pairs = pa.size() / 2;
                        rs.points = new float[pairs * 2];
                        rs.pointCount = pairs;
                        for (int i = 0; i < pairs * 2; i++) {
                            rs.points[i] = pa.get(i).getAsFloat();
                        }
                        if (pairs >= 2 && !so.has("a")) {
                            rs.angle = (float) Math.atan2(rs.points[1] - rs.points[3], rs.points[0] - rs.points[2]);
                        }
                    }
                    snap.snakes.add(rs);
                }
            }
            if (obj.has("foods") && obj.get("foods").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("foods")) {
                    if (!el.isJsonArray()) {
                        continue;
                    }
                    JsonArray fa = el.getAsJsonArray();
                    if (fa.size() < 5) {
                        continue;
                    }
                    RenderFood rf = new RenderFood();
                    rf.id = fa.get(0).getAsInt();
                    rf.x = fa.get(1).getAsFloat();
                    rf.y = fa.get(2).getAsFloat();
                    rf.value = fa.get(3).getAsInt();
                    rf.colorIndex = Math.floorMod(fa.get(4).getAsInt(), ORB_COLOR_COUNT);
                    snap.foods.add(rf);
                }
            }
            if (obj.has("lb") && obj.get("lb").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("lb")) {
                    if (!el.isJsonArray()) {
                        continue;
                    }
                    JsonArray la = el.getAsJsonArray();
                    if (la.size() < 2) {
                        continue;
                    }
                    String name = la.get(0).getAsString();
                    int len = la.get(1).getAsInt();
                    snap.leaderboard.add(new LeaderboardEntry(name, len, false));
                }
            }
            if (obj.has("mm") && obj.get("mm").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("mm")) {
                    if (!el.isJsonArray()) {
                        continue;
                    }
                    JsonArray ma = el.getAsJsonArray();
                    if (ma.size() < 2) {
                        continue;
                    }
                    snap.minimap.add(new MinimapDot(ma.get(0).getAsFloat(), ma.get(1).getAsFloat(), false));
                }
            }
            return snap;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void applyOnlineSnapshot(ServerSnapshot snap, float dt) {
        totalSnakes = Math.max(1, snap.totalSnakes);
        if (snap.youAlive) {
            onlineSawAlive = true;
            if (snap.youLen > lastOnlineLen + 1) {
                SlitherSoundEngine.playEat();
            }
            lastOnlineLen = snap.youLen;
            currentLength = Math.max(1, snap.youLen);
            playerRank = Math.max(1, snap.youRank);
        } else if (phase == Phase.PLAYING && onlineSawAlive) {
            triggerGameOver(snap.killer == null || snap.killer.isBlank() ? "Another Snake" : snap.killer);
        }

        float camLerp = Math.min(1.0f, dt * 11.5f);
        cameraX += (snap.youX - cameraX) * camLerp;
        cameraY += (snap.youY - cameraY) * camLerp;

        float segLerp = Math.min(1.0f, dt * 14.0f);
        Map<String, RenderSnake> nextMap = new HashMap<>(snap.snakes.size() * 2);
        renderSnakes.clear();
        for (int i = 0; i < snap.snakes.size(); i++) {
            RenderSnake incoming = snap.snakes.get(i);
            RenderSnake prev = interpSnakes.get(incoming.id);
            RenderSnake smooth = new RenderSnake();
            smooth.id = incoming.id;
            smooth.name = incoming.name;
            smooth.skin = incoming.skin;
            smooth.boosting = incoming.boosting;
            smooth.invulnerable = incoming.invulnerable;
            smooth.isLocal = incoming.isLocal;
            smooth.radius = prev != null ? prev.radius + (incoming.radius - prev.radius) * segLerp : incoming.radius;
            smooth.angle = prev != null ? lerpAngle(prev.angle, incoming.angle, segLerp) : incoming.angle;
            smooth.pointCount = incoming.pointCount;
            smooth.points = new float[incoming.pointCount * 2];
            if (prev != null && prev.pointCount > 0 && incoming.pointCount > 0) {
                for (int p = 0; p < incoming.pointCount; p++) {
                    int prevIdx = Math.min(prev.pointCount - 1, p);
                    float px = prev.points[prevIdx * 2];
                    float py = prev.points[prevIdx * 2 + 1];
                    float tx = incoming.points[p * 2];
                    float ty = incoming.points[p * 2 + 1];
                    float d2 = (tx - px) * (tx - px) + (ty - py) * (ty - py);
                    if (d2 > 220.0f * 220.0f) {
                        smooth.points[p * 2] = tx;
                        smooth.points[p * 2 + 1] = ty;
                    } else {
                        smooth.points[p * 2] = px + (tx - px) * segLerp;
                        smooth.points[p * 2 + 1] = py + (ty - py) * segLerp;
                    }
                }
            } else {
                System.arraycopy(incoming.points, 0, smooth.points, 0, incoming.pointCount * 2);
            }
            nextMap.put(smooth.id, smooth);
            renderSnakes.add(smooth);
        }
        interpSnakes.clear();
        interpSnakes.putAll(nextMap);

        renderFoods.clear();
        renderFoods.addAll(snap.foods);

        leaderboard.clear();
        for (int i = 0; i < snap.leaderboard.size(); i++) {
            LeaderboardEntry e = snap.leaderboard.get(i);
            boolean isMe = e.name.equalsIgnoreCase(playerUsername);
            leaderboard.add(new LeaderboardEntry(e.name, e.length, isMe));
        }

        minimapDots.clear();
        minimapDots.addAll(snap.minimap);
        if (snap.youAlive) {
            minimapDots.add(new MinimapDot(snap.youX / ARENA_RADIUS, snap.youY / ARENA_RADIUS, true));
        }
    }

    private void initLocalWorld(boolean spawnPlayer) {
        localSnakes.clear();
        localFoods.clear();
        nextLocalFoodId = 1;
        populateLocalAmbientFood();
        for (int i = 0; i < LOCAL_BOT_COUNT; i++) {
            float starterMass = START_MASS + rng.nextInt(54);
            LocalSnake bot = createLocalSnake("b_" + i, BOT_NAMES[i % BOT_NAMES.length], i % SKIN_COUNT, true, starterMass);
            bot.botRole = i % 3;
            localSnakes.add(bot);
        }
        if (spawnPlayer) {
            LocalSnake player = createLocalSnake("local_player", playerUsername, selectedSkin, false, START_MASS);
            localSnakes.add(player);
            cameraX = player.x;
            cameraY = player.y;
            targetAngle = player.angle;
        } else if (!localSnakes.isEmpty()) {
            cameraX = 0.0f;
            cameraY = 0.0f;
        }
        localWorldReady = true;
        rebuildLocalRenderView();
    }

    private float[] findLocalSafeSpawn() {
        float bestX = 0.0f;
        float bestY = 0.0f;
        float bestDistSq = -1.0f;
        float maxR = ARENA_RADIUS - 360.0f;
        for (int attempt = 0; attempt < 22; attempt++) {
            float a = rng.nextFloat() * (float) (Math.PI * 2.0);
            float r = (float) Math.sqrt(rng.nextFloat()) * maxR;
            float cx = (float) Math.cos(a) * r;
            float cy = (float) Math.sin(a) * r;
            float nearestSq = 1e12f;
            for (int s = 0; s < localSnakes.size(); s++) {
                LocalSnake other = localSnakes.get(s);
                if (!other.alive) {
                    continue;
                }
                int step = Math.max(1, other.path.size() / 16);
                for (int i = 0; i < other.path.size(); i += step) {
                    float[] pt = other.path.get(i);
                    float dx = cx - pt[0];
                    float dy = cy - pt[1];
                    float d2 = dx * dx + dy * dy;
                    if (d2 < nearestSq) {
                        nearestSq = d2;
                    }
                }
            }
            if (nearestSq > bestDistSq) {
                bestDistSq = nearestSq;
                bestX = cx;
                bestY = cy;
            }
            if (nearestSq >= 340.0f * 340.0f) {
                break;
            }
        }
        return new float[] { bestX, bestY };
    }

    private LocalSnake createLocalSnake(String id, String name, int skin, boolean isBot, float mass) {
        float[] pos = findLocalSafeSpawn();
        float angle = (float) Math.atan2(-pos[1], -pos[0]) + (rng.nextFloat() - 0.5f) * 1.4f;
        float radius = computeRadius(mass);
        float bodyLen = targetBodyLength(mass);
        float segStep = Math.max(5.5f, radius * 0.45f);
        int segCount = Math.max(12, (int) (bodyLen / segStep));
        LocalSnake s = new LocalSnake();
        s.id = id;
        s.name = name;
        s.skin = skin;
        s.isBot = isBot;
        s.alive = true;
        s.x = pos[0];
        s.y = pos[1];
        s.angle = angle;
        s.targetAngle = angle;
        s.mass = mass;
        s.radius = radius;
        s.invulnTimer = 1.5f;
        s.botDecisionTimer = 0.10f + rng.nextFloat() * 0.20f;
        s.botWanderAngle = angle;
        s.botAggression = 0.45f + rng.nextFloat() * 0.55f;
        s.botRole = isBot ? rng.nextInt(3) : 0;
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        for (int i = 0; i < segCount; i++) {
            s.path.add(new float[] { s.x - cos * i * segStep, s.y - sin * i * segStep });
        }
        return s;
    }

    private void populateLocalAmbientFood() {
        int ambient = 0;
        for (int i = 0; i < localFoods.size(); i++) {
            if (!localFoods.get(i).loot) {
                ambient++;
            }
        }
        while (ambient < AMBIENT_FOOD_TARGET && localFoods.size() < MAX_TOTAL_FOOD) {
            float a = rng.nextFloat() * (float) (Math.PI * 2.0);
            float r = (float) Math.sqrt(rng.nextFloat()) * (ARENA_RADIUS - 90.0f);
            float roll = rng.nextFloat();
            int val = roll < 0.14f ? 3 : (roll < 0.45f ? 2 : 1);
            LocalFood orb = new LocalFood();
            orb.id = nextLocalFoodId++;
            orb.x = (float) Math.cos(a) * r;
            orb.y = (float) Math.sin(a) * r;
            orb.val = val;
            orb.col = rng.nextInt(ORB_COLOR_COUNT);
            orb.loot = false;
            localFoods.add(orb);
            ambient++;
        }
    }

    private void spawnLocalFood(float x, float y, int val, int col, boolean loot) {
        if (localFoods.size() >= MAX_TOTAL_FOOD) {
            for (int i = 0; i < localFoods.size(); i++) {
                if (!localFoods.get(i).loot) {
                    localFoods.remove(i);
                    break;
                }
            }
            if (localFoods.size() >= MAX_TOTAL_FOOD) {
                return;
            }
        }
        float dist = (float) Math.hypot(x, y);
        if (dist > ARENA_RADIUS - 35.0f) {
            float sc = (ARENA_RADIUS - 35.0f) / dist;
            x *= sc;
            y *= sc;
        }
        LocalFood orb = new LocalFood();
        orb.id = nextLocalFoodId++;
        orb.x = x;
        orb.y = y;
        orb.val = val;
        orb.col = Math.floorMod(col, ORB_COLOR_COUNT);
        orb.loot = loot;
        localFoods.add(orb);
    }

    private void dropLocalCorpseLoot(LocalSnake s) {
        int n = s.path.size();
        if (n == 0) {
            return;
        }
        int dropCount = Math.min(54, Math.max(8, (int) (s.mass * 0.36f)));
        int valPerOrb = Math.min(8, Math.max(4, Math.round((s.mass * 0.72f) / dropCount)));
        for (int i = 0; i < dropCount; i++) {
            int idx = Math.min(n - 1, (i * n) / dropCount);
            float[] pt = s.path.get(idx);
            float jr = rng.nextFloat() * Math.max(8.0f, s.radius * 0.85f);
            float ja = rng.nextFloat() * (float) (Math.PI * 2.0);
            spawnLocalFood(
                    pt[0] + (float) Math.cos(ja) * jr,
                    pt[1] + (float) Math.sin(ja) * jr,
                    valPerOrb,
                    (s.skin + (i % 3)) % ORB_COLOR_COUNT,
                    true
            );
        }
    }

    private void stepLocalSimulation(float dt) {
        populateLocalAmbientFood();

        for (int i = 0; i < localSnakes.size(); i++) {
            LocalSnake s = localSnakes.get(i);
            if (!s.alive) {
                if (s.isBot) {
                    s.respawnTimer -= dt;
                    if (s.respawnTimer <= 0.0f) {
                        LocalSnake fresh = createLocalSnake(s.id, s.name, s.skin, true, START_MASS + rng.nextInt(48));
                        localSnakes.set(i, fresh);
                    }
                }
                continue;
            }
            if (s.invulnTimer > 0.0f) {
                s.invulnTimer = Math.max(0.0f, s.invulnTimer - dt);
            }
            if (s.isBot) {
                updateLocalBotAI(s, dt);
            } else {
                s.targetAngle = targetAngle;
                s.boosting = playerBoosting && s.mass > MIN_BOOST_MASS;
            }
            advanceLocalSnake(s, dt);
        }

        handleLocalFood();
        handleLocalCollisions();

        LocalSnake player = findLocalPlayer();
        if (player != null && player.alive) {
            currentLength = Math.max(1, (int) Math.floor(player.mass));
            float camLerp = Math.min(1.0f, dt * 10.5f);
            cameraX += (player.x - cameraX) * camLerp;
            cameraY += (player.y - cameraY) * camLerp;
        } else if (phase == Phase.TITLE) {
            float orbitX = (float) Math.cos(animClock * 0.14f) * 460.0f;
            float orbitY = (float) Math.sin(animClock * 0.11f) * 320.0f;
            cameraX += (orbitX - cameraX) * Math.min(1.0f, dt * 1.5f);
            cameraY += (orbitY - cameraY) * Math.min(1.0f, dt * 1.5f);
        }
    }

    private void updateLocalBotAI(LocalSnake bot, float dt) {
        bot.botDecisionTimer -= dt;
        if (bot.botBoostTimer > 0.0f) {
            bot.botBoostTimer = Math.max(0.0f, bot.botBoostTimer - dt);
        }

        float distCenter = (float) Math.hypot(bot.x, bot.y);
        if (distCenter > ARENA_RADIUS - 230.0f) {
            bot.targetAngle = (float) Math.atan2(-bot.y, -bot.x);
            bot.boosting = false;
            return;
        }

        float avoidX = 0.0f;
        float avoidY = 0.0f;
        float dangerScore = 0.0f;
        float nearestDangerSq = 1e12f;
        float dangerRange = 108.0f + bot.radius * 2.5f;
        float dangerRangeSq = dangerRange * dangerRange;
        float fx = (float) Math.cos(bot.angle);
        float fy = (float) Math.sin(bot.angle);

        LocalSnake nearestPrey = null;
        float nearestPreySq = (bot.botRole == 0 ? 600.0f : (bot.botRole == 1 ? 360.0f : 300.0f));
        nearestPreySq *= nearestPreySq;

        for (int s = 0; s < localSnakes.size(); s++) {
            LocalSnake other = localSnakes.get(s);
            if (!other.alive || other == bot) {
                continue;
            }
            float hdx = other.x - bot.x;
            float hdy = other.y - bot.y;
            float hd2 = hdx * hdx + hdy * hdy;
            if (other.invulnTimer <= 0.1f && hd2 < nearestPreySq && hd2 > 55.0f * 55.0f) {
                nearestPreySq = hd2;
                nearestPrey = other;
            }
            int step = other.path.size() > 36 ? 2 : 1;
            for (int i = 0; i < other.path.size(); i += step) {
                float[] pt = other.path.get(i);
                float dx = pt[0] - bot.x;
                float dy = pt[1] - bot.y;
                float d2 = dx * dx + dy * dy;
                if (d2 > dangerRangeSq || d2 < 1.0f) {
                    continue;
                }
                float d = (float) Math.sqrt(d2);
                float dot = (dx * fx + dy * fy) / d;
                float closeFloor = bot.radius + other.radius + 32.0f;
                if (dot < -0.22f && d > closeFloor) {
                    continue;
                }
                if (d2 < nearestDangerSq) {
                    nearestDangerSq = d2;
                }
                float proximity = (dangerRange - d) / dangerRange;
                float coneMul = dot > 0.35f ? 2.1f : (dot > -0.1f ? 1.1f : 0.65f);
                float w = proximity * coneMul;
                avoidX -= (dx / d) * w;
                avoidY -= (dy / d) * w;
                dangerScore += w;
            }
        }

        if (dangerScore > 0.68f) {
            bot.targetAngle = (float) Math.atan2(avoidY, avoidX);
            bot.boosting = nearestDangerSq < 74.0f * 74.0f && bot.mass > 22.0f;
            return;
        }

        if (bot.botDecisionTimer <= 0.0f) {
            bot.botDecisionTimer = 0.14f + rng.nextFloat() * 0.18f;

            LocalFood bestFood = null;
            float bestFoodScore = -1.0f;
            LocalFood bestLoot = null;
            float bestLootScore = -1.0f;
            for (int i = 0; i < localFoods.size(); i++) {
                LocalFood orb = localFoods.get(i);
                float dx = orb.x - bot.x;
                float dy = orb.y - bot.y;
                float d2 = dx * dx + dy * dy;
                if (d2 > 640.0f * 640.0f) {
                    continue;
                }
                float score = (orb.loot ? orb.val * 5.0f : orb.val) / ((float) Math.sqrt(d2) + 42.0f);
                if (orb.loot && score > bestLootScore) {
                    bestLootScore = score;
                    bestLoot = orb;
                }
                if (score > bestFoodScore) {
                    bestFoodScore = score;
                    bestFood = orb;
                }
            }

            if (bot.botRole == 0 && nearestPrey != null && bot.mass > 18.0f) {
                float preyDist = (float) Math.sqrt(nearestPreySq);
                float lead = Math.min(185.0f, 70.0f + preyDist * 0.32f);
                float pfCos = (float) Math.cos(nearestPrey.angle);
                float pfSin = (float) Math.sin(nearestPrey.angle);
                float sideCross = (bot.x - nearestPrey.x) * pfSin - (bot.y - nearestPrey.y) * pfCos;
                float sidePush = (sideCross >= 0.0f ? -1.0f : 1.0f) * Math.min(48.0f, preyDist * 0.18f);
                float aimX = nearestPrey.x + pfCos * lead - pfSin * sidePush;
                float aimY = nearestPrey.y + pfSin * lead + pfCos * sidePush;
                bot.botWanderAngle = (float) Math.atan2(aimY - bot.y, aimX - bot.x);
                if (preyDist < 360.0f && bot.mass > 22.0f) {
                    bot.botBoostTimer = 0.40f + rng.nextFloat() * 0.45f;
                }
            } else if (bot.botRole == 1 && nearestPrey != null && bot.mass > 19.0f) {
                float preyDist = (float) Math.sqrt(nearestPreySq);
                float pfCos = (float) Math.cos(nearestPrey.angle);
                float pfSin = (float) Math.sin(nearestPrey.angle);
                float interceptX = nearestPrey.x + pfCos * Math.min(130.0f, preyDist * 0.42f);
                float interceptY = nearestPrey.y + pfSin * Math.min(130.0f, preyDist * 0.42f);
                bot.botWanderAngle = (float) Math.atan2(interceptY - bot.y, interceptX - bot.x);
                if (preyDist < 260.0f && bot.mass > 22.0f && rng.nextFloat() < 0.72f) {
                    bot.botBoostTimer = 0.35f + rng.nextFloat() * 0.35f;
                }
            } else if (bot.botRole == 2 && bestLoot != null) {
                bot.botWanderAngle = (float) Math.atan2(bestLoot.y - bot.y, bestLoot.x - bot.x);
                if (bot.mass > 21.0f && rng.nextFloat() < 0.68f) {
                    bot.botBoostTimer = 0.45f + rng.nextFloat() * 0.45f;
                }
            } else if (bot.botRole == 2 && nearestPrey != null && bot.mass > 24.0f && rng.nextFloat() < 0.55f) {
                float aimX = nearestPrey.x + (float) Math.cos(nearestPrey.angle) * 110.0f;
                float aimY = nearestPrey.y + (float) Math.sin(nearestPrey.angle) * 110.0f;
                bot.botWanderAngle = (float) Math.atan2(aimY - bot.y, aimX - bot.x);
                bot.botBoostTimer = 0.38f + rng.nextFloat() * 0.35f;
            } else if (bestFood != null) {
                bot.botWanderAngle = (float) Math.atan2(bestFood.y - bot.y, bestFood.x - bot.x);
                if (bestFood.loot && bot.mass > 23.0f && rng.nextFloat() < 0.55f) {
                    bot.botBoostTimer = 0.40f + rng.nextFloat() * 0.40f;
                }
            } else {
                bot.botWanderAngle = wrapAngle(bot.angle + (rng.nextFloat() - 0.5f) * 1.15f);
            }
        }

        bot.targetAngle = bot.botWanderAngle;
        bot.boosting = bot.botBoostTimer > 0.0f && bot.mass > 21.0f;
    }

    private void advanceLocalSnake(LocalSnake s, float dt) {
        s.radius = computeRadius(s.mass);
        float maxTurn = (4.65f / (1.0f + (s.radius - 13.0f) * 0.045f)) * dt;
        float diff = wrapAngle(s.targetAngle - s.angle);
        if (Math.abs(diff) <= maxTurn) {
            s.angle = s.targetAngle;
        } else {
            s.angle = wrapAngle(s.angle + Math.signum(diff) * maxTurn);
        }

        boolean canBoost = s.boosting && s.mass > MIN_BOOST_MASS;
        s.boosting = canBoost;
        float boostSpeed = s.isBot ? BOT_BOOST_SPEED : PLAYER_BOOST_SPEED;
        float speed = canBoost ? boostSpeed : BASE_SPEED;
        float stepDist = speed * dt;
        s.x += (float) Math.cos(s.angle) * stepDist;
        s.y += (float) Math.sin(s.angle) * stepDist;

        if (canBoost) {
            float drain = BOOST_MASS_DRAIN * dt;
            s.mass = Math.max(MIN_BOOST_MASS, s.mass - drain);
            s.boostDropAccum += drain;
            if (s.boostDropAccum >= 2.2f) {
                s.boostDropAccum -= 2.2f;
                float[] tail = s.path.isEmpty() ? new float[] { s.x, s.y } : s.path.get(s.path.size() - 1);
                spawnLocalFood(
                        tail[0] + (rng.nextFloat() - 0.5f) * 8.0f,
                        tail[1] + (rng.nextFloat() - 0.5f) * 8.0f,
                        2,
                        s.skin % ORB_COLOR_COUNT,
                        false
                );
            }
        }

        if (s.path.isEmpty() || distSq(s.x, s.y, s.path.get(0)[0], s.path.get(0)[1]) >= 25.0f) {
            s.path.add(0, new float[] { s.x, s.y });
        } else {
            s.path.get(0)[0] = s.x;
            s.path.get(0)[1] = s.y;
        }

        float maxLen = targetBodyLength(s.mass);
        float accLen = 0.0f;
        int keepCount = s.path.size();
        for (int i = 1; i < s.path.size(); i++) {
            float[] prev = s.path.get(i - 1);
            float[] cur = s.path.get(i);
            float seg = (float) Math.hypot(cur[0] - prev[0], cur[1] - prev[1]);
            if (accLen + seg >= maxLen) {
                float remain = maxLen - accLen;
                if (seg > 0.001f) {
                    float t = remain / seg;
                    cur[0] = prev[0] + (cur[0] - prev[0]) * t;
                    cur[1] = prev[1] + (cur[1] - prev[1]) * t;
                }
                keepCount = i + 1;
                break;
            }
            accLen += seg;
        }
        while (s.path.size() > keepCount) {
            s.path.remove(s.path.size() - 1);
        }
    }

    private void handleLocalFood() {
        for (int sIdx = 0; sIdx < localSnakes.size(); sIdx++) {
            LocalSnake s = localSnakes.get(sIdx);
            if (!s.alive) {
                continue;
            }
            float pullR = s.radius + 26.0f;
            float pullRSq = pullR * pullR;
            float eatR = s.radius + 11.0f;
            float eatRSq = eatR * eatR;

            Iterator<LocalFood> it = localFoods.iterator();
            while (it.hasNext()) {
                LocalFood orb = it.next();
                float dx = s.x - orb.x;
                float dy = s.y - orb.y;
                float d2 = dx * dx + dy * dy;
                if (d2 <= eatRSq) {
                    s.mass += orb.val * 0.85f;
                    if (!s.isBot) {
                        SlitherSoundEngine.playEat();
                    }
                    it.remove();
                } else if (d2 <= pullRSq) {
                    orb.x += dx * 0.25f;
                    orb.y += dy * 0.25f;
                }
            }
        }
    }

    private void handleLocalCollisions() {
        List<LocalSnake> dead = new ArrayList<>();
        List<String> killers = new ArrayList<>();

        for (int i = 0; i < localSnakes.size(); i++) {
            LocalSnake s = localSnakes.get(i);
            if (!s.alive) {
                continue;
            }
            if (Math.hypot(s.x, s.y) + s.radius >= ARENA_RADIUS) {
                dead.add(s);
                killers.add("Arena Wall");
                continue;
            }
            if (s.invulnTimer > 0.0f) {
                continue;
            }
            String hitBy = null;
            for (int j = 0; j < localSnakes.size(); j++) {
                LocalSnake other = localSnakes.get(j);
                if (!other.alive || other == s || other.invulnTimer > 0.0f) {
                    continue;
                }
                float hitDist = s.radius * 0.72f + other.radius * 0.82f;
                float hitDistSq = hitDist * hitDist;
                for (int k = 0; k < other.path.size(); k++) {
                    float[] pt = other.path.get(k);
                    float dx = s.x - pt[0];
                    float dy = s.y - pt[1];
                    if (dx * dx + dy * dy < hitDistSq) {
                        hitBy = other.name;
                        break;
                    }
                }
                if (hitBy != null) {
                    break;
                }
            }
            if (hitBy != null) {
                dead.add(s);
                killers.add(hitBy);
            }
        }

        for (int i = 0; i < dead.size(); i++) {
            LocalSnake victim = dead.get(i);
            if (!victim.alive) {
                continue;
            }
            victim.alive = false;
            victim.killer = killers.get(i);
            dropLocalCorpseLoot(victim);
            if (victim.isBot) {
                victim.respawnTimer = 1.2f + rng.nextFloat() * 0.8f;
            } else if (phase == Phase.PLAYING) {
                currentLength = Math.max(1, (int) Math.floor(victim.mass));
                triggerGameOver(victim.killer);
            }
        }
    }

    private void rebuildLocalRenderView() {
        List<LocalSnake> alive = new ArrayList<>();
        for (int i = 0; i < localSnakes.size(); i++) {
            LocalSnake s = localSnakes.get(i);
            if (s.alive) {
                alive.add(s);
            }
        }
        alive.sort(Comparator.comparingDouble((LocalSnake s) -> -s.mass));
        totalSnakes = Math.max(1, alive.size());

        leaderboard.clear();
        for (int i = 0; i < alive.size(); i++) {
            LocalSnake s = alive.get(i);
            if (!s.isBot) {
                playerRank = i + 1;
            }
            if (i < 5) {
                leaderboard.add(new LeaderboardEntry(s.name, (int) Math.floor(s.mass), !s.isBot));
            }
        }

        minimapDots.clear();
        renderSnakes.clear();
        float viewR = 1160.0f;
        float viewRSq = viewR * viewR;

        for (int i = 0; i < alive.size(); i++) {
            LocalSnake s = alive.get(i);
            minimapDots.add(new MinimapDot(s.x / ARENA_RADIUS, s.y / ARENA_RADIUS, !s.isBot));

            boolean near = false;
            int step = Math.max(1, s.path.size() / 10);
            for (int k = 0; k < s.path.size(); k += step) {
                float[] pt = s.path.get(k);
                float dx = pt[0] - cameraX;
                float dy = pt[1] - cameraY;
                if (dx * dx + dy * dy <= viewRSq) {
                    near = true;
                    break;
                }
            }
            if (!near) {
                continue;
            }

            RenderSnake rs = new RenderSnake();
            rs.id = s.id;
            rs.name = s.name;
            rs.skin = s.skin;
            rs.boosting = s.boosting;
            rs.invulnerable = s.invulnTimer > 0.0f;
            rs.isLocal = !s.isBot;
            rs.radius = s.radius;
            rs.angle = s.angle;
            int n = s.path.size();
            int sampleCount = Math.min(n, 64);
            rs.points = new float[sampleCount * 2];
            rs.pointCount = sampleCount;
            if (n <= sampleCount) {
                for (int k = 0; k < n; k++) {
                    float[] pt = s.path.get(k);
                    rs.points[k * 2] = pt[0];
                    rs.points[k * 2 + 1] = pt[1];
                }
            } else {
                for (int k = 0; k < sampleCount; k++) {
                    int idx = Math.min(n - 1, Math.round((k * (n - 1.0f)) / (sampleCount - 1.0f)));
                    float[] pt = s.path.get(idx);
                    rs.points[k * 2] = pt[0];
                    rs.points[k * 2 + 1] = pt[1];
                }
            }
            renderSnakes.add(rs);
        }

        renderFoods.clear();
        for (int i = 0; i < localFoods.size(); i++) {
            LocalFood f = localFoods.get(i);
            float dx = f.x - cameraX;
            float dy = f.y - cameraY;
            if (dx * dx + dy * dy > viewRSq) {
                continue;
            }
            RenderFood rf = new RenderFood();
            rf.id = f.id;
            rf.x = f.x;
            rf.y = f.y;
            rf.value = f.val;
            rf.colorIndex = f.col;
            renderFoods.add(rf);
        }
    }

    private LocalSnake findLocalPlayer() {
        for (int i = 0; i < localSnakes.size(); i++) {
            LocalSnake s = localSnakes.get(i);
            if (!s.isBot) {
                return s;
            }
        }
        return null;
    }

    private void triggerGameOver(String killerName) {
        if (phase == Phase.GAME_OVER) {
            return;
        }
        phase = Phase.GAME_OVER;
        killedBy = (killerName == null || killerName.isBlank()) ? "Arena Wall" : killerName;
        deathInputLockTimer = DEATH_INPUT_LOCK_DURATION;
        gameOverTimer = 0.0f;
        flashTimer = 0.28f;
        shakeTimer = 0.26f;
        playerBoosting = false;
        prevBoosting = false;
        SlitherSoundEngine.playDie();
        recordRunStats();
        version++;
    }

    private void recordRunStats() {
        if (runRecorded) {
            return;
        }
        runRecorded = true;
        gamesPlayed++;
        if (currentLength > bestLength) {
            bestLength = currentLength;
            newBest = true;
        }
        saveAccountStats();
    }

    private String resolveWsBaseUrl() {
        if (customWsBaseUrl != null && !customWsBaseUrl.isBlank()) {
            return customWsBaseUrl;
        }
        try {
            Class<?> clientCls = Class.forName("com.strenthphone.StrenthphoneClient");
            Object relay = clientCls.getMethod("relay").invoke(null);
            if (relay != null) {
                Method m = relay.getClass().getMethod("wsBaseUrl");
                Object res = m.invoke(relay);
                if (res instanceof String s && !s.isBlank()) {
                    return s;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String resolveAccessToken() {
        if (customAccessToken != null && !customAccessToken.isBlank()) {
            return customAccessToken;
        }
        try {
            Class<?> clientCls = Class.forName("com.strenthphone.StrenthphoneClient");
            Object relay = clientCls.getMethod("relay").invoke(null);
            if (relay != null) {
                Method m = relay.getClass().getMethod("accessToken");
                Object res = m.invoke(relay);
                if (res instanceof String s && !s.isBlank()) {
                    return s;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Path resolveSavePath() {
        try {
            Class<?> fl = Class.forName("net.fabricmc.loader.api.FabricLoader");
            Object inst = fl.getMethod("getInstance").invoke(null);
            if (inst != null) {
                Object dir = inst.getClass().getMethod("getConfigDir").invoke(inst);
                if (dir instanceof Path p) {
                    return p.resolve("strenthphone_slither.json");
                }
            }
        } catch (Throwable ignored) {
        }
        return Path.of(System.getProperty("strenthphone.slither.save", "strenthphone_slither.json"));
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
            bestLength = Math.max(0, stats.bestLength);
            gamesPlayed = Math.max(0, stats.gamesPlayed);
            selectedSkin = Math.floorMod(stats.selectedSkin, SKIN_COUNT);
        } else {
            bestLength = 0;
            gamesPlayed = 0;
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
        stats.bestLength = Math.max(0, bestLength);
        stats.gamesPlayed = Math.max(0, gamesPlayed);
        stats.selectedSkin = Math.floorMod(selectedSkin, SKIN_COUNT);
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

    private static float computeRadius(float mass) {
        return 13.0f + (float) Math.min(18.0, Math.log1p(Math.max(0.0, mass - 10.0) * 0.08) * 4.5);
    }

    private static float targetBodyLength(float mass) {
        return 76.0f + mass * 2.55f;
    }

    private static float wrapAngle(float a) {
        float r = a;
        while (r > Math.PI) {
            r -= (float) (Math.PI * 2.0);
        }
        while (r < -Math.PI) {
            r += (float) (Math.PI * 2.0);
        }
        return r;
    }

    private static float lerpAngle(float a, float b, float t) {
        return wrapAngle(a + wrapAngle(b - a) * t);
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : def;
    }

    private static boolean bool(JsonObject o, String key, boolean def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsBoolean() : def;
    }

    private static int integer(JsonObject o, String key, int def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : def;
    }

    private static float flt(JsonObject o, String key, float def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsFloat() : def;
    }

    public int stateHash() {
        int h = version;
        h = 31 * h + phase.ordinal();
        h = 31 * h + currentLength;
        h = 31 * h + bestLength;
        h = 31 * h + selectedSkin;
        h = 31 * h + Math.round(cameraX);
        h = 31 * h + Math.round(cameraY);
        h = 31 * h + (onlineMode && onlineConnected ? 1 : 0);
        return h;
    }
}
