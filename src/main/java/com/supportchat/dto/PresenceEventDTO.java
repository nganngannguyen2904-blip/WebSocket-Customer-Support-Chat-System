package com.supportchat.dto;

public class PresenceEventDTO {
    private Long userId;
    private String username;
    private String role;
    private boolean online;

    public PresenceEventDTO() {}

    public PresenceEventDTO(Long userId, String username, String role, boolean online) {
        this.userId = userId;
        this.username = username;
        this.role = role;
        this.online = online;
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }
}
