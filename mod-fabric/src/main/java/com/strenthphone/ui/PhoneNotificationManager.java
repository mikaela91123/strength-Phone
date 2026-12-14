package com.strenthphone.ui;

import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.VoiceAudioEngine;
import com.strenthphone.phone.MessagesAppState;
import com.strenthphone.phone.PhoneDataStore;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;

public final class PhoneNotificationManager {
    public record MessageToast(String senderName, String previewText, long shownAtMs, long expiresAtMs, boolean systemTest, String groupId) {
        public MessageToast(String senderName, String previewText, long shownAtMs, long expiresAtMs, boolean systemTest) {
            this(senderName, previewText, shownAtMs, expiresAtMs, systemTest, null);
        }
    }

    public record IncomingCallBanner(
            String callId,
            String callerUuid,
            String callerName,
            boolean video,
            long startedAtMs,
            String groupId,
            String groupName
    ) {
        public IncomingCallBanner(String callId, String callerUuid, String callerName, boolean video, long startedAtMs) {
            this(callId, callerUuid, callerName, video, startedAtMs, null, null);
        }

        public boolean isGroup() {
            return groupId != null && !groupId.isEmpty();
        }
    }

    public record IncomingGameInviteBanner(
            String inviteId,
            String fromUuid,
            String fromUsername,
            long startedAtMs,
            long expiresAtMs
    ) {}

    private static final long MESSAGE_DURATION_MS = 4800L;
    private static final long CALL_RING_TIMEOUT_MS = 35_000L;
    private static final long GAME_INVITE_TIMEOUT_MS = 25_000L;
    private static final long RING_CHIME_INTERVAL_MS = 1750L;

    private volatile MessageToast activeMessage = null;
    private volatile IncomingCallBanner activeCall = null;
    private volatile IncomingGameInviteBanner activeGameInvite = null;
    private long lastRingChimeMs = 0L;
    private long secondChimeDueMs = 0L;

    public MessageToast activeMessage() {
        return activeMessage;
    }

    public IncomingCallBanner activeCall() {
        return activeCall;
    }

    public IncomingGameInviteBanner activeGameInvite() {
        return activeGameInvite;
    }

    public boolean hasActiveBanner() {
        return activeCall != null || activeGameInvite != null || activeMessage != null;
    }

