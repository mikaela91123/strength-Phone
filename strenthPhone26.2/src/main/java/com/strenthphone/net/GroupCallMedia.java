package com.strenthphone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.GroupCallAudio;
import com.strenthphone.phone.CameraAppState;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.Function;

public final class GroupCallMedia implements AutoCloseable {
    public static final int MAX_REMOTE_PEERS = 5;

    public record PeerView(
            String uuid,
            String username,
            BufferedImage videoFrame,
            boolean muted,
            boolean cameraOn,
            boolean connected,
            int speakingLevel
    ) {}

    private static final class PeerLink {
        final String uuid;
        final String username;
        final CallVideo frames = new CallVideo();
        final ArrayBlockingQueue<byte[]> receivedFrames = new ArrayBlockingQueue<>(1);
        volatile InetSocketAddress relayAddress;
        volatile CallPackets packets;
        volatile BufferedImage remoteFrame;
        volatile long lastVideo;
        volatile long lastReceived;
        volatile boolean muted;
        volatile boolean cameraOn;
        volatile boolean decoderStarted;
        final long joinedAtNanos = System.nanoTime();

        PeerLink(String uuid, String username) {
            this.uuid = uuid;
            this.username = username == null || username.isEmpty() ? "Player" : username;
        }
    }

    final String callId;
    final String groupId;
    final boolean video;
    final GroupCallAudio audio;
    private final String self;
    private final PrivateKey signing;
    private final Function<String, RelayClient.PeerInfo> peerLookup;
    private final Function<Boolean, JsonObject> credentials;
    private final Consumer<JsonObject> signal;
    private final Consumer<String> failed;
    private final KeyPair ephemeral;
    private final Map<String, PeerLink> peers = new ConcurrentHashMap<>();
    private final Map<InetSocketAddress, PeerLink> peerByAddress = new ConcurrentHashMap<>();
    private volatile TurnAllocation relay;
    private volatile InetSocketAddress localRelayAddress;
    private volatile String localPublicKeyB64;
    private volatile String localSignature;
    private volatile boolean closed;
    private volatile boolean camera;
    private volatile boolean mediaThreadsStarted;
    volatile int revision;
    volatile String status = "Connecting group call…";

    GroupCallMedia(
            String callId,
            String groupId,
            String self,
            boolean video,
            PrivateKey signing,
            Function<String, RelayClient.PeerInfo> peerLookup,
            Function<Boolean, JsonObject> credentials,
            Consumer<JsonObject> signal,
            Consumer<String> failed
    ) throws Exception {
        this.callId = callId;
        this.groupId = groupId;
        this.self = self;
        this.video = video;
        this.signing = signing;
        this.peerLookup = peerLookup;
        this.credentials = credentials;
        this.signal = signal;
        this.failed = failed;
        this.ephemeral = CryptoBox.generateX25519();
        this.audio = new GroupCallAudio(this::broadcastMedia);
    }

    void setControls(boolean muted, boolean speaker, boolean camera) {
        boolean changed = this.audio.muted != muted || this.camera != camera;
        this.audio.muted = muted;
        this.audio.setSpeaker(speaker);
        this.camera = camera;
        if (changed && !peers.isEmpty()) {
            Thread.ofVirtual().start(this::sendControlStateAll);
        }
    }

    public List<PeerView> peerViews() {
        long now = System.nanoTime();
        List<PeerLink> list = new ArrayList<>(peers.values());
        list.sort(Comparator.comparingLong(p -> p.joinedAtNanos));
        List<PeerView> out = new ArrayList<>(list.size());
        for (PeerLink p : list) {
            BufferedImage frame = (now - p.lastVideo < 3_000_000_000L) ? p.remoteFrame : null;
            boolean connected = p.packets != null && p.lastReceived > 0;
            out.add(new PeerView(
                    p.uuid,
                    p.username,
                    frame,
                    p.muted,
                    p.cameraOn && frame != null,
                    connected,
                    audio.speakingLevel(p.uuid)
            ));
        }
        return out;
    }

