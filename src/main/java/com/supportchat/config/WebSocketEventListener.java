package com.supportchat.config;

import com.supportchat.dto.PresenceEventDTO;
import com.supportchat.model.User;
import com.supportchat.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.LocalDateTime;

@Component
public class WebSocketEventListener {

    private static final Logger log = LoggerFactory.getLogger(WebSocketEventListener.class);

    private final OnlineUserTracker onlineUserTracker;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketEventListener(OnlineUserTracker onlineUserTracker,
                                  UserRepository userRepository,
                                  SimpMessagingTemplate messagingTemplate) {
        this.onlineUserTracker = onlineUserTracker;
        this.userRepository = userRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal principal = accessor.getUser();
        String sessionId = accessor.getSessionId();
        if (principal == null || sessionId == null) {
            return;
        }
        String username = principal.getName();
        onlineUserTracker.userConnected(username, sessionId);
        updateUserOnlineStatus(username, true);
        log.info("WebSocket connected: user={}, sessionId={}", username, sessionId);
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        if (sessionId == null) {
            return;
        }
        String wentOfflineUsername = onlineUserTracker.userDisconnected(sessionId);
        if (wentOfflineUsername != null) {
            updateUserOnlineStatus(wentOfflineUsername, false);
            log.info("WebSocket disconnected (now offline): user={}, sessionId={}", wentOfflineUsername, sessionId);
        }
    }

    private void updateUserOnlineStatus(String username, boolean online) {
        userRepository.findByUsername(username).ifPresent(user -> {
            user.setOnline(online);
            user.setLastSeen(LocalDateTime.now());
            User saved = userRepository.save(user);
            messagingTemplate.convertAndSend(
                "/topic/presence",
                new PresenceEventDTO(saved.getId(), saved.getUsername(), saved.getRole().name(), online)
            );
            messagingTemplate.convertAndSend(
                "/topic/admin.events",
                java.util.Map.of(
                    "type", online ? "WS_CONNECT" : "WS_DISCONNECT",
                    "summary", saved.getFullName() + " (" + saved.getRole() + ") " + (online ? "đã kết nối WebSocket" : "đã ngắt kết nối WebSocket"),
                    "activeSessions", onlineUserTracker.getActiveSessionCount(),
                    "onlineUsers", onlineUserTracker.getOnlineUserCount(),
                    "time", java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
                )
            );
        });
    }
}
