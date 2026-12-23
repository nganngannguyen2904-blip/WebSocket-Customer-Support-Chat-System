package com.supportchat.controller;

import com.supportchat.config.OnlineUserTracker;
import com.supportchat.dto.ChatMessageDTO;
import com.supportchat.dto.ConversationSummaryDTO;
import com.supportchat.dto.CreateUserRequest;
import com.supportchat.model.ConversationStatus;
import com.supportchat.model.Role;
import com.supportchat.model.User;
import com.supportchat.service.ChatService;
import com.supportchat.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final ChatService chatService;
    private final OnlineUserTracker onlineUserTracker;

    public AdminController(UserService userService,
                           ChatService chatService,
                           OnlineUserTracker onlineUserTracker) {
        this.userService = userService;
        this.chatService = chatService;
        this.onlineUserTracker = onlineUserTracker;
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        User currentUser = userService.findByUsername(principal.getName());
        List<ConversationSummaryDTO> conversations = chatService.getAllConversationsForAdmin();
        Double avgRating = chatService.getAverageRating();

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("totalCustomers", userService.countByRole(Role.CUSTOMER));
        model.addAttribute("totalStaff", userService.countByRole(Role.STAFF));
        model.addAttribute("totalAdmins", userService.countByRole(Role.ADMIN));
        model.addAttribute("onlineCustomers", userService.countOnlineByRole(Role.CUSTOMER));
        model.addAttribute("activeWsSessions", onlineUserTracker.getActiveSessionCount());
        model.addAttribute("onlineTotalUsers", onlineUserTracker.getOnlineUserCount());
        model.addAttribute("averageRating", avgRating != null ? String.format("%.1f", avgRating) : "5.0");
        model.addAttribute("ratedCount", chatService.countRatedConversations());
        model.addAttribute("totalConversations", chatService.countAllConversations());
        model.addAttribute("openConversations",
                chatService.countConversationsByStatus(ConversationStatus.OPEN)
                + chatService.countConversationsByStatus(ConversationStatus.IN_PROGRESS));
        model.addAttribute("resolvedConversations", chatService.countConversationsByStatus(ConversationStatus.RESOLVED));
        model.addAttribute("totalMessages", chatService.countAllMessages());
        model.addAttribute("recentConversations", conversations.stream().limit(8).toList());
        return "admin/dashboard";
    }

    @GetMapping("/users")
    public String users(Principal principal,
                        @RequestParam(value = "role", required = false) String roleFilter,
                        Model model) {
        User currentUser = userService.findByUsername(principal.getName());
        List<User> userList;
        if (roleFilter != null && !roleFilter.isBlank() && !"ALL".equalsIgnoreCase(roleFilter)) {
            userList = userService.findByRole(Role.valueOf(roleFilter.toUpperCase()));
        } else {
            userList = userService.findAllUsers();
        }

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("users", userList);
        model.addAttribute("selectedRole", roleFilter == null ? "ALL" : roleFilter.toUpperCase());
        if (!model.containsAttribute("createUserRequest")) {
            model.addAttribute("createUserRequest", new CreateUserRequest());
        }
        return "admin/users";
    }

    @PostMapping("/users/create")
    public String createUser(@Valid @ModelAttribute("createUserRequest") CreateUserRequest request,
                             BindingResult bindingResult,
                             RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    bindingResult.getAllErrors().get(0).getDefaultMessage());
            return "redirect:/admin/users";
        }
        try {
            userService.createUserByAdmin(request);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã tạo tài khoản " + request.getUsername() + " (" + request.getRole() + ") thành công.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/toggle-active")
    public String toggleUserActive(@PathVariable Long id,
                                   Principal principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            userService.toggleActive(id, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật trạng thái tài khoản.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/role")
    public String updateUserRole(@PathVariable Long id,
                                 @RequestParam("role") Role role,
                                 Principal principal,
                                 RedirectAttributes redirectAttributes) {
        try {
            userService.updateRole(id, role, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật vai trò người dùng.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/history")
    public String history(Principal principal,
                          @RequestParam(value = "conversationId", required = false) Long conversationId,
                          Model model) {
        User currentUser = userService.findByUsername(principal.getName());
        List<ConversationSummaryDTO> conversations = chatService.getAllConversationsForAdmin();

        Long selectedId = conversationId;
        if (selectedId == null && !conversations.isEmpty()) {
            selectedId = conversations.get(0).getId();
        }

        List<ChatMessageDTO> messages = List.of();
        ConversationSummaryDTO selectedConversation = null;
        if (selectedId != null) {
            final Long targetId = selectedId;
            selectedConversation = conversations.stream()
                    .filter(c -> c.getId().equals(targetId))
                    .findFirst()
                    .orElse(null);
            if (selectedConversation != null) {
                messages = chatService.getMessages(selectedId, currentUser);
            }
        }

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("conversations", conversations);
        model.addAttribute("selectedConversation", selectedConversation);
        model.addAttribute("messages", messages);
        return "admin/history";
    }
}
