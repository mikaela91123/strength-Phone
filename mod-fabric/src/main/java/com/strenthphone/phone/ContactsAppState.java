package com.strenthphone.phone;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ContactsAppState {
    public enum View {
        LIST,
        DETAIL,
        MY_CARD,
        ADD_REQUEST
    }

    public View view = View.LIST;
    public String selectedFriend = null;
    public boolean searchFocused = false;
    public String searchQuery = "";
    public String addUsernameInput = "";
    public String addFeedback = "";
    public boolean addFeedbackSuccess = false;
    public float scrollOffset = 0.0f;

    public void openDetail(String username) {
        this.selectedFriend = username;
        this.view = View.DETAIL;
        this.searchFocused = false;
    }

    public void openMyCard() {
        this.view = View.MY_CARD;
        this.searchFocused = false;
        this.scrollOffset = 0.0f;
    }

    public void openAddRequest() {
        this.view = View.ADD_REQUEST;
        this.searchFocused = false;
        this.addUsernameInput = "";
        this.addFeedback = "";
        this.addFeedbackSuccess = false;
    }

    public void backToList() {
        this.view = View.LIST;
        this.selectedFriend = null;
        this.addFeedback = "";
    }

    public List<PhoneDataStore.MutualContact> filteredContacts(PhoneDataStore store) {
        String q = searchQuery.trim().toLowerCase(Locale.ENGLISH);
        if (q.isEmpty()) {
            return store.contacts();
        }
        List<PhoneDataStore.MutualContact> out = new ArrayList<>();
        for (PhoneDataStore.MutualContact c : store.contacts()) {
            if (c.username().toLowerCase(Locale.ENGLISH).contains(q)) {
                out.add(c);
            }
        }
        return out;
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + view.ordinal();
        h = 31 * h + (selectedFriend == null ? 0 : selectedFriend.hashCode());
        h = 31 * h + (searchFocused ? 1 : 0);
        h = 31 * h + searchQuery.hashCode();
        h = 31 * h + addUsernameInput.hashCode();
        h = 31 * h + addFeedback.hashCode();
        h = 31 * h + Math.round(scrollOffset);
        return h;
    }
}
