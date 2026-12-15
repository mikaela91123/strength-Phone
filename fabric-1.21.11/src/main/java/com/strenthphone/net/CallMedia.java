package com.strenthphone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.strenthphone.StrenthphoneClient;
import com.strenthphone.audio.CallAudio;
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
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.Function;

final class CallMedia implements AutoCloseable {
    final String callId;
    final String peer;
    final boolean video;
    final CallAudio audio;
    private final String self;
    private final PrivateKey signing;
    private final PublicKey peerSigning;
    private final Consumer<JsonObject> signal;
    private final Consumer<String> failed;
    private final Function<Boolean, JsonObject> credentials;
    private final KeyPair ephemeral;
    private final CallVideo frames = new CallVideo();
    private final ArrayBlockingQueue<byte[]> receivedFrames = new ArrayBlockingQueue<>(1);
    private volatile JsonObject announcement;
    private volatile TurnAllocation relay;
    private volatile CallPackets packets;
    private volatile boolean closed;
    private volatile boolean camera;
    private volatile long lastReceived;
    private volatile long lastVideo;
    private volatile BufferedImage remoteFrame;
    volatile int revision;
    volatile boolean peerMuted;
    volatile String status = "Connecting media…";

    CallMedia(String callId, String self, String peer, boolean video, PrivateKey signing, PublicKey peerSigning,
              Function<Boolean, JsonObject> credentials, Consumer<JsonObject> signal, Consumer<String> failed) throws Exception {
        this.callId = callId;
        this.self = self;
        this.peer = peer;
        this.video = video;
        this.signing = signing;
        this.peerSigning = peerSigning;
        this.credentials = credentials;
        this.signal = signal;
        this.failed = failed;
        ephemeral = CryptoBox.generateX25519();
        audio = new CallAudio(this::send);
    }

    void setControls(boolean muted, boolean speaker, boolean camera) {
        boolean changed = this.audio.muted != muted || this.camera != camera;
        this.audio.muted = muted;
        this.audio.setSpeaker(speaker);
        this.camera = camera;
        if (changed && packets != null) {
            Thread.ofVirtual().start(this::sendControlState);
        }
    }

    private void sendControlState() {
        try {
            send(new byte[]{0, (byte) (camera ? 1 : 0), (byte) (audio.acceptsFullband() ? 1 : 0), (byte) (audio.muted ? 1 : 0)});
        } catch (Exception ignored) {
        }
    }

    void announce(JsonObject event) {
        if (packets == null && peer.equals(event.get("fromUuid").getAsString())) {
            announcement = event;
        }
    }

    BufferedImage remoteFrame() {
        return System.nanoTime() - lastVideo < 3_000_000_000L ? remoteFrame : null;
    }

    void run() {
        try {
            InetSocketAddress address = allocateWithRetry();
            if (closed) {
                return;
            }
            String publicKey = Base64.getEncoder().encodeToString(ephemeral.getPublic().getEncoded());
            String ip = address.getAddress().getHostAddress();
            JsonObject local = new JsonObject();
            local.addProperty("type", "CALL_TURN_ALLOC");
            local.addProperty("callId", callId);
            local.addProperty("toUuid", peer);
            local.addProperty("turnRelayIp", ip);
            local.addProperty("turnRelayPort", address.getPort());
            local.addProperty("ephemCallPub", publicKey);
            local.addProperty("signature", CryptoBox.signEd25519(signing, proof(self, peer, publicKey, ip, address.getPort())));
            long started = System.nanoTime();
            long refresh = started;
            long signaled = 0;
            while (!closed) {
                long now = System.nanoTime();
                if (lastReceived == 0 && now - signaled > 1_200_000_000L) {
                    signal.accept(local);
                    signaled = now;
                }
                JsonObject offer = announcement;
                if (packets == null && offer != null) {
                    connect(offer);
                }
                if (packets != null) {
                    sendControlState();
                }
                if (now - (lastReceived == 0 ? started : lastReceived) > 22_000_000_000L) {
                    throw new IOException("Peer media unavailable");
                }
                if (now - refresh > 150_000_000_000L) {
                    relay.refresh();
                    refresh = now;
                }
                Thread.sleep(500);
            }
        } catch (Exception e) {
            if (!closed) {
                StrenthphoneClient.LOGGER.warn("Call media disconnected: {}", e.getClass().getSimpleName());
                failed.accept(e instanceof IOException && e.getMessage() != null && e.getMessage().startsWith("Peer")
                        ? "Peer media unavailable" : "Media relay unavailable");
            }
        } finally {
            close();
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
                                server.get("credential").getAsString(), this::receive);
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

    private String proof(String sender, String recipient, String key, String ip, int port) {
        return String.join("\n", "strenthphone-media-v1", callId, sender, recipient, key, ip, Integer.toString(port));
    }

    private void connect(JsonObject offer) throws Exception {
        String ip = offer.get("turnRelayIp").getAsString();
        int port = offer.get("turnRelayPort").getAsInt();
        String key = offer.get("ephemCallPub").getAsString();
        if (!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}") || port < 1 || port > 65535) {
            return;
        }
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(peerSigning);
        verifier.update(proof(peer, self, key, ip, port).getBytes(StandardCharsets.UTF_8));
        if (!verifier.verify(Base64.getDecoder().decode(offer.get("signature").getAsString()))) {
            com.strenthphone.StrenthphoneClient.LOGGER.warn("CallMedia signature verification failed for peer {} in call {} (identity key mismatch)", peer, callId);
            return;
        }
        PublicKey remote = CryptoBox.decodeX25519Public(key);
        byte[] shared = CryptoBox.deriveX25519Shared(ephemeral.getPrivate(), remote);
        CallPackets keys = new CallPackets(direction(shared, self, peer), direction(shared, peer, self));
        Arrays.fill(shared, (byte) 0);
        relay.permit(new InetSocketAddress(InetAddress.getByName(ip), port));
        if (closed) {
            return;
        }
        packets = keys;
        if (video) {
            Thread.ofVirtual().name("strenthphone-video-send").start(this::sendVideo);
            Thread.ofVirtual().name("strenthphone-video-receive").start(this::decodeVideo);
        }
        audio.start();
    }

