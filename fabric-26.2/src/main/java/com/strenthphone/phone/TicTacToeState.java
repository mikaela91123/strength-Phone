package com.strenthphone.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.net.RelayClient;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class TicTacToeState {
    public static final long INVITE_TIMEOUT_MS = 25_000L;
    private static final float BOT_THINK_DURATION = 0.35f;

    public enum Screen {
        MENU,
        FRIEND_LIST,
        PLAYING
    }

    public record OnlineFriend(String uuid, String username) {}

    private static final class AccountStats {
        int wins = 0;
        int draws = 0;
        int losses = 0;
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
                return loader.getConfigDir().resolve("strenthphone_ttt.json");
            }
        } catch (Throwable ignored) {
        }
        return Path.of(System.getProperty("strenthphone.ttt.save", "strenthphone_ttt.json"));
    }

    public Screen screen = Screen.MENU;
    public TicTacToeBot.Difficulty difficulty = TicTacToeBot.Difficulty.MEDIUM;
    public String playerUsername = "Steve";

    public int wins = 0;
    public int draws = 0;
    public int losses = 0;

    public boolean vsFriend = false;
    public String matchInviteId = "";
    public String opponentUuid = "";
    public String opponentUsername = "Medium Bot";
    public int localMark = TicTacToeBot.X;
    public int currentTurn = TicTacToeBot.X;
    public final int[] board = new int[9];
    public final float[] cellAnim = new float[9];
    public int winner = 0;
    public int[] winLine = null;
    public float winLineAnim = 0.0f;
    public float botThinkTimer = 0.0f;
    public boolean rematchRequestedByMe = false;
    public boolean rematchRequestedByPeer = false;
    public boolean peerLeft = false;
    public String statusBanner = "";
    public float statusBannerTimer = 0.0f;

    public String pendingInviteId = null;
    public String pendingInviteUuid = null;
    public String pendingInviteUsername = null;
    public long pendingInviteExpiresAtMs = 0L;
    public float friendListScroll = 0.0f;
    public List<OnlineFriend> onlineFriends = new ArrayList<>();

    private String loadedAccountKey = "";
    private boolean resultRecorded = false;
    private long lastFriendsPullMs = 0L;
    private int version = 1;

    public TicTacToeState() {
    }

    public void prepareForOpen(String username) {
        ensureAccountLoaded(username);
        pullOnlineFriendsFromRelay();
        RelayClient relay = safeRelay();
        if (relay != null) {
            relay.refreshFriendsForGameAsync();
        }
        version++;
    }

    public void setDifficulty(TicTacToeBot.Difficulty next) {
        if (next != null && next != difficulty) {
            difficulty = next;
            version++;
        }
    }

    public void openFriendList(String username) {
        ensureAccountLoaded(username);
        screen = Screen.FRIEND_LIST;
        friendListScroll = 0.0f;
        pullOnlineFriendsFromRelay();
        RelayClient relay = safeRelay();
        if (relay != null) {
            relay.refreshFriendsForGameAsync();
        }
        version++;
    }

    public void startBotMatch(String username) {
        ensureAccountLoaded(username);
        cancelPendingInviteSilent();
        vsFriend = false;
        matchInviteId = "";
        opponentUuid = "";
        opponentUsername = difficulty.label() + " Bot";
        localMark = TicTacToeBot.X;
        resetBoardForMatch(TicTacToeBot.X);
        screen = Screen.PLAYING;
        version++;
    }

    public void inviteFriend(OnlineFriend friend) {
        if (friend == null || friend.uuid() == null || friend.uuid().isEmpty()) {
            return;
        }
        cancelPendingInviteSilent();
        String inviteId = UUID.randomUUID().toString();
        pendingInviteId = inviteId;
        pendingInviteUuid = friend.uuid();
        pendingInviteUsername = friend.username();
        pendingInviteExpiresAtMs = System.currentTimeMillis() + INVITE_TIMEOUT_MS;
        statusBanner = "";
        statusBannerTimer = 0.0f;
        RelayClient relay = safeRelay();
        if (relay != null) {
            relay.sendTttSignalAsync(friend.uuid(), "TTT_INVITE", inviteId, -1);
        }
        version++;
    }

    public void cancelPendingInvite() {
        if (pendingInviteId != null && pendingInviteUuid != null) {
            RelayClient relay = safeRelay();
            if (relay != null) {
                relay.sendTttSignalAsync(pendingInviteUuid, "TTT_LEAVE", pendingInviteId, -1);
            }
        }
        pendingInviteId = null;
        pendingInviteUuid = null;
        pendingInviteUsername = null;
        pendingInviteExpiresAtMs = 0L;
        version++;
    }

    private void cancelPendingInviteSilent() {
        if (pendingInviteId != null && pendingInviteUuid != null) {
            RelayClient relay = safeRelay();
            if (relay != null) {
                relay.sendTttSignalAsync(pendingInviteUuid, "TTT_LEAVE", pendingInviteId, -1);
            }
        }
        pendingInviteId = null;
        pendingInviteUuid = null;
        pendingInviteUsername = null;
        pendingInviteExpiresAtMs = 0L;
    }

    public void startAcceptedFriendMatch(String inviteId, String peerUuid, String peerUsername, String localUsername) {
        ensureAccountLoaded(localUsername);
        cancelPendingInviteSilent();
        if (screen == Screen.PLAYING && vsFriend && !peerLeft && !matchInviteId.isEmpty() && !matchInviteId.equals(inviteId)) {
            RelayClient relay = safeRelay();
            if (relay != null) {
                relay.sendTttSignalAsync(opponentUuid, "TTT_LEAVE", matchInviteId, -1);
            }
        }
        vsFriend = true;
        matchInviteId = inviteId != null ? inviteId : "";
        opponentUuid = peerUuid != null ? peerUuid : "";
        opponentUsername = (peerUsername != null && !peerUsername.isBlank()) ? peerUsername : "Friend";
        localMark = TicTacToeBot.O;
        resetBoardForMatch(TicTacToeBot.X);
        screen = Screen.PLAYING;
        TicTacToeSoundEngine.playPlace();
        version++;
    }

    public void onPeerAccepted(String inviteId, String fromUuid, String fromUsername) {
        if (pendingInviteId == null || !pendingInviteId.equals(inviteId)) {
            return;
        }
        String peerName = (fromUsername != null && !fromUsername.isBlank())
                ? fromUsername
                : (pendingInviteUsername != null ? pendingInviteUsername : "Friend");
        String peerUuid = (fromUuid != null && !fromUuid.isEmpty()) ? fromUuid : pendingInviteUuid;
        pendingInviteId = null;
        pendingInviteUuid = null;
        pendingInviteUsername = null;
        pendingInviteExpiresAtMs = 0L;
        vsFriend = true;
        matchInviteId = inviteId;
        opponentUuid = peerUuid != null ? peerUuid : "";
        opponentUsername = peerName;
        localMark = TicTacToeBot.X;
        resetBoardForMatch(TicTacToeBot.X);
        screen = Screen.PLAYING;
        TicTacToeSoundEngine.playPlace();
        version++;
    }

    public void onPeerDeclined(String inviteId, String fromUuid, String reason) {
        if (pendingInviteId == null || !pendingInviteId.equals(inviteId)) {
            return;
        }
        String name = pendingInviteUsername != null ? pendingInviteUsername : "Friend";
        pendingInviteId = null;
        pendingInviteUuid = null;
        pendingInviteUsername = null;
        pendingInviteExpiresAtMs = 0L;
        String msg = switch (reason == null ? "" : reason) {
            case "OFFLINE" -> name + " is offline";
            case "DND" -> name + " has Do Not Disturb on";
            case "RATE_LIMITED" -> "Slow down and try again";
            case "PRIVACY" -> "Unable to invite " + name;
            default -> name + " declined the invite";
        };
        showBanner(msg, 3.5f);
        version++;
    }

    public void onPeerMove(String inviteId, String fromUuid, int cell) {
        if (screen != Screen.PLAYING || !vsFriend || peerLeft || winner != 0) {
            return;
        }
        if (inviteId == null || !inviteId.equals(matchInviteId)) {
            return;
        }
        int peerMark = TicTacToeBot.opponentOf(localMark);
        if (currentTurn != peerMark || cell < 0 || cell >= 9 || board[cell] != TicTacToeBot.EMPTY) {
            return;
        }
        applyMove(cell, peerMark);
        version++;
    }

    public void onPeerRematch(String inviteId, String fromUuid) {
        if (screen != Screen.PLAYING || !vsFriend || peerLeft || winner == 0) {
            return;
        }
        if (inviteId == null || !inviteId.equals(matchInviteId)) {
            return;
        }
        rematchRequestedByPeer = true;
        if (rematchRequestedByMe) {
            localMark = TicTacToeBot.opponentOf(localMark);
            resetBoardForMatch(TicTacToeBot.X);
            TicTacToeSoundEngine.playPlace();
        }
        version++;
    }

    public void onPeerLeft(String inviteId, String fromUuid) {
        if (pendingInviteId != null && pendingInviteId.equals(inviteId)) {
            String name = pendingInviteUsername != null ? pendingInviteUsername : "Friend";
            pendingInviteId = null;
            pendingInviteUuid = null;
            pendingInviteUsername = null;
            pendingInviteExpiresAtMs = 0L;
            showBanner(name + " cancelled", 3.0f);
            version++;
            return;
        }
        if (screen == Screen.PLAYING && vsFriend && inviteId != null && inviteId.equals(matchInviteId)) {
            peerLeft = true;
            rematchRequestedByMe = false;
            rematchRequestedByPeer = false;
            statusBanner = opponentUsername + " left the match";
            statusBannerTimer = 0.0f;
            version++;
        }
    }

    public void clickCell(int cell) {
        if (screen != Screen.PLAYING || winner != 0 || peerLeft) {
            return;
        }
        if (currentTurn != localMark) {
            return;
        }
        if (cell < 0 || cell >= 9 || board[cell] != TicTacToeBot.EMPTY) {
            return;
        }
        applyMove(cell, localMark);
        if (vsFriend) {
            RelayClient relay = safeRelay();
            if (relay != null) {
                relay.sendTttSignalAsync(opponentUuid, "TTT_MOVE", matchInviteId, cell);
            }
        } else if (winner == 0) {
            botThinkTimer = BOT_THINK_DURATION;
        }
        version++;
    }

    public void clickRematch() {
        if (screen != Screen.PLAYING) {
            return;
        }
        if (peerLeft) {
            leaveToMenu();
            return;
        }
        if (winner == 0) {
            return;
        }
        if (!vsFriend) {
            localMark = TicTacToeBot.X;
            resetBoardForMatch(TicTacToeBot.X);
            TicTacToeSoundEngine.playPlace();
            version++;
            return;
        }
        if (!rematchRequestedByMe) {
            rematchRequestedByMe = true;
            RelayClient relay = safeRelay();
            if (relay != null) {
                relay.sendTttSignalAsync(opponentUuid, "TTT_REMATCH", matchInviteId, -1);
            }
            if (rematchRequestedByPeer) {
                localMark = TicTacToeBot.opponentOf(localMark);
                resetBoardForMatch(TicTacToeBot.X);
                TicTacToeSoundEngine.playPlace();
            }
            version++;
        }
    }

    public void leaveToMenu() {
        if (screen == Screen.PLAYING && vsFriend && !peerLeft && !matchInviteId.isEmpty()) {
            RelayClient relay = safeRelay();
            if (relay != null) {
                relay.sendTttSignalAsync(opponentUuid, "TTT_LEAVE", matchInviteId, -1);
            }
        }
        cancelPendingInviteSilent();
        vsFriend = false;
        matchInviteId = "";
        opponentUuid = "";
        peerLeft = false;
        rematchRequestedByMe = false;
        rematchRequestedByPeer = false;
        botThinkTimer = 0.0f;
        screen = Screen.MENU;
        pullOnlineFriendsFromRelay();
        version++;
    }

    public boolean update(float rawDt) {
        float dt = Math.max(0.001f, Math.min(0.05f, rawDt));
        boolean changed = false;

        if (statusBannerTimer > 0.0f) {
            statusBannerTimer = Math.max(0.0f, statusBannerTimer - dt);
            if (statusBannerTimer == 0.0f && !peerLeft) {
                statusBanner = "";
            }
            changed = true;
        }

        if (pendingInviteId != null) {
            if (System.currentTimeMillis() >= pendingInviteExpiresAtMs) {
                cancelPendingInvite();
                showBanner("Invite timed out", 3.2f);
            }
            changed = true;
        }

        if (screen == Screen.MENU || screen == Screen.FRIEND_LIST) {
            long now = System.currentTimeMillis();
            if (now - lastFriendsPullMs >= 1500L) {
                if (pullOnlineFriendsFromRelay()) {
                    changed = true;
                }
            }
        }

        if (screen == Screen.PLAYING) {
            for (int i = 0; i < 9; i++) {
                if (board[i] != TicTacToeBot.EMPTY && cellAnim[i] < 1.0f) {
                    cellAnim[i] = Math.min(1.0f, cellAnim[i] + dt * 4.8f);
                    changed = true;
                }
            }
            if (winLine != null && winLineAnim < 1.0f) {
                winLineAnim = Math.min(1.0f, winLineAnim + dt * 3.4f);
                changed = true;
            }
            if (!vsFriend && winner == 0 && currentTurn != localMark) {
                if (botThinkTimer > 0.0f) {
                    botThinkTimer = Math.max(0.0f, botThinkTimer - dt);
                    changed = true;
                }
                if (botThinkTimer <= 0.0f) {
                    int botMark = TicTacToeBot.opponentOf(localMark);
                    int move = TicTacToeBot.chooseMove(board, botMark, difficulty);
                    if (move >= 0 && move < 9 && board[move] == TicTacToeBot.EMPTY) {
                        applyMove(move, botMark);
                    }
                    changed = true;
                }
            }
        }

        if (changed) {
            version++;
        }
        return changed;
    }

    public void scrollFriends(float delta, float viewportHeight) {
        if (screen != Screen.FRIEND_LIST) {
            return;
        }
        float contentH = onlineFriends.size() * 76.0f;
        float maxScroll = Math.max(0.0f, contentH - viewportHeight);
        friendListScroll = Math.max(0.0f, Math.min(maxScroll, friendListScroll + delta));
        version++;
    }

    public boolean isLocalTurn() {
        return screen == Screen.PLAYING && winner == 0 && !peerLeft && currentTurn == localMark;
    }

    public int pendingInviteSecondsLeft() {
        if (pendingInviteId == null) {
            return 0;
        }
        long rem = Math.max(0L, pendingInviteExpiresAtMs - System.currentTimeMillis());
        return (int) Math.ceil(rem / 1000.0);
    }

    private void resetBoardForMatch(int startingMark) {
        Arrays.fill(board, TicTacToeBot.EMPTY);
        Arrays.fill(cellAnim, 0.0f);
        currentTurn = startingMark;
        winner = 0;
        winLine = null;
        winLineAnim = 0.0f;
        botThinkTimer = 0.0f;
        rematchRequestedByMe = false;
        rematchRequestedByPeer = false;
        peerLeft = false;
        resultRecorded = false;
        statusBanner = "";
        statusBannerTimer = 0.0f;
    }

    private void applyMove(int cell, int mark) {
        board[cell] = mark;
        cellAnim[cell] = 0.0f;
        int res = TicTacToeBot.checkWinner(board);
        if (res != TicTacToeBot.EMPTY) {
            winner = res;
            winLine = TicTacToeBot.findWinLine(board);
            winLineAnim = 0.0f;
            recordOutcome(res);
            if (res == TicTacToeBot.DRAW) {
                TicTacToeSoundEngine.playDraw();
            } else if (res == localMark) {
                TicTacToeSoundEngine.playWin();
            } else {
                TicTacToeSoundEngine.playLose();
            }
        } else {
            currentTurn = TicTacToeBot.opponentOf(mark);
            TicTacToeSoundEngine.playPlace();
        }
    }

    private void recordOutcome(int res) {
        if (resultRecorded) {
            return;
        }
        resultRecorded = true;
        if (res == TicTacToeBot.DRAW) {
            draws++;
        } else if (res == localMark) {
            wins++;
        } else {
            losses++;
        }
        saveAccountStats();
    }

    private void showBanner(String message, float durationSec) {
        statusBanner = message != null ? message : "";
        statusBannerTimer = durationSec;
    }

    private boolean pullOnlineFriendsFromRelay() {
        lastFriendsPullMs = System.currentTimeMillis();
        RelayClient relay = safeRelay();
        if (relay == null) {
            return false;
        }
        List<RelayClient.PeerInfo> peers = relay.onlineFriends();
        List<OnlineFriend> next = new ArrayList<>(peers.size());
        for (RelayClient.PeerInfo p : peers) {
            if (p != null && p.online() && p.uuid() != null && !p.uuid().isEmpty() && p.username() != null && !p.username().isBlank()) {
                next.add(new OnlineFriend(p.uuid(), p.username()));
            }
        }
        if (!next.equals(onlineFriends)) {
            onlineFriends = next;
            version++;
            return true;
        }
        return false;
    }

    private static RelayClient safeRelay() {
        try {
            return StrenthphoneClient.relay();
        } catch (Throwable ignored) {
            return null;
        }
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
            wins = Math.max(0, stats.wins);
            draws = Math.max(0, stats.draws);
            losses = Math.max(0, stats.losses);
        } else {
            wins = 0;
            draws = 0;
            losses = 0;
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
        stats.wins = Math.max(0, wins);
        stats.draws = Math.max(0, draws);
        stats.losses = Math.max(0, losses);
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
        h = 31 * h + screen.ordinal();
        h = 31 * h + difficulty.ordinal();
        h = 31 * h + winner;
        h = 31 * h + currentTurn;
        h = 31 * h + onlineFriends.size();
        h = 31 * h + (pendingInviteId != null ? pendingInviteId.hashCode() : 0);
        h = 31 * h + (rematchRequestedByMe ? 1 : 0) + (rematchRequestedByPeer ? 2 : 0) + (peerLeft ? 4 : 0);
        return h;
    }
}
