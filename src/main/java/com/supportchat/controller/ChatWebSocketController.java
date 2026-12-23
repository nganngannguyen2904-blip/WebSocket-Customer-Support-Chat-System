package com.supportchat.controller;

import com.supportchat.dto.ChatMessageDTO;
import com.supportchat.dto.ChatMessageRequest;
import com.supportchat.dto.ReadReceiptRequest;
import com.supportchat.model.Conversation;
import com.supportchat.model.Role;
import com.supportchat.model.User;
import com.supportchat.service.ChatService;
import com.supportchat.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.Map;

/**
 * Controller xử lý thông điệp WebSocket STOMP hai chiều theo thời gian thực.
 *
 * Luồng hoạt động:
 * 1. Client gửi STOMP frame đến /app/chat.send
 * 2. Server xác thực người gửi, kiểm tra quyền tham gia hội thoại, lưu vào MySQL
 * 3. Server phát tin nhắn ngay lập tức qua SimpMessagingTemplate đến:
 *    - /topic/conversation.{conversationId} (khung chat đang mở của cả hai phía)
 *    - /topic/staff.notifications (danh sách hội thoại & thông báo của nhân viên)
 *    - /user/{customerUsername}/queue/notifications (thông báo cho khách hàng)
 */
@Controller
public class ChatWebSocketController {

    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketController.class);

    private final UserService userService;
    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatWebSocketController(UserService userService,
                                   ChatService chatService,
                                   SimpMessagingTemplate messagingTemplate) {
        this.userService = userService;
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat.send")
    public void sendMessage(@Payload ChatMessageRequest request, Principal principal) {
        if (principal == null || request == null || request.getConversationId() == null) {
            return;
        }
        try {
            User sender = userService.findByUsername(principal.getName());
            ChatMessageDTO savedMessage = chatService.saveMessage(
                    request.getConversationId(), sender, request.getContent());

            // 1. Gửi ngay lập tức đến tất cả người đang mở cuộc hội thoại này
            messagingTemplate.convertAndSend(
                    "/topic/conversation." + savedMessage.getConversationId(),
                    savedMessage
            );

            // 2. Phát thông báo cập nhật danh sách hội thoại & badge tin nhắn mới
            Conversation conv = chatService.findConversationById(savedMessage.getConversationId());
            if (sender.getRole() == Role.CUSTOMER) {
                messagingTemplate.convertAndSend("/topic/staff.notifications", savedMessage);
            } else {
                messagingTemplate.convertAndSendToUser(
                        conv.getCustomer().getUsername(),
                        "/queue/notifications",
                        savedMessage
                );
                messagingTemplate.convertAndSend("/topic/staff.notifications", savedMessage);
            }

            // 3. Phát sự kiện live telemetry lên Admin Dashboard
            messagingTemplate.convertAndSend("/topic/admin.events", Map.of(
                    "type", "CHAT_MESSAGE",
                    "summary", sender.getFullName() + " (" + sender.getRole() + ") gửi tin nhắn trong hội thoại #" + savedMessage.getConversationId(),
                    "time", savedMessage.getTimeFormatted() != null ? savedMessage.getTimeFormatted() : ""
            ));
        } catch (Exception ex) {
            log.warn("Không thể gửi tin nhắn WebSocket cho user={}: {}", principal.getName(), ex.getMessage());
            messagingTemplate.convertAndSendToUser(
                    principal.getName(),
                    "/queue/errors",
                    Map.of("message", ex.getMessage() != null ? ex.getMessage() : "Không thể gửi tin nhắn.")
            );
        }
    }

    @MessageMapping("/chat.read")
    public void markAsRead(@Payload ReadReceiptRequest request, Principal principal) {
        if (principal == null || request == null || request.getConversationId() == null) {
            return;
        }
        try {
            User reader = userService.findByUsername(principal.getName());
            chatService.markAsRead(request.getConversationId(), reader);
            messagingTemplate.convertAndSend(
                    "/topic/conversation." + request.getConversationId() + ".read",
                    Map.of(
                            "conversationId", request.getConversationId(),
                            "readerUsername", reader.getUsername()
                    )
            );
        } catch (Exception ex) {
            log.debug("Bỏ qua đánh dấu đã đọc lỗi: {}", ex.getMessage());
        }
    }

    @MessageMapping("/chat.typing")
    public void handleTyping(@Payload Map<String, Object> payload, Principal principal) {
        if (principal == null || payload == null || payload.get("conversationId") == null) {
            return;
        }
        try {
            Long convId = Long.valueOf(payload.get("conversationId").toString());
            boolean typing = Boolean.parseBoolean(String.valueOf(payload.getOrDefault("typing", true)));
            User sender = userService.findByUsername(principal.getName());
            messagingTemplate.convertAndSend(
                    "/topic/conversation." + convId + ".typing",
                    Map.of(
                            "conversationId", convId,
                            "username", sender.getUsername(),
                            "fullName", sender.getFullName(),
                            "typing", typing
                    )
            );
        } catch (Exception ex) {
            log.debug("Bỏ qua typing event lỗi: {}", ex.getMessage());
        }
    }

    /**
     * Đo độ trễ (RTT latency) trực tiếp trên kết nối WebSocket STOMP.
     * Client gửi timestamp qua /app/chat.ping -> Server phản hồi ngay lập tức về /user/queue/pong.
     */
    @MessageMapping("/chat.ping")
    public void handlePing(@Payload Map<String, Object> payload, Principal principal) {
        if (principal == null) {
            return;
        }
        Object clientSentAt = payload != null ? payload.get("sentAt") : System.currentTimeMillis();
        messagingTemplate.convertAndSendToUser(
                principal.getName(),
                "/queue/pong",
                Map.of(
                        "sentAt", clientSentAt != null ? clientSentAt : System.currentTimeMillis(),
                        "serverTime", System.currentTimeMillis()
                )
        );
    }
}
