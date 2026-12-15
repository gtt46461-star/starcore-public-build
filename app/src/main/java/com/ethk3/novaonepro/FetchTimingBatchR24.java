package com.ethk3.novaonepro;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Transient timing projections belonging to a single service poll, on its own
 * thread. The HTTP ledger, payload validator and issue timeline remain synchronous.
 * A later stage replaces only the snapshot of the same original request.
 */
final class FetchTimingBatchR24 implements AutoCloseable {
    private static final class Request {
        final String hash;
        Object writer;
        Runnable submit;
        Request(String hash) { this.hash = hash; }
    }
    private final Map<String, Request> requests = new LinkedHashMap<>();
    private boolean closed;

    void register(String id, String payload) {
        if (!closed && requests.size() < 16 && id != null && !id.isEmpty()
                && payload != null && !payload.isEmpty())
            requests.putIfAbsent(id, new Request(payload));
    }

    // Out-of-scope, secondary-owner and overflow observations keep the ordinary
    // submission path. They must never overwrite a pending original.
    boolean defer(String id, String payload, Object writer, Runnable submit) {
        Request request = requests.get(id);
        if (closed || request == null || writer == null || submit == null
                || !request.hash.equals(payload) || (request.writer != null && request.writer != writer))
            return false;
        request.writer = writer;
        request.submit = submit;
        return true;
    }

    // Called only after the independent ledger read proves a different body
    // was committed. An admission timeout or an unknown outcome is insufficient.
    void rejectOriginal(String id, String payload) {
        Request request = requests.get(id);
        if (request != null && request.hash.equals(payload)) requests.remove(id);
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        try {
            for (Request request : requests.values()) {
                if (request.submit != null) request.submit.run();
            }
        } finally {
            requests.clear();
        }
    }
}
