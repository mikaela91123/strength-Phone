package com.strenthphone.phone;

import com.strenthphone.StrenthphoneClient;

import java.util.Locale;
import java.util.UUID;

public final class FaceTimeAppState {
    public enum CallPhase {
        IDLE,
        CALLING,
        RINGING,
        CONNECTED,
        ENDED
    }

    public String activeCallId = null;
    public String activeCallUser = null;
    public boolean groupCall = false;
    public String activeGroupId = null;
    public String activeGroupName = null;
    public String pinnedPeerUuid = null;
    public boolean outgoingCall = true;
    public CallPhase callPhase = CallPhase.IDLE;
    public long callStartMillis = 0L;
    public long connectedAtMillis = 0L;
    public long endedAtMillis = 0L;
    public String endBannerText = "Call Ended";
    public boolean muted = false;
    public boolean speaker = true;
    public boolean cameraOn = true;
    public boolean frontCamera = true;
    public boolean showFriends = true;
    public float scrollOffset = 0.0f;

    public void startCall(String username) {
        if (activeCallUser != null || StrenthphoneClient.phoneAppState().isInVoiceCall()) return;
        String id = UUID.randomUUID().toString();
        this.activeCallId = id;
        this.activeCallUser = username;
        this.groupCall = false;
        this.activeGroupId = null;
        this.activeGroupName = null;
        this.pinnedPeerUuid = null;
        this.outgoingCall = true;
        this.callPhase = CallPhase.CALLING;
        this.callStartMillis = System.currentTimeMillis();
        this.connectedAtMillis = 0L;
        this.endedAtMillis = 0L;
        this.muted = false;
        this.speaker = true;
        this.cameraOn = true;
        this.frontCamera = true;
        if (StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().sendCallOfferAsync(username, id, true);
        }
    }

    public void acceptIncomingCall(String callId, String username) {
        this.activeCallId = callId;
        this.activeCallUser = username;
        this.groupCall = false;
        this.activeGroupId = null;
        this.activeGroupName = null;
        this.pinnedPeerUuid = null;
        this.outgoingCall = false;
        this.callPhase = CallPhase.CONNECTED;
        this.callStartMillis = System.currentTimeMillis();
        this.connectedAtMillis = this.callStartMillis;
        this.endedAtMillis = 0L;
        this.muted = false;
        this.speaker = true;
        this.cameraOn = true;
        this.frontCamera = true;
    }

    public void startGroupCall(String groupId, String groupName, boolean videoEnabled) {
        if (activeCallUser != null || StrenthphoneClient.phoneAppState().isInVoiceCall()) {
            return;
        }
        if (groupId == null || groupId.isEmpty()) {
            return;
        }
        String id = UUID.randomUUID().toString();
        String label = (groupName == null || groupName.isBlank()) ? "Group Call" : groupName;
        this.activeCallId = id;
        this.activeCallUser = label;
        this.groupCall = true;
        this.activeGroupId = groupId;
        this.activeGroupName = label;
        this.pinnedPeerUuid = null;
        this.outgoingCall = true;
        this.callPhase = CallPhase.CONNECTED;
        this.callStartMillis = System.currentTimeMillis();
        this.connectedAtMillis = this.callStartMillis;
        this.endedAtMillis = 0L;
        this.muted = false;
        this.speaker = true;
        this.cameraOn = videoEnabled;
        this.frontCamera = true;
        if (StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().sendGroupCallOfferAsync(groupId, id, label, videoEnabled);
        }
    }

    public void acceptIncomingGroupCall(String callId, String groupId, String groupName, boolean videoEnabled) {
        String label = (groupName == null || groupName.isBlank()) ? "Group Call" : groupName;
        this.activeCallId = callId;
        this.activeCallUser = label;
        this.groupCall = true;
        this.activeGroupId = groupId;
        this.activeGroupName = label;
        this.pinnedPeerUuid = null;
        this.outgoingCall = false;
        this.callPhase = CallPhase.CONNECTED;
        this.callStartMillis = System.currentTimeMillis();
        this.connectedAtMillis = this.callStartMillis;
        this.endedAtMillis = 0L;
        this.muted = false;
        this.speaker = true;
        this.cameraOn = videoEnabled;
        this.frontCamera = true;
    }

    public void togglePin(String peerKey) {
        if (peerKey == null || peerKey.isEmpty()) {
            this.pinnedPeerUuid = null;
            return;
        }
        if (peerKey.equals(this.pinnedPeerUuid)) {
            this.pinnedPeerUuid = null;
        } else {
            this.pinnedPeerUuid = peerKey;
        }
    }

    public boolean isGroupCall() {
        return groupCall && activeGroupId != null && !activeGroupId.isEmpty();
    }

    public void onPeerRinging(String callId) {
        if (activeCallUser != null && callId != null && callId.equals(activeCallId) && callPhase == CallPhase.CALLING) {
            this.callPhase = CallPhase.RINGING;
        }
    }