    private byte[] direction(byte[] shared, String from, String to) throws Exception {
        return CryptoBox.hkdfSha256(shared, ("strenthphone-media-v1:" + callId + ":" + from + ":" + to).getBytes(StandardCharsets.UTF_8));
    }

    private void send(byte[] bytes) throws Exception {
        TurnAllocation transport = relay;
        CallPackets keys = packets;
        if (!closed && transport != null && keys != null) {
            transport.send(keys.seal(bytes));
        }
    }

    private void receive(byte[] data) {
        CallPackets keys = packets;
        if (closed || keys == null) {
            return;
        }
        try {
            byte[] clear = keys.open(data);
            if (clear == null) {
                return;
            }
            lastReceived = System.nanoTime();
            status = "";
            ByteBuffer b = ByteBuffer.wrap(clear);
            switch (b.get()) {
                case 0 -> {
                    if (b.hasRemaining() && b.get() == 0) {
                        remoteFrame = null;
                        lastVideo = 0;
                        revision++;
                    }
                    audio.setPeerFullband(b.hasRemaining() && b.get() == 1);
                    boolean muted = b.hasRemaining() && b.get() == 1;
                    if (peerMuted != muted) {
                        peerMuted = muted;
                        revision++;
                    }
                }
                case 1 -> audio.receive(b);
                case 2 -> {
                    if (video) {
                        byte[] jpeg = frames.accept(b);
                        if (jpeg != null) {
                            receivedFrames.poll();
                            receivedFrames.offer(jpeg);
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
                CameraAppState state = StrenthphoneClient.cameraState();
                int version = state.callVersion();
                BufferedImage frame = state.callFrame();
                if (!camera || version == previous || frame == null) {
                    Thread.sleep(25);
                    continue;
                }
                previous = version;
                byte[] jpeg = CallVideo.encode(frame);
                frameId++;
                int sentChunks = 0;
                for (int offset = 0; camera && !closed && offset < jpeg.length; offset += CallVideo.CHUNK) {
                    send(CallVideo.fragment(frameId, jpeg, offset));
                    sentChunks++;
                    if ((sentChunks & 3) == 0 && offset + CallVideo.CHUNK < jpeg.length) {
                        LockSupport.parkNanos(900_000L);
                    }
                }
                long elapsedMs = (System.nanoTime() - loopStart) / 1_000_000L;
                long waitMs = Math.max(8L, 52L - elapsedMs);
                Thread.sleep(waitMs);
            }
        } catch (Exception e) {
            if (!closed) {
                failed.accept("Video send failed");
            }
        }
    }

    private void decodeVideo() {
        while (!closed) {
            try {
                byte[] next = receivedFrames.poll(500, TimeUnit.MILLISECONDS);
                if (next == null) {
                    continue;
                }
                BufferedImage frame = CallVideo.decode(next);
                if (frame != null && !closed) {
                    remoteFrame = frame;
                    lastVideo = System.nanoTime();
                    revision++;
                }
            } catch (IOException ignored) {
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        audio.releaseSpeakerBridge();
        TurnAllocation transport = relay;
        remoteFrame = null;
        Thread.ofVirtual().start(() -> {
            if (transport != null) {
                transport.close();
            }
            audio.close();
        });
    }
}
