package com.supportchat.controller;

import com.supportchat.dto.ConversationSummaryDTO;
import com.supportchat.model.ConversationStatus;
import com.supportchat.model.Role;
import com.supportchat.model.User;
import com.supportchat.service.ChatService;
import com.supportchat.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/staff")
public class StaffController {

    private final UserService userService;
    private final ChatService chatService;

    public StaffController(UserService userService, ChatService chatService) {
        this.userService = userService;
        this.chatService = chatService;
    }

    @GetMapping("/conversations")
    public String staffConversations(Principal principal, Model model) {
        User currentUser = userService.findByUsername(principal.getName());
        List<ConversationSummaryDTO> conversations = chatService.getConversationsForUser(currentUser);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("conversations", conversations);
        model.addAttribute("openCount", chatService.countConversationsByStatus(ConversationStatus.OPEN));
        model.addAttribute("inProgressCount", chatService.countConversationsByStatus(ConversationStatus.IN_PROGRESS));
        model.addAttribute("resolvedCount", chatService.countConversationsByStatus(ConversationStatus.RESOLVED));
        model.addAttribute("onlineCustomers", userService.countOnlineByRole(Role.CUSTOMER));
        return "staff/conversations";
    }

    @GetMapping("/chat")
    public String staffChat(Principal principal,
                            @RequestParam(value = "conversationId", required = false) Long conversationId,
                            Model model) {
        User currentUser = userService.findByUsername(principal.getName());
        List<ConversationSummaryDTO> conversations = chatService.getConversationsForUser(currentUser);

        Long activeConversationId = conversationId;
        if (activeConversationId == null && !conversations.isEmpty()) {
            activeConversationId = conversations.get(0).getId();
        }

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("conversations", conversations);
        model.addAttribute("activeConversationId", activeConversationId);
        return "staff/chat";
    }
}
