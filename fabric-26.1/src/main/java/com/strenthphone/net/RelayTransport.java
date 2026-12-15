package com.strenthphone.net;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.Socket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class RelayTransport {
    public record HttpResult(int statusCode, byte[] body, Map<String, List<String>> headers) {
        public String bodyText() {
            return new String(body, StandardCharsets.UTF_8);
        }

        public Optional<String> header(String name) {
            if (headers == null || name == null) {
                return Optional.empty();
            }
            for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name) && entry.getValue() != null && !entry.getValue().isEmpty()) {
                    return Optional.ofNullable(entry.getValue().get(0));
                }
            }
            return Optional.empty();
        }
    }

    public interface SocketSession {
        boolean isOpen();
        void sendText(String text) throws IOException;
        void close();
    }

    public interface SocketHandler {
        void onOpen(SocketSession session);
        void onText(SocketSession session, String text);
        void onClosed(SocketSession session, int code, String reason);
        void onFailure(SocketSession session, Throwable error);
    }

    private static final Gson GSON = new Gson();
    private static final SecureRandom RNG = new SecureRandom();
    private static final String WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private final HttpClient directClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(12))
            .build();
    private final HttpClient noProxyDohClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .proxy(ProxySelector.of(null))
            .build();

    private volatile String pinnedHost = null;
    private volatile String pinnedIp = null;
    private volatile long pinnedExpiresAt = 0L;

    public boolean isPinnedMode(String url) {
        String host = hostOf(url);
        return pinnedIp != null && host != null && host.equalsIgnoreCase(pinnedHost) && System.currentTimeMillis() < pinnedExpiresAt;
    }

    public String activePinnedIp() {
        return pinnedIp;
    }

    public HttpResult send(String method, String url, Map<String, String> headers, byte[] body, int timeoutMs) throws IOException {
        URI uri = URI.create(url);
        String host = uri.getHost();
        if (host != null && isPinnedMode(url)) {
            try {
                return sendPinned(method, uri, host, pinnedIp, headers, body, timeoutMs);
            } catch (IOException pinnedErr) {
                pinnedIp = null;
                pinnedExpiresAt = 0L;
                throw pinnedErr;
            }
        }
        try {
            return sendViaClient(directClient, method, uri, headers, body, timeoutMs);
        } catch (IOException primaryError) {
            if (host == null || !shouldRetryWithDoh(primaryError)) {
                throw primaryError;
            }
            List<String> candidates = resolveAllViaDoh(host);
            IOException lastErr = primaryError;
            for (String ip : candidates) {
                try {
                    HttpResult result = sendPinned(method, uri, host, ip, headers, body, timeoutMs);
                    pinnedHost = host;
                    pinnedIp = ip;
                    pinnedExpiresAt = System.currentTimeMillis() + 300_000L;
                    return result;
                } catch (IOException e) {
                    lastErr = e;
                }
            }
            throw lastErr;
        }
    }

    public void connectWebSocket(String url, SocketHandler handler) {
        URI uri = URI.create(url);
        String host = uri.getHost();
        if (host != null && isPinnedMode(url)) {
            connectPinnedWebSocket(uri, host, List.of(pinnedIp), handler);
            return;
        }
        directClient.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .buildAsync(uri, new StandardWsAdapter(handler))
                .whenComplete((ws, err) -> {
                    if (err != null || ws == null) {
                        Throwable cause = err != null && err.getCause() != null ? err.getCause() : err;
                        if (host != null && cause != null && shouldRetryWithDoh(cause)) {
                            List<String> candidates = resolveAllViaDoh(host);
                            if (!candidates.isEmpty()) {
                                connectPinnedWebSocket(uri, host, candidates, handler);
                                return;
                            }
                        }
                        handler.onFailure(null, cause != null ? cause : new IOException("WebSocket connect failed"));
                    }
                });
    }

    private static String hostOf(String url) {
        try {
            return URI.create(url).getHost();
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean shouldRetryWithDoh(Throwable t) {
        for (Throwable cur = t; cur != null; cur = cur.getCause()) {
            String msg = cur.getMessage() == null ? "" : cur.getMessage().toLowerCase(Locale.ENGLISH);
            if (cur instanceof javax.net.ssl.SSLException
                    || cur instanceof java.net.UnknownHostException
                    || cur instanceof java.net.ConnectException
                    || cur instanceof java.nio.channels.UnresolvedAddressException
                    || msg.contains("plaintext")
                    || msg.contains("unrecognized ssl")) {
                return true;
            }
        }
        return false;
    }

    private static HttpResult sendViaClient(HttpClient client, String method, URI uri, Map<String, String> headers, byte[] body, int timeoutMs) throws IOException {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(Duration.ofMillis(timeoutMs));
            if (headers != null) {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    b.header(entry.getKey(), entry.getValue());
                }
            }
            HttpRequest.BodyPublisher pub = body != null
                    ? HttpRequest.BodyPublishers.ofByteArray(body)
                    : HttpRequest.BodyPublishers.noBody();
            b.method(method, pub);
            HttpResponse<byte[]> resp = client.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
            HttpHeaders hh = resp.headers();
            return new HttpResult(resp.statusCode(), resp.body(), hh.map());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        }
    }

    public List<String> resolveAllViaDoh(String host) {
        Set<String> ips = new LinkedHashSet<>();
        String encoded = URLEncoder.encode(host, StandardCharsets.UTF_8);
        String[] endpoints = new String[] {
                "https://1.1.1.1/dns-query?name=" + encoded + "&type=A",
                "https://8.8.8.8/resolve?name=" + encoded + "&type=A"
        };
        for (String endpoint : endpoints) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint))
                        .timeout(Duration.ofSeconds(5))
                        .header("Accept", "application/dns-json")
                        .GET()
                        .build();
                HttpResponse<String> resp = noProxyDohClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (resp.statusCode() != 200) {
                    continue;
                }
                JsonObject obj = GSON.fromJson(resp.body(), JsonObject.class);
                if (obj == null || !obj.has("Answer") || !obj.get("Answer").isJsonArray()) {
                    continue;
                }
                for (JsonElement el : obj.getAsJsonArray("Answer")) {
                    JsonObject ans = el.getAsJsonObject();
                    if (ans.has("type") && ans.get("type").getAsInt() == 1 && ans.has("data")) {
                        String ip = ans.get("data").getAsString().trim();
                        if (ip.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) {
                            ips.add(ip);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        List<String> result = new ArrayList<>(ips);
        result.sort((a, b) -> Boolean.compare(a.startsWith("188.114."), b.startsWith("188.114.")));
        return result;
    }

    private static HttpResult sendPinned(String method, URI uri, String sniHost, String ip, Map<String, String> headers, byte[] body, int timeoutMs) throws IOException {
        int port = uri.getPort() > 0 ? uri.getPort() : 443;
        try (SSLSocket ssl = openPinnedTlsSocket(sniHost, ip, port, 3_500, timeoutMs)) {
            String path = (uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath())
                    + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
            StringBuilder req = new StringBuilder(256);
            req.append(method).append(' ').append(path).append(" HTTP/1.1\r\n");
            req.append("Host: ").append(sniHost).append("\r\n");
            req.append("Connection: close\r\n");
            boolean hasUserAgent = false;
            if (headers != null) {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    String k = entry.getKey();
                    if (k.equalsIgnoreCase("Host") || k.equalsIgnoreCase("Connection") || k.equalsIgnoreCase("Content-Length")) {
                        continue;
                    }
                    if (k.equalsIgnoreCase("User-Agent")) {
                        hasUserAgent = true;
                    }
                    req.append(k).append(": ").append(entry.getValue()).append("\r\n");
                }
            }
            if (!hasUserAgent) {
                req.append("User-Agent: Strenthphone/0.1\r\n");
            }
            if (body != null) {
                req.append("Content-Length: ").append(body.length).append("\r\n");
            }
            req.append("\r\n");

            OutputStream out = ssl.getOutputStream();
            out.write(req.toString().getBytes(StandardCharsets.US_ASCII));
            if (body != null && body.length > 0) {
                out.write(body);
            }
            out.flush();

            BufferedInputStream in = new BufferedInputStream(ssl.getInputStream());
            String statusLine = readHttpLine(in);
            if (statusLine == null || !statusLine.startsWith("HTTP/")) {
                throw new IOException("Invalid HTTP response: " + statusLine);
            }
            int statusCode = parseStatusCode(statusLine);
            Map<String, List<String>> respHeaders = new LinkedHashMap<>();
            long contentLength = -1L;
            boolean chunked = false;
            String line;
            while ((line = readHttpLine(in)) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    String k = line.substring(0, colon).trim();
                    String v = line.substring(colon + 1).trim();
                    respHeaders.computeIfAbsent(k, unused -> new ArrayList<>(1)).add(v);
                    if (k.equalsIgnoreCase("Content-Length")) {
                        try {
                            contentLength = Long.parseLong(v);
                        } catch (NumberFormatException ignored) {
                        }
                    } else if (k.equalsIgnoreCase("Transfer-Encoding") && v.toLowerCase(Locale.ENGLISH).contains("chunked")) {
                        chunked = true;
                    }
                }
            }

            byte[] respBody;
            if (chunked) {
                respBody = readChunkedBody(in);
            } else if (contentLength >= 0) {
                respBody = readFixedBody(in, (int) Math.min(contentLength, 16_777_216L));
            } else {
                respBody = in.readAllBytes();
            }
            return new HttpResult(statusCode, respBody, respHeaders);
        }
    }

    private static int parseStatusCode(String statusLine) throws IOException {
        String[] parts = statusLine.split(" ", 3);
        if (parts.length < 2) {
            throw new IOException("Malformed status line: " + statusLine);
        }
        try {
            return Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException e) {
            throw new IOException("Invalid status code: " + statusLine, e);
        }
    }

    private static byte[] readFixedBody(InputStream in, int length) throws IOException {
        byte[] buf = new byte[length];
        int off = 0;
        while (off < length) {
            int n = in.read(buf, off, length - off);
            if (n < 0) {
                break;
            }
            off += n;
        }
        return off == length ? buf : java.util.Arrays.copyOf(buf, off);
    }

    private static byte[] readChunkedBody(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (true) {
            String sizeLine = readHttpLine(in);
            if (sizeLine == null) {
                break;
            }
            int semi = sizeLine.indexOf(';');
            String hex = (semi >= 0 ? sizeLine.substring(0, semi) : sizeLine).trim();
            if (hex.isEmpty()) {
                continue;
            }
            int chunkLen = Integer.parseInt(hex, 16);
            if (chunkLen == 0) {
                while (true) {
                    String trailer = readHttpLine(in);
                    if (trailer == null || trailer.isEmpty()) {
                        break;
                    }
                }
                break;
            }
            byte[] chunk = readFixedBody(in, chunkLen);
            out.write(chunk);
            readHttpLine(in);
        }
        return out.toByteArray();
    }

    private static SSLSocket openPinnedTlsSocket(String sniHost, String ip, int port, int connectTimeoutMs, int soTimeoutMs) throws IOException {
        Socket raw = new Socket();
        try {
            raw.connect(new InetSocketAddress(InetAddress.getByName(ip), port), connectTimeoutMs);
            raw.setSoTimeout(soTimeoutMs);
            SSLSocketFactory base = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket ssl = (SSLSocket) base.createSocket(raw, sniHost, port, true);
            SSLParameters params = ssl.getSSLParameters();
            params.setServerNames(List.of(new SNIHostName(sniHost)));
            params.setEndpointIdentificationAlgorithm("HTTPS");
            ssl.setSSLParameters(params);
            ssl.startHandshake();
            return ssl;
        } catch (IOException e) {
            try {
                raw.close();
            } catch (IOException ignored) {
            }
            throw e;
        }
    }

    private void connectPinnedWebSocket(URI uri, String host, List<String> candidateIps, SocketHandler handler) {
        Thread.ofVirtual().name("strenthphone-ws-pinned").start(() -> {
            IOException lastErr = null;
            int port = uri.getPort() > 0 ? uri.getPort() : 443;
            for (String ip : candidateIps) {
                PinnedWsSession session = null;
                try {
                    SSLSocket ssl = openPinnedTlsSocket(host, ip, port, 3_500, 15_000);
                    String path = (uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath())
                            + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
                    byte[] keyBytes = new byte[16];
                    RNG.nextBytes(keyBytes);
                    String wsKey = Base64.getEncoder().encodeToString(keyBytes);
                    String req = "GET " + path + " HTTP/1.1\r\n"
                            + "Host: " + host + "\r\n"
                            + "Upgrade: websocket\r\n"
                            + "Connection: Upgrade\r\n"
                            + "Sec-WebSocket-Key: " + wsKey + "\r\n"
                            + "Sec-WebSocket-Version: 13\r\n\r\n";
                    OutputStream out = ssl.getOutputStream();
                    out.write(req.getBytes(StandardCharsets.US_ASCII));
                    out.flush();

                    BufferedInputStream bis = new BufferedInputStream(ssl.getInputStream());
                    String statusLine = readHttpLine(bis);
                    if (statusLine == null || !statusLine.contains("101")) {
                        ssl.close();
                        lastErr = new IOException("WebSocket handshake rejected: " + statusLine);
                        continue;
                    }
                    String acceptHeader = null;
                    String line;
                    while ((line = readHttpLine(bis)) != null && !line.isEmpty()) {
                        int colon = line.indexOf(':');
                        if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase("Sec-WebSocket-Accept")) {
                            acceptHeader = line.substring(colon + 1).trim();
                        }
                    }
                    String expected = Base64.getEncoder().encodeToString(
                            MessageDigest.getInstance("SHA-1").digest((wsKey + WS_GUID).getBytes(StandardCharsets.US_ASCII)));
                    if (!expected.equals(acceptHeader)) {
                        ssl.close();
                        lastErr = new IOException("Invalid Sec-WebSocket-Accept");
                        continue;
                    }

                    pinnedHost = host;
                    pinnedIp = ip;
                    pinnedExpiresAt = System.currentTimeMillis() + 300_000L;
                    ssl.setSoTimeout(0);
                    session = new PinnedWsSession(ssl, out);
                    handler.onOpen(session);
                    session.readLoop(new DataInputStream(bis), handler);
                    return;
                } catch (Exception e) {
                    if (session != null) {
                        session.close();
                    }
                    lastErr = e instanceof IOException io ? io : new IOException(e);
                }
            }
            handler.onFailure(null, lastErr != null ? lastErr : new IOException("WebSocket connect failed"));
        });
    }

    private static String readHttpLine(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream(128);
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                byte[] arr = buf.toByteArray();
                int len = arr.length;
                if (len > 0 && arr[len - 1] == '\r') {
                    len--;
                }
                return new String(arr, 0, len, StandardCharsets.US_ASCII);
            }
            buf.write(b);
            if (buf.size() > 8192) {
                throw new IOException("Oversized HTTP header line");
            }
        }
        return buf.size() == 0 ? null : buf.toString(StandardCharsets.US_ASCII);
    }

    private static final class PinnedWsSession implements SocketSession {
        private final SSLSocket socket;
        private final OutputStream out;
        private final Object writeLock = new Object();
        private volatile boolean open = true;

        PinnedWsSession(SSLSocket socket, OutputStream out) {
            this.socket = socket;
            this.out = out;
        }

        @Override
        public boolean isOpen() {
            return open && !socket.isClosed();
        }

        @Override
        public void sendText(String text) throws IOException {
            sendFrame(0x1, text.getBytes(StandardCharsets.UTF_8));
        }

        void sendPong(byte[] payload) throws IOException {
            sendFrame(0xA, payload);
        }

        private void sendFrame(int opcode, byte[] payload) throws IOException {
            if (!isOpen()) {
                throw new IOException("WebSocket closed");
            }
            byte[] mask = new byte[4];
            RNG.nextBytes(mask);
            int len = payload.length;
            ByteArrayOutputStream frame = new ByteArrayOutputStream(len + 14);
            frame.write(0x80 | (opcode & 0x0F));
            if (len < 126) {
                frame.write(0x80 | len);
            } else if (len <= 65535) {
                frame.write(0x80 | 126);
                frame.write((len >>> 8) & 0xFF);
                frame.write(len & 0xFF);
            } else {
                frame.write(0x80 | 127);
                for (int i = 7; i >= 0; i--) {
                    frame.write(i < 4 ? (len >>> (i * 8)) & 0xFF : 0);
                }
            }
            frame.write(mask);
            for (int i = 0; i < len; i++) {
                frame.write(payload[i] ^ mask[i & 3]);
            }
            synchronized (writeLock) {
                out.write(frame.toByteArray());
                out.flush();
            }
        }

        void readLoop(DataInputStream in, SocketHandler handler) {
            ByteArrayOutputStream msgBuf = new ByteArrayOutputStream();
            int currentOpcode = -1;
            try {
                while (open) {
                    int b0;
                    try {
                        b0 = in.readUnsignedByte();
                    } catch (EOFException eof) {
                        handler.onClosed(this, 1000, "EOF");
                        close();
                        return;
                    }
                    int b1 = in.readUnsignedByte();
                    boolean fin = (b0 & 0x80) != 0;
                    int opcode = b0 & 0x0F;
                    boolean masked = (b1 & 0x80) != 0;
                    long len = b1 & 0x7F;
                    if (len == 126) {
                        len = in.readUnsignedShort();
                    } else if (len == 127) {
                        len = in.readLong();
                    }
                    if (len < 0 || len > 8_388_608L) {
                        throw new IOException("Oversized WebSocket frame");
                    }
                    byte[] mask = null;
                    if (masked) {
                        mask = new byte[4];
                        in.readFully(mask);
                    }
                    byte[] data = new byte[(int) len];
                    in.readFully(data);
                    if (mask != null) {
                        for (int i = 0; i < data.length; i++) {
                            data[i] ^= mask[i & 3];
                        }
                    }

                    if (opcode == 0x8) {
                        int closeCode = data.length >= 2 ? ((data[0] & 0xFF) << 8) | (data[1] & 0xFF) : 1000;
                        String reason = data.length > 2 ? new String(data, 2, data.length - 2, StandardCharsets.UTF_8) : "";
                        close();
                        handler.onClosed(this, closeCode, reason);
                        return;
                    }
                    if (opcode == 0x9) {
                        try {
                            sendPong(data);
                        } catch (IOException ignored) {
                        }
                        continue;
                    }
                    if (opcode == 0xA) {
                        continue;
                    }
                    if (opcode != 0x0) {
                        msgBuf.reset();
                        currentOpcode = opcode;
                    }
                    msgBuf.write(data);
                    if (fin && currentOpcode == 0x1) {
                        String text = msgBuf.toString(StandardCharsets.UTF_8);
                        msgBuf.reset();
                        currentOpcode = -1;
                        handler.onText(this, text);
                    }
                }
            } catch (IOException e) {
                if (open) {
                    close();
                    handler.onFailure(this, e);
                }
            }
        }

        @Override
        public void close() {
            open = false;
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static final class StandardWsAdapter implements java.net.http.WebSocket.Listener {
        private final SocketHandler handler;
        private final StringBuilder buffer = new StringBuilder();
        private volatile SocketSession wrapper;

        StandardWsAdapter(SocketHandler handler) {
            this.handler = handler;
        }

        @Override
        public void onOpen(java.net.http.WebSocket webSocket) {
            this.wrapper = new SocketSession() {
                @Override
                public boolean isOpen() {
                    return !webSocket.isOutputClosed() && !webSocket.isInputClosed();
                }

                @Override
                public void sendText(String text) throws IOException {
                    try {
                        webSocket.sendText(text, true).get(5, java.util.concurrent.TimeUnit.SECONDS);
                    } catch (Exception e) {
                        throw new IOException(e);
                    }
                }

                @Override
                public void close() {
                    webSocket.abort();
                }
            };
            handler.onOpen(wrapper);
            webSocket.request(1);
        }

        @Override
        public CompletableFuture<?> onText(java.net.http.WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String msg = buffer.toString();
                buffer.setLength(0);
                handler.onText(wrapper, msg);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletableFuture<?> onClose(java.net.http.WebSocket webSocket, int statusCode, String reason) {
            handler.onClosed(wrapper, statusCode, reason);
            return null;
        }

        @Override
        public void onError(java.net.http.WebSocket webSocket, Throwable error) {
            handler.onFailure(wrapper, error);
        }
    }
}
