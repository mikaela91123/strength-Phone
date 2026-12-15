package com.strenthphone.phone;

import com.strenthphone.render.TwemojiRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MessagesAppState {
    public enum View {
        INBOX,
        COMPOSE_PICKER,
        NEW_GROUP,
        CHAT,
        GROUP_INFO,
        PHOTO_PICKER,
        PHOTO_VIEWER
    }

    public View view = View.INBOX;
    public boolean editMode = false;
    public boolean searchFocused = false;
    public String searchQuery = "";
    public String activePeer = null;
    public String draftText = "";
    public boolean inputFocused = false;
    public boolean emojiDrawerOpen = false;
    public TwemojiRegistry.Category emojiCategory = TwemojiRegistry.Category.RECENTS;
    public String emojiSearchQuery = "";
    public boolean emojiSearchFocused = false;
    public float emojiScroll = 0.0f;
    public float inboxScroll = 0.0f;
    public float chatScroll = 0.0f;
    public float pickerScroll = 0.0f;
    public float groupInfoScroll = 0.0f;
    public float measuredChatHeight = 0.0f;
    public String viewingPhotoFile = null;
    public String viewingPhotoSender = null;
    public String groupNameDraft = "";
    public boolean groupNameFocused = false;
    public final List<String> selectedGroupFriends = new ArrayList<>();
    public boolean addingGroupMembers = false;
    public boolean groupBusy = false;
    public String groupActionError = "";

    public void openChat(String username, MessagesDataStore store) {
        this.activePeer = username;
        this.view = View.CHAT;
        this.chatScroll = 0.0f;
        this.inputFocused = true;
        this.emojiDrawerOpen = false;
        this.emojiSearchFocused = false;
        this.editMode = false;
        this.addingGroupMembers = false;
        this.groupNameFocused = false;
        this.groupActionError = "";
        if (username != null && !username.startsWith("group:")) {
            store.getOrCreateThread(username);
        }
        store.markThreadRead(username);
    }

    public void openGroupChat(String groupId, MessagesDataStore store) {
        if (groupId == null || groupId.isEmpty()) {
            return;
        }
        openChat("group:" + groupId, store);
    }

    public boolean isActiveGroup() {
        return activePeer != null && activePeer.startsWith("group:");
    }

    public String activeGroupId() {
        return isActiveGroup() ? activePeer.substring("group:".length()) : null;
    }

    public void openNewGroup() {
        this.view = View.NEW_GROUP;
        this.editMode = false;
        this.searchFocused = false;
        this.emojiDrawerOpen = false;
        this.emojiSearchFocused = false;
        this.groupNameDraft = "";
        this.groupNameFocused = false;
        this.selectedGroupFriends.clear();
        this.groupBusy = false;
        this.groupActionError = "";
        this.pickerScroll = 0.0f;
    }

    public void openGroupInfo() {
        if (!isActiveGroup()) {
            return;
        }
        this.view = View.GROUP_INFO;
        this.inputFocused = false;
        this.emojiDrawerOpen = false;
        this.emojiSearchFocused = false;
        this.addingGroupMembers = false;
        this.selectedGroupFriends.clear();
        this.groupBusy = false;
        this.groupActionError = "";
        this.groupInfoScroll = 0.0f;
    }

    public void closeGroupInfo() {
        this.view = View.CHAT;
        this.addingGroupMembers = false;
        this.selectedGroupFriends.clear();
        this.groupActionError = "";
        this.inputFocused = true;
    }

    public void toggleSelectedFriend(String username) {
        if (username == null || username.isEmpty()) {
            return;
        }
        for (int i = 0; i < selectedGroupFriends.size(); i++) {
            if (selectedGroupFriends.get(i).equalsIgnoreCase(username)) {
                selectedGroupFriends.remove(i);
                return;
            }
        }
        if (selectedGroupFriends.size() < 11) {
            selectedGroupFriends.add(username);
        }
    }

    public boolean isFriendSelected(String username) {
        if (username == null) {
            return false;
        }
        for (String u : selectedGroupFriends) {
            if (u.equalsIgnoreCase(username)) {
                return true;
            }
        }
        return false;
    }

    public void backToInbox() {
        this.view = View.INBOX;
        this.activePeer = null;
        this.inputFocused = false;
        this.emojiDrawerOpen = false;
        this.emojiSearchFocused = false;
        this.groupNameFocused = false;
        this.addingGroupMembers = false;
        this.selectedGroupFriends.clear();
        this.groupActionError = "";
        this.viewingPhotoFile = null;
        this.viewingPhotoSender = null;
    }

    public void openComposePicker() {
        this.view = View.COMPOSE_PICKER;
        this.editMode = false;
        this.searchFocused = false;
        this.emojiDrawerOpen = false;
        this.emojiSearchFocused = false;
        this.pickerScroll = 0.0f;
    }

    public void openPhotoPicker() {
        this.view = View.PHOTO_PICKER;
        this.pickerScroll = 0.0f;
        this.inputFocused = false;
        this.emojiDrawerOpen = false;
        this.emojiSearchFocused = false;
    }

    public void closePhotoPicker() {
        this.view = View.CHAT;
        this.inputFocused = true;
    }

    public void openPhotoViewer(String photoFile, String sender) {
        this.viewingPhotoFile = photoFile;
        this.viewingPhotoSender = sender;
        this.view = View.PHOTO_VIEWER;
        this.inputFocused = false;
        this.emojiDrawerOpen = false;
        this.emojiSearchFocused = false;
    }

    public void closePhotoViewer() {
        this.viewingPhotoFile = null;
        this.viewingPhotoSender = null;
        this.view = View.CHAT;
        this.inputFocused = true;
    }

    public void toggleEmojiDrawer() {
        this.emojiDrawerOpen = !this.emojiDrawerOpen;
        if (this.emojiDrawerOpen) {
            this.inputFocused = false;
            this.emojiSearchFocused = false;
        } else {
            this.emojiSearchFocused = false;
            this.inputFocused = true;
        }
    }

    public void closeEmojiDrawer() {
        this.emojiDrawerOpen = false;
        this.emojiSearchFocused = false;
        this.inputFocused = true;
    }

    public List<MessagesDataStore.ConversationThread> filteredThreads(MessagesDataStore store) {
        String q = searchQuery.trim().toLowerCase(Locale.ENGLISH);
        List<MessagesDataStore.ConversationThread> all = new ArrayList<>(store.threads());
        PhoneDataStore phone = com.strenthphone.StrenthphoneClient.phoneData();
        all.removeIf(thread -> !thread.isGroupThread() && thread.messages.isEmpty() && phone.findContact(thread.username) == null);
        for (PhoneDataStore.MutualContact friend : phone.contacts()) {
            if (!editMode && store.findThread(friend.username()) == null) {
                all.add(new MessagesDataStore.ConversationThread(friend.username(), 0, 0, List.of()));
            }
        }
        if (q.isEmpty()) {
            return all;
        }
        List<MessagesDataStore.ConversationThread> list = new ArrayList<>();
        for (MessagesDataStore.ConversationThread t : all) {
            boolean matches = t.displayName().toLowerCase(Locale.ENGLISH).contains(q)
                    || t.lastPreviewText().toLowerCase(Locale.ENGLISH).contains(q);
            if (!matches && t.isGroupThread() && t.memberUsernames != null) {
                for (String m : t.memberUsernames) {
                    if (m != null && m.toLowerCase(Locale.ENGLISH).contains(q)) {
                        matches = true;
                        break;
                    }
                }
            }
            if (matches) {
                list.add(t);
            }
        }
        return list;
    }

    public int stateHash(MessagesDataStore store) {
        int h = 17;
        h = 31 * h + view.ordinal();
        h = 31 * h + (editMode ? 1 : 0);
        h = 31 * h + (searchFocused ? 1 : 0);
        h = 31 * h + searchQuery.hashCode();
        h = 31 * h + (activePeer == null ? 0 : activePeer.hashCode());
        h = 31 * h + draftText.hashCode();
        h = 31 * h + (inputFocused ? 1 : 0);
        h = 31 * h + (emojiDrawerOpen ? 1 : 0);
        h = 31 * h + emojiCategory.ordinal();
        h = 31 * h + emojiSearchQuery.hashCode();
        h = 31 * h + (emojiSearchFocused ? 1 : 0);
        h = 31 * h + Math.round(emojiScroll);
        h = 31 * h + Math.round(inboxScroll);
        h = 31 * h + Math.round(chatScroll);
        h = 31 * h + Math.round(pickerScroll);
        h = 31 * h + Math.round(groupInfoScroll);
        h = 31 * h + groupNameDraft.hashCode();
        h = 31 * h + (groupNameFocused ? 1 : 0);
        h = 31 * h + selectedGroupFriends.hashCode();
        h = 31 * h + (addingGroupMembers ? 1 : 0);
        h = 31 * h + (groupBusy ? 1 : 0);
        h = 31 * h + groupActionError.hashCode();
        h = 31 * h + (viewingPhotoFile == null ? 0 : viewingPhotoFile.hashCode());
        h = 31 * h + store.version();
        return h;
    }
}
