package com.eventledger.gateway.util;

import java.util.UUID;

public class TraceIdHolder {
    private static final ThreadLocal<String> traceId = new ThreadLocal<>();

    public static String generateTraceId() {
        String id = UUID.randomUUID().toString();
        traceId.set(id);
        return id;
    }

    public static String getTraceId() {
        String id = traceId.get();
        return id != null ? id : "unknown";
    }

    public static void setTraceId(String id) {
        traceId.set(id);
    }

    public static void clear() {
        traceId.remove();
    }
}
