package com.strenthphone.net;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class IdentityKeyStore {
    public static final class LocalIdentity {
        public String uuid;
        public String ed25519Pub;
        public String ed25519Priv;
        public String x25519Pub;
        public String x25519Priv;
        public String accessToken;
        public long tokenExpiresAt;
        public String cachedUsername;
        public String syncedPrivacyMode;
        public Boolean syncedAllowFriendRequests;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path LEGACY_PATH = FabricLoader.getInstance().getConfigDir().resolve("strenthphone_identity.json");
    private static final Path STORE_PATH = resolveSharedStorePath();

    private Map<String, LocalIdentity> identities = new HashMap<>();

    private static Path resolveSharedStorePath() {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH);
            String userHome = System.getProperty("user.home", "");
            Path baseDir;
            if (os.contains("win")) {
                String appData = System.getenv("APPDATA");
                if (appData != null && !appData.isBlank()) {
                    baseDir = Path.of(appData, "Strenthphone");
                } else if (!userHome.isBlank()) {
                    baseDir = Path.of(userHome, "AppData", "Roaming", "Strenthphone");
                } else {
                    return LEGACY_PATH;
                }
            } else if (os.contains("mac")) {
                if (!userHome.isBlank()) {
                    baseDir = Path.of(userHome, "Library", "Application Support", "Strenthphone");
                } else {
                    return LEGACY_PATH;
                }
            } else {
                String xdg = System.getenv("XDG_CONFIG_HOME");
                if (xdg != null && !xdg.isBlank()) {
                    baseDir = Path.of(xdg, "strenthphone");
                } else if (!userHome.isBlank()) {
                    baseDir = Path.of(userHome, ".config", "strenthphone");
                } else {
                    return LEGACY_PATH;
                }
            }
            return baseDir.resolve("strenthphone_identity.json");
        } catch (Exception ignored) {
            return LEGACY_PATH;
        }
    }

    private static IdentityKeyStore readStore(Path path) {
        if (path == null || !Files.exists(path)) {
            return null;
        }
        try {
            IdentityKeyStore loaded = GSON.fromJson(Files.readString(path), IdentityKeyStore.class);
            if (loaded != null) {
                if (loaded.identities == null) {
                    loaded.identities = new HashMap<>();
                }
                return loaded;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static synchronized IdentityKeyStore load() {
        IdentityKeyStore shared = readStore(STORE_PATH);
        IdentityKeyStore legacy = STORE_PATH.equals(LEGACY_PATH) ? null : readStore(LEGACY_PATH);
        if (shared != null) {
            boolean merged = false;
            if (legacy != null) {
                for (Map.Entry<String, LocalIdentity> entry : legacy.identities.entrySet()) {
                    if (!shared.identities.containsKey(entry.getKey()) && entry.getValue() != null) {
                        shared.identities.put(entry.getKey(), entry.getValue());
                        merged = true;
                    }
                }
            }
            if (merged) {
                shared.save();
            }
            return shared;
        }
        if (legacy != null) {
            legacy.save();
            return legacy;
        }
        return new IdentityKeyStore();
    }

    public synchronized LocalIdentity getOrCreateIdentity(String cleanUuid) throws Exception {
        LocalIdentity id = identities.get(cleanUuid);
        if (id != null && id.ed25519Pub != null && id.ed25519Priv != null && id.x25519Pub != null && id.x25519Priv != null) {
            return id;
        }
        KeyPair ed = CryptoBox.generateEd25519();
        KeyPair x = CryptoBox.generateX25519();
        id = new LocalIdentity();
        id.uuid = cleanUuid;
        id.ed25519Pub = Base64.getEncoder().encodeToString(ed.getPublic().getEncoded());
        id.ed25519Priv = Base64.getEncoder().encodeToString(ed.getPrivate().getEncoded());
        id.x25519Pub = Base64.getEncoder().encodeToString(x.getPublic().getEncoded());
        id.x25519Priv = Base64.getEncoder().encodeToString(x.getPrivate().getEncoded());
        identities.put(cleanUuid, id);
        save();
        return id;
    }

    public synchronized PrivateKey getEd25519PrivateKey(String cleanUuid) throws Exception {
        LocalIdentity id = getOrCreateIdentity(cleanUuid);
        return CryptoBox.decodeEd25519Private(id.ed25519Priv);
    }

    public synchronized PrivateKey getX25519PrivateKey(String cleanUuid) throws Exception {
        LocalIdentity id = getOrCreateIdentity(cleanUuid);
        return CryptoBox.decodeX25519Private(id.x25519Priv);
    }

    public synchronized LocalIdentity getIdentity(String cleanUuid) {
        return cleanUuid == null ? null : identities.get(cleanUuid);
    }

    public synchronized void saveSession(
            String cleanUuid,
            String accessToken,
            long tokenExpiresAt,
            String username,
            String privacyMode,
            Boolean allowFriendRequests
    ) {
        LocalIdentity id = identities.get(cleanUuid);
        if (id == null) {
            return;
        }
        id.accessToken = accessToken;
        id.tokenExpiresAt = tokenExpiresAt;
        id.cachedUsername = username;
        if (privacyMode != null) {
            id.syncedPrivacyMode = privacyMode;
        }
        if (allowFriendRequests != null) {
            id.syncedAllowFriendRequests = allowFriendRequests;
        }
        save();
    }

    public synchronized void saveSyncedPrivacy(String cleanUuid, String privacyMode, boolean allowFriendRequests) {
        LocalIdentity id = identities.get(cleanUuid);
        if (id == null) {
            return;
        }
        id.syncedPrivacyMode = privacyMode;
        id.syncedAllowFriendRequests = allowFriendRequests;
        save();
    }

    public synchronized void clearSession(String cleanUuid) {
        LocalIdentity id = cleanUuid == null ? null : identities.get(cleanUuid);
        if (id == null) {
            return;
        }
        id.accessToken = null;
        id.tokenExpiresAt = 0L;
        save();
    }

    public synchronized void save() {
        try {
            Path parent = STORE_PATH.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path tmp = STORE_PATH.resolveSibling("strenthphone_identity.json.tmp");
            Files.writeString(tmp, GSON.toJson(this));
            try {
                Files.move(tmp, STORE_PATH, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFallback) {
                Files.move(tmp, STORE_PATH, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ignored) {
        }
    }
}
