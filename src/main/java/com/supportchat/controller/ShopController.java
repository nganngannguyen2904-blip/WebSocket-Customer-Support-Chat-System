package com.supportchat.controller;

import com.supportchat.dto.ConversationSummaryDTO;
import com.supportchat.model.Product;
import com.supportchat.model.User;
import com.supportchat.repository.ProductRepository;
import com.supportchat.service.ChatService;
import com.supportchat.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;
import java.util.List;

@Controller
public class ShopController {

    private final ProductRepository productRepository;
    private final UserService userService;
    private final ChatService chatService;

    public ShopController(ProductRepository productRepository,
                          UserService userService,
                          ChatService chatService) {
        this.productRepository = productRepository;
        this.userService = userService;
        this.chatService = chatService;
    }

    @GetMapping("/shop")
    public String shopPage(Principal principal, Model model) {
        List<Product> products = productRepository.findAllByOrderByIdAsc();
        model.addAttribute("products", products);

        if (principal != null) {
            User currentUser = userService.findByUsername(principal.getName());
            model.addAttribute("currentUser", currentUser);
            List<ConversationSummaryDTO> convs = chatService.getConversationsForUser(currentUser);
            Long defaultConvId = convs.isEmpty() ? null : convs.get(0).getId();
            model.addAttribute("activeConversationId", defaultConvId);
        }
        return "shop";
    }
}
