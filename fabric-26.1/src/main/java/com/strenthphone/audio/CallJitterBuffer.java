package com.strenthphone.audio;

import java.util.TreeMap;

final class CallJitterBuffer {
    record Frame(byte[] packet, boolean recoverPrevious) {}

    private static final long FRAME_NS = 20_000_000L;
    private final TreeMap<Integer, byte[]> packets = new TreeMap<>();
    private long lastArrival;
    private long firstArrival;
    private int highest = -1;
    private int next = -1;
    private int missing;
    private int depth;
    private double jitter;

    synchronized void offer(int sequence, byte[] packet, long now) {
        if (sequence < 0) {
            return;
        }
        if (highest >= 0 && now - lastArrival > 12 * FRAME_NS) {
            reset();
        }
        if (sequence < next || packets.putIfAbsent(sequence, packet) != null) {
            return;
        }
        if (packets.size() == 1 && next < 0) {
            firstArrival = now;
        }
        if (sequence > highest) {
            if (highest >= 0) {
                long expected = (long) (sequence - highest) * FRAME_NS;
                long variation = Math.min(6 * FRAME_NS, Math.abs(now - lastArrival - expected));
                jitter += (variation - jitter) / 16;
            }
            highest = sequence;
            lastArrival = now;
        }
        while (packets.size() > 12) {
            packets.pollFirstEntry();
        }
    }

    synchronized Frame poll(long now) {
        int target = Math.clamp(2 + (int) Math.round(3 * jitter / FRAME_NS), 2, 6);
        if (next < 0) {
            if (packets.isEmpty() || now - firstArrival < target * FRAME_NS) {
                return null;
            }
            next = packets.firstKey();
            depth = target;
        } else if (packets.isEmpty() && depth < target) {
            depth++;
            return new Frame(null, false);
        }
        if (!packets.isEmpty() && (long) packets.lastKey() - next > target + 4) {
            next = Math.max(packets.firstKey(), packets.lastKey() - target);
            packets.headMap(next).clear();
        }
        byte[] packet = packets.remove(next++);
        if (packet != null) {
            missing = 0;
            return new Frame(packet, false);
        }
        if (++missing > 3 && packets.isEmpty()) {
            reset();
            return null;
        }
        byte[] following = packets.get(next);
        return new Frame(following, following != null);
    }

    private void reset() {
        packets.clear();
        next = -1;
        highest = -1;
        missing = 0;
    }
}
