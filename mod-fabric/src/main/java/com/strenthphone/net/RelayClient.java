package com.strenthphone.net;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.authlib.yggdrasil.YggdrasilEnvironment;
import com.mojang.authlib.yggdrasil.response.KeyPairResponse;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.phone.FaceTimeAppState;
import com.strenthphone.phone.MessagesDataStore;
import com.strenthphone.phone.MineTokAppState;
import com.strenthphone.phone.MineTokVideo;
import com.strenthphone.phone.PhoneAppState;
import com.strenthphone.phone.PhoneDataStore;
import com.strenthphone.ui.PhoneNotificationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.session.Session;
import net.minecraft.network.encryption.NetworkEncryptionUtils;
import net.minecraft.text.Text;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.BiConsumer;

public final class RelayClient {
    public record PeerInfo(String uuid, String username, String ed25519Pub, String x25519Pub, boolean online) {}
    public record RemotePhoneState(
            boolean phoneOut,
            int caseColor,
            boolean placed,
            boolean inShare,
            boolean landscape,
            double placedX,
            double placedY,
            double placedZ,
            float placedYaw,
            long updatedAtMs
    ) {}

    private static final long REMOTE_PHONE_TTL_MS = 95_000L;
    private static final long PHONE_STATE_HEARTBEAT_MS = 55_000L;
    private static final long FRIENDS_REFRESH_COOLDOWN_MS = 60_000L;
    private static final long MAX_BACKOFF_MS = 600_000L;
    private static final long AUTH_REJECT_RETRY_MS = 120_000L;
    private static final long WORLD_LEAVE_GRACE_MS = 15_000L;
    private static final long WS_DROP_GRACE_MS = 10_000L;

    private static final String PRIMARY_BASE_URL = "https://api.legacy-mc.xyz";
    private static final String FALLBACK_BASE_URL = "https://strenthphone-api.strenthphone.workers.dev";
    private static final String PRIMARY_WS_URL = "wss://api.legacy-mc.xyz/v1/ws";
    private static final String FALLBACK_WS_URL = "wss://strenthphone-api.strenthphone.workers.dev/v1/ws";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final IdentityKeyStore identityStore;
    private final RelayTransport transport = new RelayTransport();
    private final ScheduledExecutorService executor = Executors.newScheduledThreadPool(4, r -> {
        Thread t = new Thread(r, "strenthphone-relay");
        t.setDaemon(true);
        return t;
    });

    private final Map<String, PeerInfo> peerByUuid = new ConcurrentHashMap<>();
    private final Map<String, PeerInfo> peerByName = new ConcurrentHashMap<>();
    private final List<PeerInfo> friendPeers = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final Map<String, RemotePhoneState> remotePhoneStates = new ConcurrentHashMap<>();
    private final Set<String> notifiedPhonePeers = ConcurrentHashMap.newKeySet();
    private final Set<String> ackedReadMessageIds = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean authenticating = new AtomicBoolean(false);
    private final AtomicBoolean connectingWs = new AtomicBoolean(false);

    private volatile boolean lastSentPhoneOut = false;
    private volatile boolean lastSentPlaced = false;
    private volatile boolean lastSentInShare = false;
    private volatile boolean lastSentLandscape;
    private volatile double lastSentPlacedX = 0.0;
    private volatile double lastSentPlacedY = 0.0;
    private volatile double lastSentPlacedZ = 0.0;
    private volatile int lastSentCaseColor = 0x1C1C1E;
    private volatile long lastPhoneBroadcastMs = 0L;
    private volatile long lastPeerScanMs = 0L;

    private volatile String accessToken = null;
    private volatile long tokenExpiresAt = 0L;
    private volatile String selfUuid = null;
    private volatile String selfUsername = null;
    private volatile String connectionStatus = "Connecting...";
    private volatile RelayTransport.SocketSession webSocket = null;
    private volatile String activeChatPeer = null;
    private volatile boolean started = false;
    private volatile boolean usingFallbackEndpoint = false;
    private volatile long nextConnectAttemptMs = 0L;
    private volatile int consecutiveFailures = 0;
    private volatile long authRetryAfterMs = 0L;
    private volatile long callOutOfWorldSinceMs = 0L;
    private volatile long callWsDownSinceMs = 0L;
    private volatile long lastFriendsSyncMs = 0L;
    private volatile boolean initialSyncCompleted = false;
    private record CachedProfileCertificate(
            String uuid,
            PrivateKey privateKey,
            byte[] publicKeyDer,
            byte[] certificateSignature,
            long expiresAtMillis
    ) {}

    private volatile JsonObject cachedTurnConfig = null;
    private volatile long cachedTurnExpiresAtMs = 0L;
    private volatile CachedProfileCertificate cachedProfileCert = null;

    public RelayClient(IdentityKeyStore identityStore) {
        this.identityStore = identityStore;
    }

    public void start() {
        if (started) {
            return;
        }
        started = true;
        StrenthphoneClient.LOGGER.info("RelayClient starting ({})", baseUrl());
        executor.scheduleWithFixedDelay(this::tickMaintenance, 1L, 30L, TimeUnit.SECONDS);
    }

    public boolean isConnected() {
        RelayTransport.SocketSession ws = webSocket;
        return accessToken != null && ws != null && ws.isOpen();
    }

    public String connectionStatus() {
        return connectionStatus;
    }

    public String selfUuid() {
        return selfUuid;
    }

    public String accessToken() {
        return accessToken;
    }

    public String wsBaseUrl() {
        return usingFallbackEndpoint ? "wss://strenthphone-api.strenthphone.workers.dev" : "wss://api.legacy-mc.xyz";
    }

    public void setActiveChatPeer(String username) {
        this.activeChatPeer = username;
    }

    public void triggerConnectNow() {
        resetBackoff();
        executor.execute(this::ensureAuthenticatedAndConnected);
    }

    private void resetBackoff() {
        consecutiveFailures = 0;
        nextConnectAttemptMs = 0L;
        authRetryAfterMs = 0L;
    }

    private void scheduleBackoff(long minDelayMs) {
        int fails = Math.min(6, consecutiveFailures + 1);
        consecutiveFailures = fails;
        long expDelay = 30_000L << Math.min(4, fails - 1);
        long delay = Math.min(MAX_BACKOFF_MS, Math.max(minDelayMs, expDelay));
        nextConnectAttemptMs = System.currentTimeMillis() + delay;
    }

    private static long parseRetryAfterMs(RelayTransport.HttpResult resp, long fallbackMs) {
        if (resp == null) {
            return fallbackMs;
        }
        return resp.header("Retry-After")
                .filter(v -> v.matches("[0-9]{1,4}"))
                .map(v -> Math.max(15_000L, Math.min(MAX_BACKOFF_MS, Long.parseLong(v) * 1000L)))
                .orElse(fallbackMs);
    }

    private void tickMaintenance() {
        ensureAuthenticatedAndConnected();
        sendWsText("ping");
    }