    public int peerCount() {
        return peers.size();
    }

    void onPeerJoined(String peerUuid, String peerUsername) {
        if (closed || peerUuid == null || peerUuid.equals(self)) {
            return;
        }
        if (!peers.containsKey(peerUuid) && peers.size() >= MAX_REMOTE_PEERS) {
            return;
        }
        peers.computeIfAbsent(peerUuid, k -> new PeerLink(peerUuid, peerUsername));
        audio.addPeer(peerUuid);
        revision++;
        sendLocalAlloc(peerUuid);
    }

    void onPeerLeft(String peerUuid) {
        if (peerUuid == null) {
            return;
        }
        PeerLink removed = peers.remove(peerUuid);
        if (removed != null) {
            if (removed.relayAddress != null) {
                peerByAddress.remove(removed.relayAddress);
                TurnAllocation alloc = relay;
                if (alloc != null) {
                    alloc.removePeer(removed.relayAddress);
                }
            }
            audio.removePeer(peerUuid);
            revision++;
        }
    }

    void onPeerTurnAlloc(JsonObject event) {
        if (closed || event == null || !event.has("fromUuid")) {
            return;
        }
        String peerUuid = event.get("fromUuid").getAsString();
        if (peerUuid.equals(self)) {
            return;
        }
        if (!peers.containsKey(peerUuid) && peers.size() >= MAX_REMOTE_PEERS) {
            return;
        }
        Thread.ofVirtual().name("strenthphone-gpeer-connect").start(() -> connectPeer(peerUuid, event));
    }

    void run() {
        try {
            InetSocketAddress address = allocateWithRetry();
            if (closed) {
                return;
            }
            String pub = Base64.getEncoder().encodeToString(ephemeral.getPublic().getEncoded());
            String ip = address.getAddress().getHostAddress();
            this.localRelayAddress = address;
            this.localPublicKeyB64 = pub;
            this.localSignature = CryptoBox.signEd25519(signing, proof(self, groupId, pub, ip, address.getPort()));
            ensureMediaThreadsStarted();
            status = "Waiting for friends…";
            revision++;

            long started = System.nanoTime();
            long refresh = started;
            long lastBroadcast = 0L;
            while (!closed) {
                long now = System.nanoTime();
                boolean hasUnconnected = peers.isEmpty();
                for (PeerLink link : peers.values()) {
                    if (link.packets == null || link.lastReceived == 0) {
                        hasUnconnected = true;
                        break;
                    }
                }
                if (hasUnconnected && now - lastBroadcast > 2_500_000_000L) {
                    sendLocalAlloc(null);
                    lastBroadcast = now;
                }
                if (!peers.isEmpty()) {
                    sendControlStateAll();
                }
                for (PeerLink link : new ArrayList<>(peers.values())) {
                    long ref = link.lastReceived > 0 ? link.lastReceived : link.joinedAtNanos;
                    if (now - ref > 26_000_000_000L) {
                        onPeerLeft(link.uuid);
                    }
                }
                if (now - refresh > 150_000_000_000L) {
                    relay.refresh();
                    refresh = now;
                }
                Thread.sleep(600);
            }
        } catch (Exception e) {
            if (!closed) {
                StrenthphoneClient.LOGGER.warn("Group call media disconnected: {}", e.getClass().getSimpleName());
                failed.accept("Media relay unavailable");
            }
        } finally {
            close();
        }
    }

    private void ensureMediaThreadsStarted() {
        if (mediaThreadsStarted) {
            return;
        }
        mediaThreadsStarted = true;
        audio.start();
        if (video) {
            Thread.ofVirtual().name("strenthphone-gvideo-send").start(this::sendVideo);
        }
    }

