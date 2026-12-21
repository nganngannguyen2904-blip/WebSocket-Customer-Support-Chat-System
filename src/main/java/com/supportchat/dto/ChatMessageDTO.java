package com.supportchat.dto;

import com.supportchat.model.Message;
import com.supportchat.model.MessageStatus;
import com.supportchat.model.MessageType;

import java.time.format.DateTimeFormatter;

public class ChatMessageDTO {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FULL_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Long id;
    private Long conversationId;
    private Long senderId;
    private String senderUsername;
    private String senderFullName;
    private String senderRole;
    private String senderInitials;
    private String senderAvatarColor;
    private String content;
    private MessageType messageType;
    private MessageStatus status;
    private String timeFormatted;
    private String fullTimeFormatted;
    private String conversationSubject;

    public static ChatMessageDTO fromEntity(Message msg) {
        ChatMessageDTO dto = new ChatMessageDTO();
        dto.setId(msg.getId());
        dto.setConversationId(msg.getConversation().getId());
        dto.setConversationSubject(msg.getConversation().getSubject());
        dto.setSenderId(msg.getSender().getId());
        dto.setSenderUsername(msg.getSender().getUsername());
        dto.setSenderFullName(msg.getSender().getFullName());
        dto.setSenderRole(msg.getSender().getRole().name());
        dto.setSenderInitials(msg.getSender().getInitials());
        dto.setSenderAvatarColor(msg.getSender().getAvatarColor());
        dto.setContent(msg.getContent());
        dto.setMessageType(msg.getMessageType());
        dto.setStatus(msg.getStatus());
        if (msg.getCreatedAt() != null) {
            dto.setTimeFormatted(msg.getCreatedAt().format(TIME_FMT));
            dto.setFullTimeFormatted(msg.getCreatedAt().format(FULL_FMT));
        }
        return dto;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getConversationId() { return conversationId; }
    public void setConversationId(Long conversationId) { this.conversationId = conversationId; }

    public Long getSenderId() { return senderId; }
    public void setSenderId(Long senderId) { this.senderId = senderId; }

    public String getSenderUsername() { return senderUsername; }
    public void setSenderUsername(String senderUsername) { this.senderUsername = senderUsername; }

    public String getSenderFullName() { return senderFullName; }
    public void setSenderFullName(String senderFullName) { this.senderFullName = senderFullName; }

    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }

    public String getSenderInitials() { return senderInitials; }
    public void setSenderInitials(String senderInitials) { this.senderInitials = senderInitials; }

    public String getSenderAvatarColor() { return senderAvatarColor; }
    public void setSenderAvatarColor(String senderAvatarColor) { this.senderAvatarColor = senderAvatarColor; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public MessageType getMessageType() { return messageType; }
    public void setMessageType(MessageType messageType) { this.messageType = messageType; }

    public MessageStatus getStatus() { return status; }
    public void setStatus(MessageStatus status) { this.status = status; }

    public String getTimeFormatted() { return timeFormatted; }
    public void setTimeFormatted(String timeFormatted) { this.timeFormatted = timeFormatted; }

    public String getFullTimeFormatted() { return fullTimeFormatted; }
    public void setFullTimeFormatted(String fullTimeFormatted) { this.fullTimeFormatted = fullTimeFormatted; }

    public String getConversationSubject() { return conversationSubject; }
    public void setConversationSubject(String conversationSubject) { this.conversationSubject = conversationSubject; }
}
