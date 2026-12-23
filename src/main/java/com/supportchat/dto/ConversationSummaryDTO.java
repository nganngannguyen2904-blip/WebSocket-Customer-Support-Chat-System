package com.supportchat.dto;

import com.supportchat.model.ConversationStatus;

public class ConversationSummaryDTO {

    private Long id;
    private String subject;
    private ConversationStatus status;

    private Long customerId;
    private String customerUsername;
    private String customerFullName;
    private String customerEmail;
    private String customerInitials;
    private String customerAvatarColor;
    private boolean customerOnline;

    private Long staffId;
    private String staffUsername;
    private String staffFullName;
    private String staffInitials;
    private String staffAvatarColor;
    private boolean staffOnline;

    private String lastMessage;
    private String lastMessageTime;
    private long unreadCount;
    private long totalMessages;
    private Integer rating;
    private String ratingComment;

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public ConversationStatus getStatus() { return status; }
    public void setStatus(ConversationStatus status) { this.status = status; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getCustomerUsername() { return customerUsername; }
    public void setCustomerUsername(String customerUsername) { this.customerUsername = customerUsername; }

    public String getCustomerFullName() { return customerFullName; }
    public void setCustomerFullName(String customerFullName) { this.customerFullName = customerFullName; }

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

    public String getCustomerInitials() { return customerInitials; }
    public void setCustomerInitials(String customerInitials) { this.customerInitials = customerInitials; }

    public String getCustomerAvatarColor() { return customerAvatarColor; }
    public void setCustomerAvatarColor(String customerAvatarColor) { this.customerAvatarColor = customerAvatarColor; }

    public boolean isCustomerOnline() { return customerOnline; }
    public void setCustomerOnline(boolean customerOnline) { this.customerOnline = customerOnline; }

    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }

    public String getStaffUsername() { return staffUsername; }
    public void setStaffUsername(String staffUsername) { this.staffUsername = staffUsername; }

    public String getStaffFullName() { return staffFullName; }
    public void setStaffFullName(String staffFullName) { this.staffFullName = staffFullName; }

    public String getStaffInitials() { return staffInitials; }
    public void setStaffInitials(String staffInitials) { this.staffInitials = staffInitials; }

    public String getStaffAvatarColor() { return staffAvatarColor; }
    public void setStaffAvatarColor(String staffAvatarColor) { this.staffAvatarColor = staffAvatarColor; }

    public boolean isStaffOnline() { return staffOnline; }
    public void setStaffOnline(boolean staffOnline) { this.staffOnline = staffOnline; }

    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }

    public String getLastMessageTime() { return lastMessageTime; }
    public void setLastMessageTime(String lastMessageTime) { this.lastMessageTime = lastMessageTime; }

    public long getUnreadCount() { return unreadCount; }
    public void setUnreadCount(long unreadCount) { this.unreadCount = unreadCount; }

    public long getTotalMessages() { return totalMessages; }
    public void setTotalMessages(long totalMessages) { this.totalMessages = totalMessages; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public String getRatingComment() { return ratingComment; }
    public void setRatingComment(String ratingComment) { this.ratingComment = ratingComment; }
}
