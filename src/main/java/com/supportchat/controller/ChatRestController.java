package com.supportchat.controller;

import com.supportchat.dto.ChatMessageDTO;
import com.supportchat.dto.ConversationSummaryDTO;
import com.supportchat.model.ConversationStatus;
import com.supportchat.model.User;
import com.supportchat.service.ChatService;
import com.supportchat.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatRestController {

    private final UserService userService;
    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatRestController(UserService userService,
                              ChatService chatService,
                              SimpMessagingTemplate messagingTemplate) {
        this.userService = userService;
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping("/conversations")
    public List<ConversationSummaryDTO> getConversations(Principal principal) {
        User currentUser = userService.findByUsername(principal.getName());
        return chatService.getConversationsForUser(currentUser);
    }

    @PostMapping("/conversations")
    public ResponseEntity<ConversationSummaryDTO> createConversation(
            Principal principal,
            @RequestBody(required = false) Map<String, String> payload) {
        User currentUser = userService.findByUsername(principal.getName());
        String subject = payload != null ? payload.get("subject") : null;
        ConversationSummaryDTO created = chatService.createConversation(currentUser, subject);

        // Thông báo thời gian thực đến các nhân viên hỗ trợ về hội thoại mới
        messagingTemplate.convertAndSend("/topic/staff.conversations", created);
        return ResponseEntity.ok(created);
    }

    @GetMapping("/conversations/{id}/messages")
    public List<ChatMessageDTO> getMessages(@PathVariable Long id, Principal principal) {
        User currentUser = userService.findByUsername(principal.getName());
        return chatService.getMessages(id, currentUser);
    }

    @PostMapping("/conversations/{id}/assign")
    public ResponseEntity<ConversationSummaryDTO> assignStaff(@PathVariable Long id, Principal principal) {
        User staff = userService.findByUsername(principal.getName());
        ConversationSummaryDTO updated = chatService.assignStaffToConversation(id, staff);
        ChatMessageDTO joinMsg = chatService.createSystemMessage(
                id, staff, "Nhân viên " + staff.getFullName() + " đã tham gia hỗ trợ cuộc hội thoại.");
        messagingTemplate.convertAndSend("/topic/conversation." + id, joinMsg);
        messagingTemplate.convertAndSend("/topic/staff.conversations", updated);
        messagingTemplate.convertAndSend("/topic/admin.events", Map.of(
                "type", "STAFF_JOIN",
                "summary", staff.getFullName() + " đã tiếp nhận hội thoại #" + id,
                "time", joinMsg.getTimeFormatted() != null ? joinMsg.getTimeFormatted() : ""
        ));
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/conversations/{id}/status")
    public ResponseEntity<ConversationSummaryDTO> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> payload,
            Principal principal) {
        User actor = userService.findByUsername(principal.getName());
        ConversationStatus newStatus = ConversationStatus.valueOf(payload.get("status").toUpperCase());
        ConversationSummaryDTO updated = chatService.updateConversationStatus(id, newStatus, actor);

        String statusText = newStatus == ConversationStatus.RESOLVED
                ? "Cuộc hội thoại đã được đánh dấu ĐÃ GIẢI QUYẾT bởi " + actor.getFullName() + "."
                : "Cuộc hội thoại đã được MỞ LẠI bởi " + actor.getFullName() + ".";
        ChatMessageDTO sysMsg = chatService.createSystemMessage(id, actor, statusText);
        messagingTemplate.convertAndSend("/topic/conversation." + id, sysMsg);
        messagingTemplate.convertAndSend("/topic/conversation." + id + ".status", Map.of(
                "conversationId", id,
                "status", newStatus.name(),
                "actorName", actor.getFullName()
        ));
        messagingTemplate.convertAndSend("/topic/staff.conversations", updated);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/conversations/{id}/rate")
    public ResponseEntity<ConversationSummaryDTO> rateConversation(
            @PathVariable Long id,
            @RequestBody Map<String, Object> payload,
            Principal principal) {
        User customer = userService.findByUsername(principal.getName());
        int rating = Integer.parseInt(payload.get("rating").toString());
        String comment = payload.get("comment") != null ? payload.get("comment").toString() : null;
        ConversationSummaryDTO updated = chatService.rateConversation(id, customer, rating, comment);

        String stars = "★".repeat(rating) + "☆".repeat(5 - rating);
        String msgText = "Khách hàng " + customer.getFullName() + " đã đánh giá " + rating + "/5 sao (" + stars + ")"
                + (comment != null && !comment.isBlank() ? ": \"" + comment.trim() + "\"" : "");
        ChatMessageDTO sysMsg = chatService.createSystemMessage(id, customer, msgText);
        messagingTemplate.convertAndSend("/topic/conversation." + id, sysMsg);
        messagingTemplate.convertAndSend("/topic/staff.conversations", updated);
        messagingTemplate.convertAndSend("/topic/admin.events", Map.of(
                "type", "CSAT_RATING",
                "summary", msgText,
                "time", sysMsg.getTimeFormatted() != null ? sysMsg.getTimeFormatted() : ""
        ));
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/conversations/{id}/read")
    public ResponseEntity<Map<String, Object>> markRead(@PathVariable Long id, Principal principal) {
        User reader = userService.findByUsername(principal.getName());
        chatService.markAsRead(id, reader);
        messagingTemplate.convertAndSend("/topic/conversation." + id + ".read", Map.of(
                "conversationId", id,
                "readerUsername", reader.getUsername()
        ));
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