    public void onPeerAccepted(String callId) {
        if (activeCallUser != null && callId != null && callId.equals(activeCallId) && (callPhase == CallPhase.CALLING || callPhase == CallPhase.RINGING)) {
            this.callPhase = CallPhase.CONNECTED;
            this.connectedAtMillis = System.currentTimeMillis();
        }
    }

    public void onPeerTerminated(String callId, String reasonText, PhoneDataStore store) {
        if (activeCallUser == null) {
            return;
        }
        if (callId != null && !callId.isEmpty() && activeCallId != null && !callId.equals(activeCallId)) {
            return;
        }
        long talkSec = connectedAtMillis > 0L ? Math.max(0L, (System.currentTimeMillis() - connectedAtMillis) / 1000L) : 0L;
        if (outgoingCall) {
            store.logOutgoingFaceTime(activeCallUser, talkSec);
        } else {
            store.logIncomingFaceTime(activeCallUser, false, talkSec);
        }
        this.callPhase = CallPhase.ENDED;
        this.endedAtMillis = System.currentTimeMillis();
        this.endBannerText = reasonText == null || reasonText.isEmpty() ? "Call Ended" : reasonText;
    }

    public void endCall(PhoneDataStore store) {
        String peer = this.activeCallUser;
        String id = this.activeCallId;
        boolean wasGroup = this.groupCall;
        String grpId = this.activeGroupId;
        CallPhase prev = this.callPhase;
        if (peer != null && prev != CallPhase.ENDED && !wasGroup) {
            long talkSec = connectedAtMillis > 0L ? Math.max(0L, (System.currentTimeMillis() - connectedAtMillis) / 1000L) : 0L;
            if (outgoingCall) {
                store.logOutgoingFaceTime(peer, talkSec);
            } else {
                store.logIncomingFaceTime(peer, false, talkSec);
            }
        }
        this.activeCallId = null;
        this.activeCallUser = null;
        this.groupCall = false;
        this.activeGroupId = null;
        this.activeGroupName = null;
        this.pinnedPeerUuid = null;
        this.callPhase = CallPhase.IDLE;
        this.connectedAtMillis = 0L;
        this.endedAtMillis = 0L;
        if (id != null && prev != CallPhase.ENDED && StrenthphoneClient.relay() != null) {
            if (wasGroup && grpId != null) {
                StrenthphoneClient.relay().sendGroupCallLeaveAsync(grpId, id);
            } else if (peer != null) {
                StrenthphoneClient.relay().sendCallSignalAsync(peer, id, "CALL_END", null);
            }
        }
    }

    public void tick() {
        if (callPhase == CallPhase.ENDED && activeCallUser != null && System.currentTimeMillis() - endedAtMillis >= 1400L) {
            this.activeCallId = null;
            this.activeCallUser = null;
            this.groupCall = false;
            this.activeGroupId = null;
            this.activeGroupName = null;
            this.pinnedPeerUuid = null;
            this.callPhase = CallPhase.IDLE;
            this.connectedAtMillis = 0L;
            this.endedAtMillis = 0L;
        }
    }

    public boolean isInCall() {
        return activeCallUser != null;
    }

    public boolean isRinging() {
        return activeCallUser != null && (callPhase == CallPhase.CALLING || callPhase == CallPhase.RINGING);
    }

    public String formattedStatus() {
        if (callPhase == CallPhase.CALLING) {
            return "Calling...";
        }
        if (callPhase == CallPhase.RINGING) {
            return "Ringing...";
        }
        if (callPhase == CallPhase.ENDED) {
            return endBannerText;
        }
        long base = connectedAtMillis > 0L ? connectedAtMillis : callStartMillis;
        long talkSec = Math.max(0L, (System.currentTimeMillis() - base) / 1000L);
        long mins = talkSec / 60L;
        long secs = talkSec % 60L;
        return String.format(Locale.ENGLISH, "%02d:%02d", mins, secs);
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + (activeCallUser == null ? 0 : activeCallUser.hashCode());
        h = 31 * h + (groupCall ? 1 : 0);
        h = 31 * h + (activeGroupId == null ? 0 : activeGroupId.hashCode());
        h = 31 * h + (pinnedPeerUuid == null ? 0 : pinnedPeerUuid.hashCode());
        h = 31 * h + Boolean.hashCode(showFriends);
        h = 31 * h + callPhase.ordinal();
        h = 31 * h + (muted ? 1 : 0);
        h = 31 * h + (speaker ? 1 : 0);
        h = 31 * h + (cameraOn ? 1 : 0);
        h = 31 * h + (frontCamera ? 1 : 0);
        h = 31 * h + Math.round(scrollOffset);
        if (activeCallUser != null) {
            h = 31 * h + (int) ((System.currentTimeMillis() - callStartMillis) / 1000L);
        }
        return h;
    }
}
