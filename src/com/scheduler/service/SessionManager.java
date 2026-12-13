package com.scheduler.service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Maps random login tokens to user ids. ConcurrentHashMap is used because
 * several server threads read and write it at the same time.
 * Sessions are held in memory, so a server restart logs everyone out.
 */
public final class SessionManager {
    private static final Map<String, Integer> SESSIONS = new ConcurrentHashMap<>();

    private SessionManager() {}

    public static String create(int userId) {
        String token = UUID.randomUUID().toString();
        SESSIONS.put(token, userId);
        return token;
    }

    /** Returns the user id for the token, or -1 if the token is unknown. */
    public static int userIdFor(String token) {
        return token == null ? -1 : SESSIONS.getOrDefault(token, -1);
    }
}
