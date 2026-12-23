package com.supportchat.config;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Theo dõi các phiên WebSocket đang hoạt động của từng người dùng.
 * Một người dùng có thể mở nhiều tab trình duyệt cùng lúc,
 * chỉ chuyển sang ngoại tuyến khi tất cả các phiên đều ngắt kết nối.
 */
@Component
public class OnlineUserTracker {

    private final Map<String, Set<String>> userSessions = new ConcurrentHashMap<>();
    private final Map<String, String> sessionToUser = new ConcurrentHashMap<>();

    public boolean userConnected(String username, String sessionId) {
        sessionToUser.put(sessionId, username);
        Set<String> sessions = userSessions.computeIfAbsent(username, k -> ConcurrentHashMap.newKeySet());
        boolean wasOffline = sessions.isEmpty();
        sessions.add(sessionId);
        return wasOffline;
    }

    public String userDisconnected(String sessionId) {
        String username = sessionToUser.remove(sessionId);
        if (username == null) {
            return null;
        }
        Set<String> sessions = userSessions.get(username);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                userSessions.remove(username);
                return username;
            }
        }
        return null;
    }

    public boolean isOnline(String username) {
        Set<String> sessions = userSessions.get(username);
        return sessions != null && !sessions.isEmpty();
    }

    public int getActiveSessionCount() {
        return sessionToUser.size();
    }

    public int getOnlineUserCount() {
        return userSessions.size();
    }
}
