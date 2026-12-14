package com.strenthphone.phone;

import com.strenthphone.StrenthphoneClient;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MineTokAppState {
    public enum BottomTab {
        HOME,
        FRIENDS,
        SAVED,
        PROFILE
    }

    public enum HomeFeed {
        FOLLOWING,
        FOR_YOU
    }

    public static final class VideoPost {
        public String id;
        public String authorUuid;
        public String authorUsername;
        public String caption;
        public String videoKey;
        public int durationMs;
        public int likesCount;
        public int commentsCount;
        public int bookmarksCount;
        public int viewsCount;
        public long createdAt;
        public boolean liked;
        public boolean bookmarked;
        public boolean following;
        public boolean isOwner;
    }

    public record CommentItem(
            String id,
            String videoId,
            String authorUuid,
            String authorUsername,
            String text,
            long createdAt,
            boolean canDelete
    ) {}

    public static final class ProfileData {
        public String uuid = "";
        public String username = "";
        public boolean isSelf = true;
        public int followersCount = 0;
        public int followingCount = 0;
        public int totalLikes = 0;
        public boolean isFollowing = false;
        public List<VideoPost> videos = new ArrayList<>();
    }

    public BottomTab bottomTab = BottomTab.HOME;
    public HomeFeed homeFeed = HomeFeed.FOR_YOU;
    public List<VideoPost> feed = new ArrayList<>();
    public int activeIndex = 0;
    public boolean loadingFeed = false;
    public String feedError = "";

    public boolean paused = false;
    public boolean muted = false;
    public long playStartWallMs = System.currentTimeMillis();
    public int playBasePosMs = 0;

    public boolean searchOpen = false;
    public boolean searchFocused = false;
    public String searchQuery = "";

    public boolean commentsOpen = false;
    public boolean loadingComments = false;
    public List<CommentItem> comments = new ArrayList<>();
    public float commentsScroll = 0.0f;
    public String commentDraft = "";
    public boolean commentFocused = false;
    public String commentError = "";
    public boolean postingComment = false;

    public boolean shareOpen = false;
    public float shareScroll = 0.0f;

    public boolean createOpen = false;
    public float createPickerScroll = 0.0f;
    public PhotoLibraryStore.PhotoEntry selectedUploadVideo = null;
    public String captionDraft = "";
    public boolean captionFocused = false;
    public boolean uploading = false;
    public String uploadStatus = "";

    public ProfileData profile = new ProfileData();
    public String viewingProfileUuid = null;
    public boolean loadingProfile = false;
    public float profileScroll = 0.0f;
    public boolean watchingProfileFeed = false;

    public String toastMessage = "";
    public long toastExpiresAtMs = 0L;

    private final Set<String> countedViews = new HashSet<>();
    private int version = 1;

    public void bumpVersion() {
        version++;
    }

    public VideoPost currentVideo() {
        if (feed == null || feed.isEmpty() || activeIndex < 0 || activeIndex >= feed.size()) {
            return null;
        }
        return feed.get(activeIndex);
    }

    public boolean isShowingVideoFeed() {
        if (createOpen) {
            return false;
        }
        if (bottomTab == BottomTab.PROFILE && !watchingProfileFeed) {
            return false;
        }
        return true;
    }

    public void showToast(String msg) {
        this.toastMessage = msg == null ? "" : msg;
        this.toastExpiresAtMs = System.currentTimeMillis() + 2600L;
        bumpVersion();
    }

    public String activeToast() {
        if (toastMessage == null || toastMessage.isEmpty()) {
            return "";
        }
        if (System.currentTimeMillis() > toastExpiresAtMs) {
            toastMessage = "";
            return "";
        }
        return toastMessage;
    }

    public void resetPlaybackForCurrent() {
        this.paused = false;
        this.playBasePosMs = 0;
        this.playStartWallMs = System.currentTimeMillis();
        VideoPost v = currentVideo();
        if (v != null) {
            MineTokStore store = StrenthphoneClient.mineTokStore();
            if (store != null) {
                store.ensureCached(v.id, v.videoKey);
                if (activeIndex + 1 < feed.size()) {
                    VideoPost next = feed.get(activeIndex + 1);
                    store.ensureCached(next.id, next.videoKey);
                }
            }
            if (countedViews.add(v.id) && StrenthphoneClient.relay() != null) {
                v.viewsCount++;
                StrenthphoneClient.relay().recordMineTokViewAsync(v.id);
            }
        }
        bumpVersion();
    }

    public int currentPositionMs() {
        VideoPost v = currentVideo();
        if (v == null) {
            return 0;
        }
        MineTokStore store = StrenthphoneClient.mineTokStore();
        int dur = store != null ? store.durationMs(v.id, v.durationMs) : Math.max(400, v.durationMs);
        if (dur <= 0) {
            dur = 1000;
        }
        if (paused) {
            return playBasePosMs % dur;
        }
        long elapsed = Math.max(0L, System.currentTimeMillis() - playStartWallMs);
        return (int) ((playBasePosMs + elapsed) % dur);
    }

    public void togglePause() {
        int pos = currentPositionMs();
        if (paused) {
            paused = false;
            playBasePosMs = pos;
            playStartWallMs = System.currentTimeMillis();
        } else {
            playBasePosMs = pos;
            paused = true;
        }
        bumpVersion();
    }

    public void stepVideo(int delta) {
        if (feed == null || feed.isEmpty()) {
            return;
        }
        int next = Math.max(0, Math.min(feed.size() - 1, activeIndex + delta));
        if (next != activeIndex) {
            activeIndex = next;
            commentsOpen = false;
            shareOpen = false;
            commentFocused = false;
            resetPlaybackForCurrent();
        }
    }

    public void syncAudio(boolean appVisible) {
        if (StrenthphoneClient.videoAudio() == null) {
            return;
        }
        VideoPost v = isShowingVideoFeed() ? currentVideo() : null;
        if (!appVisible || v == null || paused || muted || commentsOpen || shareOpen || createOpen) {
            StrenthphoneClient.videoAudio().stop();
            return;
        }
        MineTokStore store = StrenthphoneClient.mineTokStore();
        Path cached = store != null ? store.cachedPath(v.id) : null;
        if (cached != null && store.isCached(v.id)) {
            StrenthphoneClient.videoAudio().sync(cached, true, currentPositionMs());
        } else {
            StrenthphoneClient.videoAudio().stop();
        }
    }

    public void openFeedTab(BottomTab tab) {
        this.bottomTab = tab;
        this.createOpen = false;
        this.commentsOpen = false;
        this.shareOpen = false;
        this.searchOpen = false;
        this.searchFocused = false;
        this.watchingProfileFeed = false;
        this.viewingProfileUuid = null;
        if (tab == BottomTab.PROFILE) {
            loadProfile(null);
        } else {
            reloadFeed();
        }
        bumpVersion();
    }

    public void switchHomeFeed(HomeFeed sub) {
        if (this.homeFeed != sub || this.bottomTab != BottomTab.HOME) {
            this.bottomTab = BottomTab.HOME;
            this.homeFeed = sub;
            this.watchingProfileFeed = false;
            this.commentsOpen = false;
            this.shareOpen = false;
            reloadFeed();
        }
    }

    public void openProfile(String uuid) {
        this.bottomTab = BottomTab.PROFILE;
        this.viewingProfileUuid = uuid;
        this.watchingProfileFeed = false;
        this.commentsOpen = false;
        this.shareOpen = false;
        this.createOpen = false;
        this.profileScroll = 0.0f;
        loadProfile(uuid);
    }

    public void openCreate() {
        this.createOpen = true;
        this.commentsOpen = false;
        this.shareOpen = false;
        this.searchOpen = false;
        this.searchFocused = false;
        this.selectedUploadVideo = null;
        this.captionDraft = "";
        this.captionFocused = false;
        this.uploadStatus = "";
        this.createPickerScroll = 0.0f;
        bumpVersion();
    }

    public void closeCreate() {
        this.createOpen = false;
        this.captionFocused = false;
        this.selectedUploadVideo = null;
        this.uploadStatus = "";
        bumpVersion();
    }

    public void openComments() {
        VideoPost v = currentVideo();
        if (v == null) {
            return;
        }
        this.commentsOpen = true;
        this.shareOpen = false;
        this.commentsScroll = 0.0f;
        this.commentError = "";
        this.commentDraft = "";
        this.commentFocused = false;
        this.loadingComments = true;
        this.comments = new ArrayList<>();
        bumpVersion();
        if (StrenthphoneClient.relay() != null) {
            StrenthphoneClient.relay().fetchMineTokCommentsAsync(v.id, list -> {
                this.loadingComments = false;
                this.comments = list == null ? new ArrayList<>() : new ArrayList<>(list);
                bumpVersion();
            });
        }
    }

    public void reloadFeed() {
        String tabParam = switch (bottomTab) {
            case FRIENDS -> "friends";
            case SAVED -> "saved";
            case HOME -> homeFeed == HomeFeed.FOLLOWING ? "following" : "foryou";
            case PROFILE -> "foryou";
        };
        this.loadingFeed = true;
        this.feedError = "";
        bumpVersion();
        if (StrenthphoneClient.relay() == null) {
            this.loadingFeed = false;
            this.feedError = "Offline";
            bumpVersion();
            return;
        }
        StrenthphoneClient.relay().fetchMineTokFeedAsync(tabParam, searchOpen ? searchQuery : "", (ok, posts, err) -> {
            this.loadingFeed = false;
            if (ok) {
                this.feed = posts == null ? new ArrayList<>() : new ArrayList<>(posts);
                this.activeIndex = 0;
                this.feedError = "";
                resetPlaybackForCurrent();
            } else {
                this.feedError = err == null ? "Failed to load feed" : err;
            }
            bumpVersion();
        });
    }

    public void loadProfile(String uuid) {
        this.loadingProfile = true;
        bumpVersion();
        if (StrenthphoneClient.relay() == null) {
            this.loadingProfile = false;
            bumpVersion();
            return;
        }
        StrenthphoneClient.relay().fetchMineTokProfileAsync(uuid, data -> {
            this.loadingProfile = false;
            if (data != null) {
                this.profile = data;
            }
            bumpVersion();
        });
    }

    public void openProfileVideo(int idx) {
        if (profile == null || profile.videos == null || idx < 0 || idx >= profile.videos.size()) {
            return;
        }
        this.feed = new ArrayList<>(profile.videos);
        this.activeIndex = idx;
        this.watchingProfileFeed = true;
        resetPlaybackForCurrent();
    }

    public int stateHash() {
        int h = 17;
        h = 31 * h + version;
        h = 31 * h + bottomTab.ordinal();
        h = 31 * h + homeFeed.ordinal();
        h = 31 * h + activeIndex;
        h = 31 * h + (loadingFeed ? 1 : 0);
        h = 31 * h + (paused ? 1 : 0);
        h = 31 * h + (muted ? 1 : 0);
        h = 31 * h + (searchOpen ? 1 : 0);
        h = 31 * h + (searchFocused ? 1 : 0);
        h = 31 * h + searchQuery.hashCode();
        h = 31 * h + (commentsOpen ? 1 : 0);
        h = 31 * h + (loadingComments ? 1 : 0);
        h = 31 * h + comments.size();
        h = 31 * h + Math.round(commentsScroll);
        h = 31 * h + commentDraft.hashCode();
        h = 31 * h + (commentFocused ? 1 : 0);
        h = 31 * h + commentError.hashCode();
        h = 31 * h + (shareOpen ? 1 : 0);
        h = 31 * h + Math.round(shareScroll);
        h = 31 * h + (createOpen ? 1 : 0);
        h = 31 * h + Math.round(createPickerScroll);
        h = 31 * h + (selectedUploadVideo == null ? 0 : selectedUploadVideo.fileName().hashCode());
        h = 31 * h + captionDraft.hashCode();
        h = 31 * h + (captionFocused ? 1 : 0);
        h = 31 * h + (uploading ? 1 : 0);
        h = 31 * h + uploadStatus.hashCode();
        h = 31 * h + (loadingProfile ? 1 : 0);
        h = 31 * h + Math.round(profileScroll);
        h = 31 * h + (watchingProfileFeed ? 1 : 0);
        h = 31 * h + activeToast().hashCode();
        if (StrenthphoneClient.mineTokStore() != null) {
            h = 31 * h + StrenthphoneClient.mineTokStore().frameVersion();
        }
        return h;
    }
}
