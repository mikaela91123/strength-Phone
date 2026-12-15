package com.strenthphone.phone;

import com.strenthphone.StrenthphoneClient;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;

public final class ShareAppState {
    public enum Visibility {
        OFF,
        FRIENDS_ONLY
    }

    public record NearbyPlayer(String username, double distance, boolean mutualFriend, boolean requestPending) {}

    public Visibility visibility = Visibility.FRIENDS_ONLY;
    public String photoPickerTarget = null;
    public float scrollOffset = 0.0f;
    public float pickerScrollOffset = 0.0f;
    public String toastMessage = "";
    public long toastUntilMillis = 0L;

    public boolean isPickingPhoto() {
        return photoPickerTarget != null;
    }

    public void openPhotoPicker(String friendName) {
        this.photoPickerTarget = friendName;
        this.pickerScrollOffset = 0.0f;
    }

    public void closePhotoPicker() {
        this.photoPickerTarget = null;
    }

    public void showToast(String msg) {
        this.toastMessage = msg;
        this.toastUntilMillis = System.currentTimeMillis() + 2400L;
    }

    public boolean hasActiveToast() {
        return !toastMessage.isEmpty() && System.currentTimeMillis() < toastUntilMillis;
    }

    public List<NearbyPlayer> scanNearbyPlayers(MinecraftClient mc, PhoneDataStore store) {
        List<NearbyPlayer> result = new ArrayList<>();
        if (visibility == Visibility.OFF || store == null || StrenthphoneClient.relay() == null) {
            return result;
        }
        for (String name : StrenthphoneClient.relay().friendsInShare()) {
            boolean blocked = false;
            for (String b : store.blockedPlayers()) {
                if (b.equalsIgnoreCase(name)) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) {
                continue;
            }
            if (store.findContact(name) != null) {
                result.add(new NearbyPlayer(name, 0.0, true, false));
            }
        }
        return result;
    }

    public int stateHash(MinecraftClient mc, PhoneDataStore store) {
        int h = 17;
        h = 31 * h + visibility.ordinal();
        h = 31 * h + (photoPickerTarget == null ? 0 : photoPickerTarget.hashCode());
        h = 31 * h + Math.round(scrollOffset);
        h = 31 * h + Math.round(pickerScrollOffset);
        h = 31 * h + (hasActiveToast() ? toastMessage.hashCode() : 0);
        List<NearbyPlayer> nearby = scanNearbyPlayers(mc, store);
        h = 31 * h + nearby.size();
        for (NearbyPlayer p : nearby) {
            h = 31 * h + p.username().hashCode();
        }
        return h;
    }
}
