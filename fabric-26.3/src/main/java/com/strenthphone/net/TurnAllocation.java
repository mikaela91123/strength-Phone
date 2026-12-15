package com.strenthphone.net;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class TurnAllocation implements AutoCloseable {
    private static final int MAGIC_COOKIE = 0x2112A442;
    private static final int HEADER_BYTES = 20;
    private static final int ALLOCATE = 0x0003;
    private static final int REFRESH = 0x0004;
    private static final int CREATE_PERMISSION = 0x0008;
    private static final int SEND_INDICATION = 0x0016;
    private static final int DATA_INDICATION = 0x0017;
    private static final int SUCCESS_RESPONSE = 0x0100;
    private static final int USERNAME = 0x0006;
    private static final int MESSAGE_INTEGRITY = 0x0008;
    private static final int ERROR_CODE = 0x0009;
    private static final int LIFETIME = 0x000D;
    private static final int XOR_PEER_ADDRESS = 0x0012;
    private static final int DATA = 0x0013;
    private static final int REALM = 0x0014;
    private static final int NONCE = 0x0015;
    private static final int XOR_RELAYED_ADDRESS = 0x0016;
    private static final int REQUESTED_TRANSPORT = 0x0019;
    private static final int UDP_PROTOCOL = 17;
    private static final int INTEGRITY_ATTR_BYTES = 24;
    private static final SecureRandom RNG = new SecureRandom();
    private final String username;
    private final String password;
    private final DatagramSocket udp;
    private final SSLSocket tls;
    private final DataInputStream input;
    private final OutputStream output;
    private final Map<String, CompletableFuture<byte[]>> replies = new ConcurrentHashMap<>();
    private final Consumer<byte[]> receiver;
    private final BiConsumer<InetSocketAddress, byte[]> peerReceiver;
    private volatile InetSocketAddress peer;
    private final Set<InetSocketAddress> peers = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closing = new AtomicBoolean();
    private volatile boolean allocated;
    private String realm;
    private byte[] nonce;
    private byte[] authKey;

    public TurnAllocation(String host, int port, boolean secure, String user, String pass, Consumer<byte[]> receiver) throws IOException {
        this(host, port, secure, user, pass, receiver, null);
    }

    public TurnAllocation(String host, int port, boolean secure, String user, String pass, BiConsumer<InetSocketAddress, byte[]> peerReceiver) throws IOException {
        this(host, port, secure, user, pass, null, peerReceiver);
    }

    private TurnAllocation(
            String host,
            int port,
            boolean secure,
            String user,
            String pass,
            Consumer<byte[]> receiver,
            BiConsumer<InetSocketAddress, byte[]> peerReceiver
    ) throws IOException {
        username = user;
        password = pass;
        this.receiver = receiver;
        this.peerReceiver = peerReceiver;
        if (secure) {
            udp = null;
            tls = (SSLSocket) SSLSocketFactory.getDefault().createSocket();
            try {
                tls.connect(new InetSocketAddress(host, port), 4000);
                tls.setTcpNoDelay(true);
                SSLParameters parameters = tls.getSSLParameters();
                parameters.setEndpointIdentificationAlgorithm("HTTPS");
                tls.setSSLParameters(parameters);
                tls.setSoTimeout(5000);
                tls.startHandshake();
                tls.setSoTimeout(0);
                input = new DataInputStream(tls.getInputStream());
                output = tls.getOutputStream();
            } catch (IOException e) {
                tls.close();
                throw e;
            }
        } else {
            tls = null;
            input = null;
            output = null;
            udp = new DatagramSocket();
            try {
                try {
                    udp.setReceiveBufferSize(1024 * 1024);
                    udp.setSendBufferSize(1024 * 1024);
                } catch (Exception ignored) {
                }
                udp.connect(new InetSocketAddress(host, port));
            } catch (Exception e) {
                udp.close();
                throw e;
            }
        }
        Thread.ofPlatform().daemon(true).priority(Thread.NORM_PRIORITY + 2).name("strenthphone-turn").start(this::read);
    }

    public InetSocketAddress allocate() throws Exception {
        byte[] transport = attribute(REQUESTED_TRANSPORT, new byte[]{UDP_PROTOCOL, 0, 0, 0});
        byte[] challenge = exchange(ALLOCATE, transport);
        if (error(challenge) != 401) {
            throw new IOException("TURN authentication challenge missing");
        }
        realm = new String(value(challenge, REALM), StandardCharsets.UTF_8);
        nonce = value(challenge, NONCE);
        authKey = MessageDigest.getInstance("MD5").digest((username + ":" + realm + ":" + password).getBytes(StandardCharsets.UTF_8));
        byte[] response = request(ALLOCATE, transport);
        InetSocketAddress address = address(value(response, XOR_RELAYED_ADDRESS));
        allocated = true;
        return address;
    }

    public synchronized void permit(InetSocketAddress address) throws Exception {
        request(CREATE_PERMISSION, attribute(XOR_PEER_ADDRESS, encodedAddress(address)));
        peer = address;
    }

    public synchronized void permitPeer(InetSocketAddress address) throws Exception {
        if (address == null) {
            return;
        }
        request(CREATE_PERMISSION, attribute(XOR_PEER_ADDRESS, encodedAddress(address)));
        peers.add(address);
    }

    public void removePeer(InetSocketAddress address) {
        if (address != null) {
            peers.remove(address);
        }
    }

    public synchronized void refresh() throws Exception {
        request(REFRESH, new byte[0]);
        if (peer != null) {
            permit(peer);
        }
        for (InetSocketAddress addr : peers) {
            try {
                request(CREATE_PERMISSION, attribute(XOR_PEER_ADDRESS, encodedAddress(addr)));
            } catch (Exception ignored) {
            }
        }
    }

    public void send(byte[] payload) throws IOException {
        InetSocketAddress target = peer;
        if (target == null) {
            return;
        }
        sendTo(target, payload);
    }

    public void sendTo(InetSocketAddress target, byte[] payload) throws IOException {
        if (target == null || payload == null) {
            return;
        }
        byte[] id = transactionId();
        byte[] attrs = join(attribute(XOR_PEER_ADDRESS, encodedAddress(target)), attribute(DATA, payload));
        write(packet(SEND_INDICATION, id, attrs, 0));
    }

    private byte[] request(int method, byte[] attrs) throws Exception {
        byte[] response = exchange(method, attrs);
        if (error(response) == 438) {
            nonce = value(response, NONCE);
            response = exchange(method, attrs);
        }
        if (ByteBuffer.wrap(response).getShort() != (method | SUCCESS_RESPONSE)) {
            throw new IOException("TURN request failed (" + error(response) + ")");
        }
        return response;
    }

    private byte[] exchange(int type, byte[] attrs) throws Exception {
        byte[] id = transactionId();
        byte[] data = requestBytes(type, id, attrs);
        CompletableFuture<byte[]> reply = new CompletableFuture<>();
        String key = HexFormat.of().formatHex(id);
        replies.put(key, reply);
        try {
            for (int attempt = 0; attempt < (udp == null ? 1 : 4); attempt++) {
                write(data);
                try {
                    byte[] response = reply.get(udp == null ? 5000 : 400L << attempt, TimeUnit.MILLISECONDS);
                    if (authKey != null && !validMac(response)) {
                        throw new IOException("Invalid TURN response signature");
                    }
                    return response;
                } catch (TimeoutException ignored) {
                }
            }
            throw new SocketTimeoutException("TURN allocation timed out");
        } finally {
            replies.remove(key);
        }
    }

    private byte[] requestBytes(int type, byte[] id, byte[] attrs) throws Exception {
        if (authKey == null) {
            return packet(type, id, attrs, 0);
        }
        byte[] fields = join(attrs, attribute(USERNAME, username.getBytes(StandardCharsets.UTF_8)),
                attribute(REALM, realm.getBytes(StandardCharsets.UTF_8)), attribute(NONCE, nonce));
        byte[] prefix = packet(type, id, fields, INTEGRITY_ATTR_BYTES);
        return join(prefix, attribute(MESSAGE_INTEGRITY, mac(prefix)));
    }

    private boolean validMac(byte[] packet) throws Exception {
        int start = offset(packet, MESSAGE_INTEGRITY);
        if (start < 0) {
            return false;
        }
        byte[] prefix = Arrays.copyOf(packet, start);
        ByteBuffer.wrap(prefix).putShort(2, (short) (start + INTEGRITY_ATTR_BYTES - HEADER_BYTES));
        return MessageDigest.isEqual(mac(prefix), value(packet, MESSAGE_INTEGRITY));
    }

    private byte[] mac(byte[] prefix) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(authKey, "HmacSHA1"));
        return mac.doFinal(prefix);
    }

    private synchronized void writeStream(byte[] bytes) throws IOException {
        output.write(bytes);
        output.flush();
    }

    private void write(byte[] bytes) throws IOException {
        if (udp != null) {
            udp.send(new DatagramPacket(bytes, bytes.length));
        } else {
            writeStream(bytes);
        }
    }

    private void read() {
        byte[] buffer = new byte[65535];
        try {
            while (true) {
                byte[] bytes;
                if (udp != null) {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    udp.receive(packet);
                    bytes = Arrays.copyOf(buffer, packet.getLength());
                } else {
                    input.readFully(buffer, 0, HEADER_BYTES);
                    int length = Short.toUnsignedInt(ByteBuffer.wrap(buffer).getShort(2));
                    if (length > buffer.length - HEADER_BYTES) {
                        throw new IOException("Oversized TURN message");
                    }
                    input.readFully(buffer, HEADER_BYTES, length);
                    bytes = Arrays.copyOf(buffer, HEADER_BYTES + length);
                }
                if (bytes.length < HEADER_BYTES || ByteBuffer.wrap(bytes).getInt(4) != MAGIC_COOKIE) {
                    continue;
                }
                if (ByteBuffer.wrap(bytes).getShort() == DATA_INDICATION) {
                    try {
                        InetSocketAddress source = address(value(bytes, XOR_PEER_ADDRESS));
                        if (peerReceiver != null) {
                            if (peers.contains(source)) {
                                peerReceiver.accept(source, value(bytes, DATA));
                            }
                        } else if (receiver != null && source.equals(peer)) {
                            receiver.accept(value(bytes, DATA));
                        }
                    } catch (IOException | RuntimeException ignored) {
                    }
                } else {
                    CompletableFuture<byte[]> reply = replies.get(HexFormat.of().formatHex(bytes, 8, HEADER_BYTES));
                    if (reply != null) {
                        reply.complete(bytes);
                    }
                }
            }
        } catch (IOException e) {
            replies.values().forEach(f -> f.completeExceptionally(e));
        }
    }

    private static int error(byte[] packet) throws IOException {
        if ((packet[0] & 1) == 0 || (packet[1] & 0x10) == 0) {
            return 0;
        }
        byte[] code = value(packet, ERROR_CODE);
        return code.length < 4 ? -1 : (code[2] & 7) * 100 + (code[3] & 255);
    }

    private static InetSocketAddress address(byte[] bytes) throws IOException {
        if (bytes.length != 8 || bytes[1] != 1) {
            throw new IOException("IPv4 relay required");
        }
        ByteBuffer b = ByteBuffer.wrap(bytes);
        int port = Short.toUnsignedInt(b.getShort(2)) ^ (MAGIC_COOKIE >>> 16);
        byte[] ip = ByteBuffer.allocate(4).putInt(b.getInt(4) ^ MAGIC_COOKIE).array();
        return new InetSocketAddress(InetAddress.getByAddress(ip), port);
    }

    private static byte[] encodedAddress(InetSocketAddress peer) {
        return ByteBuffer.allocate(8).putShort((short) 1).putShort((short) (peer.getPort() ^ (MAGIC_COOKIE >>> 16)))
                .putInt(ByteBuffer.wrap(peer.getAddress().getAddress()).getInt() ^ MAGIC_COOKIE).array();
    }

    private static int offset(byte[] bytes, int type) {
        ByteBuffer b = ByteBuffer.wrap(bytes);
        for (int i = HEADER_BYTES; i + 4 <= bytes.length;) {
            int len = Short.toUnsignedInt(b.getShort(i + 2));
            if (i + 4 + len > bytes.length) {
                break;
            }
            if (Short.toUnsignedInt(b.getShort(i)) == type) {
                return i;
            }
            i += 4 + ((len + 3) & ~3);
        }
        return -1;
    }

    private static byte[] value(byte[] bytes, int type) throws IOException {
        int start = offset(bytes, type);
        if (start < 0) {
            throw new IOException("Missing TURN attribute");
        }
        int len = Short.toUnsignedInt(ByteBuffer.wrap(bytes).getShort(start + 2));
        return Arrays.copyOfRange(bytes, start + 4, start + 4 + len);
    }

    private static byte[] attribute(int type, byte[] bytes) {
        return ByteBuffer.allocate(4 + ((bytes.length + 3) & ~3)).putShort((short) type).putShort((short) bytes.length).put(bytes).array();
    }

    private static byte[] transactionId() {
        byte[] id = new byte[12];
        RNG.nextBytes(id);
        return id;
    }

    private static byte[] packet(int type, byte[] id, byte[] attrs, int extra) {
        return ByteBuffer.allocate(HEADER_BYTES + attrs.length).putShort((short) type).putShort((short) (attrs.length + extra))
                .putInt(MAGIC_COOKIE).put(id).put(attrs).array();
    }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    @Override
    public void close() {
        if (!closing.compareAndSet(false, true)) {
            return;
        }
        if (udp != null && allocated) {
            try {
                write(requestBytes(REFRESH, transactionId(), attribute(LIFETIME, new byte[4])));
            } catch (Exception ignored) {
            }
        }
        if (udp != null) {
            udp.close();
        }
        if (tls != null) {
            try {
                tls.close();
            } catch (IOException ignored) {
            }
        }
    }
}
