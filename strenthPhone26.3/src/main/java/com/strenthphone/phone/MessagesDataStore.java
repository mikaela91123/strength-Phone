package com.strenthphone.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MessagesDataStore {
    public static final class MessageEntry {
        public String id;
        public boolean fromSelf;
        public String senderUsername;
        public String text;
        public String photoFileName;
        public String voiceFileName;
        public long voiceDurationMs;
        public int[] voiceWaveform;
        public String timeLabel;
        public String statusLabel;
        public long timestampMillis;

        public MessageEntry() {
        }

        public MessageEntry(
                String id,
                boolean fromSelf,
                String text,
                String photoFileName,
                String timeLabel,
                String statusLabel,
                long timestampMillis
        ) {
            this(id, fromSelf, "", text, photoFileName, timeLabel, statusLabel, timestampMillis);
        }

        public MessageEntry(
                String id,
                boolean fromSelf,
                String senderUsername,
                String text,
                String photoFileName,
                String timeLabel,
                String statusLabel,
                long timestampMillis
        ) {
            this.id = id;
            this.fromSelf = fromSelf;
            this.senderUsername = senderUsername == null ? "" : senderUsername;
            this.text = text == null ? "" : text;
            this.photoFileName = photoFileName == null ? "" : photoFileName;
            this.voiceFileName = "";
            this.voiceDurationMs = 0L;
            this.voiceWaveform = null;
            this.timeLabel = timeLabel == null ? "" : timeLabel;
            this.statusLabel = statusLabel == null ? "" : statusLabel;
            this.timestampMillis = timestampMillis;
        }

        public MessageEntry(
                String id,
                boolean fromSelf,
                String voiceFileName,
                long voiceDurationMs,
                int[] voiceWaveform,
                String timeLabel,
                String statusLabel,
                long timestampMillis
        ) {
            this(id, fromSelf, "", voiceFileName, voiceDurationMs, voiceWaveform, timeLabel, statusLabel, timestampMillis);
        }

        public MessageEntry(
                String id,
                boolean fromSelf,
                String senderUsername,
                String voiceFileName,
                long voiceDurationMs,
                int[] voiceWaveform,
                String timeLabel,
                String statusLabel,
                long timestampMillis
        ) {
            this.id = id;
            this.fromSelf = fromSelf;
            this.senderUsername = senderUsername == null ? "" : senderUsername;
            this.text = "";
            this.photoFileName = "";
            this.voiceFileName = voiceFileName == null ? "" : voiceFileName;
            this.voiceDurationMs = Math.max(0L, voiceDurationMs);
            this.voiceWaveform = voiceWaveform;
            this.timeLabel = timeLabel == null ? "" : timeLabel;
            this.statusLabel = statusLabel == null ? "" : statusLabel;
            this.timestampMillis = timestampMillis;
        }

        public boolean hasPhoto() {
            return photoFileName != null && !photoFileName.isEmpty();
        }

        public boolean hasVoice() {
            return voiceFileName != null && !voiceFileName.isEmpty();
        }
    }

    public record GroupSnapshot(
            String groupId,
            String name,
            List<String> memberUuids,
            List<String> memberUsernames,
            long updatedAtMillis
    ) {}

    public static final class ConversationThread {
        public String username;
        public boolean isGroup;
        public String groupId;
        public String groupName;
        public List<String> memberUuids = new ArrayList<>();
        public List<String> memberUsernames = new ArrayList<>();
        public int unreadCount;
        public long lastActivityMillis;
        public List<MessageEntry> messages = new ArrayList<>();

        public ConversationThread() {
        }

        public ConversationThread(String username, int unreadCount, long lastActivityMillis, List<MessageEntry> messages) {
            this.username = username;
            this.isGroup = false;
            this.groupId = "";
            this.groupName = "";
            this.unreadCount = unreadCount;
            this.lastActivityMillis = lastActivityMillis;
            this.messages = messages;
        }

        public boolean isGroupThread() {
            return isGroup && groupId != null && !groupId.isEmpty();
        }

        public String displayName() {
            if (isGroupThread()) {
                return (groupName != null && !groupName.isBlank()) ? groupName : "Group Chat";
            }
            return username == null ? "" : username;
        }

        public String lastPreviewText() {
            if (messages == null || messages.isEmpty()) {
                return isGroupThread() ? (memberUsernames != null ? memberUsernames.size() + " members" : "Group created") : "No messages yet";
            }
            MessageEntry last = messages.get(messages.size() - 1);
            String body;
            if (last.hasVoice()) {
                body = "Voice message";
            } else if (last.hasPhoto() && (last.text == null || last.text.isBlank())) {
                body = "Photo";
            } else {
                body = last.text == null ? "" : last.text;
            }
            if (isGroupThread() && !last.fromSelf && last.senderUsername != null && !last.senderUsername.isEmpty()) {
                return last.senderUsername + ": " + body;
            }
            return body;
        }

        public String lastTimeLabel() {
            if (messages == null || messages.isEmpty()) {
                return "";
            }
            return messages.get(messages.size() - 1).timeLabel;
        }
    }

    private static final Gson GSON = new GsonBuilder().create();
    private static final Path DATA_PATH = FabricLoader.getInstance().getConfigDir().resolve("strenthphone_messages.json");
    private static final Path TMP_PATH = FabricLoader.getInstance().getConfigDir().resolve("strenthphone_messages.json.tmp");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final ScheduledExecutorService SAVE_EXECUTOR = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "strenthphone-msg-save");
        t.setDaemon(true);
        return t;
    });
    private static volatile String pendingJson = null;
    private static final AtomicBoolean saveScheduled = new AtomicBoolean(false);
    private static final Object WRITE_LOCK = new Object();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(MessagesDataStore::flushPendingNow, "strenthphone-msg-flush"));
    }

    private List<ConversationThread> threads = new ArrayList<>();
    private List<String> recentEmojis = new ArrayList<>();
    private int version = 1;
    private boolean cleanV1 = false;

    public static MessagesDataStore load() {
        if (Files.exists(DATA_PATH)) {
            try {
                MessagesDataStore loaded = GSON.fromJson(Files.readString(DATA_PATH), MessagesDataStore.class);
                if (loaded != null) {
                    if (loaded.threads == null) {
                        loaded.threads = new ArrayList<>();
                    }
                    if (loaded.recentEmojis == null) {
                        loaded.recentEmojis = new ArrayList<>();
                    }
                    for (ConversationThread t : loaded.threads) {
                        if (t.messages == null) {
                            t.messages = new ArrayList<>();
                        }
                        if (t.memberUuids == null) {
                            t.memberUuids = new ArrayList<>();
                        }
                        if (t.memberUsernames == null) {
                            t.memberUsernames = new ArrayList<>();
                        }
                    }
                    if (!loaded.cleanV1) {
                        loaded.threads.clear();
                        loaded.cleanV1 = true;
                        loaded.version++;
                        loaded.save();
                    }
                    loaded.sortThreads();
                    return loaded;
                }
            } catch (Exception ignored) {
            }
        }
        MessagesDataStore store = createInitialPreview();
        store.save();
        return store;
    }

    private static MessagesDataStore createInitialPreview() {
        MessagesDataStore store = new MessagesDataStore();
        store.cleanV1 = true;
        return store;
    }

    private void sortThreads() {
        threads.sort(Comparator.comparingLong((ConversationThread t) -> t.lastActivityMillis).reversed());
    }

    public int version() {
        return version;
    }

    public List<ConversationThread> threads() {
        return threads;
    }

    public List<String> recentEmojis() {
        return recentEmojis;
    }

    public void recordRecentEmoji(String emojiChars) {
        if (emojiChars == null || emojiChars.isEmpty()) {
            return;
        }
        recentEmojis.remove(emojiChars);
        recentEmojis.add(0, emojiChars);
        if (recentEmojis.size() > 36) {
            recentEmojis.subList(36, recentEmojis.size()).clear();
        }
        version++;
        save();
    }

    public int totalUnreadCount() {
        int sum = 0;
        for (ConversationThread t : threads) {
            sum += Math.max(0, t.unreadCount);
        }
        return sum;
    }

    public int otherUnreadCount(String activePeer) {
        int sum = 0;
        for (ConversationThread t : threads) {
            if (activePeer == null || !t.username.equalsIgnoreCase(activePeer)) {
                sum += Math.max(0, t.unreadCount);
            }
        }
        return sum;
    }

    public ConversationThread findThread(String username) {
        if (username == null) {
            return null;
        }
        for (ConversationThread t : threads) {
            if (t.username.equalsIgnoreCase(username)) {
                return t;
            }
        }
        return null;
    }

    public ConversationThread getOrCreateThread(String username) {
        ConversationThread existing = findThread(username);
        if (existing != null) {
            return existing;
        }
        ConversationThread created = new ConversationThread(username, 0, System.currentTimeMillis(), new ArrayList<>());
        threads.add(created);
        sortThreads();
        version++;
        save();
        return created;
    }

    public void markThreadRead(String username) {
        ConversationThread t = findThread(username);
        if (t != null && t.unreadCount != 0) {
            t.unreadCount = 0;
            version++;
            save();
        }
    }

    public String sendTextMessage(String username, String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        if (text.isEmpty() || username == null || username.isEmpty()) {
            return null;
        }
        String id = UUID.randomUUID().toString();
        ConversationThread t = getOrCreateThread(username);
        long now = System.currentTimeMillis();
        String timeStr = LocalTime.now().format(TIME_FMT);
        t.messages.add(new MessageEntry(id, true, text, "", timeStr, "Sending", now));
        t.lastActivityMillis = now;
        t.unreadCount = 0;
        sortThreads();
        version++;
        save();
        return id;
    }

    public String sendPhotoMessage(String username, String photoFileName) {
        if (photoFileName == null || photoFileName.isEmpty() || username == null || username.isEmpty()) {
            return null;
        }
        String id = UUID.randomUUID().toString();
        ConversationThread t = getOrCreateThread(username);
        long now = System.currentTimeMillis();
        String timeStr = LocalTime.now().format(TIME_FMT);
        t.messages.add(new MessageEntry(id, true, "", photoFileName, timeStr, "Sending", now));
        t.lastActivityMillis = now;
        t.unreadCount = 0;
        sortThreads();
        version++;
        save();
        return id;
    }

    public String sendVoiceMessage(String username, String voiceFileName, long durationMs, int[] waveform) {
        if (voiceFileName == null || voiceFileName.isEmpty() || username == null || username.isEmpty()) {
            return null;
        }
        String id = UUID.randomUUID().toString();
        ConversationThread t = getOrCreateThread(username);
        long now = System.currentTimeMillis();
        String timeStr = LocalTime.now().format(TIME_FMT);
        t.messages.add(new MessageEntry(id, true, voiceFileName, durationMs, waveform, timeStr, "Sending", now));
        t.lastActivityMillis = now;
        t.unreadCount = 0;
        sortThreads();
        version++;
        save();
        return id;
    }

    public boolean receiveIncomingVoiceMessage(
            String id,
            String peerUsername,
            String voiceFileName,
            long durationMs,
            int[] waveform,
            long timestampMillis,
            boolean markUnread
    ) {
        if (id == null || peerUsername == null || peerUsername.isEmpty() || voiceFileName == null || voiceFileName.isEmpty()) {
            return false;
        }
        ConversationThread t = getOrCreateThread(peerUsername);
        for (MessageEntry m : t.messages) {
            if (id.equals(m.id)) {
                if (m.voiceFileName == null || m.voiceFileName.isEmpty()) {
                    m.voiceFileName = voiceFileName;
                    m.voiceDurationMs = Math.max(0L, durationMs);
                    m.voiceWaveform = waveform;
                    version++;
                    save();
                }
                return false;
            }
        }
        long ts = timestampMillis > 0 ? timestampMillis : System.currentTimeMillis();
        String timeStr = LocalDateTime.ofInstant(Instant.ofEpochMilli(ts), ZoneId.systemDefault()).format(TIME_FMT);
        t.messages.add(new MessageEntry(id, false, voiceFileName, durationMs, waveform, timeStr, "", ts));
        t.messages.sort(Comparator.comparingLong(m -> m.timestampMillis));
        t.lastActivityMillis = Math.max(t.lastActivityMillis, ts);
        if (markUnread) {
            t.unreadCount = Math.max(0, t.unreadCount) + 1;
        }
        sortThreads();
        version++;
        save();
        return true;
    }

    public boolean receiveIncomingMessage(
            String id,
            String peerUsername,
            String text,
            String photoFileName,
            long timestampMillis,
            boolean markUnread
    ) {
        if (id == null || peerUsername == null || peerUsername.isEmpty()) {
            return false;
        }
        ConversationThread t = getOrCreateThread(peerUsername);
        for (MessageEntry m : t.messages) {
            if (id.equals(m.id)) {
                if (photoFileName != null && !photoFileName.isEmpty() && (m.photoFileName == null || m.photoFileName.isEmpty())) {
                    m.photoFileName = photoFileName;
                    version++;
                    save();
                }
                return false;
            }
        }
        long ts = timestampMillis > 0 ? timestampMillis : System.currentTimeMillis();
        String timeStr = LocalDateTime.ofInstant(Instant.ofEpochMilli(ts), ZoneId.systemDefault()).format(TIME_FMT);
        t.messages.add(new MessageEntry(id, false, text == null ? "" : text, photoFileName == null ? "" : photoFileName, timeStr, "", ts));
        t.messages.sort(Comparator.comparingLong(m -> m.timestampMillis));
        t.lastActivityMillis = Math.max(t.lastActivityMillis, ts);
        if (markUnread) {
            t.unreadCount = Math.max(0, t.unreadCount) + 1;
        }
        sortThreads();
        version++;
        save();
        return true;
    }

    public void updateMessageStatuses(List<String> ids, String statusLabel) {
        if (ids == null || ids.isEmpty() || statusLabel == null) {
            return;
        }
        boolean changed = false;
        for (ConversationThread t : threads) {
            for (MessageEntry m : t.messages) {
                if (ids.contains(m.id)) {
                    boolean read = "Read".equals(m.statusLabel);
                    boolean delivered = "Delivered".equals(m.statusLabel);
                    if (!statusLabel.equals(m.statusLabel) && !read && (!delivered || "Read".equals(statusLabel))) {
                        m.statusLabel = statusLabel;
                        changed = true;
                    }
                }
            }
        }
        if (changed) {
            version++;
            save();
        }
    }

    public ConversationThread findGroupThread(String groupId) {
        if (groupId == null || groupId.isEmpty()) {
            return null;
        }
        for (ConversationThread t : threads) {
            if (t.isGroupThread() && groupId.equals(t.groupId)) {
                return t;
            }
        }
        return null;
    }

    public ConversationThread upsertGroup(
            String groupId,
            String name,
            List<String> memberUuids,
            List<String> memberUsernames,
            long updatedAtMillis
    ) {
        if (groupId == null || groupId.isEmpty()) {
            return null;
        }
        ConversationThread t = findGroupThread(groupId);
        if (t == null) {
            t = new ConversationThread("group:" + groupId, 0, Math.max(System.currentTimeMillis(), updatedAtMillis), new ArrayList<>());
            t.isGroup = true;
            t.groupId = groupId;
            threads.add(t);
        }
        t.groupName = name == null || name.isBlank() ? "Group Chat" : name.trim();
        t.memberUuids = memberUuids == null ? new ArrayList<>() : new ArrayList<>(memberUuids);
        t.memberUsernames = memberUsernames == null ? new ArrayList<>() : new ArrayList<>(memberUsernames);
        if (updatedAtMillis > t.lastActivityMillis) {
            t.lastActivityMillis = updatedAtMillis;
        }
        sortThreads();
        version++;
        save();
        return t;
    }

    public void syncGroupsFromRelay(List<GroupSnapshot> groups) {
        if (groups == null) {
            return;
        }
        java.util.Set<String> keepIds = new java.util.HashSet<>();
        boolean changed = false;
        for (GroupSnapshot g : groups) {
            if (g == null || g.groupId() == null || g.groupId().isEmpty()) {
                continue;
            }
            keepIds.add(g.groupId());
            ConversationThread existing = findGroupThread(g.groupId());
            if (existing == null) {
                ConversationThread created = new ConversationThread("group:" + g.groupId(), 0, g.updatedAtMillis(), new ArrayList<>());
                created.isGroup = true;
                created.groupId = g.groupId();
                created.groupName = g.name();
                created.memberUuids = new ArrayList<>(g.memberUuids());
                created.memberUsernames = new ArrayList<>(g.memberUsernames());
                threads.add(created);
                changed = true;
            } else {
                if (!g.name().equals(existing.groupName)
                        || !g.memberUuids().equals(existing.memberUuids)
                        || !g.memberUsernames().equals(existing.memberUsernames)) {
                    existing.groupName = g.name();
                    existing.memberUuids = new ArrayList<>(g.memberUuids());
                    existing.memberUsernames = new ArrayList<>(g.memberUsernames());
                    changed = true;
                }
                if (g.updatedAtMillis() > existing.lastActivityMillis) {
                    existing.lastActivityMillis = g.updatedAtMillis();
                    changed = true;
                }
            }
        }
        if (threads.removeIf(t -> t.isGroupThread() && !keepIds.contains(t.groupId))) {
            changed = true;
        }
        if (changed) {
            sortThreads();
            version++;
            save();
        }
    }

    public void removeGroup(String groupId) {
        if (groupId == null || groupId.isEmpty()) {
            return;
        }
        if (threads.removeIf(t -> t.isGroupThread() && groupId.equals(t.groupId))) {
            version++;
            save();
        }
    }

    public String sendGroupTextMessage(String groupId, String rawText, String selfUsername) {
        String text = rawText == null ? "" : rawText.trim();
        ConversationThread t = findGroupThread(groupId);
        if (text.isEmpty() || t == null) {
            return null;
        }
        String id = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();
        String timeStr = LocalTime.now().format(TIME_FMT);
        t.messages.add(new MessageEntry(id, true, selfUsername == null ? "" : selfUsername, text, "", timeStr, "Sending", now));
        t.lastActivityMillis = now;
        t.unreadCount = 0;
        sortThreads();
        version++;
        save();
        return id;
    }

    public String sendGroupPhotoMessage(String groupId, String photoFileName, String selfUsername) {
        ConversationThread t = findGroupThread(groupId);
        if (photoFileName == null || photoFileName.isEmpty() || t == null) {
            return null;
        }
        String id = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();
        String timeStr = LocalTime.now().format(TIME_FMT);
        t.messages.add(new MessageEntry(id, true, selfUsername == null ? "" : selfUsername, "", photoFileName, timeStr, "Sending", now));
        t.lastActivityMillis = now;
        t.unreadCount = 0;
        sortThreads();
        version++;
        save();
        return id;
    }

    public String sendGroupVoiceMessage(String groupId, String voiceFileName, long durationMs, int[] waveform, String selfUsername) {
        ConversationThread t = findGroupThread(groupId);
        if (voiceFileName == null || voiceFileName.isEmpty() || t == null) {
            return null;
        }
        String id = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();
        String timeStr = LocalTime.now().format(TIME_FMT);
        t.messages.add(new MessageEntry(id, true, selfUsername == null ? "" : selfUsername, voiceFileName, durationMs, waveform, timeStr, "Sending", now));
        t.lastActivityMillis = now;
        t.unreadCount = 0;
        sortThreads();
        version++;
        save();
        return id;
    }

    public boolean receiveIncomingGroupMessage(
            String id,
            String groupId,
            String senderUsername,
            boolean fromSelf,
            String text,
            String photoFileName,
            long timestampMillis,
            boolean markUnread
    ) {
        if (id == null || groupId == null || groupId.isEmpty()) {
            return false;
        }
        ConversationThread t = findGroupThread(groupId);
        if (t == null) {
            return false;
        }
        for (MessageEntry m : t.messages) {
            if (id.equals(m.id)) {
                if (photoFileName != null && !photoFileName.isEmpty() && (m.photoFileName == null || m.photoFileName.isEmpty())) {
                    m.photoFileName = photoFileName;
                    version++;
                    save();
                }
                return false;
            }
        }
        long ts = timestampMillis > 0 ? timestampMillis : System.currentTimeMillis();
        String timeStr = LocalDateTime.ofInstant(Instant.ofEpochMilli(ts), ZoneId.systemDefault()).format(TIME_FMT);
        t.messages.add(new MessageEntry(id, fromSelf, senderUsername == null ? "" : senderUsername,
                text == null ? "" : text, photoFileName == null ? "" : photoFileName, timeStr, fromSelf ? "Sent" : "", ts));
        t.messages.sort(Comparator.comparingLong(m -> m.timestampMillis));
        t.lastActivityMillis = Math.max(t.lastActivityMillis, ts);
        if (markUnread && !fromSelf) {
            t.unreadCount = Math.max(0, t.unreadCount) + 1;
        }
        sortThreads();
        version++;
        save();
        return true;
    }

    public boolean receiveIncomingGroupVoiceMessage(
            String id,
            String groupId,
            String senderUsername,
            boolean fromSelf,
            String voiceFileName,
            long durationMs,
            int[] waveform,
            long timestampMillis,
            boolean markUnread
    ) {
        if (id == null || groupId == null || groupId.isEmpty() || voiceFileName == null || voiceFileName.isEmpty()) {
            return false;
        }
        ConversationThread t = findGroupThread(groupId);
        if (t == null) {
            return false;
        }
        for (MessageEntry m : t.messages) {
            if (id.equals(m.id)) {
                if (m.voiceFileName == null || m.voiceFileName.isEmpty()) {
                    m.voiceFileName = voiceFileName;
                    m.voiceDurationMs = Math.max(0L, durationMs);
                    m.voiceWaveform = waveform;
                    version++;
                    save();
                }
                return false;
            }
        }
        long ts = timestampMillis > 0 ? timestampMillis : System.currentTimeMillis();
        String timeStr = LocalDateTime.ofInstant(Instant.ofEpochMilli(ts), ZoneId.systemDefault()).format(TIME_FMT);
        t.messages.add(new MessageEntry(id, fromSelf, senderUsername == null ? "" : senderUsername,
                voiceFileName, durationMs, waveform, timeStr, fromSelf ? "Sent" : "", ts));
        t.messages.sort(Comparator.comparingLong(m -> m.timestampMillis));
        t.lastActivityMillis = Math.max(t.lastActivityMillis, ts);
        if (markUnread && !fromSelf) {
            t.unreadCount = Math.max(0, t.unreadCount) + 1;
        }
        sortThreads();
        version++;
        save();
        return true;
    }

    public long latestTimestampMillis() {
        long max = 0L;
        for (ConversationThread t : threads) {
            if (!t.isGroupThread() && t.lastActivityMillis > max) {
                max = t.lastActivityMillis;
            }
        }
        return max;
    }

    public long latestGroupTimestampMillis() {
        long max = 0L;
        for (ConversationThread t : threads) {
            if (t.isGroupThread() && t.messages != null && !t.messages.isEmpty()) {
                long last = t.messages.get(t.messages.size() - 1).timestampMillis;
                if (last > max) {
                    max = last;
                }
            }
        }
        return max;
    }

    public void deleteThread(String username) {
        if (threads.removeIf(t -> t.username.equalsIgnoreCase(username))) {
            version++;
            save();
        }
    }

    public void save() {
        try {
            pendingJson = GSON.toJson(this);
            if (saveScheduled.compareAndSet(false, true)) {
                SAVE_EXECUTOR.schedule(() -> {
                    saveScheduled.set(false);
                    flushPendingNow();
                }, 250L, TimeUnit.MILLISECONDS);
            }
        } catch (Exception ignored) {
        }
    }

    private static void flushPendingNow() {
        String json = pendingJson;
        if (json == null) {
            return;
        }
        pendingJson = null;
        synchronized (WRITE_LOCK) {
            try {
                Files.createDirectories(DATA_PATH.getParent());
                Files.writeString(TMP_PATH, json);
                Files.move(TMP_PATH, DATA_PATH, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
    }
}
