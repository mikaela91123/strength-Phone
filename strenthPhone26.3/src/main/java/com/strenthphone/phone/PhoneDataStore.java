package com.strenthphone.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PhoneDataStore {
    public enum CallDirection {
        OUTGOING,
        INCOMING,
        MISSED
    }

    public record CallEntry(String id, String username, CallDirection direction, String timeLabel) {
        public boolean isMissed() {
            return direction == CallDirection.MISSED;
        }
    }

    public record MutualContact(String username, boolean online, String note) {}

    public record FriendRequest(String username, boolean incoming, String timeLabel) {}

    public record FaceTimeEntry(String id, String username, CallDirection direction, String detailText, String timeLabel) {
        public boolean isMissed() {
            return direction == CallDirection.MISSED;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DATA_PATH = FabricLoader.getInstance().getConfigDir().resolve("strenthphone_phone.json");
    private static final DateTimeFormatter SHORT_TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private List<CallEntry> recents = new ArrayList<>();
    private List<FaceTimeEntry> faceTimeRecents = new ArrayList<>();
    private List<MutualContact> contacts = new ArrayList<>();
    private List<FriendRequest> friendRequests = new ArrayList<>();
    private List<String> blockedPlayers = new ArrayList<>();
    private boolean allowFriendRequests = true;
    private boolean requestsSeeded = false;
    private boolean faceTimeSeeded = false;
    private boolean cleanV1 = false;
    private transient Map<String, String> uuidByUsername = new ConcurrentHashMap<>();
    private transient Map<String, String> usernameByUuid = new ConcurrentHashMap<>();

    public static PhoneDataStore load() {
        if (Files.exists(DATA_PATH)) {
            try {
                PhoneDataStore loaded = GSON.fromJson(Files.readString(DATA_PATH), PhoneDataStore.class);
                if (loaded != null) {
                    if (loaded.recents == null) {
                        loaded.recents = new ArrayList<>();
                    }
                    if (loaded.faceTimeRecents == null) {
                        loaded.faceTimeRecents = new ArrayList<>();
                    }
                    if (loaded.contacts == null) {
                        loaded.contacts = new ArrayList<>();
                    }
                    if (loaded.friendRequests == null) {
                        loaded.friendRequests = new ArrayList<>();
                    }
                    if (loaded.blockedPlayers == null) {
                        loaded.blockedPlayers = new ArrayList<>();
                    }
                    if (loaded.uuidByUsername == null) {
                        loaded.uuidByUsername = new ConcurrentHashMap<>();
                    }
                    if (loaded.usernameByUuid == null) {
                        loaded.usernameByUuid = new ConcurrentHashMap<>();
                    }
                    if (!loaded.cleanV1) {
                        loaded.recents.clear();
                        loaded.faceTimeRecents.clear();
                        loaded.contacts.clear();
                        loaded.friendRequests.clear();
                        loaded.blockedPlayers.clear();
                        loaded.cleanV1 = true;
                        loaded.requestsSeeded = true;
                        loaded.faceTimeSeeded = true;
                        loaded.save();
                    }
                    loaded.sortContacts();
                    return loaded;
                }
            } catch (Exception ignored) {
            }
        }
        PhoneDataStore store = createInitialPreview();
        store.save();
        return store;
    }

    private static PhoneDataStore createInitialPreview() {
        PhoneDataStore store = new PhoneDataStore();
        store.cleanV1 = true;
        store.requestsSeeded = true;
        store.faceTimeSeeded = true;
        return store;
    }

    public void bindUserUuid(String uuid, String username) {
        if (uuid != null && !uuid.isEmpty() && username != null && !username.isEmpty()) {
            uuidByUsername.put(username.toLowerCase(Locale.ENGLISH), uuid);
            usernameByUuid.put(uuid, username);
        }
    }

    public String uuidForUsername(String username) {
        if (username == null) {
            return null;
        }
        return uuidByUsername.get(username.toLowerCase(Locale.ENGLISH));
    }

    public String usernameForUuid(String uuid) {
        if (uuid == null) {
            return null;
        }
        return usernameByUuid.get(uuid);
    }

    public void syncFromRelay(
            List<MutualContact> nextContacts,
            List<FriendRequest> nextRequests,
            List<String> nextBlocked,
            boolean allowReq,
            Map<String, String> nextUuids
    ) {
        contacts.clear();
        if (nextContacts != null) {
            contacts.addAll(nextContacts);
        }
        friendRequests.clear();
        if (nextRequests != null) {
            friendRequests.addAll(nextRequests);
        }
        blockedPlayers.clear();
        if (nextBlocked != null) {
            blockedPlayers.addAll(nextBlocked);
        }
        this.allowFriendRequests = allowReq;
        if (nextUuids != null) {
            for (Map.Entry<String, String> e : nextUuids.entrySet()) {
                bindUserUuid(e.getValue(), e.getKey());
            }
        }
        this.cleanV1 = true;
        sortContacts();
        save();
    }

    private void sortContacts() {
        contacts.sort(Comparator.comparing(c -> c.username().toLowerCase(Locale.ENGLISH)));
    }

    public void save() {
        try {
            Files.createDirectories(DATA_PATH.getParent());
            Files.writeString(DATA_PATH, GSON.toJson(this));
        } catch (IOException ignored) {
        }
    }

    public List<CallEntry> recents() {
        return recents;
    }

    public List<FaceTimeEntry> faceTimeRecents() {
        return faceTimeRecents;
    }

    public List<MutualContact> contacts() {
        return contacts;
    }

    public List<FriendRequest> friendRequests() {
        return friendRequests;
    }

    public List<String> blockedPlayers() {
        return blockedPlayers;
    }

    public boolean isAllowFriendRequests() {
        return allowFriendRequests;
    }

    public void setAllowFriendRequests(boolean allow) {
        this.allowFriendRequests = allow;
        save();
    }

    public int missedCount() {
        int count = 0;
        for (CallEntry entry : recents) {
            if (entry.isMissed()) {
                count++;
            }
        }
        return count;
    }

    public int incomingRequestCount() {
        int count = 0;
        for (FriendRequest req : friendRequests) {
            if (req.incoming()) {
                count++;
            }
        }
        return count;
    }

    public MutualContact findContact(String username) {
        if (username == null) {
            return null;
        }
        for (MutualContact c : contacts) {
            if (c.username().equalsIgnoreCase(username)) {
                return c;
            }
        }
        return null;
    }

    public String friendRequestError(String rawUsername, String selfUsername) {
        String name = rawUsername == null ? "" : rawUsername.trim();
        if (name.length() < 3 || name.length() > 16 || !name.matches("[A-Za-z0-9_]+")) {
            return "Enter a valid Minecraft username (3-16 chars)";
        }
        if (selfUsername != null && name.equalsIgnoreCase(selfUsername)) {
            return "You cannot send a request to yourself";
        }
        if (findContact(name) != null) {
            return name + " is already in your Contacts";
        }
        for (String blocked : blockedPlayers) {
            if (blocked.equalsIgnoreCase(name)) {
                return "Unblock " + name + " first in My Card";
            }
        }
        for (FriendRequest req : friendRequests) {
            if (req.incoming() && req.username().equalsIgnoreCase(name)) {
                return name + " already sent you a request";
            }
        }
        return null;
    }

    public void acceptFriendRequest(String username) {
        boolean removed = friendRequests.removeIf(r -> r.incoming() && r.username().equalsIgnoreCase(username));
        if (removed) {
            if (findContact(username) == null) {
                contacts.add(new MutualContact(username, true, "Online"));
                sortContacts();
            }
            save();
        }
    }

    public void declineOrCancelRequest(String username) {
        if (friendRequests.removeIf(r -> r.username().equalsIgnoreCase(username))) {
            save();
        }
    }

    public void blockPlayer(String username) {
        contacts.removeIf(c -> c.username().equalsIgnoreCase(username));
        friendRequests.removeIf(r -> r.username().equalsIgnoreCase(username));
        boolean exists = false;
        for (String b : blockedPlayers) {
            if (b.equalsIgnoreCase(username)) {
                exists = true;
                break;
            }
        }
        if (!exists) {
            blockedPlayers.add(username);
        }
        save();
    }

    public void unblockPlayer(String username) {
        if (blockedPlayers.removeIf(b -> b.equalsIgnoreCase(username))) {
            save();
        }
    }

    public void removeRecentById(String id) {
        if (recents.removeIf(e -> e.id().equals(id))) {
            save();
        }
    }

    public void removeContactByName(String username) {
        if (contacts.removeIf(c -> c.username().equalsIgnoreCase(username))) {
            save();
        }
    }

    public void logOutgoingVoiceCall(String username) {
        String nowLabel = LocalTime.now().format(SHORT_TIME);
        recents.add(0, new CallEntry(UUID.randomUUID().toString(), username, CallDirection.OUTGOING, nowLabel));
        if (recents.size() > 40) {
            recents.remove(recents.size() - 1);
        }
        save();
    }

    public void logIncomingVoiceCall(String username, boolean missed) {
        if (username == null || username.isEmpty()) {
            return;
        }
        String nowLabel = LocalTime.now().format(SHORT_TIME);
        recents.add(0, new CallEntry(UUID.randomUUID().toString(), username, missed ? CallDirection.MISSED : CallDirection.INCOMING, nowLabel));
        if (recents.size() > 40) {
            recents.remove(recents.size() - 1);
        }
        save();
    }

    public void logOutgoingFaceTime(String username, long talkSeconds) {
        logFaceTimeCall(username, CallDirection.OUTGOING, talkSeconds);
    }

    public void logIncomingFaceTime(String username, boolean missed, long talkSeconds) {
        logFaceTimeCall(username, missed ? CallDirection.MISSED : CallDirection.INCOMING, talkSeconds);
    }

    private void logFaceTimeCall(String username, CallDirection dir, long talkSeconds) {
        if (username == null || username.isEmpty()) {
            return;
        }
        String nowLabel = LocalTime.now().format(SHORT_TIME);
        String detail;
        if (dir == CallDirection.MISSED) {
            detail = "Missed";
        } else {
            String prefix = dir == CallDirection.INCOMING ? "Incoming" : "Outgoing";
            if (talkSeconds <= 0L) {
                detail = prefix + ", Canceled";
            } else if (talkSeconds < 60L) {
                detail = prefix + ", " + talkSeconds + " sec";
            } else {
                detail = prefix + ", " + Math.max(1L, talkSeconds / 60L) + " min";
            }
        }
        faceTimeRecents.add(0, new FaceTimeEntry(UUID.randomUUID().toString(), username, dir, detail, nowLabel));
        if (faceTimeRecents.size() > 40) {
            faceTimeRecents.remove(faceTimeRecents.size() - 1);
        }
        save();
    }
}
