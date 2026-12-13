package com.scheduleopt.web;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory HTTP session store keyed by secure random session tokens.
 */
public class SessionManager {
    private static final long SESSION_TTL_SECONDS = 86400L; // 24 hours
    private final SecureRandom random = new SecureRandom();
    private final Map<String, SessionEntry> sessions = new ConcurrentHashMap<>();

    public String createSession(int userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new SessionEntry(userId, Instant.now().plusSeconds(SESSION_TTL_SECONDS)));
        return token;
    }

    public Integer getUserId(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        SessionEntry entry = sessions.get(token);
        if (entry == null) {
            return null;
        }
        if (Instant.now().isAfter(entry.expiresAt)) {
            sessions.remove(token);
            return null;
        }
        return entry.userId;
    }

    public void invalidate(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    private static final class SessionEntry {
        final int userId;
        final Instant expiresAt;

        SessionEntry(int userId, Instant expiresAt) {
            this.userId = userId;
            this.expiresAt = expiresAt;
        }
    }
}
