package com.supportchat.config;

import com.supportchat.model.*;
import com.supportchat.repository.ConversationParticipantRepository;
import com.supportchat.repository.ConversationRepository;
import com.supportchat.repository.MessageRepository;
import com.supportchat.repository.ProductRepository;
import com.supportchat.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
    private final ProductRepository productRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           ConversationRepository conversationRepository,
                           ConversationParticipantRepository participantRepository,
                           MessageRepository messageRepository,
                           ProductRepository productRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.messageRepository = messageRepository;
        this.productRepository = productRepository;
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

        if (productRepository.count() == 0) {
            createProduct("Tai nghe Chống Ồn Pro XM5", "Âm thanh", 6490000,
                    "Chống ồn chủ động ANC, pin 30 giờ, kết nối Bluetooth 5.3 đa thiết bị, bảo hành 12 tháng.",
                    "bi-headphones", "Bán chạy", "#2563EB", 18);
            createProduct("Bàn phím Cơ Không Dây K75", "Phụ kiện PC", 1890000,
                    "Switch êm tay, LED RGB 16.8 triệu màu, hỗ trợ 3 chế độ kết nối Bluetooth / 2.4G / USB-C.",
                    "bi-keyboard-fill", "Mới về", "#0284C7", 25);
            createProduct("Chuột Công Thái Học UltraLight", "Phụ kiện PC", 1250000,
                    "Trọng lượng siêu nhẹ 59g, cảm biến 26.000 DPI, pin sạc dùng liên tục đến 70 giờ.",
                    "bi-mouse3-fill", "Giảm 15%", "#4F46E5", 32);
            createProduct("Đồng hồ Thông Minh Fit Watch S4", "Thiết bị đeo", 3290000,
                    "Màn hình AMOLED sắc nét, đo nhịp tim/SpO2 24/7, kháng nước 5ATM, nghe gọi Bluetooth.",
                    "bi-smartwatch", "Hot", "#0D9488", 14);
            createProduct("Sạc Nhanh GaN 100W 4 Cổng", "Sạc & Cáp", 890000,
                    "Công nghệ GaN nhỏ gọn, sạc đồng thời Laptop + Điện thoại, bảo vệ quá nhiệt thông minh.",
                    "bi-lightning-charge-fill", "Ưu đãi", "#D97706", 40);
            createProduct("Balo Laptop Chống Sốc 16 inch", "Phụ kiện", 750000,
                    "Chất liệu vải trượt nước cao cấp, ngăn chống sốc dày dặn, tích hợp cổng sạc USB ngoài.",
                    "bi-backpack-fill", "Phổ biến", "#1E3A8A", 22);
        }
    }

    private void createProduct(String name, String category, long price, String desc,
                               String iconClass, String badge, String color, int stock) {
        Product p = new Product();
        p.setName(name);
        p.setCategory(category);
        p.setPrice(BigDecimal.valueOf(price));
        p.setDescription(desc);
        p.setIconClass(iconClass);
        p.setBadgeText(badge);
        p.setAccentColor(color);
        p.setStock(stock);
        productRepository.save(p);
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
