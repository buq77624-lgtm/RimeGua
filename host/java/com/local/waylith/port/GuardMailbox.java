package com.local.waylith.port;

import java.util.Arrays;
import java.util.Locale;

/** One short-lived, single-use delivery in the workshop process. No disk persistence. */
final class GuardMailbox {
    static final long TTL = 12000L;
    private byte[] current;
    private String ticket;
    private long expires;

    static String normalize(String raw) {
        String value = raw.trim();
        if (value.length() != 5) return "";
        for (int i = 0; i < 5; i++) {
            char c = value.charAt(i);
            if (!(c >= 'a' && c <= 'z') && !(c >= 'A' && c <= 'Z') && !(c >= '0' && c <= '9')) return "";
        }
        return value.toUpperCase(Locale.ROOT);
    }

    synchronized boolean offer(String id, byte[] value, long now) {
        if (current != null && now >= expires) clear();
        if (current != null || id == null || id.isEmpty() || value == null || value.length < 1 || value.length > 4096)
            return false;
        current = Arrays.copyOf(value, value.length);
        ticket = id;
        expires = now + TTL;
        return true;
    }

    synchronized byte[] take(String id, long now) {
        if (now >= expires) clear();
        if (current == null || !ticket.equals(id)) return null;
        byte[] result = current;
        current = null;
        ticket = null;
        return result;
    }

    synchronized void discard(String id) {
        if (current != null && ticket.equals(id)) clear();
    }

    synchronized void clear() {
        if (current != null) Arrays.fill(current, (byte)0);
        current = null;
        ticket = null;
    }
}