    public void pushMessage(String senderName, String text, boolean isPhoto, boolean isVoice, long voiceDurationMs) {
        if (senderName == null || senderName.isBlank()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            if (StrenthphoneClient.config() != null && (StrenthphoneClient.config().isAirplaneMode() || !StrenthphoneClient.config().isNotificationsEnabled())) {
                return;
            }
            if (mc.currentScreen instanceof PhoneScreen ps && ps.isViewingMessagesChatWith(senderName)) {
                return;
            }
            String preview;
            if (isVoice) {
                preview = "Voice message (" + VoiceAudioEngine.formatDuration(voiceDurationMs) + ")";
            } else if (isPhoto && (text == null || text.isBlank())) {
                preview = "Sent a photo";
            } else {
                preview = text == null ? "" : text.trim();
            }
            if (preview.isEmpty()) {
                preview = "New message";
            }
            long now = System.currentTimeMillis();
            this.activeMessage = new MessageToast(senderName, preview, now, now + MESSAGE_DURATION_MS, false);
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.35f, 0.45f));
            }
        });
    }

    public void pushGroupMessage(String groupId, String groupName, String senderName, String text, boolean isPhoto, boolean isVoice, long voiceDurationMs) {
        if (groupId == null || groupId.isEmpty()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            if (StrenthphoneClient.config() != null && (StrenthphoneClient.config().isAirplaneMode() || !StrenthphoneClient.config().isNotificationsEnabled())) {
                return;
            }
            if (mc.currentScreen instanceof PhoneScreen ps && ps.isViewingMessagesChatWith("group:" + groupId)) {
                return;
            }
            String body;
            if (isVoice) {
                body = "Voice message (" + VoiceAudioEngine.formatDuration(voiceDurationMs) + ")";
            } else if (isPhoto && (text == null || text.isBlank())) {
                body = "Sent a photo";
            } else {
                body = text == null ? "" : text.trim();
            }
            if (body.isEmpty()) {
                body = "New message";
            }
            String preview = (senderName != null && !senderName.isBlank()) ? (senderName + ": " + body) : body;
            String title = (groupName != null && !groupName.isBlank()) ? groupName : "Group Chat";
            long now = System.currentTimeMillis();
            this.activeMessage = new MessageToast(title, preview, now, now + MESSAGE_DURATION_MS, false, groupId);
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.35f, 0.45f));
            }
        });
    }

    public void pushIncomingGroupCall(String callId, String groupId, String groupName, String callerUuid, String callerName, boolean video) {
        if (callId == null || callId.isEmpty() || groupId == null || groupId.isEmpty()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            boolean dnd = StrenthphoneClient.config() != null && (StrenthphoneClient.config().isAirplaneMode() || !StrenthphoneClient.config().isNotificationsEnabled());
            boolean busy = activeCall != null
                    || StrenthphoneClient.phoneAppState().isInVoiceCall()
                    || StrenthphoneClient.faceTimeAppState().isInCall();
            if (dnd || busy) {
                return;
            }
            String title = (groupName != null && !groupName.isBlank()) ? groupName : "Group Call";
            long now = System.currentTimeMillis();
            this.activeCall = new IncomingCallBanner(callId, callerUuid, callerName == null ? title : callerName, video, now, groupId, title);
            this.lastRingChimeMs = 0L;
            this.secondChimeDueMs = 0L;
        });
    }

    public void pushIncomingCall(String callId, String callerUuid, String callerName, boolean video) {
        if (callId == null || callId.isEmpty() || callerName == null || callerName.isBlank()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            boolean dnd = StrenthphoneClient.config() != null && (StrenthphoneClient.config().isAirplaneMode() || !StrenthphoneClient.config().isNotificationsEnabled());
            boolean busy = activeCall != null
                    || StrenthphoneClient.phoneAppState().isInVoiceCall()
                    || StrenthphoneClient.faceTimeAppState().isInCall();
            if (dnd || busy) {
                if (StrenthphoneClient.relay() != null) {
                    StrenthphoneClient.relay().sendCallSignalByUuidAsync(callerUuid, callId, "CALL_DECLINE", dnd ? "DND" : "BUSY");
                }
                return;
            }
            long now = System.currentTimeMillis();
            this.activeCall = new IncomingCallBanner(callId, callerUuid, callerName, video, now);
            this.lastRingChimeMs = 0L;
            this.secondChimeDueMs = 0L;
            if (StrenthphoneClient.relay() != null) {
                StrenthphoneClient.relay().sendCallSignalByUuidAsync(callerUuid, callId, "CALL_RINGING", null);
            }
        });
    }

    public void dismissIncomingCallFromPeer(String callId) {
        MinecraftClient.getInstance().execute(() -> {
            IncomingCallBanner current = this.activeCall;
            if (current != null && (callId == null || callId.isEmpty() || callId.equals(current.callId()))) {
                this.activeCall = null;
                logMissedCall(current);
            }
        });
    }

    public boolean acceptIncomingCall(MinecraftClient mc) {
        IncomingCallBanner call = this.activeCall;
        if (call == null) {
            return false;
        }
        this.activeCall = null;
        if (call.isGroup()) {
            if (StrenthphoneClient.relay() != null) {
                StrenthphoneClient.relay().sendGroupCallJoinAsync(call.groupId(), call.callId(), call.video());
            }
            StrenthphoneClient.faceTimeAppState().acceptIncomingGroupCall(call.callId(), call.groupId(), call.groupName(), call.video());
            PhoneApp targetApp = PhoneApp.VIDEO;
            if (mc.currentScreen instanceof PhoneScreen ps) {
                ps.openCallApp(targetApp);
            } else {
                PhoneScreen pinned = StrenthphoneClient.activePhoneScreen(mc);
                if (pinned != null) {
                    StrenthphoneClient.clearPinnedPhoneRefOnly();
                    pinned.onResumeFromPin();
                    pinned.openCallApp(targetApp);
                    mc.setScreen(pinned);
                } else {
                    mc.setScreen(new PhoneScreen(targetApp));
                }
            }
            return true;
        }
        if (StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().sendCallSignalByUuidAsync(call.callerUuid(), call.callId(), "CALL_ACCEPT", null);
        }
        PhoneDataStore store = StrenthphoneClient.phoneData();
        if (call.video()) {
            StrenthphoneClient.faceTimeAppState().acceptIncomingCall(call.callId(), call.callerName());
        } else {
            StrenthphoneClient.phoneAppState().acceptIncomingCall(call.callId(), call.callerName(), store);
        }
        PhoneApp targetApp = call.video() ? PhoneApp.VIDEO : PhoneApp.PHONE;
        if (mc.currentScreen instanceof PhoneScreen ps) {
            ps.openCallApp(targetApp);
        } else {
            PhoneScreen pinned = StrenthphoneClient.activePhoneScreen(mc);
            if (pinned != null) {
                StrenthphoneClient.clearPinnedPhoneRefOnly();
                pinned.onResumeFromPin();
                pinned.openCallApp(targetApp);
                mc.setScreen(pinned);
            } else {
                mc.setScreen(new PhoneScreen(targetApp));
            }
        }
        return true;
    }

    public boolean declineIncomingCall() {
        IncomingCallBanner call = this.activeCall;
        if (call == null) {
            return false;
        }
        this.activeCall = null;
        if (call.isGroup()) {
            return true;
        }
        if (StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().sendCallSignalByUuidAsync(call.callerUuid(), call.callId(), "CALL_DECLINE", "DECLINED");
        }
        logMissedCall(call);
        return true;
    }

    public void clearMessageToast() {
        this.activeMessage = null;
    }

    public void pushGameInvite(String inviteId, String fromUuid, String fromUsername) {
        if (inviteId == null || inviteId.isEmpty() || fromUuid == null || fromUuid.isEmpty()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            boolean dnd = StrenthphoneClient.config() != null
                    && (StrenthphoneClient.config().isAirplaneMode() || !StrenthphoneClient.config().isNotificationsEnabled());
            if (dnd) {
                if (StrenthphoneClient.relay() != null) {
                    StrenthphoneClient.relay().sendTttSignalAsync(fromUuid, "TTT_DECLINE", inviteId, -1);
                }
                return;
            }
            String display = (fromUsername != null && !fromUsername.isBlank()) ? fromUsername : "Friend";
            long now = System.currentTimeMillis();
            this.activeGameInvite = new IncomingGameInviteBanner(inviteId, fromUuid, display, now, now + GAME_INVITE_TIMEOUT_MS);
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.45f, 0.5f));
            }
        });
    }

    public void dismissGameInvite(String inviteId) {
        MinecraftClient.getInstance().execute(() -> {
            IncomingGameInviteBanner current = this.activeGameInvite;
            if (current != null && (inviteId == null || inviteId.isEmpty() || inviteId.equals(current.inviteId()))) {
                this.activeGameInvite = null;
            }
        });
    }

    public boolean acceptGameInvite(MinecraftClient mc) {
        IncomingGameInviteBanner invite = this.activeGameInvite;
        if (invite == null) {
            return false;
        }
        this.activeGameInvite = null;
        if (StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().sendTttSignalAsync(invite.fromUuid(), "TTT_ACCEPT", invite.inviteId(), -1);
        }
        if (StrenthphoneClient.config() != null && !StrenthphoneClient.config().isAppInstalled(PhoneApp.TIC_TAC_TOE)) {
            StrenthphoneClient.config().setAppInstalled(PhoneApp.TIC_TAC_TOE, true);
        }
        String localName = com.strenthphone.render.ContactsAppRenderer.localPlayerName();
        StrenthphoneClient.ticTacToeAppState().startAcceptedFriendMatch(
                invite.inviteId(),
                invite.fromUuid(),
                invite.fromUsername(),
                localName
        );
        PhoneApp targetApp = PhoneApp.TIC_TAC_TOE;
        if (mc.currentScreen instanceof PhoneScreen ps) {
            ps.openCallApp(targetApp);
        } else {
            PhoneScreen pinned = StrenthphoneClient.activePhoneScreen(mc);
            if (pinned != null) {
                StrenthphoneClient.clearPinnedPhoneRefOnly();
                pinned.onResumeFromPin();
                pinned.openCallApp(targetApp);
                mc.setScreen(pinned);
            } else {
                mc.setScreen(new PhoneScreen(targetApp));
            }
        }
        return true;
    }

    public boolean declineGameInvite() {
        IncomingGameInviteBanner invite = this.activeGameInvite;
        if (invite == null) {
            return false;
        }
        this.activeGameInvite = null;
        if (StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().sendTttSignalAsync(invite.fromUuid(), "TTT_DECLINE", invite.inviteId(), -1);
        }
        return true;
    }

    public void pushTestNotification(boolean replayAnimation) {
        long now = System.currentTimeMillis();
        MessageToast current = this.activeMessage;
        if (!replayAnimation && current != null && current.systemTest() && now < current.expiresAtMs()) {
            this.activeMessage = new MessageToast("System", "Test", current.shownAtMs(), now + 3600L, true);
            return;
        }
        this.activeMessage = new MessageToast("System", "Test", now, now + 3600L, true);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.35f, 0.35f));
        }
    }

    public void tick(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        MessageToast msg = this.activeMessage;
        if (msg != null && now >= msg.expiresAtMs()) {
            this.activeMessage = null;
        }
        IncomingGameInviteBanner invite = this.activeGameInvite;
        if (invite != null && now >= invite.expiresAtMs()) {
            this.activeGameInvite = null;
        }
        IncomingCallBanner call = this.activeCall;
        if (call != null) {
            if (now - call.startedAtMs() >= CALL_RING_TIMEOUT_MS) {
                this.activeCall = null;
                if (!call.isGroup()) {
                    if (StrenthphoneClient.relay() != null) {
                        StrenthphoneClient.relay().sendCallSignalByUuidAsync(call.callerUuid(), call.callId(), "CALL_DECLINE", "NO_ANSWER");
                    }
                    logMissedCall(call);
                }
                return;
            }
            if (mc.getSoundManager() != null) {
                if (now - lastRingChimeMs >= RING_CHIME_INTERVAL_MS) {
                    lastRingChimeMs = now;
                    secondChimeDueMs = now + 220L;
                    mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.2f, 0.55f));
                } else if (secondChimeDueMs > 0L && now >= secondChimeDueMs) {
                    secondChimeDueMs = 0L;
                    mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.5f, 0.55f));
                }
            }
        }
    }

    private static void logMissedCall(IncomingCallBanner call) {
        PhoneDataStore store = StrenthphoneClient.phoneData();
        if (store == null) {
            return;
        }
        if (call.video()) {
            store.logIncomingFaceTime(call.callerName(), true, 0L);
        } else {
            store.logIncomingVoiceCall(call.callerName(), true);
        }
    }
}
