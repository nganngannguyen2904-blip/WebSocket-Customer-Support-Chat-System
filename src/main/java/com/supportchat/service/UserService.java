package com.supportchat.service;

import com.supportchat.dto.CreateUserRequest;
import com.supportchat.dto.RegisterRequest;
import com.supportchat.model.Role;
import com.supportchat.model.User;
import com.supportchat.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Random;

@Service
public class UserService {

    private static final String[] AVATAR_COLORS = {
        "#2563EB", "#0284C7", "#0D9488", "#4F46E5", "#7C3AED", "#0369A1", "#1D4ED8"
    };

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Random random = new Random();

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng: " + username));
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng với ID: " + id));
    }

    public List<User> findAllUsers() {
        return userRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<User> findByRole(Role role) {
        return userRepository.findByRoleOrderByCreatedAtDesc(role);
    }

    public long countByRole(Role role) {
        return userRepository.countByRole(role);
    }

    public long countOnlineByRole(Role role) {
        return userRepository.countByRoleAndOnlineTrue(role);
    }

    @Transactional
    public User registerCustomer(RegisterRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Tên đăng nhập đã tồn tại trong hệ thống.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email này đã được sử dụng.");
        }
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        }

        User user = new User();
        user.setUsername(username);
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.CUSTOMER);
        user.setAvatarColor(AVATAR_COLORS[random.nextInt(AVATAR_COLORS.length)]);
        user.setActive(true);
        user.setOnline(false);

        return userRepository.save(user);
    }

    @Transactional
    public User createUserByAdmin(CreateUserRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Tên đăng nhập đã tồn tại.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email đã tồn tại.");
        }

        User user = new User();
        user.setUsername(username);
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());
        user.setAvatarColor(AVATAR_COLORS[random.nextInt(AVATAR_COLORS.length)]);
        user.setActive(true);
        user.setOnline(false);

        return userRepository.save(user);
    }

    @Transactional
    public void toggleActive(Long userId, String currentAdminUsername) {
        User user = findById(userId);
        if (user.getUsername().equals(currentAdminUsername)) {
            throw new IllegalArgumentException("Không thể tự khóa tài khoản quản trị đang đăng nhập.");
        }
        user.setActive(!user.isActive());
        userRepository.save(user);
    }

    @Transactional
    public void updateRole(Long userId, Role newRole, String currentAdminUsername) {
        User user = findById(userId);
        if (user.getUsername().equals(currentAdminUsername)) {
            throw new IllegalArgumentException("Không thể tự thay đổi vai trò của chính mình.");
        }
        user.setRole(newRole);
        userRepository.save(user);
    }
}
