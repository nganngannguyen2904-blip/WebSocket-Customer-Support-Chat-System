package com.supportchat.config;

import com.supportchat.model.*;
import com.supportchat.repository.ConversationParticipantRepository;
import com.supportchat.repository.ConversationRepository;
import com.supportchat.repository.MessageRepository;
import com.supportchat.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Khởi tạo dữ liệu mẫu chuẩn với mật khẩu mã hóa BCrypt (123456)
 * nếu hệ thống chưa có tài khoản mẫu trong MySQL.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageRepository messageRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           ConversationRepository conversationRepository,
                           ConversationParticipantRepository participantRepository,
                           MessageRepository messageRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.messageRepository = messageRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Đặt lại trạng thái online = false khi server vừa khởi động
        userRepository.findAll().forEach(u -> {
            if (u.isOnline()) {
                u.setOnline(false);
                userRepository.save(u);
            }
        });

        User admin = ensureUser("admin", "123456", "Quản trị viên Hệ thống", "admin@supportchat.vn", "0901000001", Role.ADMIN, "#1E3A8A");
        User staff1 = ensureUser("staff01", "123456", "Nguyễn Minh Anh", "minhanh@supportchat.vn", "0902000001", Role.STAFF, "#0284C7");
        User staff2 = ensureUser("staff02", "123456", "Trần Quốc Bảo", "quocbao@supportchat.vn", "0902000002", Role.STAFF, "#0D9488");
        User customer1 = ensureUser("customer01", "123456", "Lê Thị Thu Hà", "thuha@gmail.com", "0913000001", Role.CUSTOMER, "#2563EB");
        User customer2 = ensureUser("customer02", "123456", "Phạm Văn Nam", "vannam@gmail.com", "0913000002", Role.CUSTOMER, "#7C3AED");

        if (conversationRepository.count() == 0) {
            Conversation conv1 = createConversation(customer1, staff1, "Hỗ trợ kiểm tra đơn hàng #DH202601", ConversationStatus.IN_PROGRESS);
            addMessage(conv1, customer1, "Xin chào, mình muốn kiểm tra trạng thái đơn hàng #DH202601 đặt hôm qua ạ.", MessageStatus.READ, LocalDateTime.now().minusMinutes(25));
            addMessage(conv1, staff1, "Chào chị Thu Hà! Em là Minh Anh từ bộ phận CSKH. Đơn hàng #DH202601 của chị đang được đóng gói và dự kiến giao trong hôm nay ạ.", MessageStatus.READ, LocalDateTime.now().minusMinutes(22));
            addMessage(conv1, customer1, "Cảm ơn em nhiều nhé! Nếu cần đổi địa chỉ giao hàng thì báo ở đây luôn được không em?", MessageStatus.SENT, LocalDateTime.now().minusMinutes(18));

            Conversation conv2 = createConversation(customer2, null, "Tư vấn chính sách bảo hành sản phẩm", ConversationStatus.OPEN);
            addMessage(conv2, customer2, "Chào shop, cho mình hỏi sản phẩm mua online được bảo hành trong bao lâu ạ?", MessageStatus.SENT, LocalDateTime.now().minusMinutes(10));

            log.info("Đã khởi tạo dữ liệu mẫu (5 tài khoản, 2 cuộc hội thoại) thành công. Admin={}, Staff={}", admin.getUsername(), staff2.getUsername());
        }
    }

    private User ensureUser(String username, String rawPassword, String fullName, String email, String phone, Role role, String avatarColor) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            User user = new User();
            user.setUsername(username);
            user.setPassword(passwordEncoder.encode(rawPassword));
            user.setFullName(fullName);
            user.setEmail(email);
            user.setPhone(phone);
            user.setRole(role);
            user.setAvatarColor(avatarColor);
            user.setActive(true);
            user.setOnline(false);
            return userRepository.save(user);
        });
    }

    private Conversation createConversation(User customer, User staff, String subject, ConversationStatus status) {
        Conversation conv = new Conversation();
        conv.setCustomer(customer);
        conv.setStaff(staff);
        conv.setSubject(subject);
        conv.setStatus(status);
        Conversation saved = conversationRepository.save(conv);

        addParticipant(saved, customer);
        if (staff != null) {
            addParticipant(saved, staff);
        }
        return saved;
    }

    private void addParticipant(Conversation conv, User user) {
        ConversationParticipant p = new ConversationParticipant();
        p.setConversation(conv);
        p.setUser(user);
        participantRepository.save(p);
    }

    private void addMessage(Conversation conv, User sender, String content, MessageStatus status, LocalDateTime createdAt) {
        Message msg = new Message();
        msg.setConversation(conv);
        msg.setSender(sender);
        msg.setContent(content);
        msg.setMessageType(MessageType.CHAT);
        msg.setStatus(status);
        msg.setCreatedAt(createdAt);
        messageRepository.save(msg);
    }
}