    private void sendLocalAlloc(String targetUuid) {
        InetSocketAddress addr = localRelayAddress;
        String pub = localPublicKeyB64;
        String sig = localSignature;
        if (closed || addr == null || pub == null || sig == null) {
            return;
        }
        JsonObject msg = new JsonObject();
        msg.addProperty("type", "GROUP_CALL_TURN_ALLOC");
        msg.addProperty("groupId", groupId);
        msg.addProperty("callId", callId);
        if (targetUuid != null && !targetUuid.isEmpty()) {
            msg.addProperty("toUuid", targetUuid);
        }
        msg.addProperty("turnRelayIp", addr.getAddress().getHostAddress());
        msg.addProperty("turnRelayPort", addr.getPort());
        msg.addProperty("ephemCallPub", pub);
        msg.addProperty("signature", sig);
        signal.accept(msg);
    }

    private void connectPeer(String peerUuid, JsonObject offer) {
        try {
            TurnAllocation alloc = relay;
            for (int wait = 0; wait < 30 && alloc == null && !closed; wait++) {
                Thread.sleep(100);
                alloc = relay;
            }
            if (closed || alloc == null) {
                return;
            }
            String ip = offer.get("turnRelayIp").getAsString();
            int port = offer.get("turnRelayPort").getAsInt();
            String key = offer.get("ephemCallPub").getAsString();
            String sig = offer.get("signature").getAsString();
            if (!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}") || port < 1 || port > 65535) {
                return;
            }
            RelayClient.PeerInfo info = peerLookup.apply(peerUuid);
            if (info == null || info.ed25519Pub() == null || info.ed25519Pub().isEmpty()) {
                return;
            }
            PublicKey peerSigning = CryptoBox.decodeEd25519Public(info.ed25519Pub());
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(peerSigning);
            verifier.update(proof(peerUuid, groupId, key, ip, port).getBytes(StandardCharsets.UTF_8));
            if (!verifier.verify(Base64.getDecoder().decode(sig))) {
                com.strenthphone.StrenthphoneClient.LOGGER.warn("GroupCallMedia signature verification failed for peer {} in group {} (identity key mismatch)", peerUuid, groupId);
                return;
            }
            InetSocketAddress addr = new InetSocketAddress(InetAddress.getByName(ip), port);
            String uname = offer.has("fromUsername") && !offer.get("fromUsername").isJsonNull()
                    ? offer.get("fromUsername").getAsString() : info.username();
            PeerLink link = peers.computeIfAbsent(peerUuid, k -> new PeerLink(peerUuid, uname));
            if (link.packets != null && addr.equals(link.relayAddress)) {
                return;
            }
            PublicKey remote = CryptoBox.decodeX25519Public(key);
            byte[] shared = CryptoBox.deriveX25519Shared(ephemeral.getPrivate(), remote);
            CallPackets keys = new CallPackets(direction(shared, self, peerUuid), direction(shared, peerUuid, self));
            Arrays.fill(shared, (byte) 0);
            alloc.permitPeer(addr);
            if (closed) {
                return;
            }
            if (link.relayAddress != null && !link.relayAddress.equals(addr)) {
                peerByAddress.remove(link.relayAddress);
            }
            link.relayAddress = addr;
            link.packets = keys;
            peerByAddress.put(addr, link);
            audio.addPeer(peerUuid);
            if (video && !link.decoderStarted) {
                link.decoderStarted = true;
                Thread.ofVirtual().name("strenthphone-gvideo-dec").start(() -> decodePeerVideo(link));
            }
            status = "";
            revision++;
            sendLocalAlloc(peerUuid);
            sendControlStateTo(link);
        } catch (Exception ignored) {
        }
    }

    private void sendControlStateAll() {
        byte[] ctrl = new byte[]{0, (byte) (camera ? 1 : 0), (byte) (audio.acceptsFullband() ? 1 : 0), (byte) (audio.muted ? 1 : 0)};
        for (PeerLink link : peers.values()) {
            sendToPeer(link, ctrl);
        }
    }

    private void sendControlStateTo(PeerLink link) {
        byte[] ctrl = new byte[]{0, (byte) (camera ? 1 : 0), (byte) (audio.acceptsFullband() ? 1 : 0), (byte) (audio.muted ? 1 : 0)};
        sendToPeer(link, ctrl);
    }

    private void broadcastMedia(byte[] clearBytes) {
        if (closed || clearBytes == null) {
            return;
        }
        for (PeerLink link : peers.values()) {
            sendToPeer(link, clearBytes);
        }
    }

    private void sendToPeer(PeerLink link, byte[] clearBytes) {
        TurnAllocation alloc = relay;
        CallPackets keys = link.packets;
        InetSocketAddress addr = link.relayAddress;
        if (closed || alloc == null || keys == null || addr == null) {
            return;
        }
        try {
            alloc.sendTo(addr, keys.seal(clearBytes));
        } catch (Exception ignored) {
        }
    }

    private void receiveFromPeer(InetSocketAddress source, byte[] data) {
        if (closed || source == null) {
            return;
        }
        PeerLink link = peerByAddress.get(source);
        if (link == null) {
            return;
        }
        CallPackets keys = link.packets;
        if (keys == null) {
            return;
        }
        try {
            byte[] clear = keys.open(data);
            if (clear == null) {
                return;
            }
            link.lastReceived = System.nanoTime();
            status = "";
            ByteBuffer b = ByteBuffer.wrap(clear);
            switch (b.get()) {
                case 0 -> {
                    boolean cam = b.hasRemaining() && b.get() == 1;
                    if (b.hasRemaining()) {
                        b.get();
                    }
                    boolean muted = b.hasRemaining() && b.get() == 1;
                    boolean changed = link.cameraOn != cam || link.muted != muted;
                    link.cameraOn = cam;
                    if (!cam) {
                        link.remoteFrame = null;
                        link.lastVideo = 0;
                    }
                    link.muted = muted;
                    if (changed) {
                        revision++;
                    }
                }
                case 1 -> audio.receive(link.uuid, b);
                case 2 -> {
                    if (video) {
                        byte[] jpeg = link.frames.accept(b);
                        if (jpeg != null) {
                            link.receivedFrames.poll();
                            link.receivedFrames.offer(jpeg);
                        }
                    }
                }
                default -> {
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void sendVideo() {
        int previous = StrenthphoneClient.cameraState().callVersion();
        long frameId = 0;
        try {
            while (!closed) {
                long loopStart = System.nanoTime();
                int remoteCount = peers.size();
                if (!camera || remoteCount == 0) {
                    Thread.sleep(60);
                    continue;
                }
                CameraAppState state = StrenthphoneClient.cameraState();
                int version = state.callVersion();
                if (version != previous) {
                    BufferedImage frame = state.callFrame();
                    if (frame != null) {
                        previous = version;
                        int maxW = remoteCount <= 2 ? 200 : (remoteCount == 3 ? 176 : 152);
                        int maxH = remoteCount <= 2 ? 250 : (remoteCount == 3 ? 220 : 190);
                        float quality = remoteCount <= 2 ? 0.72f : 0.62f;
                        byte[] jpeg = CallVideo.encodeScaled(frame, maxW, maxH, quality);
                        long id = ++frameId;
                        int chunks = (jpeg.length + CallVideo.CHUNK - 1) / CallVideo.CHUNK;
                        long paceNs = chunks > 1 ? Math.min(2_400_000L, 28_000_000L / chunks) : 0L;
                        for (int offset = 0; offset < jpeg.length && !closed; offset += CallVideo.CHUNK) {
                            byte[] frag = CallVideo.fragment(id, jpeg, offset);
                            broadcastMedia(frag);
                            if (paceNs > 0L && offset + CallVideo.CHUNK < jpeg.length) {
                                LockSupport.parkNanos(paceNs);
                            }
                        }
                    }
                }
                long minIntervalNs = remoteCount <= 2 ? 83_000_000L : 100_000_000L;
                long elapsed = System.nanoTime() - loopStart;
                long remainingMs = (minIntervalNs - elapsed) / 1_000_000L;
                if (remainingMs > 1L) {
                    Thread.sleep(remainingMs);
                } else {
                    Thread.sleep(8);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void decodePeerVideo(PeerLink link) {
        try {
            while (!closed && peers.containsKey(link.uuid)) {
                byte[] jpeg = link.receivedFrames.poll(500, TimeUnit.MILLISECONDS);
                if (jpeg == null) {
                    continue;
                }
                BufferedImage decoded = CallVideo.decode(jpeg);
                if (decoded != null) {
                    link.remoteFrame = decoded;
                    link.cameraOn = true;
                    link.lastVideo = System.nanoTime();
                    revision++;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private InetSocketAddress allocateWithRetry() throws Exception {
        JsonObject cached = credentials.apply(false);
        if (cached != null && cached.has("iceServers")) {
            try {
                return allocate(cached.getAsJsonArray("iceServers"));
            } catch (Exception firstError) {
                if (closed) {
                    throw firstError;
                }
            }
        }
        if (closed) {
            throw new IOException("Call ended");
        }
        JsonObject fresh = credentials.apply(true);
        if (fresh == null || !fresh.has("iceServers")) {
            Thread.sleep(450L);
            if (closed) {
                throw new IOException("Call ended");
            }
            fresh = credentials.apply(true);
        }
        if (fresh == null || !fresh.has("iceServers")) {
            throw new IOException("TURN credentials unavailable");
        }
        return allocate(fresh.getAsJsonArray("iceServers"));
    }

    private InetSocketAddress allocate(JsonArray servers) throws Exception {
        for (boolean secure : new boolean[]{false, true}) {
            for (JsonElement entry : servers) {
                JsonObject server = entry.getAsJsonObject();
                if (!server.has("username") || !server.has("credential")) {
                    continue;
                }
                JsonElement urls = server.get("urls");
                List<String> urlsToTry = new ArrayList<>();
                if (urls.isJsonArray()) {
                    urls.getAsJsonArray().forEach(u -> urlsToTry.add(u.getAsString()));
                } else {
                    urlsToTry.add(urls.getAsString());
                }
                for (String url : urlsToTry) {
                    if (closed) {
                        throw new IOException("Call ended");
                    }
                    if (!(secure ? url.startsWith("turns:") : url.startsWith("turn:") && !url.contains("transport=tcp"))) {
                        continue;
                    }
                    URI uri = URI.create(url.replaceFirst("^turns?:", "https://"));
                    if (!"turn.cloudflare.com".equalsIgnoreCase(uri.getHost())) {
                        continue;
                    }
                    int port = uri.getPort() < 0 ? (secure ? 5349 : 3478) : uri.getPort();
                    TurnAllocation allocation = null;
                    try {
                        allocation = new TurnAllocation(uri.getHost(), port, secure, server.get("username").getAsString(),
                                server.get("credential").getAsString(), this::receiveFromPeer);
                        relay = allocation;
                        if (closed) {
                            throw new IOException("Call ended");
                        }
                        return allocation.allocate();
                    } catch (Exception e) {
                        if (allocation != null) {
                            allocation.close();
                        }
                    }
                }
            }
        }
        throw new IOException("No available TURN relay");
    }

    private String proof(String sender, String grpId, String key, String ip, int port) {
        return String.join("\n", "strenthphone-gmedia-v1", callId, grpId, sender, key, ip, Integer.toString(port));
    }

    private byte[] direction(byte[] shared, String from, String to) throws Exception {
        return CryptoBox.hkdfSha256(shared, ("strenthphone-gmedia-v1:" + callId + ":" + from + ":" + to).getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() {
        closed = true;
        audio.close();
        TurnAllocation transport = relay;
        if (transport != null) {
            transport.close();
        }
        peers.clear();
        peerByAddress.clear();
    }
}
