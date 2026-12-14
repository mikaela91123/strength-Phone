package com.strenthphone.phone;

import com.strenthphone.StrenthphoneClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class PhoneAppState {
    public enum Tab {
        RECENTS,
        CONTACTS
    }

    public enum CallPhase {
        IDLE,
        CALLING,
        RINGING,
        CONNECTED,
        ENDED
    }

    public Tab activeTab = Tab.RECENTS;
    public boolean editMode = false;
    public boolean searchOpen = false;
    public String searchQuery = "";
    public float scrollOffset = 0.0f;

    public String activeCallId = null;
    public String activeCallUser = null;
    public boolean outgoingCall = true;
    public CallPhase callPhase = CallPhase.IDLE;
    public long callStartMillis = 0L;
    public long connectedAtMillis = 0L;
    public long endedAtMillis = 0L;
    public String endBannerText = "Call Ended";
    public boolean callMuted = false;
    public boolean callSpeaker = false;

    public void startVoiceCall(String username, PhoneDataStore store) {
        if (activeCallUser != null || StrenthphoneClient.faceTimeAppState().isInCall()) return;
        String id = UUID.randomUUID().toString();
        this.activeCallId = id;
        this.activeCallUser = username;
        this.outgoingCall = true;
        this.callPhase = CallPhase.CALLING;
        this.callStartMillis = System.currentTimeMillis();
        this.connectedAtMillis = 0L;
        this.endedAtMillis = 0L;
        this.callMuted = false;
        this.callSpeaker = false;
        this.editMode = false;
        this.searchOpen = false;
        store.logOutgoingVoiceCall(username);
        if (StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().sendCallOfferAsync(username, id, false);
        }
    }

    public void acceptIncomingCall(String callId, String username, PhoneDataStore store) {
        this.activeCallId = callId;
        this.activeCallUser = username;
        this.outgoingCall = false;
        this.callPhase = CallPhase.CONNECTED;
        this.callStartMillis = System.currentTimeMillis();
        this.connectedAtMillis = this.callStartMillis;
        this.endedAtMillis = 0L;
        this.callMuted = false;
        this.callSpeaker = false;
        this.editMode = false;
        this.searchOpen = false;
        store.logIncomingVoiceCall(username, false);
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

    public void onPeerTerminated(String callId, String reasonText) {
        if (activeCallUser == null) {
            return;
        }
        if (callId != null && !callId.isEmpty() && activeCallId != null && !callId.equals(activeCallId)) {
            return;
        }
        this.callPhase = CallPhase.ENDED;
        this.endedAtMillis = System.currentTimeMillis();
        this.endBannerText = reasonText == null || reasonText.isEmpty() ? "Call Ended" : reasonText;
    }

    public void endVoiceCall() {
        String peer = this.activeCallUser;
        String id = this.activeCallId;
        CallPhase prev = this.callPhase;
        this.activeCallId = null;
        this.activeCallUser = null;
        this.callPhase = CallPhase.IDLE;
        this.connectedAtMillis = 0L;
        this.endedAtMillis = 0L;
        this.callMuted = false;
        this.callSpeaker = false;
        if (peer != null && id != null && prev != CallPhase.ENDED && StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().sendCallSignalAsync(peer, id, "CALL_END", null);
        }
    }

    public void tick() {
        if (callPhase == CallPhase.ENDED && activeCallUser != null && System.currentTimeMillis() - endedAtMillis >= 1400L) {
            this.activeCallId = null;
            this.activeCallUser = null;
            this.callPhase = CallPhase.IDLE;
            this.connectedAtMillis = 0L;
            this.endedAtMillis = 0L;
        }
    }

    public boolean isInVoiceCall() {
        return activeCallUser != null;
    }

    public boolean isRingingPulse() {
        return callPhase == CallPhase.CALLING || callPhase == CallPhase.RINGING;
    }

    public String formattedCallDuration() {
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

    public List<PhoneDataStore.CallEntry> filteredRecents(PhoneDataStore store) {
        String q = searchQuery.trim().toLowerCase(Locale.ENGLISH);
        if (!searchOpen || q.isEmpty()) {
            return store.recents();
        }
        List<PhoneDataStore.CallEntry> result = new ArrayList<>();
        for (PhoneDataStore.CallEntry e : store.recents()) {
            if (e.username().toLowerCase(Locale.ENGLISH).contains(q)) {
                result.add(e);
            }
        }
        return result;
    }

    public List<PhoneDataStore.MutualContact> filteredContacts(PhoneDataStore store) {
        String q = searchQuery.trim().toLowerCase(Locale.ENGLISH);
        if (!searchOpen || q.isEmpty()) {
            return store.contacts();
        }
        List<PhoneDataStore.MutualContact> result = new ArrayList<>();
        for (PhoneDataStore.MutualContact c : store.contacts()) {
            if (c.username().toLowerCase(Locale.ENGLISH).contains(q)) {
                result.add(c);
            }
        }
        return result;
    }

    public void switchTab(Tab tab) {
        if (this.activeTab != tab) {
            this.activeTab = tab;
            this.editMode = false;
            this.scrollOffset = 0.0f;
        }
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + activeTab.ordinal();
        h = 31 * h + (editMode ? 1 : 0);
        h = 31 * h + (searchOpen ? 1 : 0);
        h = 31 * h + searchQuery.hashCode();
        h = 31 * h + Math.round(scrollOffset);
        h = 31 * h + (activeCallUser == null ? 0 : activeCallUser.hashCode());
        h = 31 * h + callPhase.ordinal();
        h = 31 * h + (callMuted ? 1 : 0);
        h = 31 * h + (callSpeaker ? 1 : 0);
        if (activeCallUser != null) {
            h = 31 * h + (int) ((System.currentTimeMillis() - callStartMillis) / 1000L);
        }
        return h;
    }
}
