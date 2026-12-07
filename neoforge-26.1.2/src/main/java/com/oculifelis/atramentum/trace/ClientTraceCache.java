package com.oculifelis.atramentum.trace;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the client knows about nearby traces, per chunk. Plain data only (no client classes), so the payload handlers
 * can point here on either side. Fading is worked out on read from the synced tables, like on the server.
 */
public final class ClientTraceCache {
    private static final Map<Long, TraceStore> CHUNKS = new ConcurrentHashMap<>();

    private ClientTraceCache() {}

    public static void accept(long chunk, List<TraceStore.PointData> points) {
        if (points.isEmpty()) CHUNKS.remove(chunk);
        else CHUNKS.put(chunk, TraceStore.fromData(points));
    }

    /** Forgets a chunk the client unloaded; the server sends it again when it comes back into view. */
    public static void remove(long chunk) {
        CHUNKS.remove(chunk);
    }

    public static void clear() {
        CHUNKS.clear();
    }

    public static TraceStore get(long chunk) {
        return CHUNKS.get(chunk);
    }

    public static Map<Long, TraceStore> all() {
        return CHUNKS;
    }
}
