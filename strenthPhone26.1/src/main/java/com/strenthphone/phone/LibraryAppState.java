package com.strenthphone.phone;

import com.strenthphone.StrenthphoneClient;

import java.util.HashSet;
import java.util.Set;

public final class LibraryAppState {
    public boolean favoritesOnly = false;
    public boolean selectMode = false;
    public final Set<String> selectedFiles = new HashSet<>();
    public int viewerIndex = -1;
    public float scrollOffset = 0.0f;
    public String toastMessage = "";
    public long toastUntilMillis = 0L;
    public boolean videoPlaying = true;
    public int videoPositionMs = 0;
    private int lastPlayedIndex = -1;

    public boolean isViewingPhoto() {
        return viewerIndex >= 0;
    }

    public void openViewer(int index) {
        this.viewerIndex = index;
        this.selectMode = false;
        this.selectedFiles.clear();
        this.videoPlaying = true;
        this.videoPositionMs = 0;
        this.lastPlayedIndex = index;
    }

    public void closeViewer() {
        this.viewerIndex = -1;
        this.videoPlaying = true;
        this.videoPositionMs = 0;
        this.lastPlayedIndex = -1;
        StrenthphoneClient.videoAudio().stop();
    }

    public void toggleVideoPlaying() {
        this.videoPlaying = !this.videoPlaying;
        if (!this.videoPlaying) {
            StrenthphoneClient.videoAudio().stop();
        }
    }

    public void seekVideo(int positionMs, int durationMs) {
        this.videoPositionMs = Math.max(0, Math.min(Math.max(1, durationMs), positionMs));
        StrenthphoneClient.videoAudio().seek(this.videoPositionMs);
    }

    public boolean updatePlayback(float dt, PhotoLibraryStore.PhotoEntry entry) {
        if (!isViewingPhoto() || entry == null || !entry.video()) {
            StrenthphoneClient.videoAudio().stop();
            return false;
        }
        if (viewerIndex != lastPlayedIndex) {
            lastPlayedIndex = viewerIndex;
            videoPositionMs = 0;
            videoPlaying = true;
            StrenthphoneClient.videoAudio().stop();
        }
        if (!videoPlaying || entry.durationMs() <= 0) {
            StrenthphoneClient.videoAudio().stop();
            return false;
        }
        videoPositionMs += Math.max(1, Math.round(dt * 1000.0f));
        if (videoPositionMs >= entry.durationMs()) {
            videoPositionMs %= entry.durationMs();
        }
        StrenthphoneClient.photos().getVideoPlaybackFrame(entry, videoPositionMs);
        StrenthphoneClient.videoAudio().sync(entry.path(), true, videoPositionMs);
        return true;
    }

    public void toggleSelectMode() {
        this.selectMode = !this.selectMode;
        if (!this.selectMode) {
            this.selectedFiles.clear();
        }
    }

    public void toggleSelection(String fileName) {
        if (!selectedFiles.remove(fileName)) {
            selectedFiles.add(fileName);
        }
    }

    public void showToast(String msg) {
        this.toastMessage = msg;
        this.toastUntilMillis = System.currentTimeMillis() + 2200L;
    }

    public boolean hasActiveToast() {
        return !toastMessage.isEmpty() && System.currentTimeMillis() < toastUntilMillis;
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + (favoritesOnly ? 1 : 0);
        h = 31 * h + (selectMode ? 1 : 0);
        h = 31 * h + selectedFiles.hashCode();
        h = 31 * h + viewerIndex;
        h = 31 * h + (videoPlaying ? 1 : 0);
        h = 31 * h + (videoPositionMs / 40);
        h = 31 * h + Math.round(scrollOffset);
        h = 31 * h + (hasActiveToast() ? toastMessage.hashCode() : 0);
        return h;
    }
}
