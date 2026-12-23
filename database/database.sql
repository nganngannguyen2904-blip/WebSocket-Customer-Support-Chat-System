-- ============================================================
-- WEBSOCKET CUSTOMER SUPPORT CHAT SYSTEM - MYSQL SCHEMA
-- Database: customer_support_chat
-- Charset: utf8mb4 (Hỗ trợ đầy đủ tiếng Việt & Emoji)
-- ============================================================

CREATE DATABASE IF NOT EXISTS customer_support_chat
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE customer_support_chat;

-- ------------------------------------------------------------
-- 1. Bảng users: Lưu tài khoản Quản trị viên, Nhân viên, Khách hàng
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL COMMENT 'Mật khẩu mã hóa BCrypt',
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    phone VARCHAR(20) NULL,
    role ENUM('ADMIN', 'STAFF', 'CUSTOMER') NOT NULL DEFAULT 'CUSTOMER',
    avatar_color VARCHAR(20) NOT NULL DEFAULT '#2563EB',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_online BOOLEAN NOT NULL DEFAULT FALSE,
    last_seen DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_users_role (role),
    INDEX idx_users_online (is_online)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 2. Bảng conversations: Lưu các cuộc hội thoại hỗ trợ
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS conversations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    staff_id BIGINT NULL,
    subject VARCHAR(200) NOT NULL DEFAULT 'Hỗ trợ khách hàng',
    status ENUM('OPEN', 'IN_PROGRESS', 'RESOLVED') NOT NULL DEFAULT 'OPEN',
    rating INT NULL COMMENT 'Đánh giá CSAT 1-5 sao',
    rating_comment VARCHAR(300) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_conv_customer FOREIGN KEY (customer_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_conv_staff FOREIGN KEY (staff_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_conv_customer (customer_id),
    INDEX idx_conv_staff (staff_id),
    INDEX idx_conv_status (status),
    INDEX idx_conv_updated (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 3. Bảng conversation_participants: Thành viên tham gia hội thoại
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS conversation_participants (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    conversation_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    joined_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_read_at DATETIME NULL,
    CONSTRAINT uk_conv_participant UNIQUE (conversation_id, user_id),
    CONSTRAINT fk_part_conv FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
    CONSTRAINT fk_part_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 4. Bảng messages: Lưu nội dung tin nhắn thời gian thực
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    conversation_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    message_type ENUM('CHAT', 'SYSTEM') NOT NULL DEFAULT 'CHAT',
    status ENUM('SENT', 'DELIVERED', 'READ') NOT NULL DEFAULT 'SENT',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_msg_conv FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_msg_conv_created (conversation_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 5. Bảng products: Sản phẩm cửa hàng TechGear Store (mô phỏng bán hàng)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS products (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(60) NOT NULL,
    price DECIMAL(12, 0) NOT NULL,
    description VARCHAR(500) NULL,
    icon_class VARCHAR(60) NOT NULL DEFAULT 'bi-laptop',
    badge_text VARCHAR(40) NULL,
    accent_color VARCHAR(20) NULL DEFAULT '#2563EB',
    stock INT NOT NULL DEFAULT 10
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DỮ LIỆU MẪU (Mật khẩu mặc định cho tất cả tài khoản: 123456)
-- BCrypt hash (cost 10) cho "123456":
-- $2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy (demo)
-- Lưu ý: DataInitializer trong Spring Boot cũng tự động đồng bộ
-- hash BCrypt chuẩn cho các tài khoản mẫu nếu database trống.
-- ============================================================

INSERT IGNORE INTO users (username, password, full_name, email, phone, role, avatar_color, is_active, is_online) VALUES
('admin',      '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2j9B1f7n3q2K4J6F5V6K8Q2Z9mK', 'Quản trị viên Hệ thống', 'admin@supportchat.vn',      '0901000001', 'ADMIN',    '#1E3A8A', TRUE, FALSE),
('staff01',    '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2j9B1f7n3q2K4J6F5V6K8Q2Z9mK', 'Nguyễn Minh Anh',        'minhanh@supportchat.vn',    '0902000001', 'STAFF',    '#0284C7', TRUE, FALSE),
('staff02',    '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2j9B1f7n3q2K4J6F5V6K8Q2Z9mK', 'Trần Quốc Bảo',          'quocbao@supportchat.vn',    '0902000002', 'STAFF',    '#0D9488', TRUE, FALSE),
('customer01', '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2j9B1f7n3q2K4J6F5V6K8Q2Z9mK', 'Lê Thị Thu Hà',          'thuha@gmail.com',           '0913000001', 'CUSTOMER', '#2563EB', TRUE, FALSE),
('customer02', '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2j9B1f7n3q2K4J6F5V6K8Q2Z9mK', 'Phạm Văn Nam',           'vannam@gmail.com',          '0913000002', 'CUSTOMER', '#7C3AED', TRUE, FALSE);