    private void ensureAuthenticatedAndConnected() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) {
            return;
        }
        Session session = mc.getSession();
        if (session == null || session.getUuidOrNull() == null) {
            connectionStatus = "Offline session";
            return;
        }
        String mcToken = session.getAccessToken();
        if (mcToken == null || mcToken.isBlank() || mcToken.equals("0")) {
            connectionStatus = "Mojang account required";
            return;
        }
        long now = System.currentTimeMillis();
        if (authRetryAfterMs > 0L && now < authRetryAfterMs) {
            return;
        }
        String cleanUuid = session.getUuidOrNull().toString().replace("-", "").toLowerCase(Locale.ENGLISH);
        String username = session.getUsername();
        if (accessToken == null || now + 3_600_000L >= tokenExpiresAt) {
            if (!tryRestoreCachedSession(cleanUuid, username, now)) {
                if (now < nextConnectAttemptMs) {
                    return;
                }
                if (!authenticateSync(mc, session)) {
                    return;
                }
            }
        }
        if (webSocket == null) {
            if (now < nextConnectAttemptMs) {
                return;
            }
            connectWebSocket();
        }
    }

    private boolean tryRestoreCachedSession(String cleanUuid, String username, long now) {
        IdentityKeyStore.LocalIdentity id = identityStore.getIdentity(cleanUuid);
        if (id == null || id.accessToken == null || id.accessToken.isBlank()) {
            return false;
        }
        if (id.ed25519Pub == null || id.ed25519Pub.isBlank() || id.x25519Pub == null || id.x25519Pub.isBlank()) {
            return false;
        }
        if (now + 3_600_000L >= id.tokenExpiresAt) {
            return false;
        }
        if (id.cachedUsername == null || !id.cachedUsername.equalsIgnoreCase(username)) {
            return false;
        }
        this.accessToken = id.accessToken;
        RelayTransport.HttpResult meResp = sendJsonRaw("GET", baseUrl() + "/v1/auth/me", null, true);
        if (meResp == null) {
            this.accessToken = null;
            this.tokenExpiresAt = 0L;
            return false;
        }
        if (meResp.statusCode() == 401 || meResp.statusCode() == 403 || meResp.statusCode() == 404) {
            StrenthphoneClient.LOGGER.warn("Cached relay session rejected (HTTP {}); re-authenticating", meResp.statusCode());
            identityStore.clearSession(cleanUuid);
            this.accessToken = null;
            this.tokenExpiresAt = 0L;
            return false;
        }
        JsonObject me = meResp.statusCode() == 200 ? parseObject(meResp.bodyText()) : null;
        if (me == null) {
            this.accessToken = null;
            this.tokenExpiresAt = 0L;
            return false;
        }
        try {
            String serverEd = me.has("ed25519Pub") && !me.get("ed25519Pub").isJsonNull() ? me.get("ed25519Pub").getAsString().trim() : "";
            String serverX = me.has("x25519Pub") && !me.get("x25519Pub").isJsonNull() ? me.get("x25519Pub").getAsString().trim() : "";
            if (!id.ed25519Pub.trim().equals(serverEd) || !id.x25519Pub.trim().equals(serverX)) {
                StrenthphoneClient.LOGGER.warn("Cached session public key mismatch with relay; clearing token to re-authenticate");
                identityStore.clearSession(cleanUuid);
                this.accessToken = null;
                this.tokenExpiresAt = 0L;
                return false;
            }
            if (me.has("privacyMode") && !me.get("privacyMode").isJsonNull() && me.has("allowFriendRequests") && !me.get("allowFriendRequests").isJsonNull()) {
                identityStore.saveSyncedPrivacy(cleanUuid, me.get("privacyMode").getAsString(), me.get("allowFriendRequests").getAsBoolean());
            }
        } catch (Exception e) {
            this.accessToken = null;
            this.tokenExpiresAt = 0L;
            return false;
        }
        this.tokenExpiresAt = id.tokenExpiresAt;
        this.selfUuid = cleanUuid;
        this.selfUsername = id.cachedUsername;
        this.connectionStatus = "Connecting...";
        boolean airplane = StrenthphoneClient.config().isAirplaneMode();
        boolean allowReq = StrenthphoneClient.phoneData().isAllowFriendRequests();
        String desiredPrivacy = airplane ? "DND" : "FRIENDS_ONLY";
        if (!desiredPrivacy.equals(id.syncedPrivacyMode)
                || id.syncedAllowFriendRequests == null
                || id.syncedAllowFriendRequests != allowReq) {
            updatePrivacyInternal(airplane, allowReq);
        }
        return true;
    }

    private boolean authenticateSync(MinecraftClient mc, Session session) {
        if (!authenticating.compareAndSet(false, true)) {
            return false;
        }
        try {
            UUID rawUuid = session.getUuidOrNull();
            if (rawUuid == null) {
                connectionStatus = "Offline session";
                return false;
            }
            String cleanUuid = rawUuid.toString().replace("-", "").toLowerCase(Locale.ENGLISH);
            String username = session.getUsername();

            RelayTransport.HttpResult challengeResp = sendJsonRaw("GET", baseUrl() + "/v1/auth/challenge", null, false);
            if (challengeResp == null) {
                connectionStatus = "Relay unreachable";
                scheduleBackoff(30_000L);
                return false;
            }
            if (challengeResp.statusCode() == 429) {
                connectionStatus = "Server busy";
                scheduleBackoff(parseRetryAfterMs(challengeResp, 60_000L));
                return false;
            }
            JsonObject challenge = challengeResp.statusCode() >= 200 && challengeResp.statusCode() < 300
                    ? parseObject(challengeResp.bodyText()) : null;
            if (challenge == null || !challenge.has("serverId") || !challenge.has("challengeToken")) {
                connectionStatus = "Relay unreachable";
                scheduleBackoff(30_000L);
                return false;
            }
            String serverId = challenge.get("serverId").getAsString();
            String challengeToken = challenge.get("challengeToken").getAsString();

            IdentityKeyStore.LocalIdentity id = identityStore.getOrCreateIdentity(cleanUuid);
            PrivateKey edPriv = CryptoBox.decodeEd25519Private(id.ed25519Priv);
            String toSign = "strenthphone:" + serverId + ":" + cleanUuid + ":" + id.x25519Pub;
            String signature = CryptoBox.signEd25519(edPriv, toSign);

            JsonObject body = new JsonObject();
            body.addProperty("username", username);
            body.addProperty("uuid", cleanUuid);
            body.addProperty("serverId", serverId);
            body.addProperty("challengeToken", challengeToken);
            body.addProperty("ed25519Pub", id.ed25519Pub);
            body.addProperty("x25519Pub", id.x25519Pub);
            body.addProperty("signature", signature);
            JsonObject proof = null;
            if (challenge.has("profileProofVersion") && challenge.get("profileProofVersion").getAsInt() == 1) {
                try {
                    proof = createProfileProof(mc, id, challengeToken, cleanUuid);
                } catch (Exception e) {
                    StrenthphoneClient.LOGGER.warn("Profile proof unavailable, falling back to joinServer: {}", e.getMessage());
                }
            }
            if (proof != null) {
                body.add("profileProof", proof);
            } else {
                connectionStatus = "Connecting...";
                mc.getApiServices().sessionService().joinServer(rawUuid, session.getAccessToken(), serverId);
            }

            RelayTransport.HttpResult rawAuth = sendJsonRaw("POST", baseUrl() + "/v1/auth/mojang", body, false);
            if (rawAuth == null) {
                StrenthphoneClient.LOGGER.warn("Relay /v1/auth/mojang returned null response");
                connectionStatus = "Relay unreachable";
                scheduleBackoff(30_000L);
                return false;
            }
            if (rawAuth.statusCode() == 429) {
                connectionStatus = "Server busy";
                scheduleBackoff(parseRetryAfterMs(rawAuth, 60_000L));
                return false;
            }
            if (rawAuth.statusCode() < 200 || rawAuth.statusCode() >= 300) {
                StrenthphoneClient.LOGGER.warn("Relay /v1/auth/mojang HTTP {}: {}", rawAuth.statusCode(), rawAuth.bodyText());
                JsonObject rejection = parseObject(rawAuth.bodyText());
                connectionStatus = rejection != null && rejection.has("mojangStatus")
                        ? "Mojang verification failed (" + rejection.get("mojangStatus").getAsString() + ")"
                        : "Auth rejected (" + rawAuth.statusCode() + ")";
                if (rawAuth.statusCode() == 401 || rawAuth.statusCode() == 403) {
                    authRetryAfterMs = System.currentTimeMillis() + AUTH_REJECT_RETRY_MS;
                } else {
                    scheduleBackoff(30_000L);
                }
                return false;
            }
            JsonObject authResp = parseObject(rawAuth.bodyText());
            if (authResp == null || !authResp.has("accessToken")) {
                StrenthphoneClient.LOGGER.warn("Relay /v1/auth/mojang missing accessToken: {}", rawAuth.bodyText());
                connectionStatus = "Auth rejected";
                scheduleBackoff(60_000L);
                return false;
            }

            this.accessToken = authResp.get("accessToken").getAsString();
            this.tokenExpiresAt = authResp.get("expiresAt").getAsLong();
            this.selfUuid = authResp.get("uuid").getAsString();
            this.selfUsername = authResp.get("username").getAsString();
            this.connectionStatus = "Online";
            resetBackoff();
            StrenthphoneClient.LOGGER.info("Relay authenticated as {} ({})", this.selfUsername, this.selfUuid);

            String serverPrivacy = authResp.has("privacyMode") ? authResp.get("privacyMode").getAsString() : "FRIENDS_ONLY";
            boolean serverAllowReq = !authResp.has("allowFriendRequests") || authResp.get("allowFriendRequests").getAsBoolean();
            identityStore.saveSession(this.selfUuid, this.accessToken, this.tokenExpiresAt, this.selfUsername, serverPrivacy, serverAllowReq);

            boolean airplane = StrenthphoneClient.config().isAirplaneMode();
            boolean allowReq = StrenthphoneClient.phoneData().isAllowFriendRequests();
            String desiredPrivacy = airplane ? "DND" : "FRIENDS_ONLY";
            if (!desiredPrivacy.equals(serverPrivacy) || allowReq != serverAllowReq) {
                updatePrivacyInternal(airplane, allowReq);
            }
            syncFriendsSync();
            syncGroupsSync();
            syncMessagesSync();
            syncGroupMessagesSync();
            initialSyncCompleted = true;
            return true;
        } catch (Exception e) {
            StrenthphoneClient.LOGGER.warn("Relay authentication failed: {}", e.getMessage());
            connectionStatus = "Offline (" + e.getClass().getSimpleName() + ")";
            scheduleBackoff(30_000L);
            return false;
        } finally {
            authenticating.set(false);
        }
    }

    private JsonObject createProfileProof(MinecraftClient mc, IdentityKeyStore.LocalIdentity identity, String challenge, String uuid) throws Exception {
        CachedProfileCertificate cert = resolveProfileCertificate(mc, uuid);
        if (cert == null || cert.expiresAtMillis() <= System.currentTimeMillis()) {
            connectionStatus = "Minecraft profile certificate unavailable";
            return null;
        }
        JsonObject profile = getJson("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid + "?unsigned=false", false);
        if (profile == null || !profile.has("properties")) {
            connectionStatus = "Minecraft profile unavailable";
            return null;
        }
        for (JsonElement element : profile.getAsJsonArray("properties")) {
            JsonObject property = element.getAsJsonObject();
            if (!"textures".equals(property.get("name").getAsString()) || !property.has("signature")) {
                continue;
            }
            String message = String.join("\n", "strenthphone:api.legacy-mc.xyz:profile:v1", challenge, uuid, identity.ed25519Pub, identity.x25519Pub);
            Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(cert.privateKey());
            signer.update(message.getBytes(StandardCharsets.UTF_8));
            Base64.Encoder base64 = Base64.getEncoder();
            JsonObject proof = new JsonObject();
            proof.addProperty("publicKey", base64.encodeToString(cert.publicKeyDer()));
            proof.addProperty("expiresAt", cert.expiresAtMillis());
            proof.addProperty("certificate", base64.encodeToString(cert.certificateSignature()));
            proof.addProperty("signature", base64.encodeToString(signer.sign()));
            proof.addProperty("textures", property.get("value").getAsString());
            proof.addProperty("texturesSignature", property.get("signature").getAsString());
            return proof;
        }
        connectionStatus = "Signed Minecraft profile unavailable";
        return null;
    }

    private CachedProfileCertificate resolveProfileCertificate(MinecraftClient mc, String uuid) {
        long now = System.currentTimeMillis();
        CachedProfileCertificate cached = cachedProfileCert;
        if (cached != null && uuid.equals(cached.uuid()) && cached.expiresAtMillis() > now + 60_000L) {
            return cached;
        }
        String mcToken = mc.getSession().getAccessToken();
        try {
            YggdrasilAuthenticationService auth = new YggdrasilAuthenticationService(mc.getNetworkProxy(), YggdrasilEnvironment.PROD.getEnvironment());
            KeyPairResponse certificate = auth.createUserApiService(mcToken).getKeyPair();
            if (certificate != null && certificate.keyPair() != null && certificate.publicKeySignature() != null) {
                long expiresAt = Instant.parse(certificate.expiresAt()).toEpochMilli();
                if (expiresAt > now) {
                    PrivateKey priv = NetworkEncryptionUtils.decodeRsaPrivateKeyPem(certificate.keyPair().privateKey());
                    byte[] pubDer = NetworkEncryptionUtils.decodeRsaPublicKeyPem(certificate.keyPair().publicKey()).getEncoded();
                    ByteBuffer issuerSignature = certificate.publicKeySignature().duplicate();
                    byte[] sigBytes = new byte[issuerSignature.remaining()];
                    issuerSignature.get(sigBytes);
                    CachedProfileCertificate resolved = new CachedProfileCertificate(uuid, priv, pubDer, sigBytes, expiresAt);
                    cachedProfileCert = resolved;
                    return resolved;
                }
            }
        } catch (Exception e) {
            StrenthphoneClient.LOGGER.warn("Authlib key pair unavailable, using direct certificate endpoint: {}", e.getMessage());
        }
        CachedProfileCertificate direct = fetchDirectProfileCertificate(mcToken, uuid);
        if (direct != null) {
            cachedProfileCert = direct;
        }
        return direct;
    }

    private CachedProfileCertificate fetchDirectProfileCertificate(String mcAccessToken, String uuid) {
        if (mcAccessToken == null || mcAccessToken.isBlank() || mcAccessToken.equals("0")) {
            return null;
        }
        try {
            Map<String, String> headers = new HashMap<>();
            headers.put("Authorization", "Bearer " + mcAccessToken);
            headers.put("Accept", "application/json");
            RelayTransport.HttpResult resp = transport.send(
                    "POST",
                    "https://api.minecraftservices.com/player/certificates",
                    headers,
                    new byte[0],
                    15_000
            );
            if (resp == null || resp.statusCode() < 200 || resp.statusCode() >= 300) {
                return null;
            }
            JsonObject obj = parseObject(resp.bodyText());
            if (obj == null || !obj.has("keyPair") || !obj.get("keyPair").isJsonObject()
                    || !obj.has("publicKeySignatureV2") || !obj.has("expiresAt")) {
                return null;
            }
            JsonObject kp = obj.getAsJsonObject("keyPair");
            if (!kp.has("privateKey") || !kp.has("publicKey")) {
                return null;
            }
            long expiresAt = Instant.parse(obj.get("expiresAt").getAsString()).toEpochMilli();
            if (expiresAt <= System.currentTimeMillis()) {
                return null;
            }
            byte[] privDer = decodePemDer(kp.get("privateKey").getAsString());
            byte[] pubDerRaw = decodePemDer(kp.get("publicKey").getAsString());
            byte[] sigV2 = Base64.getDecoder().decode(obj.get("publicKeySignatureV2").getAsString().trim());
            KeyFactory kf = KeyFactory.getInstance("RSA");
            PrivateKey priv = kf.generatePrivate(new PKCS8EncodedKeySpec(privDer));
            byte[] pubDer = kf.generatePublic(new X509EncodedKeySpec(pubDerRaw)).getEncoded();
            return new CachedProfileCertificate(uuid, priv, pubDer, sigV2, expiresAt);
        } catch (Exception e) {
            StrenthphoneClient.LOGGER.warn("Direct Minecraft certificate fetch failed: {}", e.getMessage());
            return null;
        }
    }

    private static byte[] decodePemDer(String pem) {
        StringBuilder sb = new StringBuilder(pem.length());
        for (String line : pem.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("-----")) {
                continue;
            }
            sb.append(trimmed);
        }
        return Base64.getDecoder().decode(sb.toString());
    }

    private void connectWebSocket() {
        String token = this.accessToken;
        if (token == null || !connectingWs.compareAndSet(false, true)) {
            return;
        }
        try {
            String wsUrl = wsUrl() + "?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
            transport.connectWebSocket(wsUrl, new WsListener());
        } catch (Exception e) {
            connectingWs.set(false);
            this.webSocket = null;
        }
    }

    public void syncAllAsync() {
        executor.execute(() -> {
            if (accessToken == null) {
                ensureAuthenticatedAndConnected();
                return;
            }
            syncFriendsSync();
            syncGroupsSync();
            syncMessagesSync();
            syncGroupMessagesSync();
        });
    }

    public void refreshFriendsAsync() {
        if (accessToken != null && System.currentTimeMillis() - lastFriendsSyncMs >= FRIENDS_REFRESH_COOLDOWN_MS) {
            executor.execute(this::syncFriendsSync);
        }
    }

    public void refreshFriendsForGameAsync() {
        if (accessToken != null && System.currentTimeMillis() - lastFriendsSyncMs >= 8_000L) {
            executor.execute(this::syncFriendsSync);
        }
    }

    public List<PeerInfo> onlineFriends() {
        List<PeerInfo> list = new ArrayList<>();
        for (PeerInfo p : friendPeers) {
            if (p != null && p.online()) {
                list.add(p);
            }
        }
        list.sort(java.util.Comparator.comparing(PeerInfo::username, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public void sendTttSignalAsync(String peerUuid, String type, String inviteId, int cell) {
        if (peerUuid == null || peerUuid.isEmpty() || type == null || inviteId == null || inviteId.isEmpty()) {
            return;
        }
        executor.execute(() -> {
            if (accessToken == null || webSocket == null || !webSocket.isOpen()) {
                ensureAuthenticatedAndConnected();
            }
            JsonObject frame = new JsonObject();
            frame.addProperty("type", type);
            frame.addProperty("toUuid", peerUuid);
            frame.addProperty("inviteId", inviteId);
            if (cell >= 0 && cell <= 8) {
                frame.addProperty("cell", cell);
            }
            sendWsJson(frame);
        });
    }

    public void sendFriendRequestAsync(String username, BiConsumer<Boolean, String> feedback) {
        executor.execute(() -> {
            if (accessToken == null) {
                resetBackoff();
                ensureAuthenticatedAndConnected();
                if (accessToken == null) {
                    MinecraftClient.getInstance().execute(() -> feedback.accept(false, connectionStatus));
                    return;
                }
            }
            JsonObject req = new JsonObject();
            req.addProperty("username", username == null ? "" : username.trim());
            RelayTransport.HttpResult resp = sendJsonRaw("POST", baseUrl() + "/v1/friends/request", req, true);
            if (resp == null) {
                MinecraftClient.getInstance().execute(() -> feedback.accept(false, "Request unconfirmed. Check your connection."));
                return;
            }
            JsonObject json = parseObject(resp.bodyText());
            String status = json != null && json.has("status") ? json.get("status").getAsString() : "";
            if (resp.statusCode() >= 200 && resp.statusCode() < 300 && ("PENDING".equals(status) || "FRIEND".equals(status))) {
                String resolvedName = json.has("username") ? json.get("username").getAsString() : username;
                String message = "FRIEND".equals(status) ? "You are friends with " + resolvedName
                        : resp.statusCode() == 201 ? "Request sent to " + resolvedName : "Request already pending for " + resolvedName;
                MinecraftClient.getInstance().execute(() -> feedback.accept(true, message));
                syncFriendsSync();
                return;
            }
            String err = json != null && json.has("error") ? json.get("error").getAsString() : "Request failed";
            MinecraftClient.getInstance().execute(() -> feedback.accept(false, err));
        });
    }

    public void respondFriendRequestAsync(String username, boolean accept) {
        executor.execute(() -> {
            if (accessToken == null) {
                return;
            }
            PeerInfo peer = resolvePeerSync(username);
            if (peer == null) {
                return;
            }
            JsonObject req = new JsonObject();
            req.addProperty("targetUuid", peer.uuid());
            req.addProperty("accept", accept);
            postJson(baseUrl() + "/v1/friends/respond", req, true);
            syncFriendsSync();
        });
    }

    public void removeFriendAsync(String username) {
        deleteFriendAsync(username, false);
    }

    public void unblockPlayerAsync(String username) {
        deleteFriendAsync(username, true);
    }

    private void deleteFriendAsync(String username, boolean unblock) {
        String knownUuid = StrenthphoneClient.phoneData().uuidForUsername(username);
        executor.execute(() -> {
            if (accessToken == null) {
                friendChangeFailed(null);
                return;
            }
            String uuid = knownUuid;
            if (uuid == null && !unblock) {
                PeerInfo peer = resolvePeerSync(username);
                if (peer != null) {
                    uuid = peer.uuid();
                }
            }
            if (uuid == null) {
                friendChangeFailed(null);
                syncFriendsSync();
                return;
            }
            String path = unblock ? "/v1/friends/block/" : "/v1/friends/";
            finishFriendChange(sendJsonRaw("DELETE", baseUrl() + path + uuid, null, true));
        });
    }

    public void blockPlayerAsync(String username) {
        String uuid = StrenthphoneClient.phoneData().uuidForUsername(username);
        executor.execute(() -> {
            if (accessToken == null) {
                friendChangeFailed(null);
                return;
            }
            JsonObject req = new JsonObject();
            if (uuid != null) {
                req.addProperty("targetUuid", uuid);
            } else {
                req.addProperty("username", username);
            }
            finishFriendChange(sendJsonRaw("POST", baseUrl() + "/v1/friends/block", req, true));
        });
    }

    private void finishFriendChange(RelayTransport.HttpResult response) {
        if (!successful(response)) {
            friendChangeFailed(response);
        }
        syncFriendsSync();
    }

    private void friendChangeFailed(RelayTransport.HttpResult response) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String message = response != null && response.statusCode() == 429
                ? "Slow down a bit and try again." : "Couldn't update Contacts. Try again.";
        mc.execute(() -> {
            if (mc.player != null) {
                mc.inGameHud.getChatHud().addMessage(Text.literal(message));
            }
        });
    }

    private static boolean successful(RelayTransport.HttpResult response) {
        return response != null && response.statusCode() >= 200 && response.statusCode() < 300;
    }

    private static String sendFailure(RelayTransport.HttpResult response) {
        if (response == null) {
            return "Not sent";
        }
        if (response.statusCode() == 429) {
            return response.header("Retry-After").filter(seconds -> seconds.matches("[0-9]{1,3}"))
                    .map(seconds -> "Too fast. Try again in " + seconds + "s").orElse("Too fast. Try again shortly.");
        }
        if (response.statusCode() == 403) {
            return "Can't send to this player";
        }
        return "Not sent";
    }

    private void setSendStatus(String id, String label) {
        if (id != null) {
            MinecraftClient.getInstance().execute(() ->
                StrenthphoneClient.messages().updateMessageStatuses(List.of(id), label));
        }
    }

    private boolean sendMessage(JsonObject body, String id, Consumer<String> onResult) {
        RelayTransport.HttpResult response = sendJsonRaw("POST", baseUrl() + "/v1/messages/send", body, true);
        if (successful(response)) {
            setSendStatus(id, "Sent");
            return true;
        }
        String label = sendFailure(response);
        setSendStatus(id, label);
        if (onResult != null) {
            notifyUi(onResult, label);
        }
        return false;
    }

    public void updatePrivacyAsync(boolean airplaneMode, boolean allowFriendRequests) {
        executor.execute(() -> updatePrivacyInternal(airplaneMode, allowFriendRequests));
    }

    private void updatePrivacyInternal(boolean airplaneMode, boolean allowFriendRequests) {
        if (accessToken == null) {
            return;
        }
        String privacyMode = airplaneMode ? "DND" : "FRIENDS_ONLY";
        JsonObject req = new JsonObject();
        req.addProperty("privacyMode", privacyMode);
        req.addProperty("allowFriendRequests", allowFriendRequests);
        RelayTransport.HttpResult resp = sendJsonRaw("PATCH", baseUrl() + "/v1/auth/me", req, true);
        if (successful(resp) && selfUuid != null) {
            identityStore.saveSyncedPrivacy(selfUuid, privacyMode, allowFriendRequests);
        }
    }

    public void sendTextMessageAsync(String peerUsername, String msgId, String text) {
        executor.execute(() -> {
            if (accessToken == null || selfUuid == null || msgId == null) {
                setSendStatus(msgId, "Not sent");
                return;
            }
            PeerInfo peer = resolvePeerSync(peerUsername);
            if (peer == null) {
                setSendStatus(msgId, "Can't send to this player");
                return;
            }
            try {
                JsonObject inner = new JsonObject();
                inner.addProperty("v", 1);
                inner.addProperty("text", text);
                CryptoBox.EncryptedEnvelope env = CryptoBox.encryptMessage(
                        selfUuid,
                        peer.uuid(),
                        peer.x25519Pub(),
                        GSON.toJson(inner)
                );

                JsonObject body = new JsonObject();
                body.addProperty("id", msgId);
                body.addProperty("toUuid", peer.uuid());
                body.addProperty("ephemPub", env.ephemPub());
                body.addProperty("nonce", env.nonce());
                body.addProperty("ciphertext", env.ciphertext());

                sendMessage(body, msgId, null);
            } catch (Exception e) {
                setSendStatus(msgId, "Not sent");
                StrenthphoneClient.LOGGER.warn("Failed to encrypt/send message: {}", e.getMessage());
            }
        });
    }

    public void sendPhotoMessageAsync(String peerUsername, String msgId, Path photoPath, String caption, Consumer<String> onResult) {
        executor.execute(() -> {
            if (accessToken == null || selfUuid == null || photoPath == null) {
                setSendStatus(msgId, "Not sent");
                if (onResult != null) {
                    notifyUi(onResult, "Offline: saved locally only");
                }
                return;
            }
            PeerInfo peer = resolvePeerSync(peerUsername);
            if (peer == null) {
                setSendStatus(msgId, "Can't send to this player");
                if (onResult != null) {
                    notifyUi(onResult, "Friend key not found");
                }
                return;
            }
            try {
                byte[] compactBytes = encodeShareImage(photoPath);
                if (compactBytes == null || compactBytes.length > 760_000) {
                    setSendStatus(msgId, "Photo too large");
                    if (onResult != null) {
                        notifyUi(onResult, "Photo too large to send");
                    }
                    return;
                }

                CryptoBox.EncryptedPhoto encPhoto = CryptoBox.encryptPhoto(compactBytes);
                RelayTransport.HttpResult upResp = sendWithFallback(
                        "PUT",
                        baseUrl() + "/v1/photos/upload?toUuid=" + URLEncoder.encode(peer.uuid(), StandardCharsets.UTF_8),
                        Map.of("Authorization", "Bearer " + accessToken, "Content-Type", "application/octet-stream"),
                        encPhoto.encryptedBytes(),
                        25_000
                );
                if (!successful(upResp)) {
                    String label = sendFailure(upResp);
                    setSendStatus(msgId, label);
                    if (onResult != null) {
                        notifyUi(onResult, label);
                    }
                    return;
                }
                JsonObject upJson = parseObject(upResp.bodyText());
                if (upJson == null || !upJson.has("photoKey")) {
                    setSendStatus(msgId, "Not sent");
                    return;
                }
                String photoKey = upJson.get("photoKey").getAsString();

                JsonObject inner = new JsonObject();
                inner.addProperty("v", 1);
                inner.addProperty("text", caption == null ? "" : caption);
                inner.addProperty("photoKeyB64", encPhoto.photoKeyB64());
                inner.addProperty("photoNonceB64", encPhoto.photoNonceB64());
                inner.addProperty("fileName", photoPath.getFileName().toString());

                CryptoBox.EncryptedEnvelope env = CryptoBox.encryptMessage(
                        selfUuid,
                        peer.uuid(),
                        peer.x25519Pub(),
                        GSON.toJson(inner)
                );

                String effectiveId = msgId != null ? msgId : UUID.randomUUID().toString();
                JsonObject body = new JsonObject();
                body.addProperty("id", effectiveId);
                body.addProperty("toUuid", peer.uuid());
                body.addProperty("ephemPub", env.ephemPub());
                body.addProperty("nonce", env.nonce());
                body.addProperty("ciphertext", env.ciphertext());
                body.addProperty("photoKey", photoKey);

                if (sendMessage(body, msgId, onResult) && onResult != null) {
                    notifyUi(onResult, "Sent encrypted photo to " + peer.username() + "!");
                }
            } catch (Exception e) {
                setSendStatus(msgId, "Not sent");
                StrenthphoneClient.LOGGER.warn("Failed to send encrypted photo: {}", e.getMessage());
                if (onResult != null) {
                    notifyUi(onResult, "Failed to send photo");
                }
            }
        });
    }

    public void sendVoiceMessageAsync(String peerUsername, String msgId, Path voicePath, long durationMs, int[] waveform) {
        executor.execute(() -> {
            if (accessToken == null || selfUuid == null || voicePath == null || !Files.exists(voicePath)) {
                setSendStatus(msgId, "Not sent");
                return;
            }
            PeerInfo peer = resolvePeerSync(peerUsername);
            if (peer == null) {
                setSendStatus(msgId, "Can't send to this player");
                return;
            }
            try {
                byte[] voiceBytes = Files.readAllBytes(voicePath);
                if (voiceBytes.length < 16 || voiceBytes.length > 760_000) {
                    setSendStatus(msgId, "Not sent");
                    return;
                }
                CryptoBox.EncryptedPhoto encVoice = CryptoBox.encryptPhoto(voiceBytes);
                RelayTransport.HttpResult upResp = sendWithFallback(
                        "PUT",
                        baseUrl() + "/v1/photos/upload?toUuid=" + URLEncoder.encode(peer.uuid(), StandardCharsets.UTF_8),
                        Map.of("Authorization", "Bearer " + accessToken, "Content-Type", "application/octet-stream"),
                        encVoice.encryptedBytes(),
                        25_000
                );
                if (!successful(upResp)) {
                    setSendStatus(msgId, sendFailure(upResp));
                    return;
                }
                JsonObject upJson = parseObject(upResp.bodyText());
                if (upJson == null || !upJson.has("photoKey")) {
                    setSendStatus(msgId, "Not sent");
                    return;
                }
                String mediaKey = upJson.get("photoKey").getAsString();

                JsonObject inner = new JsonObject();
                inner.addProperty("v", 1);
                inner.addProperty("kind", "voice");
                inner.addProperty("text", "");
                inner.addProperty("voiceKeyB64", encVoice.photoKeyB64());
                inner.addProperty("voiceNonceB64", encVoice.photoNonceB64());
                inner.addProperty("voiceDurationMs", durationMs);
                inner.addProperty("fileName", voicePath.getFileName().toString());
                if (waveform != null) {
                    JsonArray arr = new JsonArray();
                    for (int wv : waveform) {
                        arr.add(wv);
                    }
                    inner.add("voiceWaveform", arr);
                }

                CryptoBox.EncryptedEnvelope env = CryptoBox.encryptMessage(
                        selfUuid,
                        peer.uuid(),
                        peer.x25519Pub(),
                        GSON.toJson(inner)
                );

                String effectiveId = msgId != null ? msgId : UUID.randomUUID().toString();
                JsonObject body = new JsonObject();
                body.addProperty("id", effectiveId);
                body.addProperty("toUuid", peer.uuid());
                body.addProperty("ephemPub", env.ephemPub());
                body.addProperty("nonce", env.nonce());
                body.addProperty("ciphertext", env.ciphertext());
                body.addProperty("photoKey", mediaKey);

                sendMessage(body, msgId, null);
            } catch (Exception e) {
                setSendStatus(msgId, "Not sent");
                StrenthphoneClient.LOGGER.warn("Failed to send encrypted voice note: {}", e.getMessage());
            }
        });
    }

    private volatile CallMedia media;
    private volatile GroupCallMedia groupMedia;

    public BufferedImage remoteVideo() {
        CallMedia call = media;
        return call == null ? null : call.remoteFrame();
    }

    public List<GroupCallMedia.PeerView> groupCallPeers() {
        GroupCallMedia gm = groupMedia;
        return gm == null ? List.of() : gm.peerViews();
    }

    public int mediaRevision() {
        GroupCallMedia gm = groupMedia;
        if (gm != null) {
            return gm.revision;
        }
        CallMedia call = media;
        return call == null ? 0 : call.revision;
    }

    public boolean isPeerMuted() {
        CallMedia call = media;
        return call != null && call.peerMuted;
    }

    public String mediaStatus() {
        GroupCallMedia gm = groupMedia;
        if (gm != null) {
            if (!gm.status.isEmpty()) {
                return gm.status;
            }
            return gm.audio.inputError.isEmpty() ? gm.audio.outputError : gm.audio.inputError;
        }
        CallMedia call = media;
        if (call == null) {
            return "";
        }
        if (!call.status.isEmpty()) {
            return call.status;
        }
        return call.audio.inputError.isEmpty() ? call.audio.outputError : call.audio.inputError;
    }

    public RemotePhoneState getRemotePhoneState(UUID playerUuid) {
        if (playerUuid == null) {
            return null;
        }
        String key = normalizeUuid(playerUuid);
        RemotePhoneState st = remotePhoneStates.get(key);
        if (st == null || !st.phoneOut()) {
            return null;
        }
        if (System.currentTimeMillis() - st.updatedAtMs() > REMOTE_PHONE_TTL_MS) {
            remotePhoneStates.remove(key, st);
            return null;
        }
        return st;
    }

    public List<RemotePhoneState> allRemotePlacedPhones() {
        if (remotePhoneStates.isEmpty()) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        List<RemotePhoneState> list = null;
        for (Map.Entry<String, RemotePhoneState> e : remotePhoneStates.entrySet()) {
            RemotePhoneState st = e.getValue();
            if (now - st.updatedAtMs() > REMOTE_PHONE_TTL_MS) {
                remotePhoneStates.remove(e.getKey(), st);
                continue;
            }
            if (st.placed()) {
                if (list == null) {
                    list = new ArrayList<>();
                }
                list.add(st);
            }
        }
        return list == null ? List.of() : list;
    }

    public List<String> friendsInShare() {
        List<String> list = new ArrayList<>();
        if (remotePhoneStates.isEmpty()) {
            return list;
        }
        long now = System.currentTimeMillis();
        PhoneDataStore store = StrenthphoneClient.phoneData();
        if (store == null) {
            return list;
        }
        for (PhoneDataStore.MutualContact contact : store.contacts()) {
            String uuid = store.uuidForUsername(contact.username());
            if (uuid == null || uuid.isEmpty()) {
                PeerInfo info = peerByName.get(contact.username().toLowerCase(Locale.ENGLISH));
                if (info != null) {
                    uuid = info.uuid();
                }
            }
            if (uuid == null || uuid.isEmpty()) {
                continue;
            }
            String norm = uuid.replace("-", "").toLowerCase(Locale.ENGLISH);
            RemotePhoneState st = remotePhoneStates.get(norm);
            if (st == null) {
                continue;
            }
            if (now - st.updatedAtMs() > REMOTE_PHONE_TTL_MS) {
                remotePhoneStates.remove(norm, st);
                continue;
            }
            if (st.inShare() && st.phoneOut()) {
                list.add(contact.username());
            }
        }
        list.sort(String.CASE_INSENSITIVE_ORDER);
        return list;
    }

    public void tickPhonePresence(MinecraftClient mc) {
        if (mc == null) {
            return;
        }
        boolean inWorld = mc.world != null && mc.player != null;
        if (!inWorld) {
            if ((lastSentPhoneOut || lastSentPlaced || lastSentInShare) && !notifiedPhonePeers.isEmpty() && isConnected()) {
                List<String> targets = new ArrayList<>(notifiedPhonePeers);
                sendPhoneStateAsync(targets, false, lastSentCaseColor, false, false, false, 0.0, 0.0, 0.0, 0.0f);
            }
            notifiedPhonePeers.clear();
            remotePhoneStates.clear();
            lastSentPhoneOut = false;
            lastSentPlaced = false;
            lastSentInShare = false;
            lastSentLandscape = false;
            return;
        }
        if (!isConnected()) {
            notifiedPhonePeers.clear();
            lastSentPhoneOut = false;
            lastSentPlaced = false;
            lastSentInShare = false;
            lastSentLandscape = false;
            return;
        }
        boolean airplane = StrenthphoneClient.config().isAirplaneMode();
        com.strenthphone.phone.CameraAppState cam = StrenthphoneClient.cameraState();
        boolean placed = !airplane && cam != null && cam.isTripodPlaced();
        com.strenthphone.ui.PhoneScreen activeScreen = StrenthphoneClient.activePhoneScreen(mc);
        boolean phoneOut = !airplane && !placed && activeScreen != null;
        boolean inShare = phoneOut && activeScreen.isInShareDiscovery();
        boolean landscape = phoneOut && activeScreen.isSlitherOpen();
        int caseColor = StrenthphoneClient.config().getCaseColor() & 0xFFFFFF;
        double px = placed ? cam.tripodX() : 0.0;
        double py = placed ? cam.tripodY() : 0.0;
        double pz = placed ? cam.tripodZ() : 0.0;
        float pyaw = placed ? cam.tripodModelYaw() : 0.0f;
        boolean active = phoneOut || placed;
        long now = System.currentTimeMillis();

        boolean posChanged = placed && (!lastSentPlaced
                || Math.abs(px - lastSentPlacedX) > 0.05
                || Math.abs(py - lastSentPlacedY) > 0.05
                || Math.abs(pz - lastSentPlacedZ) > 0.05);

        if (phoneOut != lastSentPhoneOut || placed != lastSentPlaced || inShare != lastSentInShare || landscape != lastSentLandscape || posChanged || (active && caseColor != lastSentCaseColor)) {
            List<String> nearby = collectPresenceTargets(mc, inShare || lastSentInShare);
            if (!active) {
                Set<String> notify = new LinkedHashSet<>(notifiedPhonePeers);
                notify.addAll(nearby);
                if (!notify.isEmpty()) {
                    sendPhoneStateAsync(new ArrayList<>(notify), false, caseColor, false, false, false, 0.0, 0.0, 0.0, 0.0f);
                }
                notifiedPhonePeers.clear();
            } else {
                if (!nearby.isEmpty()) {
                    sendPhoneStateAsync(nearby, phoneOut, caseColor, placed, inShare, landscape, px, py, pz, pyaw);
                }
                notifiedPhonePeers.clear();
                notifiedPhonePeers.addAll(nearby);
            }
            lastSentPhoneOut = phoneOut;
            lastSentPlaced = placed;
            lastSentInShare = inShare;
            lastSentLandscape = landscape;
            lastSentPlacedX = px;
            lastSentPlacedY = py;
            lastSentPlacedZ = pz;
            lastSentCaseColor = caseColor;
            lastPhoneBroadcastMs = now;
            lastPeerScanMs = now;
            return;
        }

        if (!active) {
            return;
        }

        if (now - lastPhoneBroadcastMs >= PHONE_STATE_HEARTBEAT_MS) {
            List<String> nearby = collectPresenceTargets(mc, inShare);
            if (!nearby.isEmpty()) {
                sendPhoneStateAsync(nearby, phoneOut, caseColor, placed, inShare, landscape, px, py, pz, pyaw);
            }
            notifiedPhonePeers.clear();
            notifiedPhonePeers.addAll(nearby);
            lastPhoneBroadcastMs = now;
            lastPeerScanMs = now;
        } else if (now - lastPeerScanMs >= 4_000L) {
            List<String> nearby = collectPresenceTargets(mc, inShare);
            List<String> newlyVisible = new ArrayList<>();
            for (String u : nearby) {
                if (!notifiedPhonePeers.contains(u)) {
                    newlyVisible.add(u);
                }
            }
            if (!newlyVisible.isEmpty()) {
                sendPhoneStateAsync(newlyVisible, phoneOut, caseColor, placed, inShare, landscape, px, py, pz, pyaw);
                notifiedPhonePeers.addAll(newlyVisible);
            }
            notifiedPhonePeers.retainAll(nearby);
            lastPeerScanMs = now;
        }
    }

    private List<String> collectPresenceTargets(MinecraftClient mc, boolean includeFriends) {
        Set<String> targets = new LinkedHashSet<>();
        if (includeFriends) {
            PhoneDataStore store = StrenthphoneClient.phoneData();
            if (store != null) {
                for (PhoneDataStore.MutualContact contact : store.contacts()) {
                    if (!contact.online()) {
                        continue;
                    }
                    String u = store.uuidForUsername(contact.username());
                    if (u == null || u.isEmpty()) {
                        PeerInfo pi = peerByName.get(contact.username().toLowerCase(Locale.ENGLISH));
                        if (pi != null) {
                            u = pi.uuid();
                        }
                    }
                    if (u != null && !u.isEmpty()) {
                        targets.add(u.replace("-", "").toLowerCase(Locale.ENGLISH));
                    }
                    if (targets.size() >= 24) {
                        return new ArrayList<>(targets);
                    }
                }
            }
        }
        for (String u : collectNearbyPlayerUuids(mc)) {
            targets.add(u);
            if (targets.size() >= 24) {
                break;
            }
        }
        return new ArrayList<>(targets);
    }

    private List<String> collectNearbyPlayerUuids(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        UUID self = mc.player.getUuid();
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (p == null || p == mc.player) {
                continue;
            }
            UUID uid = p.getUuid();
            if (uid == null || uid.equals(self)) {
                continue;
            }
            if (p.squaredDistanceTo(mc.player) > 96.0 * 96.0) {
                continue;
            }
            result.add(normalizeUuid(uid));
            if (result.size() >= 24) {
                break;
            }
        }
        return result;
    }

    private void sendPhoneStateAsync(
            List<String> targets,
            boolean phoneOut,
            int caseColor,
            boolean placed,
            boolean inShare,
            boolean landscape,
            double x,
            double y,
            double z,
            float yaw
    ) {
        if (targets == null || targets.isEmpty()) {
            return;
        }
        executor.execute(() -> {
            if (!isConnected()) {
                return;
            }
            JsonObject frame = new JsonObject();
            frame.addProperty("type", "PHONE_STATE");
            JsonArray arr = new JsonArray();
            int count = 0;
            for (String t : targets) {
                if (t != null && !t.isEmpty()) {
                    arr.add(t);
                    if (++count >= 24) {
                        break;
                    }
                }
            }
            if (count == 0) {
                return;
            }
            frame.add("toUuids", arr);
            frame.addProperty("phoneOut", phoneOut);
            frame.addProperty("landscape", landscape);
            frame.addProperty("caseColor", caseColor & 0xFFFFFF);
            frame.addProperty("placed", placed);
            frame.addProperty("inShare", inShare);
            if (placed) {
                frame.addProperty("x", x);
                frame.addProperty("y", y);
                frame.addProperty("z", z);
                frame.addProperty("yaw", yaw);
            }
            sendWsJson(frame);
        });
    }

    private static String normalizeUuid(UUID uuid) {
        return uuid.toString().replace("-", "").toLowerCase(Locale.ENGLISH);
    }

    public void tickCall(boolean inWorld) {
        PhoneAppState voice = StrenthphoneClient.phoneAppState();
        FaceTimeAppState video = StrenthphoneClient.faceTimeAppState();
        boolean videoConnected = video.callPhase == FaceTimeAppState.CallPhase.CONNECTED;
        boolean voiceConnected = voice.callPhase == PhoneAppState.CallPhase.CONNECTED;
        boolean isGroupVideo = videoConnected && video.isGroupCall();
        String id = videoConnected ? video.activeCallId : voiceConnected ? voice.activeCallId : null;
        if (id != null) {
            long now = System.currentTimeMillis();
            boolean airplane = StrenthphoneClient.config().isAirplaneMode();
            boolean shouldEnd = airplane;
            if (!shouldEnd && !inWorld) {
                if (callOutOfWorldSinceMs == 0L) {
                    callOutOfWorldSinceMs = now;
                }
                MinecraftClient mc = MinecraftClient.getInstance();
                String screenName = mc != null && mc.currentScreen != null ? mc.currentScreen.getClass().getSimpleName() : "";
                boolean onMenuScreen = screenName.contains("Title")
                        || screenName.contains("Multiplayer")
                        || screenName.contains("SelectWorld");
                if (onMenuScreen || now - callOutOfWorldSinceMs >= WORLD_LEAVE_GRACE_MS) {
                    shouldEnd = true;
                }
            } else {
                callOutOfWorldSinceMs = 0L;
            }
            if (!shouldEnd && !isConnected()) {
                if (callWsDownSinceMs == 0L) {
                    callWsDownSinceMs = now;
                }
                if (now - callWsDownSinceMs >= WS_DROP_GRACE_MS) {
                    shouldEnd = true;
                }
            } else {
                callWsDownSinceMs = 0L;
            }
            if (shouldEnd) {
                if (videoConnected) {
                    video.endCall(StrenthphoneClient.phoneData());
                } else {
                    voice.endVoiceCall();
                }
                id = null;
                isGroupVideo = false;
                callOutOfWorldSinceMs = 0L;
                callWsDownSinceMs = 0L;
            }
        } else {
            callOutOfWorldSinceMs = 0L;
            callWsDownSinceMs = 0L;
        }
        if (groupMedia != null && (!isGroupVideo || !groupMedia.callId.equals(id))) {
            GroupCallMedia old = groupMedia;
            groupMedia = null;
            old.close();
        }
        if (media != null && (isGroupVideo || !media.callId.equals(id))) {
            CallMedia old = media;
            media = null;
            old.close();
        }
        if (id == null) {
            return;
        }
        if (isGroupVideo) {
            boolean muted = video.muted;
            boolean speaker = video.speaker;
            boolean camera = video.cameraOn;
            if (groupMedia != null) {
                groupMedia.setControls(muted, speaker, camera);
                return;
            }
            String callId = id;
            String groupId = video.activeGroupId;
            try {
                GroupCallMedia gm = new GroupCallMedia(
                        callId,
                        groupId,
                        selfUuid,
                        true,
                        identityStore.getEd25519PrivateKey(selfUuid),
                        this::resolvePeerByUuidSync,
                        this::fetchTurnCredentials,
                        this::sendWsJson,
                        reason -> MinecraftClient.getInstance().execute(() -> {
                            FaceTimeAppState ft = StrenthphoneClient.faceTimeAppState();
                            if (ft.isGroupCall() && callId.equals(ft.activeCallId)) {
                                ft.endCall(StrenthphoneClient.phoneData());
                            }
                        })
                );
                gm.setControls(muted, speaker, camera);
                groupMedia = gm;
                Thread.ofVirtual().name("strenthphone-group-call").start(gm::run);
            } catch (Exception e) {
                video.endCall(StrenthphoneClient.phoneData());
            }
            return;
        }
        boolean muted = videoConnected ? video.muted : voice.callMuted;
        boolean speaker = videoConnected ? video.speaker : voice.callSpeaker;
        boolean camera = videoConnected && video.cameraOn;
        if (media != null) {
            media.setControls(muted, speaker, camera);
            return;
        }
        String callId = id;
        String name = videoConnected ? video.activeCallUser : voice.activeCallUser;
        try {
            PeerInfo peer = peerByName.get(name.toLowerCase(Locale.ENGLISH));
            if (peer == null) {
                throw new IllegalStateException("Missing peer identity");
            }
            CallMedia call = new CallMedia(callId, selfUuid, peer.uuid(), videoConnected, identityStore.getEd25519PrivateKey(selfUuid),
                    CryptoBox.decodeEd25519Public(peer.ed25519Pub()),
                    this::fetchTurnCredentials,
                    this::sendWsJson, reason -> MinecraftClient.getInstance().execute(() -> failCall(callId, name, reason)));
            call.setControls(muted, speaker, camera);
            media = call;
            Thread.ofVirtual().name("strenthphone-call").start(call::run);
        } catch (Exception e) {
            failCall(callId, name, "Media identity unavailable");
        }
    }

    private JsonObject fetchTurnCredentials(boolean forceRefresh) {
        long now = System.currentTimeMillis();
        JsonObject cached = cachedTurnConfig;
        if (!forceRefresh && cached != null && now < cachedTurnExpiresAtMs) {
            return cached;
        }
        JsonObject fresh = postJson(baseUrl() + "/v1/calls/turn-credentials", new JsonObject(), true);
        if (fresh != null && fresh.has("iceServers")) {
            long ttlSec = fresh.has("ttl") ? fresh.get("ttl").getAsLong() : 3600L;
            long cacheMs = Math.max(60_000L, Math.min(2_700_000L, ttlSec * 750L));
            cachedTurnConfig = fresh;
            cachedTurnExpiresAtMs = now + cacheMs;
        }
        return fresh;
    }

    private void failCall(String id, String name, String reason) {
        PhoneAppState voice = StrenthphoneClient.phoneAppState();
        FaceTimeAppState video = StrenthphoneClient.faceTimeAppState();
        if (!id.equals(voice.activeCallId) && !id.equals(video.activeCallId)) {
            return;
        }
        sendCallSignalAsync(name, id, "CALL_END", null);
        voice.onPeerTerminated(id, reason);
        video.onPeerTerminated(id, reason, StrenthphoneClient.phoneData());
    }

    private void closeCallsWith(String uuid) {
        PhoneNotificationManager.IncomingCallBanner incoming = StrenthphoneClient.notifications().activeCall();
        if (incoming != null && uuid.equals(incoming.callerUuid())) {
            StrenthphoneClient.notifications().dismissIncomingCallFromPeer(incoming.callId());
        }
        PhoneDataStore store = StrenthphoneClient.phoneData();
        PhoneAppState voice = StrenthphoneClient.phoneAppState();
        FaceTimeAppState video = StrenthphoneClient.faceTimeAppState();
        CallMedia call = media;
        if (call != null && uuid.equals(call.peer)) {
            media = null;
            call.close();
            voice.onPeerTerminated(call.callId, "Call Ended");
            video.onPeerTerminated(call.callId, "Call Ended", store);
        } else {
            if (uuid.equals(store.uuidForUsername(voice.activeCallUser))) {
                voice.onPeerTerminated(voice.activeCallId, "Call Ended");
            }
            if (uuid.equals(store.uuidForUsername(video.activeCallUser))) {
                video.onPeerTerminated(video.activeCallId, "Call Ended", store);
            }
        }
    }

    public void sendCallOfferAsync(String peerUsername, String callId, boolean video) {
        executor.execute(() -> {
            if (accessToken == null || peerUsername == null || callId == null) {
                return;
            }
            PeerInfo peer = resolvePeerSync(peerUsername);
            if (peer == null) {
                MinecraftClient.getInstance().execute(() -> {
                    if (video) {
                        StrenthphoneClient.faceTimeAppState().onPeerTerminated(callId, "Unavailable", StrenthphoneClient.phoneData());
                    } else {
                        StrenthphoneClient.phoneAppState().onPeerTerminated(callId, "Unavailable");
                    }
                });
                return;
            }
            JsonObject frame = new JsonObject();
            frame.addProperty("type", "CALL_OFFER");
            frame.addProperty("toUuid", peer.uuid());
            frame.addProperty("callId", callId);
            frame.addProperty("mode", video ? "video" : "voice");
            sendWsJson(frame);
        });
    }

    public void sendCallSignalAsync(String peerUsername, String callId, String signalType, String reason) {
        executor.execute(() -> {
            if (peerUsername == null || callId == null || signalType == null) {
                return;
            }
            PeerInfo peer = resolvePeerSync(peerUsername);
            if (peer != null) {
                sendWsCallSignal(peer.uuid(), callId, signalType, reason);
            }
        });
    }

    public void sendCallSignalByUuidAsync(String peerUuid, String callId, String signalType, String reason) {
        executor.execute(() -> sendWsCallSignal(peerUuid, callId, signalType, reason));
    }

    public void sendGroupCallOfferAsync(String groupId, String callId, String groupName, boolean video) {
        executor.execute(() -> {
            if (accessToken == null || groupId == null || callId == null) {
                return;
            }
            JsonObject frame = new JsonObject();
            frame.addProperty("type", "GROUP_CALL_OFFER");
            frame.addProperty("groupId", groupId);
            frame.addProperty("callId", callId);
            if (groupName != null && !groupName.isBlank()) {
                frame.addProperty("groupName", groupName);
            }
            frame.addProperty("mode", video ? "video" : "voice");
            sendWsJson(frame);
        });
    }

    public void sendGroupCallJoinAsync(String groupId, String callId, boolean video) {
        executor.execute(() -> {
            if (accessToken == null || groupId == null || callId == null) {
                return;
            }
            JsonObject frame = new JsonObject();
            frame.addProperty("type", "GROUP_CALL_JOIN");
            frame.addProperty("groupId", groupId);
            frame.addProperty("callId", callId);
            frame.addProperty("mode", video ? "video" : "voice");
            sendWsJson(frame);
        });
    }

    public void sendGroupCallLeaveAsync(String groupId, String callId) {
        executor.execute(() -> {
            if (groupId == null || callId == null) {
                return;
            }
            JsonObject frame = new JsonObject();
            frame.addProperty("type", "GROUP_CALL_LEAVE");
            frame.addProperty("groupId", groupId);
            frame.addProperty("callId", callId);
            sendWsJson(frame);
        });
    }

    public void createGroupAsync(String groupName, List<String> memberUsernames, BiConsumer<Boolean, String> callback) {
        executor.execute(() -> {
            if (accessToken == null || selfUuid == null) {
                MinecraftClient.getInstance().execute(() -> callback.accept(false, connectionStatus));
                return;
            }
            JsonArray arr = new JsonArray();
            if (memberUsernames != null) {
                for (String u : memberUsernames) {
                    PeerInfo p = resolvePeerSync(u);
                    if (p != null && !p.uuid().equals(selfUuid)) {
                        arr.add(p.uuid());
                    }
                }
            }
            if (arr.isEmpty()) {
                MinecraftClient.getInstance().execute(() -> callback.accept(false, "Select at least one friend"));
                return;
            }
            JsonObject body = new JsonObject();
            if (groupName != null && !groupName.isBlank()) {
                body.addProperty("name", groupName.trim());
            }
            body.add("memberUuids", arr);
            RelayTransport.HttpResult resp = sendJsonRaw("POST", baseUrl() + "/v1/groups", body, true);
            if (!successful(resp)) {
                JsonObject err = resp != null ? parseObject(resp.bodyText()) : null;
                String msg = err != null && err.has("error") ? err.get("error").getAsString() : "Couldn't create group";
                MinecraftClient.getInstance().execute(() -> callback.accept(false, msg));
                return;
            }
            JsonObject json = parseObject(resp.bodyText());
            String newId = json != null && json.has("group") && json.get("group").isJsonObject()
                    && json.getAsJsonObject("group").has("id")
                    ? json.getAsJsonObject("group").get("id").getAsString()
                    : "";
            syncGroupsSync();
            MinecraftClient.getInstance().execute(() -> callback.accept(true, newId));
        });
    }

    public void addGroupMembersAsync(String groupId, List<String> usernames, BiConsumer<Boolean, String> callback) {
        executor.execute(() -> {
            if (accessToken == null || groupId == null || groupId.isEmpty()) {
                if (callback != null) {
                    MinecraftClient.getInstance().execute(() -> callback.accept(false, "Offline"));
                }
                return;
            }
            JsonArray arr = new JsonArray();
            if (usernames != null) {
                for (String u : usernames) {
                    PeerInfo p = resolvePeerSync(u);
                    if (p != null) {
                        arr.add(p.uuid());
                    }
                }
            }
            if (arr.isEmpty()) {
                if (callback != null) {
                    MinecraftClient.getInstance().execute(() -> callback.accept(false, "Friend not found"));
                }
                return;
            }
            JsonObject body = new JsonObject();
            body.add("memberUuids", arr);
            RelayTransport.HttpResult resp = sendJsonRaw("POST", baseUrl() + "/v1/groups/" + URLEncoder.encode(groupId, StandardCharsets.UTF_8) + "/members", body, true);
            syncGroupsSync();
            if (callback != null) {
                boolean ok = successful(resp);
                MinecraftClient.getInstance().execute(() -> callback.accept(ok, ok ? "Added" : "Couldn't add friend"));
            }
        });
    }

    public void leaveGroupAsync(String groupId, Runnable onDone) {
        executor.execute(() -> {
            if (accessToken != null && groupId != null && !groupId.isEmpty()) {
                sendJsonRaw("DELETE", baseUrl() + "/v1/groups/" + URLEncoder.encode(groupId, StandardCharsets.UTF_8) + "/leave", null, true);
            }
            MinecraftClient.getInstance().execute(() -> {
                StrenthphoneClient.messages().removeGroup(groupId);
                if (onDone != null) {
                    onDone.run();
                }
            });
        });
    }

    public void sendGroupTextMessageAsync(String groupId, String msgId, String text) {
        executor.execute(() -> {
            if (accessToken == null || selfUuid == null || groupId == null || msgId == null) {
                setSendStatus(msgId, "Not sent");
                return;
            }
            try {
                JsonObject inner = new JsonObject();
                inner.addProperty("v", 1);
                inner.addProperty("text", text);
                sendGroupPayloadSync(groupId, msgId, GSON.toJson(inner), null, null);
            } catch (Exception e) {
                setSendStatus(msgId, "Not sent");
                StrenthphoneClient.LOGGER.warn("Failed to send group message: {}", e.getMessage());
            }
        });
    }

    public void sendGroupPhotoMessageAsync(String groupId, String msgId, Path photoPath, String caption, Consumer<String> onResult) {
        executor.execute(() -> {
            if (accessToken == null || selfUuid == null || groupId == null || photoPath == null) {
                setSendStatus(msgId, "Not sent");
                if (onResult != null) {
                    notifyUi(onResult, "Offline: saved locally only");
                }
                return;
            }
            try {
                byte[] compactBytes = encodeShareImage(photoPath);
                if (compactBytes == null || compactBytes.length > 760_000) {
                    setSendStatus(msgId, "Photo too large");
                    if (onResult != null) {
                        notifyUi(onResult, "Photo too large to send");
                    }
                    return;
                }
                CryptoBox.EncryptedPhoto encPhoto = CryptoBox.encryptPhoto(compactBytes);
                RelayTransport.HttpResult upResp = sendWithFallback(
                        "PUT",
                        baseUrl() + "/v1/photos/upload?groupId=" + URLEncoder.encode(groupId, StandardCharsets.UTF_8),
                        Map.of("Authorization", "Bearer " + accessToken, "Content-Type", "application/octet-stream"),
                        encPhoto.encryptedBytes(),
                        25_000
                );
                if (!successful(upResp)) {
                    String label = sendFailure(upResp);
                    setSendStatus(msgId, label);
                    if (onResult != null) {
                        notifyUi(onResult, label);
                    }
                    return;
                }
                JsonObject upJson = parseObject(upResp.bodyText());
                if (upJson == null || !upJson.has("photoKey")) {
                    setSendStatus(msgId, "Not sent");
                    return;
                }
                String photoKey = upJson.get("photoKey").getAsString();
                JsonObject inner = new JsonObject();
                inner.addProperty("v", 1);
                inner.addProperty("text", caption == null ? "" : caption);
                inner.addProperty("photoKeyB64", encPhoto.photoKeyB64());
                inner.addProperty("photoNonceB64", encPhoto.photoNonceB64());
                inner.addProperty("fileName", photoPath.getFileName().toString());
                sendGroupPayloadSync(groupId, msgId, GSON.toJson(inner), photoKey, onResult);
            } catch (Exception e) {
                setSendStatus(msgId, "Not sent");
                if (onResult != null) {
                    notifyUi(onResult, "Failed to send photo");
                }
            }
        });
    }

    public void sendGroupVoiceMessageAsync(String groupId, String msgId, Path voicePath, long durationMs, int[] waveform) {
        executor.execute(() -> {
            if (accessToken == null || selfUuid == null || groupId == null || voicePath == null || !Files.exists(voicePath)) {
                setSendStatus(msgId, "Not sent");
                return;
            }
            try {
                byte[] voiceBytes = Files.readAllBytes(voicePath);
                if (voiceBytes.length < 16 || voiceBytes.length > 760_000) {
                    setSendStatus(msgId, "Not sent");
                    return;
                }
                CryptoBox.EncryptedPhoto encVoice = CryptoBox.encryptPhoto(voiceBytes);
                RelayTransport.HttpResult upResp = sendWithFallback(
                        "PUT",
                        baseUrl() + "/v1/photos/upload?groupId=" + URLEncoder.encode(groupId, StandardCharsets.UTF_8),
                        Map.of("Authorization", "Bearer " + accessToken, "Content-Type", "application/octet-stream"),
                        encVoice.encryptedBytes(),
                        25_000
                );
                if (!successful(upResp)) {
                    setSendStatus(msgId, sendFailure(upResp));
                    return;
                }
                JsonObject upJson = parseObject(upResp.bodyText());
                if (upJson == null || !upJson.has("photoKey")) {
                    setSendStatus(msgId, "Not sent");
                    return;
                }
                String mediaKey = upJson.get("photoKey").getAsString();
                JsonObject inner = new JsonObject();
                inner.addProperty("v", 1);
                inner.addProperty("kind", "voice");
                inner.addProperty("text", "");
                inner.addProperty("voiceKeyB64", encVoice.photoKeyB64());
                inner.addProperty("voiceNonceB64", encVoice.photoNonceB64());
                inner.addProperty("voiceDurationMs", durationMs);
                inner.addProperty("fileName", voicePath.getFileName().toString());
                if (waveform != null) {
                    JsonArray arr = new JsonArray();
                    for (int wv : waveform) {
                        arr.add(wv);
                    }
                    inner.add("voiceWaveform", arr);
                }
                sendGroupPayloadSync(groupId, msgId, GSON.toJson(inner), mediaKey, null);
            } catch (Exception e) {
                setSendStatus(msgId, "Not sent");
            }
        });
    }

    private void sendGroupPayloadSync(String groupId, String msgId, String plainJson, String photoKey, Consumer<String> onResult) throws Exception {
        MessagesDataStore.ConversationThread thread = StrenthphoneClient.messages().findGroupThread(groupId);
        List<String> memberUuids = thread != null && thread.memberUuids != null ? new ArrayList<>(thread.memberUuids) : new ArrayList<>();
        if (memberUuids.isEmpty()) {
            syncGroupsSync();
            thread = StrenthphoneClient.messages().findGroupThread(groupId);
            if (thread != null && thread.memberUuids != null) {
                memberUuids = new ArrayList<>(thread.memberUuids);
            }
        }
        JsonArray envelopes = new JsonArray();
        IdentityKeyStore.LocalIdentity ownId = identityStore.getIdentity(selfUuid);
        for (String uuid : memberUuids) {
            if (uuid == null || uuid.isEmpty()) {
                continue;
            }
            String xPub;
            if (uuid.equals(selfUuid)) {
                xPub = ownId != null ? ownId.x25519Pub : null;
            } else {
                PeerInfo peer = resolvePeerByUuidSync(uuid);
                xPub = peer != null ? peer.x25519Pub() : null;
            }
            if (xPub == null || xPub.isEmpty()) {
                continue;
            }
            CryptoBox.EncryptedEnvelope env = CryptoBox.encryptMessage(selfUuid, uuid, xPub, plainJson);
            JsonObject item = new JsonObject();
            item.addProperty("toUuid", uuid);
            item.addProperty("ephemPub", env.ephemPub());
            item.addProperty("nonce", env.nonce());
            item.addProperty("ciphertext", env.ciphertext());
            envelopes.add(item);
        }
        if (envelopes.isEmpty()) {
            setSendStatus(msgId, "Not sent");
            return;
        }
        JsonObject body = new JsonObject();
        body.addProperty("id", msgId);
        if (photoKey != null && !photoKey.isEmpty()) {
            body.addProperty("photoKey", photoKey);
        }
        body.add("envelopes", envelopes);
        RelayTransport.HttpResult resp = sendJsonRaw(
                "POST",
                baseUrl() + "/v1/groups/" + URLEncoder.encode(groupId, StandardCharsets.UTF_8) + "/messages/send",
                body,
                true
        );
        if (successful(resp)) {
            setSendStatus(msgId, "Sent");
            if (onResult != null) {
                notifyUi(onResult, "Sent to group!");
            }
        } else {
            String label = sendFailure(resp);
            setSendStatus(msgId, label);
            if (onResult != null) {
                notifyUi(onResult, label);
            }
        }
    }

    private synchronized void syncGroupsSync() {
        JsonObject data = getJson(baseUrl() + "/v1/groups", true);
        if (data == null || !data.has("groups") || !data.get("groups").isJsonArray()) {
            return;
        }
        List<MessagesDataStore.GroupSnapshot> snapshots = new ArrayList<>();
        for (JsonElement el : data.getAsJsonArray("groups")) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject g = el.getAsJsonObject();
            String id = g.has("id") ? g.get("id").getAsString() : "";
            String name = g.has("name") ? g.get("name").getAsString() : "Group Chat";
            long updatedAt = g.has("updatedAt") ? g.get("updatedAt").getAsLong() : System.currentTimeMillis();
            List<String> uuids = new ArrayList<>();
            List<String> names = new ArrayList<>();
            if (g.has("members") && g.get("members").isJsonArray()) {
                for (JsonElement mel : g.getAsJsonArray("members")) {
                    if (!mel.isJsonObject()) {
                        continue;
                    }
                    JsonObject m = mel.getAsJsonObject();
                    String mUuid = m.get("uuid").getAsString();
                    String mName = m.get("username").getAsString();
                    String edPub = m.has("ed25519Pub") ? m.get("ed25519Pub").getAsString() : "";
                    String xPub = m.has("x25519Pub") ? m.get("x25519Pub").getAsString() : "";
                    boolean online = m.has("online") && m.get("online").getAsBoolean();
                    uuids.add(mUuid);
                    names.add(mName);
                    if (!edPub.isEmpty() && !xPub.isEmpty()) {
                        PeerInfo info = new PeerInfo(mUuid, mName, edPub, xPub, online);
                        peerByUuid.put(mUuid, info);
                        peerByName.put(mName.toLowerCase(Locale.ENGLISH), info);
                    }
                }
            }
            snapshots.add(new MessagesDataStore.GroupSnapshot(id, name, uuids, names, updatedAt));
        }
        MinecraftClient.getInstance().execute(() -> StrenthphoneClient.messages().syncGroupsFromRelay(snapshots));
    }

    private void syncGroupMessagesSync() {
        long since = Math.max(0L, StrenthphoneClient.messages().latestGroupTimestampMillis() - 60_000L);
        JsonObject data = getJson(baseUrl() + "/v1/groups/messages?since=" + since + "&limit=150", true);
        if (data == null || !data.has("messages") || !data.get("messages").isJsonArray()) {
            return;
        }
        for (JsonElement el : data.getAsJsonArray("messages")) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject row = el.getAsJsonObject();
            String id = row.get("id").getAsString();
            String groupId = row.get("groupId").getAsString();
            String fromUuid = row.get("fromUuid").getAsString();
            String fromUsername = row.has("fromUsername") && !row.get("fromUsername").isJsonNull()
                    ? row.get("fromUsername").getAsString() : null;
            String ephemPub = row.get("ephemPub").getAsString();
            String nonce = row.get("nonce").getAsString();
            String ciphertext = row.get("ciphertext").getAsString();
            String photoKey = row.has("photoKey") && !row.get("photoKey").isJsonNull() ? row.get("photoKey").getAsString() : null;
            long createdAt = row.has("createdAt") ? row.get("createdAt").getAsLong() : System.currentTimeMillis();
            processInboundEncryptedGroupMessage(id, groupId, fromUuid, fromUsername, ephemPub, nonce, ciphertext, photoKey, createdAt, false);
        }
    }

    private void processInboundEncryptedGroupMessage(
            String id,
            String groupId,
            String fromUuid,
            String fromUsernameHint,
            String ephemPub,
            String nonce,
            String ciphertext,
            String photoKey,
            long createdAt,
            boolean notifyBanner
    ) {
        try {
            if (selfUuid == null || groupId == null || groupId.isEmpty()) {
                return;
            }
            if (StrenthphoneClient.messages().findGroupThread(groupId) == null) {
                syncGroupsSync();
            }
            PrivateKey ownXPriv = identityStore.getX25519PrivateKey(selfUuid);
            String plainJson = CryptoBox.decryptMessage(ownXPriv, fromUuid, selfUuid, ephemPub, nonce, ciphertext);
            JsonObject payload = parseObject(plainJson);
            if (payload == null) {
                return;
            }
            boolean fromSelf = selfUuid.equals(fromUuid);
            String kind = payload.has("kind") ? payload.get("kind").getAsString() : "";
            String text = payload.has("text") ? payload.get("text").getAsString() : "";
            PeerInfo sender = fromSelf ? null : resolvePeerByUuidSync(fromUuid);
            String senderName = fromSelf ? (selfUsername == null ? "You" : selfUsername)
                    : (sender != null ? sender.username()
                    : (fromUsernameHint != null ? fromUsernameHint : StrenthphoneClient.phoneData().usernameForUuid(fromUuid)));
            if (senderName == null || senderName.isEmpty()) {
                senderName = "Player";
            }
            final String resolvedSender = senderName;
            String groupKey = "group:" + groupId;

            if ("voice".equals(kind) && photoKey != null && !photoKey.isEmpty()
                    && payload.has("voiceKeyB64") && payload.has("voiceNonceB64")) {
                String vKeyB64 = payload.get("voiceKeyB64").getAsString();
                String vNonceB64 = payload.get("voiceNonceB64").getAsString();
                long durMs = payload.has("voiceDurationMs") ? payload.get("voiceDurationMs").getAsLong() : 0L;
                String suggestedName = payload.has("fileName") ? payload.get("fileName").getAsString() : "voice.spv";
                int[] waveform = null;
                if (payload.has("voiceWaveform") && payload.get("voiceWaveform").isJsonArray()) {
                    JsonArray arr = payload.getAsJsonArray("voiceWaveform");
                    waveform = new int[arr.size()];
                    for (int i = 0; i < arr.size(); i++) {
                        waveform[i] = arr.get(i).getAsInt();
                    }
                }
                final int[] parsedWave = waveform;
                byte[] encBytes = downloadPhotoBytesSync(photoKey);
                if (encBytes != null) {
                    byte[] plainVoice = CryptoBox.decryptPhoto(encBytes, vKeyB64, vNonceB64);
                    StrenthphoneClient.voiceAudio().saveReceivedVoiceAsync(plainVoice, suggestedName, savedName -> {
                        MinecraftClient.getInstance().execute(() -> {
                            boolean markUnread = !fromSelf && (activeChatPeer == null || !activeChatPeer.equalsIgnoreCase(groupKey));
                            boolean added = StrenthphoneClient.messages().receiveIncomingGroupVoiceMessage(
                                    id, groupId, resolvedSender, fromSelf, savedName, durMs, parsedWave, createdAt, markUnread
                            );
                            if (added && notifyBanner && !fromSelf) {
                                MessagesDataStore.ConversationThread gt = StrenthphoneClient.messages().findGroupThread(groupId);
                                StrenthphoneClient.notifications().pushGroupMessage(
                                        groupId, gt != null ? gt.displayName() : "Group Chat", resolvedSender, "", false, true, durMs
                                );
                            }
                        });
                    });
                    return;
                }
            }

            if (photoKey != null && !photoKey.isEmpty() && payload.has("photoKeyB64") && payload.has("photoNonceB64")) {
                String pKeyB64 = payload.get("photoKeyB64").getAsString();
                String pNonceB64 = payload.get("photoNonceB64").getAsString();
                String suggestedName = payload.has("fileName") ? payload.get("fileName").getAsString() : "received.png";
                byte[] encBytes = downloadPhotoBytesSync(photoKey);
                if (encBytes != null) {
                    byte[] plainPhoto = CryptoBox.decryptPhoto(encBytes, pKeyB64, pNonceB64);
                    StrenthphoneClient.photos().saveReceivedPhotoAsync(plainPhoto, suggestedName, savedName -> {
                        MinecraftClient.getInstance().execute(() -> {
                            boolean markUnread = !fromSelf && (activeChatPeer == null || !activeChatPeer.equalsIgnoreCase(groupKey));
                            boolean added = StrenthphoneClient.messages().receiveIncomingGroupMessage(
                                    id, groupId, resolvedSender, fromSelf, text, savedName, createdAt, markUnread
                            );
                            if (added && notifyBanner && !fromSelf) {
                                MessagesDataStore.ConversationThread gt = StrenthphoneClient.messages().findGroupThread(groupId);
                                StrenthphoneClient.notifications().pushGroupMessage(
                                        groupId, gt != null ? gt.displayName() : "Group Chat", resolvedSender, text, true, false, 0L
                                );
                            }
                        });
                    });
                    return;
                }
            }

            MinecraftClient.getInstance().execute(() -> {
                boolean markUnread = !fromSelf && (activeChatPeer == null || !activeChatPeer.equalsIgnoreCase(groupKey));
                boolean added = StrenthphoneClient.messages().receiveIncomingGroupMessage(
                        id, groupId, resolvedSender, fromSelf, text, "", createdAt, markUnread
                );
                if (added && notifyBanner && !fromSelf) {
                    MessagesDataStore.ConversationThread gt = StrenthphoneClient.messages().findGroupThread(groupId);
                    StrenthphoneClient.notifications().pushGroupMessage(
                            groupId, gt != null ? gt.displayName() : "Group Chat", resolvedSender, text, false, false, 0L
                    );
                }
            });
        } catch (Exception e) {
            StrenthphoneClient.LOGGER.warn("Failed to decrypt incoming group message {}: {}", id, e.getMessage());
        }
    }

    private void sendWsCallSignal(String peerUuid, String callId, String signalType, String reason) {
        if (peerUuid == null || peerUuid.isEmpty() || callId == null || signalType == null) {
            return;
        }
        JsonObject frame = new JsonObject();
        frame.addProperty("type", signalType);
        frame.addProperty("toUuid", peerUuid);
        frame.addProperty("callId", callId);
        if (reason != null && !reason.isEmpty()) {
            frame.addProperty("reason", reason);
        }
        sendWsJson(frame);
    }

    private void sendWsJson(JsonObject frame) {
        sendWsText(GSON.toJson(frame));
    }

    private synchronized void sendWsText(String text) {
        RelayTransport.SocketSession ws = this.webSocket;
        if (ws == null) {
            return;
        }
        try {
            ws.sendText(text);
        } catch (Exception e) {
            ws.close();
            if (this.webSocket == ws) {
                this.webSocket = null;
            }
        }
    }

    public void ackReadAsync(String peerUsername) {
        executor.execute(() -> {
            if (accessToken == null || peerUsername == null) {
                return;
            }
            MessagesDataStore.ConversationThread thread = StrenthphoneClient.messages().findThread(peerUsername);
            if (thread == null || thread.messages.isEmpty()) {
                return;
            }
            List<String> ids = new ArrayList<>();
            int start = Math.max(0, thread.messages.size() - 50);
            for (int i = start; i < thread.messages.size(); i++) {
                MessagesDataStore.MessageEntry m = thread.messages.get(i);
                if (!m.fromSelf && m.id != null && !ackedReadMessageIds.contains(m.id)) {
                    ids.add(m.id);
                }
            }
            if (!ids.isEmpty()) {
                if (ackMessagesSync(ids, "READ")) {
                    if (ackedReadMessageIds.size() > 2000) {
                        ackedReadMessageIds.clear();
                    }
                    ackedReadMessageIds.addAll(ids);
                }
            }
        });
    }

    private synchronized void syncFriendsSync() {
        JsonObject data = getJson(baseUrl() + "/v1/friends", true);
        if (data == null) {
            return;
        }
        lastFriendsSyncMs = System.currentTimeMillis();
        List<PhoneDataStore.MutualContact> friends = new ArrayList<>();
        List<PhoneDataStore.FriendRequest> requests = new ArrayList<>();
        List<String> blocked = new ArrayList<>();
        Map<String, String> uuids = new HashMap<>();

        List<PeerInfo> syncedFriendPeers = new ArrayList<>();
        if (data.has("friends") && data.get("friends").isJsonArray()) {
            for (JsonElement el : data.getAsJsonArray("friends")) {
                JsonObject obj = el.getAsJsonObject();
                String uuid = obj.get("uuid").getAsString();
                String name = obj.get("username").getAsString();
                String edPub = obj.get("ed25519Pub").getAsString();
                String xPub = obj.get("x25519Pub").getAsString();
                boolean online = obj.has("online") && obj.get("online").getAsBoolean();
                PeerInfo info = new PeerInfo(uuid, name, edPub, xPub, online);
                peerByUuid.put(uuid, info);
                peerByName.put(name.toLowerCase(Locale.ENGLISH), info);
                syncedFriendPeers.add(info);
                uuids.put(name, uuid);
                friends.add(new PhoneDataStore.MutualContact(name, online, online ? "Online" : "Offline"));
            }
        }
        friendPeers.clear();
        friendPeers.addAll(syncedFriendPeers);
        if (data.has("incomingRequests") && data.get("incomingRequests").isJsonArray()) {
            for (JsonElement el : data.getAsJsonArray("incomingRequests")) {
                JsonObject obj = el.getAsJsonObject();
                String uuid = obj.get("uuid").getAsString();
                String name = obj.get("username").getAsString();
                uuids.put(name, uuid);
                requests.add(new PhoneDataStore.FriendRequest(name, true, "Incoming"));
            }
        }
        if (data.has("outgoingRequests") && data.get("outgoingRequests").isJsonArray()) {
            for (JsonElement el : data.getAsJsonArray("outgoingRequests")) {
                JsonObject obj = el.getAsJsonObject();
                String uuid = obj.get("uuid").getAsString();
                String name = obj.get("username").getAsString();
                uuids.put(name, uuid);
                requests.add(new PhoneDataStore.FriendRequest(name, false, "Pending"));
            }
        }
        if (data.has("blocked") && data.get("blocked").isJsonArray()) {
            for (JsonElement el : data.getAsJsonArray("blocked")) {
                JsonObject obj = el.getAsJsonObject();
                if (obj.has("username") && !obj.get("username").isJsonNull()) {
                    String bName = obj.get("username").getAsString();
                    blocked.add(bName);
                    if (obj.has("uuid")) {
                        uuids.put(bName, obj.get("uuid").getAsString());
                    }
                }
            }
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            PhoneDataStore store = StrenthphoneClient.phoneData();
            if (mc.player != null && !StrenthphoneClient.config().isAirplaneMode() && StrenthphoneClient.config().isNotificationsEnabled()) {
                for (PhoneDataStore.FriendRequest request : requests) {
                    if (request.incoming() && !store.friendRequests().contains(request)) {
                        mc.inGameHud.getChatHud().addMessage(Text.literal(request.username() + " sent you a friend request. Open Contacts to respond."));
                    }
                }
            }
            store.syncFromRelay(friends, requests, blocked, store.isAllowFriendRequests(), uuids);
        });
    }

    private void syncMessagesSync() {
        long since = Math.max(0L, StrenthphoneClient.messages().latestTimestampMillis() - 60_000L);
        JsonObject data = getJson(baseUrl() + "/v1/messages?since=" + since + "&limit=150", true);
        if (data == null || !data.has("messages") || !data.get("messages").isJsonArray()) {
            return;
        }
        List<String> deliveredIds = new ArrayList<>();
        for (JsonElement el : data.getAsJsonArray("messages")) {
            JsonObject row = el.getAsJsonObject();
            String id = row.get("id").getAsString();
            String fromUuid = row.get("from_uuid").getAsString();
            String toUuid = row.get("to_uuid").getAsString();
            String ephemPub = row.get("ephem_pub").getAsString();
            String nonce = row.get("nonce").getAsString();
            String ciphertext = row.get("ciphertext").getAsString();
            String photoKey = row.has("photo_key") && !row.get("photo_key").isJsonNull() ? row.get("photo_key").getAsString() : null;
            String status = row.has("status") ? row.get("status").getAsString() : "SENT";
            long createdAt = row.has("created_at") ? row.get("created_at").getAsLong() : System.currentTimeMillis();

            if (fromUuid.equals(selfUuid)) {
                String label = "READ".equals(status) ? "Read" : "Delivered";
                MinecraftClient.getInstance().execute(() ->
                        StrenthphoneClient.messages().updateMessageStatuses(Collections.singletonList(id), label)
                );
                continue;
            }
            if (!toUuid.equals(selfUuid)) {
                continue;
            }
            processInboundEncryptedMessage(id, fromUuid, toUuid, null, ephemPub, nonce, ciphertext, photoKey, createdAt, false);
            deliveredIds.add(id);
        }
        if (!deliveredIds.isEmpty()) {
            ackMessagesSync(deliveredIds, "DELIVERED");
        }
    }

    private void processInboundEncryptedMessage(
            String id,
            String fromUuid,
            String toUuid,
            String fromUsernameHint,
            String ephemPub,
            String nonce,
            String ciphertext,
            String photoKey,
            long createdAt,
            boolean notifyBanner
    ) {
        try {
            PrivateKey ownXPriv = identityStore.getX25519PrivateKey(selfUuid);
            String plainJson = CryptoBox.decryptMessage(ownXPriv, fromUuid, toUuid, ephemPub, nonce, ciphertext);
            JsonObject payload = parseObject(plainJson);
            if (payload == null) {
                return;
            }
            String kind = payload.has("kind") ? payload.get("kind").getAsString() : "";
            String text = payload.has("text") ? payload.get("text").getAsString() : "";
            PeerInfo sender = resolvePeerByUuidSync(fromUuid);
            String senderName = sender != null ? sender.username()
                    : (fromUsernameHint != null ? fromUsernameHint : StrenthphoneClient.phoneData().usernameForUuid(fromUuid));
            if (senderName == null || senderName.isEmpty()) {
                return;
            }

            if ("voice".equals(kind) && photoKey != null && !photoKey.isEmpty()
                    && payload.has("voiceKeyB64") && payload.has("voiceNonceB64")) {
                String vKeyB64 = payload.get("voiceKeyB64").getAsString();
                String vNonceB64 = payload.get("voiceNonceB64").getAsString();
                long durMs = payload.has("voiceDurationMs") ? payload.get("voiceDurationMs").getAsLong() : 0L;
                String suggestedName = payload.has("fileName") ? payload.get("fileName").getAsString() : "voice.spv";
                int[] waveform = null;
                if (payload.has("voiceWaveform") && payload.get("voiceWaveform").isJsonArray()) {
                    JsonArray arr = payload.getAsJsonArray("voiceWaveform");
                    waveform = new int[arr.size()];
                    for (int i = 0; i < arr.size(); i++) {
                        waveform[i] = arr.get(i).getAsInt();
                    }
                }
                final int[] parsedWave = waveform;
                byte[] encBytes = downloadPhotoBytesSync(photoKey);
                if (encBytes != null) {
                    byte[] plainVoice = CryptoBox.decryptPhoto(encBytes, vKeyB64, vNonceB64);
                    StrenthphoneClient.voiceAudio().saveReceivedVoiceAsync(plainVoice, suggestedName, savedName -> {
                        MinecraftClient.getInstance().execute(() -> {
                            boolean markUnread = activeChatPeer == null || !activeChatPeer.equalsIgnoreCase(senderName);
                            boolean added = StrenthphoneClient.messages().receiveIncomingVoiceMessage(
                                    id,
                                    senderName,
                                    savedName,
                                    durMs,
                                    parsedWave,
                                    createdAt,
                                    markUnread
                            );
                            if (added && notifyBanner) {
                                StrenthphoneClient.notifications().pushMessage(senderName, "", false, true, durMs);
                            }
                        });
                    });
                    ackPhotoDeleteSync(photoKey);
                    return;
                }
            }

            if (photoKey != null && !photoKey.isEmpty() && payload.has("photoKeyB64") && payload.has("photoNonceB64")) {
                String pKeyB64 = payload.get("photoKeyB64").getAsString();
                String pNonceB64 = payload.get("photoNonceB64").getAsString();
                String suggestedName = payload.has("fileName") ? payload.get("fileName").getAsString() : "received.png";
                byte[] encBytes = downloadPhotoBytesSync(photoKey);
                if (encBytes != null) {
                    byte[] plainPhoto = CryptoBox.decryptPhoto(encBytes, pKeyB64, pNonceB64);
                    StrenthphoneClient.photos().saveReceivedPhotoAsync(plainPhoto, suggestedName, savedName -> {
                        MinecraftClient.getInstance().execute(() -> {
                            boolean markUnread = activeChatPeer == null || !activeChatPeer.equalsIgnoreCase(senderName);
                            boolean added = StrenthphoneClient.messages().receiveIncomingMessage(id, senderName, text, savedName, createdAt, markUnread);
                            if (added && notifyBanner) {
                                StrenthphoneClient.notifications().pushMessage(senderName, text, true, false, 0L);
                            }
                        });
                    });
                    ackPhotoDeleteSync(photoKey);
                    return;
                }
            }

            MinecraftClient.getInstance().execute(() -> {
                boolean markUnread = activeChatPeer == null || !activeChatPeer.equalsIgnoreCase(senderName);
                boolean added = StrenthphoneClient.messages().receiveIncomingMessage(id, senderName, text, "", createdAt, markUnread);
                if (added && notifyBanner) {
                    StrenthphoneClient.notifications().pushMessage(senderName, text, false, false, 0L);
                }
            });
        } catch (Exception e) {
            StrenthphoneClient.LOGGER.warn("Failed to decrypt incoming message {}: {}", id, e.getMessage());
        }
    }

    private PeerInfo resolvePeerSync(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        String key = username.trim().toLowerCase(Locale.ENGLISH);
        PeerInfo cached = peerByName.get(key);
        if (cached != null) {
            return cached;
        }
        JsonObject obj = getJson(baseUrl() + "/v1/users/lookup?username=" + URLEncoder.encode(username.trim(), StandardCharsets.UTF_8), true);
        if (obj == null || !obj.has("uuid")) {
            return null;
        }
        PeerInfo info = new PeerInfo(
                obj.get("uuid").getAsString(),
                obj.get("username").getAsString(),
                obj.get("ed25519Pub").getAsString(),
                obj.get("x25519Pub").getAsString(),
                obj.has("online") && obj.get("online").getAsBoolean()
        );
        peerByUuid.put(info.uuid(), info);
        peerByName.put(info.username().toLowerCase(Locale.ENGLISH), info);
        return info;
    }

    private PeerInfo resolvePeerByUuidSync(String uuid) {
        if (uuid == null || uuid.isBlank()) {
            return null;
        }
        PeerInfo cached = peerByUuid.get(uuid);
        if (cached != null) {
            return cached;
        }
        JsonObject obj = getJson(baseUrl() + "/v1/users/lookup?uuid=" + URLEncoder.encode(uuid, StandardCharsets.UTF_8), true);
        if (obj == null || !obj.has("uuid")) {
            return null;
        }
        PeerInfo info = new PeerInfo(
                obj.get("uuid").getAsString(),
                obj.get("username").getAsString(),
                obj.get("ed25519Pub").getAsString(),
                obj.get("x25519Pub").getAsString(),
                obj.has("online") && obj.get("online").getAsBoolean()
        );
        peerByUuid.put(info.uuid(), info);
        peerByName.put(info.username().toLowerCase(Locale.ENGLISH), info);
        return info;
    }

    private boolean ackMessagesSync(List<String> ids, String status) {
        JsonObject req = new JsonObject();
        JsonArray arr = new JsonArray();
        for (String id : ids) {
            arr.add(id);
        }
        req.add("messageIds", arr);
        req.addProperty("status", status);
        return successful(sendJsonRaw("POST", baseUrl() + "/v1/messages/ack", req, true));
    }

    private byte[] downloadPhotoBytesSync(String photoKey) {
        try {
            RelayTransport.HttpResult resp = sendWithFallback(
                    "GET",
                    baseUrl() + "/v1/photos/blob?key=" + URLEncoder.encode(photoKey, StandardCharsets.UTF_8),
                    Map.of("Authorization", "Bearer " + accessToken),
                    null,
                    25_000
            );
            return resp != null && resp.statusCode() == 200 ? resp.body() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void ackPhotoDeleteSync(String photoKey) {
        JsonObject req = new JsonObject();
        req.addProperty("photoKey", photoKey);
        postJson(baseUrl() + "/v1/photos/ack", req, true);
    }

    private byte[] encodeShareImage(Path photoPath) {
        try {
            BufferedImage raw = ImageIO.read(photoPath.toFile());
            if (raw == null) {
                return null;
            }
            int maxDim = Math.max(raw.getWidth(), raw.getHeight());
            BufferedImage scaled = raw;
            if (maxDim > 720) {
                float ratio = 720.0f / maxDim;
                int nw = Math.max(1, Math.round(raw.getWidth() * ratio));
                int nh = Math.max(1, Math.round(raw.getHeight() * ratio));
                scaled = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = scaled.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(raw, 0, 0, nw, nh, null);
                g.dispose();
            } else if (raw.getType() != BufferedImage.TYPE_INT_RGB) {
                scaled = new BufferedImage(raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = scaled.createGraphics();
                g.drawImage(raw, 0, 0, null);
                g.dispose();
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
            if (writers.hasNext()) {
                ImageWriter writer = writers.next();
                ImageWriteParam param = writer.getDefaultWriteParam();
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(0.84f);
                try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
                    writer.setOutput(ios);
                    writer.write(null, new IIOImage(scaled, null, null), param);
                } finally {
                    writer.dispose();
                }
                return out.toByteArray();
            }
            ImageIO.write(scaled, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    public interface MineTokFeedCallback {
        void onResult(boolean ok, List<MineTokAppState.VideoPost> posts, String error);
    }

    public interface MineTokCommentCallback {
        void onResult(boolean ok, MineTokAppState.CommentItem comment, String error);
    }

    public void fetchMineTokFeedAsync(String tab, String query, MineTokFeedCallback callback) {
        executor.execute(() -> {
            if (accessToken == null) {
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.onResult(false, List.of(), "Connecting to relay...");
                    }
                });
                return;
            }
            try {
                StringBuilder url = new StringBuilder(baseUrl())
                        .append("/v1/minetok/feed?tab=")
                        .append(URLEncoder.encode(tab == null ? "foryou" : tab, StandardCharsets.UTF_8))
                        .append("&limit=20");
                if (query != null && !query.isBlank()) {
                    url.append("&q=").append(URLEncoder.encode(query.trim(), StandardCharsets.UTF_8));
                }
                RelayTransport.HttpResult resp = sendJsonRaw("GET", url.toString(), null, true);
                if (!successful(resp)) {
                    String err = resp != null ? sendFailure(resp) : "Network error";
                    MinecraftClient.getInstance().execute(() -> {
                        if (callback != null) {
                            callback.onResult(false, List.of(), err);
                        }
                    });
                    return;
                }
                JsonObject obj = parseObject(resp.bodyText());
                List<MineTokAppState.VideoPost> posts = new ArrayList<>();
                if (obj != null && obj.has("videos") && obj.get("videos").isJsonArray()) {
                    for (JsonElement el : obj.getAsJsonArray("videos")) {
                        if (el.isJsonObject()) {
                            posts.add(parseMineTokVideo(el.getAsJsonObject()));
                        }
                    }
                }
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.onResult(true, posts, "");
                    }
                });
            } catch (Exception e) {
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.onResult(false, List.of(), "Failed to load feed");
                    }
                });
            }
        });
    }

    public void fetchMineTokProfileAsync(String uuid, Consumer<MineTokAppState.ProfileData> callback) {
        executor.execute(() -> {
            if (accessToken == null) {
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.accept(null);
                    }
                });
                return;
            }
            try {
                String url = baseUrl() + "/v1/minetok/profile";
                if (uuid != null && !uuid.isBlank()) {
                    url += "?uuid=" + URLEncoder.encode(uuid, StandardCharsets.UTF_8);
                }
                JsonObject obj = getJson(url, true);
                if (obj == null) {
                    MinecraftClient.getInstance().execute(() -> {
                        if (callback != null) {
                            callback.accept(null);
                        }
                    });
                    return;
                }
                MineTokAppState.ProfileData data = new MineTokAppState.ProfileData();
                data.uuid = jsonStr(obj, "uuid", "");
                data.username = jsonStr(obj, "username", "Player");
                data.isSelf = jsonBool(obj, "isSelf", false);
                data.followersCount = jsonInt(obj, "followersCount", 0);
                data.followingCount = jsonInt(obj, "followingCount", 0);
                data.totalLikes = jsonInt(obj, "totalLikes", 0);
                data.isFollowing = jsonBool(obj, "isFollowing", false);
                data.videos = new ArrayList<>();
                if (obj.has("videos") && obj.get("videos").isJsonArray()) {
                    for (JsonElement el : obj.getAsJsonArray("videos")) {
                        if (el.isJsonObject()) {
                            data.videos.add(parseMineTokVideo(el.getAsJsonObject()));
                        }
                    }
                }
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.accept(data);
                    }
                });
            } catch (Exception e) {
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.accept(null);
                    }
                });
            }
        });
    }

    public void downloadMineTokVideoAsync(String videoKey, Consumer<byte[]> callback) {
        executor.execute(() -> {
            if (accessToken == null || videoKey == null || videoKey.isBlank()) {
                if (callback != null) {
                    callback.accept(null);
                }
                return;
            }
            try {
                String url = baseUrl() + "/v1/minetok/videos/blob?key=" + URLEncoder.encode(videoKey, StandardCharsets.UTF_8);
                RelayTransport.HttpResult resp = sendWithFallback(
                        "GET",
                        url,
                        Map.of("Authorization", "Bearer " + accessToken),
                        null,
                        30_000
                );
                if (successful(resp) && resp.body() != null && resp.body().length >= 16) {
                    if (callback != null) {
                        callback.accept(resp.body());
                    }
                } else if (callback != null) {
                    callback.accept(null);
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.accept(null);
                }
            }
        });
    }

    public void uploadMineTokVideoAsync(Path spvPath, String caption, BiConsumer<Boolean, String> callback) {
        executor.execute(() -> {
            if (accessToken == null) {
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.accept(false, "Not connected to relay");
                    }
                });
                return;
            }
            try {
                MineTokVideo.EncodedVideo encoded = MineTokVideo.encodeFromSpv(spvPath);
                if (encoded == null || encoded.bytes() == null || encoded.bytes().length < 16) {
                    MinecraftClient.getInstance().execute(() -> {
                        if (callback != null) {
                            callback.accept(false, "Could not encode video");
                        }
                    });
                    return;
                }
                if (encoded.bytes().length > MineTokVideo.MAX_UPLOAD_BYTES) {
                    MinecraftClient.getInstance().execute(() -> {
                        if (callback != null) {
                            callback.accept(false, "Video too large (max 15s)");
                        }
                    });
                    return;
                }
                String cleanCaption = caption == null ? "" : caption.trim();
                if (cleanCaption.length() > 120) {
                    cleanCaption = cleanCaption.substring(0, 120);
                }
                String url = baseUrl() + "/v1/minetok/videos/upload?durationMs=" + encoded.durationMs()
                        + "&caption=" + URLEncoder.encode(cleanCaption, StandardCharsets.UTF_8);
                RelayTransport.HttpResult resp = sendWithFallback(
                        "PUT",
                        url,
                        Map.of("Authorization", "Bearer " + accessToken, "Content-Type", "application/octet-stream"),
                        encoded.bytes(),
                        45_000
                );
                if (successful(resp)) {
                    JsonObject obj = parseObject(resp.bodyText());
                    if (obj != null && obj.has("video") && obj.get("video").isJsonObject()) {
                        String id = jsonStr(obj.getAsJsonObject("video"), "id", "");
                        if (!id.isEmpty() && StrenthphoneClient.mineTokStore() != null) {
                            StrenthphoneClient.mineTokStore().saveLocallyToCache(id, encoded.bytes());
                        }
                    }
                    MinecraftClient.getInstance().execute(() -> {
                        if (callback != null) {
                            callback.accept(true, "Posted!");
                        }
                    });
                } else {
                    String err = "Upload failed";
                    if (resp != null && resp.statusCode() == 429) {
                        int retry = extractRetryAfter(resp, 60);
                        err = "Upload cooldown: wait " + retry + "s";
                    } else if (resp != null) {
                        JsonObject ej = parseObject(resp.bodyText());
                        if (ej != null && ej.has("error")) {
                            err = ej.get("error").getAsString();
                        }
                    }
                    String finalErr = err;
                    MinecraftClient.getInstance().execute(() -> {
                        if (callback != null) {
                            callback.accept(false, finalErr);
                        }
                    });
                }
            } catch (Exception e) {
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.accept(false, "Upload error");
                    }
                });
            }
        });
    }

    public void deleteMineTokVideoAsync(String videoId, Consumer<Boolean> callback) {
        executor.execute(() -> {
            boolean ok = false;
            if (accessToken != null && videoId != null && !videoId.isBlank()) {
                RelayTransport.HttpResult resp = sendJsonRaw(
                        "DELETE",
                        baseUrl() + "/v1/minetok/videos/" + URLEncoder.encode(videoId, StandardCharsets.UTF_8),
                        null,
                        true
                );
                ok = successful(resp);
            }
            boolean finalOk = ok;
            MinecraftClient.getInstance().execute(() -> {
                if (finalOk && StrenthphoneClient.mineTokStore() != null) {
                    StrenthphoneClient.mineTokStore().removeCached(videoId);
                }
                if (callback != null) {
                    callback.accept(finalOk);
                }
            });
        });
    }

    public void recordMineTokViewAsync(String videoId) {
        if (videoId == null || videoId.isBlank()) {
            return;
        }
        executor.execute(() -> {
            if (accessToken == null) {
                return;
            }
            sendJsonRaw("POST", baseUrl() + "/v1/minetok/videos/" + URLEncoder.encode(videoId, StandardCharsets.UTF_8) + "/view", new JsonObject(), true);
        });
    }

    public void toggleMineTokLikeAsync(String videoId, BiConsumer<Boolean, Integer> callback) {
        executor.execute(() -> {
            if (accessToken == null || videoId == null || videoId.isBlank()) {
                return;
            }
            JsonObject obj = postJson(baseUrl() + "/v1/minetok/videos/" + URLEncoder.encode(videoId, StandardCharsets.UTF_8) + "/like", new JsonObject(), true);
            if (obj != null && callback != null) {
                boolean liked = jsonBool(obj, "liked", false);
                int count = jsonInt(obj, "likesCount", 0);
                MinecraftClient.getInstance().execute(() -> callback.accept(liked, count));
            }
        });
    }

    public void toggleMineTokBookmarkAsync(String videoId, BiConsumer<Boolean, Integer> callback) {
        executor.execute(() -> {
            if (accessToken == null || videoId == null || videoId.isBlank()) {
                return;
            }
            JsonObject obj = postJson(baseUrl() + "/v1/minetok/videos/" + URLEncoder.encode(videoId, StandardCharsets.UTF_8) + "/bookmark", new JsonObject(), true);
            if (obj != null && callback != null) {
                boolean saved = jsonBool(obj, "bookmarked", false);
                int count = jsonInt(obj, "bookmarksCount", 0);
                MinecraftClient.getInstance().execute(() -> callback.accept(saved, count));
            }
        });
    }

    public void reportMineTokVideoAsync(String videoId, Consumer<Boolean> callback) {
        executor.execute(() -> {
            boolean ok = false;
            if (accessToken != null && videoId != null && !videoId.isBlank()) {
                RelayTransport.HttpResult resp = sendJsonRaw(
                        "POST",
                        baseUrl() + "/v1/minetok/videos/" + URLEncoder.encode(videoId, StandardCharsets.UTF_8) + "/report",
                        new JsonObject(),
                        true
                );
                ok = successful(resp);
            }
            boolean finalOk = ok;
            MinecraftClient.getInstance().execute(() -> {
                if (callback != null) {
                    callback.accept(finalOk);
                }
            });
        });
    }

    public void fetchMineTokCommentsAsync(String videoId, Consumer<List<MineTokAppState.CommentItem>> callback) {
        executor.execute(() -> {
            List<MineTokAppState.CommentItem> list = new ArrayList<>();
            if (accessToken != null && videoId != null && !videoId.isBlank()) {
                JsonObject obj = getJson(baseUrl() + "/v1/minetok/videos/" + URLEncoder.encode(videoId, StandardCharsets.UTF_8) + "/comments", true);
                if (obj != null && obj.has("comments") && obj.get("comments").isJsonArray()) {
                    for (JsonElement el : obj.getAsJsonArray("comments")) {
                        if (el.isJsonObject()) {
                            list.add(parseMineTokComment(el.getAsJsonObject()));
                        }
                    }
                }
            }
            MinecraftClient.getInstance().execute(() -> {
                if (callback != null) {
                    callback.accept(list);
                }
            });
        });
    }

    public void postMineTokCommentAsync(String videoId, String text, MineTokCommentCallback callback) {
        executor.execute(() -> {
            if (accessToken == null || videoId == null || videoId.isBlank()) {
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.onResult(false, null, "Not connected");
                    }
                });
                return;
            }
            JsonObject body = new JsonObject();
            body.addProperty("text", text == null ? "" : text.trim());
            RelayTransport.HttpResult resp = sendJsonRaw(
                    "POST",
                    baseUrl() + "/v1/minetok/videos/" + URLEncoder.encode(videoId, StandardCharsets.UTF_8) + "/comments",
                    body,
                    true
            );
            if (successful(resp)) {
                JsonObject obj = parseObject(resp.bodyText());
                MineTokAppState.CommentItem item = (obj != null && obj.has("comment") && obj.get("comment").isJsonObject())
                        ? parseMineTokComment(obj.getAsJsonObject("comment")) : null;
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.onResult(item != null, item, item != null ? "" : "Failed to post");
                    }
                });
            } else {
                String err = "Failed to post comment";
                if (resp != null && resp.statusCode() == 429) {
                    int retry = extractRetryAfter(resp, 60);
                    err = "Slow down! Wait " + retry + "s before commenting again.";
                } else if (resp != null) {
                    JsonObject ej = parseObject(resp.bodyText());
                    if (ej != null && ej.has("error")) {
                        err = ej.get("error").getAsString();
                    }
                }
                String finalErr = err;
                MinecraftClient.getInstance().execute(() -> {
                    if (callback != null) {
                        callback.onResult(false, null, finalErr);
                    }
                });
            }
        });
    }

    public void deleteMineTokCommentAsync(String commentId, Consumer<Boolean> callback) {
        executor.execute(() -> {
            boolean ok = false;
            if (accessToken != null && commentId != null && !commentId.isBlank()) {
                RelayTransport.HttpResult resp = sendJsonRaw(
                        "DELETE",
                        baseUrl() + "/v1/minetok/comments/" + URLEncoder.encode(commentId, StandardCharsets.UTF_8),
                        null,
                        true
                );
                ok = successful(resp);
            }
            boolean finalOk = ok;
            MinecraftClient.getInstance().execute(() -> {
                if (callback != null) {
                    callback.accept(finalOk);
                }
            });
        });
    }

    public void toggleMineTokFollowAsync(String targetUuid, BiConsumer<Boolean, Integer> callback) {
        executor.execute(() -> {
            if (accessToken == null || targetUuid == null || targetUuid.isBlank()) {
                return;
            }
            JsonObject obj = postJson(baseUrl() + "/v1/minetok/users/" + URLEncoder.encode(targetUuid, StandardCharsets.UTF_8) + "/follow", new JsonObject(), true);
            if (obj != null && callback != null) {
                boolean following = jsonBool(obj, "following", false);
                int count = jsonInt(obj, "followersCount", 0);
                MinecraftClient.getInstance().execute(() -> callback.accept(following, count));
            }
        });
    }

    private static int extractRetryAfter(RelayTransport.HttpResult resp, int fallback) {
        if (resp == null) {
            return fallback;
        }
        JsonObject ej = parseObject(resp.bodyText());
        if (ej != null && ej.has("retryAfter")) {
            try {
                return Math.max(1, ej.get("retryAfter").getAsInt());
            } catch (Exception ignored) {
            }
        }
        var hdr = resp.header("Retry-After");
        if (hdr.isPresent()) {
            try {
                return Math.max(1, Integer.parseInt(hdr.get().trim()));
            } catch (Exception ignored) {
            }
        }
        return fallback;
    }

    private static MineTokAppState.VideoPost parseMineTokVideo(JsonObject o) {
        MineTokAppState.VideoPost p = new MineTokAppState.VideoPost();
        p.id = jsonStr(o, "id", "");
        p.authorUuid = jsonStr(o, "authorUuid", "");
        p.authorUsername = jsonStr(o, "authorUsername", "Player");
        p.caption = jsonStr(o, "caption", "");
        p.videoKey = jsonStr(o, "videoKey", "");
        p.durationMs = jsonInt(o, "durationMs", 1000);
        p.likesCount = jsonInt(o, "likesCount", 0);
        p.commentsCount = jsonInt(o, "commentsCount", 0);
        p.bookmarksCount = jsonInt(o, "bookmarksCount", 0);
        p.viewsCount = jsonInt(o, "viewsCount", 0);
        p.createdAt = jsonLong(o, "createdAt", System.currentTimeMillis());
        p.liked = jsonBool(o, "liked", false);
        p.bookmarked = jsonBool(o, "bookmarked", false);
        p.following = jsonBool(o, "following", false);
        p.isOwner = jsonBool(o, "isOwner", false);
        return p;
    }

    private static MineTokAppState.CommentItem parseMineTokComment(JsonObject o) {
        return new MineTokAppState.CommentItem(
                jsonStr(o, "id", ""),
                jsonStr(o, "videoId", ""),
                jsonStr(o, "authorUuid", ""),
                jsonStr(o, "authorUsername", "Player"),
                jsonStr(o, "text", ""),
                jsonLong(o, "createdAt", System.currentTimeMillis()),
                jsonBool(o, "canDelete", false)
        );
    }

    private static String jsonStr(JsonObject o, String k, String def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : def;
    }

    private static int jsonInt(JsonObject o, String k, int def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsInt() : def;
    }

    private static long jsonLong(JsonObject o, String k, long def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsLong() : def;
    }

    private static boolean jsonBool(JsonObject o, String k, boolean def) {
        return o.has(k) && !o.get(k).isJsonNull() && o.get(k).getAsBoolean();
    }

    private JsonObject getJson(String url, boolean auth) {
        RelayTransport.HttpResult resp = sendJsonRaw("GET", url, null, auth);
        if (resp == null || resp.statusCode() < 200 || resp.statusCode() >= 300) {
            return null;
        }
        return parseObject(resp.bodyText());
    }

    private JsonObject postJson(String url, JsonObject body, boolean auth) {
        RelayTransport.HttpResult resp = sendJsonRaw("POST", url, body, auth);
        if (resp == null || resp.statusCode() < 200 || resp.statusCode() >= 300) {
            return null;
        }
        return parseObject(resp.bodyText());
    }

    private RelayTransport.HttpResult sendJsonRaw(String method, String url, JsonObject body, boolean auth) {
        try {
            Map<String, String> headers = new HashMap<>();
            headers.put("Accept", "application/json");
            if (auth) {
                String tok = this.accessToken;
                if (tok == null) {
                    return null;
                }
                headers.put("Authorization", "Bearer " + tok);
            }
            byte[] bodyBytes = null;
            if (body != null) {
                headers.put("Content-Type", "application/json");
                bodyBytes = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
            }
            RelayTransport.HttpResult result = sendWithFallback(method, url, headers, bodyBytes, 15_000);
            if (auth && result != null && result.statusCode() == 401) {
                String uid = this.selfUuid;
                this.accessToken = null;
                this.tokenExpiresAt = 0L;
                identityStore.clearSession(uid);
            }
            return result;
        } catch (Exception e) {
            StrenthphoneClient.LOGGER.warn("Relay HTTP {} {} error: {}", method, url, e.toString());
            return null;
        }
    }

    public String baseUrl() {
        return usingFallbackEndpoint ? FALLBACK_BASE_URL : PRIMARY_BASE_URL;
    }

    private String wsUrl() {
        return usingFallbackEndpoint ? FALLBACK_WS_URL : PRIMARY_WS_URL;
    }

    private RelayTransport.HttpResult sendWithFallback(
            String method,
            String url,
            Map<String, String> headers,
            byte[] bodyBytes,
            int timeoutMs
    ) throws Exception {
        try {
            return transport.send(method, url, headers, bodyBytes, timeoutMs);
        } catch (Exception primaryError) {
            String altUrl = alternateRelayUrl(url);
            if (altUrl == null) {
                throw primaryError;
            }
            StrenthphoneClient.LOGGER.warn("Relay endpoint {} failed ({}), trying {}", url, primaryError.toString(), altUrl);
            RelayTransport.HttpResult altResult = transport.send(method, altUrl, headers, bodyBytes, timeoutMs);
            usingFallbackEndpoint = altUrl.startsWith(FALLBACK_BASE_URL);
            return altResult;
        }
    }

    private String alternateRelayUrl(String url) {
        if (url == null) {
            return null;
        }
        if (url.startsWith(PRIMARY_BASE_URL)) {
            return FALLBACK_BASE_URL + url.substring(PRIMARY_BASE_URL.length());
        }
        if (url.startsWith(FALLBACK_BASE_URL)) {
            return PRIMARY_BASE_URL + url.substring(FALLBACK_BASE_URL.length());
        }
        return null;
    }

    private static JsonObject parseObject(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return GSON.fromJson(raw, JsonObject.class);
        } catch (Exception e) {
            return null;
        }
    }

    private static void notifyUi(Consumer<String> cb, String message) {
        if (cb != null) {
            MinecraftClient.getInstance().execute(() -> cb.accept(message));
        }
    }

    private final class WsListener implements RelayTransport.SocketHandler {
        @Override
        public void onOpen(RelayTransport.SocketSession ws) {
            connectingWs.set(false);
            RelayClient.this.webSocket = ws;
            RelayClient.this.connectionStatus = "Online";
            resetBackoff();
            StrenthphoneClient.LOGGER.info("Relay WebSocket connected");
            if (!initialSyncCompleted) {
                executor.execute(() -> {
                    syncFriendsSync();
                    syncGroupsSync();
                    syncMessagesSync();
                    syncGroupMessagesSync();
                    initialSyncCompleted = true;
                });
            } else {
                refreshFriendsAsync();
            }
        }

        @Override
        public void onText(RelayTransport.SocketSession ws, String full) {
            if (!"pong".equals(full)) {
                executor.execute(() -> handleWsEvent(full));
            }
        }

        @Override
        public void onClosed(RelayTransport.SocketSession ws, int statusCode, String reason) {
            connectingWs.set(false);
            if (RelayClient.this.webSocket == ws) {
                RelayClient.this.webSocket = null;
                RelayClient.this.connectionStatus = "Reconnecting...";
                remotePhoneStates.clear();
                notifiedPhonePeers.clear();
                lastSentPhoneOut = false;
                lastSentPlaced = false;
            }
        }

        @Override
        public void onFailure(RelayTransport.SocketSession ws, Throwable error) {
            connectingWs.set(false);
            String msg = error != null && error.getMessage() != null ? error.getMessage() : "";
            boolean rateLimited = msg.contains("429");
            boolean unauthorized = msg.contains("401");
            if (unauthorized) {
                String uid = RelayClient.this.selfUuid;
                RelayClient.this.accessToken = null;
                RelayClient.this.tokenExpiresAt = 0L;
                identityStore.clearSession(uid);
            }
            if (ws == null && !rateLimited && !unauthorized) {
                usingFallbackEndpoint = !usingFallbackEndpoint;
            }
            if (ws == null || RelayClient.this.webSocket == ws) {
                RelayClient.this.webSocket = null;
                RelayClient.this.connectionStatus = rateLimited ? "Server busy" : "Reconnecting...";
                remotePhoneStates.clear();
                notifiedPhonePeers.clear();
                lastSentPhoneOut = false;
                lastSentPlaced = false;
            }
            scheduleBackoff(rateLimited ? 60_000L : 30_000L);
            StrenthphoneClient.LOGGER.warn("Relay WebSocket connect failed: {}", error != null ? error.getMessage() : "null");
        }
    }

    private boolean matchesCallPeer(String uuid, String username) {
        PeerInfo peer = peerByUuid.get(uuid);
        return peer != null && peer.username().equalsIgnoreCase(username);
    }

    private void handleWsEvent(String rawJson) {
        JsonObject ev = parseObject(rawJson);
        if (ev == null || !ev.has("type")) {
            return;
        }
        String type = ev.get("type").getAsString();
        switch (type) {
            case "CHAT_MESSAGE" -> {
                if (!ev.has("message") || !ev.get("message").isJsonObject()) {
                    return;
                }
                JsonObject m = ev.getAsJsonObject("message");
                String id = m.get("id").getAsString();
                String fromUuid = m.get("fromUuid").getAsString();
                String fromUsername = m.has("fromUsername") ? m.get("fromUsername").getAsString() : null;
                String toUuid = m.get("toUuid").getAsString();
                String ephemPub = m.get("ephemPub").getAsString();
                String nonce = m.get("nonce").getAsString();
                String ciphertext = m.get("ciphertext").getAsString();
                String photoKey = m.has("photoKey") && !m.get("photoKey").isJsonNull() ? m.get("photoKey").getAsString() : null;
                long createdAt = m.has("createdAt") ? m.get("createdAt").getAsLong() : System.currentTimeMillis();
                processInboundEncryptedMessage(id, fromUuid, toUuid, fromUsername, ephemPub, nonce, ciphertext, photoKey, createdAt, true);
                String ackStatus = (activeChatPeer != null && fromUsername != null && activeChatPeer.equalsIgnoreCase(fromUsername))
                        ? "READ" : "DELIVERED";
                if (ackMessagesSync(Collections.singletonList(id), ackStatus) && "READ".equals(ackStatus)) {
                    if (ackedReadMessageIds.size() > 2000) {
                        ackedReadMessageIds.clear();
                    }
                    ackedReadMessageIds.add(id);
                }
            }
            case "CALL_OFFER" -> {
                String callId = ev.has("callId") ? ev.get("callId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                String fromUsername = ev.has("fromUsername") ? ev.get("fromUsername").getAsString() : null;
                boolean video = ev.has("mode") && "video".equalsIgnoreCase(ev.get("mode").getAsString());
                PeerInfo sender = resolvePeerByUuidSync(fromUuid);
                String callerName = sender != null ? sender.username()
                        : (fromUsername != null ? fromUsername : StrenthphoneClient.phoneData().usernameForUuid(fromUuid));
                if (callerName != null && !callerName.isEmpty()) {
                    StrenthphoneClient.notifications().pushIncomingCall(callId, fromUuid, callerName, video);
                }
            }
            case "CALL_RINGING" -> {
                String callId = ev.has("callId") ? ev.get("callId").getAsString() : "";
                MinecraftClient.getInstance().execute(() -> {
                    StrenthphoneClient.phoneAppState().onPeerRinging(callId);
                    StrenthphoneClient.faceTimeAppState().onPeerRinging(callId);
                });
            }
            case "CALL_TURN_ALLOC" -> {
                CallMedia call = media;
                if (call != null && ev.has("fromUuid") && ev.has("callId") && call.callId.equals(ev.get("callId").getAsString())
                        && ev.has("turnRelayIp") && ev.has("turnRelayPort") && ev.has("signature") && ev.has("ephemCallPub")) {
                    call.announce(ev);
                }
            }
            case "CALL_ACCEPT" -> {
                String callId = ev.has("callId") ? ev.get("callId").getAsString() : "";
                MinecraftClient.getInstance().execute(() -> {
                    String sender = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                    PhoneAppState phone = StrenthphoneClient.phoneAppState();
                    FaceTimeAppState video = StrenthphoneClient.faceTimeAppState();
                    if (phone.outgoingCall && matchesCallPeer(sender, phone.activeCallUser)) {
                        phone.onPeerAccepted(callId);
                    }
                    if (video.outgoingCall && matchesCallPeer(sender, video.activeCallUser)) {
                        video.onPeerAccepted(callId);
                    }
                });
            }
            case "CALL_DECLINE", "CALL_END" -> {
                String callId = ev.has("callId") ? ev.get("callId").getAsString() : "";
                String reason = ev.has("reason") && !ev.get("reason").isJsonNull() ? ev.get("reason").getAsString() : "";
                String label = switch (reason) {
                    case "OFFLINE" -> "Unavailable";
                    case "BUSY" -> "Busy";
                    case "DND" -> "Unavailable";
                    case "DECLINED" -> "Declined";
                    case "RATE_LIMITED" -> "Too many calls";
                    case "NO_ANSWER" -> "No Answer";
                    default -> "CALL_DECLINE".equals(type) ? "Declined" : "Call Ended";
                };
                StrenthphoneClient.notifications().dismissIncomingCallFromPeer(callId);
                MinecraftClient.getInstance().execute(() -> {
                    StrenthphoneClient.phoneAppState().onPeerTerminated(callId, label);
                    StrenthphoneClient.faceTimeAppState().onPeerTerminated(callId, label, StrenthphoneClient.phoneData());
                });
            }
            case "MESSAGE_STATUS" -> {
                if (!ev.has("messageIds") || !ev.get("messageIds").isJsonArray()) {
                    return;
                }
                String st = ev.has("status") ? ev.get("status").getAsString() : "DELIVERED";
                String label = "READ".equals(st) ? "Read" : "Delivered";
                List<String> ids = new ArrayList<>();
                for (JsonElement el : ev.getAsJsonArray("messageIds")) {
                    ids.add(el.getAsString());
                }
                MinecraftClient.getInstance().execute(() -> StrenthphoneClient.messages().updateMessageStatuses(ids, label));
            }
            case "GROUP_UPDATED" -> syncGroupsSync();
            case "GROUP_CHAT_MESSAGE" -> {
                String id = ev.has("id") ? ev.get("id").getAsString() : "";
                String groupId = ev.has("groupId") ? ev.get("groupId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                String fromUsername = ev.has("fromUsername") && !ev.get("fromUsername").isJsonNull()
                        ? ev.get("fromUsername").getAsString() : null;
                String ephemPub = ev.has("ephemPub") ? ev.get("ephemPub").getAsString() : "";
                String nonce = ev.has("nonce") ? ev.get("nonce").getAsString() : "";
                String ciphertext = ev.has("ciphertext") ? ev.get("ciphertext").getAsString() : "";
                String photoKey = ev.has("photoKey") && !ev.get("photoKey").isJsonNull() ? ev.get("photoKey").getAsString() : null;
                long createdAt = ev.has("createdAt") ? ev.get("createdAt").getAsLong() : System.currentTimeMillis();
                if (!id.isEmpty() && !groupId.isEmpty() && !ephemPub.isEmpty()) {
                    processInboundEncryptedGroupMessage(id, groupId, fromUuid, fromUsername, ephemPub, nonce, ciphertext, photoKey, createdAt, true);
                }
            }
            case "GROUP_CALL_OFFER" -> {
                String callId = ev.has("callId") ? ev.get("callId").getAsString() : "";
                String groupId = ev.has("groupId") ? ev.get("groupId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                String fromUsername = ev.has("fromUsername") && !ev.get("fromUsername").isJsonNull()
                        ? ev.get("fromUsername").getAsString() : "Friend";
                boolean video = ev.has("mode") && "video".equalsIgnoreCase(ev.get("mode").getAsString());
                MessagesDataStore.ConversationThread gt = StrenthphoneClient.messages().findGroupThread(groupId);
                if (gt == null) {
                    syncGroupsSync();
                    gt = StrenthphoneClient.messages().findGroupThread(groupId);
                }
                String groupName = ev.has("groupName") && !ev.get("groupName").isJsonNull()
                        ? ev.get("groupName").getAsString()
                        : (gt != null ? gt.displayName() : "Group Call");
                StrenthphoneClient.notifications().pushIncomingGroupCall(callId, groupId, groupName, fromUuid, fromUsername, video);
            }
            case "GROUP_CALL_JOIN" -> {
                GroupCallMedia gm = groupMedia;
                String callId = ev.has("callId") ? ev.get("callId").getAsString() : "";
                String groupId = ev.has("groupId") ? ev.get("groupId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                String fromUsername = ev.has("fromUsername") && !ev.get("fromUsername").isJsonNull()
                        ? ev.get("fromUsername").getAsString() : "Player";
                if (gm != null && gm.groupId.equals(groupId) && gm.callId.equals(callId)) {
                    gm.onPeerJoined(fromUuid, fromUsername);
                }
            }
            case "GROUP_CALL_LEAVE" -> {
                GroupCallMedia gm = groupMedia;
                String groupId = ev.has("groupId") ? ev.get("groupId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                if (gm != null && gm.groupId.equals(groupId)) {
                    gm.onPeerLeft(fromUuid);
                }
            }
            case "GROUP_CALL_TURN_ALLOC" -> {
                GroupCallMedia gm = groupMedia;
                if (gm != null && ev.has("groupId") && ev.has("callId")
                        && gm.groupId.equals(ev.get("groupId").getAsString())
                        && gm.callId.equals(ev.get("callId").getAsString())
                        && ev.has("turnRelayIp") && ev.has("turnRelayPort")
                        && ev.has("signature") && ev.has("ephemCallPub")) {
                    gm.onPeerTurnAlloc(ev);
                }
            }
            case "FRIEND_REMOVED" -> {
                if (ev.has("uuid")) {
                    String uuid = ev.get("uuid").getAsString();
                    MinecraftClient.getInstance().execute(() -> closeCallsWith(uuid));
                }
                syncFriendsSync();
            }
            case "FRIENDS_CHANGED", "FRIEND_REQUEST", "FRIEND_ACCEPTED", "FRIEND_DECLINED" -> syncFriendsSync();
            case "PHONE_STATE" -> {
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                if (fromUuid.isEmpty()) {
                    return;
                }
                boolean out = ev.has("phoneOut") && ev.get("phoneOut").getAsBoolean();
                boolean placed = ev.has("placed") && ev.get("placed").getAsBoolean()
                        && ev.has("x") && ev.has("y") && ev.has("z");
                boolean inShare = ev.has("inShare") && ev.get("inShare").getAsBoolean();
                int color = ev.has("caseColor") ? (ev.get("caseColor").getAsInt() & 0xFFFFFF) : 0x1C1C1E;
                double px = placed ? ev.get("x").getAsDouble() : 0.0;
                double py = placed ? ev.get("y").getAsDouble() : 0.0;
                double pz = placed ? ev.get("z").getAsDouble() : 0.0;
                float pyaw = placed && ev.has("yaw") ? ev.get("yaw").getAsFloat() : 0.0f;
                String norm = fromUuid.replace("-", "").toLowerCase(Locale.ENGLISH);
                if (out || placed) {
                    remotePhoneStates.put(norm, new RemotePhoneState(out, color, placed, inShare, ev.has("landscape") && ev.get("landscape").getAsBoolean(), px, py, pz, pyaw, System.currentTimeMillis()));
                } else {
                    remotePhoneStates.remove(norm);
                }
            }
            case "TTT_INVITE" -> {
                String inviteId = ev.has("inviteId") ? ev.get("inviteId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                String fromUsername = ev.has("fromUsername") && !ev.get("fromUsername").isJsonNull()
                        ? ev.get("fromUsername").getAsString() : null;
                PeerInfo sender = resolvePeerByUuidSync(fromUuid);
                String name = sender != null ? sender.username()
                        : (fromUsername != null ? fromUsername : StrenthphoneClient.phoneData().usernameForUuid(fromUuid));
                if (!inviteId.isEmpty() && !fromUuid.isEmpty() && name != null && !name.isEmpty()) {
                    StrenthphoneClient.notifications().pushGameInvite(inviteId, fromUuid, name);
                }
            }
            case "TTT_ACCEPT" -> {
                String inviteId = ev.has("inviteId") ? ev.get("inviteId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                String fromUsername = ev.has("fromUsername") && !ev.get("fromUsername").isJsonNull()
                        ? ev.get("fromUsername").getAsString() : "";
                MinecraftClient.getInstance().execute(() ->
                        StrenthphoneClient.ticTacToeAppState().onPeerAccepted(inviteId, fromUuid, fromUsername));
            }
            case "TTT_DECLINE" -> {
                String inviteId = ev.has("inviteId") ? ev.get("inviteId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                String reason = ev.has("reason") && !ev.get("reason").isJsonNull() ? ev.get("reason").getAsString() : "";
                StrenthphoneClient.notifications().dismissGameInvite(inviteId);
                MinecraftClient.getInstance().execute(() ->
                        StrenthphoneClient.ticTacToeAppState().onPeerDeclined(inviteId, fromUuid, reason));
            }
            case "TTT_MOVE" -> {
                String inviteId = ev.has("inviteId") ? ev.get("inviteId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                int cell = ev.has("cell") ? ev.get("cell").getAsInt() : -1;
                MinecraftClient.getInstance().execute(() ->
                        StrenthphoneClient.ticTacToeAppState().onPeerMove(inviteId, fromUuid, cell));
            }
            case "TTT_REMATCH" -> {
                String inviteId = ev.has("inviteId") ? ev.get("inviteId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                MinecraftClient.getInstance().execute(() ->
                        StrenthphoneClient.ticTacToeAppState().onPeerRematch(inviteId, fromUuid));
            }
            case "TTT_LEAVE" -> {
                String inviteId = ev.has("inviteId") ? ev.get("inviteId").getAsString() : "";
                String fromUuid = ev.has("fromUuid") ? ev.get("fromUuid").getAsString() : "";
                StrenthphoneClient.notifications().dismissGameInvite(inviteId);
                MinecraftClient.getInstance().execute(() ->
                        StrenthphoneClient.ticTacToeAppState().onPeerLeft(inviteId, fromUuid));
            }
            case "PHOTO_ACKED" -> {
            }
            default -> {
            }
        }
    }
}
