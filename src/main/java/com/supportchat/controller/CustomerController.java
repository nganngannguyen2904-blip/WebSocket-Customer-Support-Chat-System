package com.supportchat.controller;

import com.supportchat.dto.ConversationSummaryDTO;
import com.supportchat.model.Conversation;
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
@RequestMapping("/customer")
public class CustomerController {

    private final UserService userService;
    private final ChatService chatService;

    public CustomerController(UserService userService, ChatService chatService) {
        this.userService = userService;
        this.chatService = chatService;
    }

    @GetMapping("/home")
    public String customerHome(Principal principal, Model model) {
        User currentUser = userService.findByUsername(principal.getName());
        List<ConversationSummaryDTO> conversations = chatService.getConversationsForUser(currentUser);
        long totalUnread = conversations.stream().mapToLong(ConversationSummaryDTO::getUnreadCount).sum();

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("conversations", conversations);
        model.addAttribute("totalConversations", conversations.size());
        model.addAttribute("totalUnread", totalUnread);
        return "customer/home";
    }

    @GetMapping("/chat")
    public String customerChat(Principal principal,
                               @RequestParam(value = "conversationId", required = false) Long conversationId,
                               Model model) {
        User currentUser = userService.findByUsername(principal.getName());
        List<ConversationSummaryDTO> conversations = chatService.getConversationsForUser(currentUser);

        Long activeConversationId = conversationId;
        if (activeConversationId == null) {
            if (!conversations.isEmpty()) {
                activeConversationId = conversations.get(0).getId();
            } else {
                Conversation defaultConv = chatService.getOrCreateDefaultConversationForCustomer(currentUser);
                activeConversationId = defaultConv.getId();
                conversations = chatService.getConversationsForUser(currentUser);
            }
        }

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("conversations", conversations);
        model.addAttribute("activeConversationId", activeConversationId);
        return "customer/chat";
    }
}
