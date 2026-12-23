# BÁO CÁO ĐỒ ÁN MÔN LẬP TRÌNH WEB

**ĐỀ TÀI:** XÂY DỰNG WEBSITE CHAT HỖ TRỢ KHÁCH HÀNG TRỰC TUYẾN SỬ DỤNG WEBSOCKET VÀ SPRING BOOT  
**TÊN HỆ THỐNG:** WEBSOCKET CUSTOMER SUPPORT CHAT SYSTEM  

---

## CHƯƠNG 1: GIỚI THIỆU ĐỀ TÀI

### 1.1. Lý do chọn đề tài
Trong bối cảnh thương mại điện tử và dịch vụ trực tuyến ngày càng phát triển mạnh mẽ, khả năng phản hồi nhanh chóng các thắc mắc của khách hàng về đơn hàng, sản phẩm, thanh toán hay bảo hành đóng vai trò quyết định đến sự hài lòng và tỷ lệ giữ chân khách hàng. Các hình thức hỗ trợ truyền thống như gửi email hoặc biểu mẫu liên hệ thường có độ trễ cao, khiến khách hàng phải chờ đợi lâu.

Với các ứng dụng web sử dụng mô hình HTTP Request/Response truyền thống, việc xây dựng tính năng nhắn tin tức thời gặp nhiều hạn chế vì máy chủ không thể chủ động đẩy dữ liệu xuống trình duyệt khi có tin nhắn mới. Do đó, việc tìm hiểu và áp dụng giao thức **WebSocket** kết hợp **STOMP** trên nền tảng **Java Spring Boot** là giải pháp thực tế, hiệu quả và được sử dụng rộng rãi trong các hệ thống hiện đại.

### 1.2. Mục tiêu đề tài
- Nghiên cứu lý thuyết về giao thức **WebSocket**, sự khác biệt giữa WebSocket với HTTP truyền thống và Polling, cũng như cơ chế hoạt động của **STOMP** và **SockJS**.
- Xây dựng hoàn chỉnh website hỗ trợ khách hàng trực tuyến có khả năng nhắn tin hai chiều theo thời gian thực giữa **Khách hàng** và **Nhân viên hỗ trợ**, không cần tải lại trang.
- Lưu trữ đầy đủ lịch sử hội thoại và tin nhắn trong cơ sở dữ liệu **MySQL** thông qua **Spring Data JPA / Hibernate**.
- Áp dụng **Spring Security** và mã hóa mật khẩu **BCrypt** để phân quyền rõ ràng cho 3 vai trò: `ADMIN`, `STAFF`, `CUSTOMER`.
- Xây dựng giao diện web hiện đại, thân thiện, hỗ trợ đầy đủ tiếng Việt và tương thích nhiều kích thước màn hình.

### 1.3. Phạm vi thực hiện
Hệ thống tập trung vào 3 nhóm người dùng chính:
1. **Khách hàng (`CUSTOMER`)**: Đăng ký, đăng nhập, tạo yêu cầu hỗ trợ, nhắn tin trực tiếp với nhân viên theo thời gian thực, nhận thông báo tin nhắn mới, xem trạng thái kết nối WebSocket và xem lại lịch sử trò chuyện.
2. **Nhân viên hỗ trợ (`STAFF`)**: Đăng nhập, xem danh sách khách hàng cần hỗ trợ, theo dõi trạng thái trực tuyến/ngoại tuyến của khách hàng, tiếp nhận và xử lý đồng thời nhiều cuộc hội thoại, đánh dấu hoàn tất hội thoại.
3. **Quản trị viên (`ADMIN`)**: Xem dashboard thống kê tổng quan, quản lý tài khoản người dùng và nhân viên hỗ trợ, phân quyền, khóa/mở khóa tài khoản và tra cứu toàn bộ lịch sử trò chuyện trong hệ thống.

### 1.4. Công nghệ sử dụng
- **Ngôn ngữ lập trình:** Java 21 (JDK 21).
- **Backend Framework:** Spring Boot 3.4.3 (Spring Web, Spring WebSocket, Spring Security, Spring Data JPA, Bean Validation).
- **Giao thức thời gian thực:** WebSocket, STOMP, SockJS.
- **Template Engine & Frontend:** Thymeleaf, HTML5, CSS3, JavaScript (ES6), Bootstrap 5.3, Bootstrap Icons.
- **Cơ sở dữ liệu:** MySQL 8 (bộ mã `utf8mb4_unicode_ci`).
- **Công cụ quản lý dự án & IDE:** Apache Maven, Visual Studio Code, Git & GitHub.

---

## CHƯƠNG 2: CƠ SỞ LÝ THUYẾT

### 2.1. Khái niệm WebSocket
**WebSocket** (được chuẩn hóa theo RFC 6455) là giao thức tầng ứng dụng cung cấp kênh giao tiếp song công toàn phần (**full-duplex**) trên một kết nối TCP duy nhất giữa Client (trình duyệt) và Server. Nhờ vậy, cả hai phía đều có thể gửi và nhận dữ liệu đồng thời, liên tục mà không cần tạo kết nối mới cho mỗi lần trao đổi.

### 2.2. Cơ chế hoạt động của WebSocket
Quá trình thiết lập và truyền dữ liệu WebSocket gồm 3 giai đoạn:
1. **Bắt tay nâng cấp (Opening Handshake):** Client gửi một HTTP GET request có chứa các header đặc biệt như `Upgrade: websocket`, `Connection: Upgrade`, `Sec-WebSocket-Key`. Nếu Server hỗ trợ, Server trả về mã trạng thái **`101 Switching Protocols`**.
2. **Truyền tải dữ liệu (Data Transfer):** Kết nối TCP được giữ mở. Hai bên trao đổi các khung dữ liệu (**WebSocket Frames**) có kích thước header rất nhỏ (chỉ từ 2 đến 14 byte), giảm đáng kể băng thông và độ trễ.
3. **Đóng kết nối (Closing Handshake):** Một trong hai phía gửi khung đóng (Close Frame) khi người dùng đóng tab, đăng xuất hoặc mất mạng.

### 2.3. So sánh HTTP Request/Response với WebSocket

| Đặc điểm | HTTP Request/Response | WebSocket |
| :--- | :--- | :--- |
| Mô hình giao tiếp | Client hỏi – Server trả lời (nửa song công) | Hai chiều đồng thời (Full-duplex) |
| Vòng đời kết nối | Ngắn hạn, kết thúc sau khi nhận response | Bền vững (Persistent connection) |
| Server chủ động đẩy dữ liệu | Không | Có (Server Push tức thì) |
| Chi phí Header | Lớn (gửi lại HTTP header mỗi lần gọi) | Rất nhỏ sau bước Handshake |
| Ứng dụng tiêu biểu | Tải trang web, REST API CRUD | Chat trực tuyến, thông báo live, bảng giá chứng khoán |

### 2.4. So sánh WebSocket với Polling
- **Short Polling:** Trình duyệt dùng `setInterval` gọi HTTP liên tục (ví dụ mỗi 2 giây) để hỏi máy chủ "có tin nhắn mới không?". Cách này tạo ra rất nhiều request rỗng gây lãng phí CPU, băng thông và vẫn có độ trễ.
- **Long Polling:** Server giữ HTTP request chờ cho đến khi có dữ liệu mới rồi mới trả về, sau đó Client lại mở request mới. Vẫn tốn chi phí thiết lập lại HTTP request liên tục.
- **WebSocket:** Duy trì duy nhất 1 kết nối TCP, chỉ truyền dữ liệu khi thực sự phát sinh tin nhắn, đạt độ trễ gần như bằng 0 và tiết kiệm tài nguyên máy chủ.

### 2.5. Khái niệm STOMP và SockJS
- **STOMP (Simple Text Oriented Messaging Protocol):** Là giao thức định dạng thông điệp chạy phía trên WebSocket. STOMP quy định cấu trúc frame gồm lệnh (`CONNECT`, `SUBSCRIBE`, `SEND`, `DISCONNECT`), headers (như `destination`) và phần thân (`body`, thường là JSON). Nhờ STOMP, hệ thống dễ dàng phân chia tin nhắn theo từng phòng hội thoại (`/topic/conversation.{id}`) hoặc gửi riêng tới từng người dùng (`/user/queue/notifications`).
- **SockJS:** Là thư viện JavaScript và module phía Server giúp giả lập giao diện WebSocket chuẩn, đồng thời tự động chuyển sang cơ chế dự phòng (HTTP Streaming / XHR Polling) trong trường hợp môi trường mạng hoặc tường lửa chặn kết nối WebSocket thuần.

### 2.6. Spring Boot WebSocket và luồng trao đổi Client – Server
Trong Spring Boot, annotation `@EnableWebSocketMessageBroker` cùng interface `WebSocketMessageBrokerConfigurer` cho phép cấu hình:
- **STOMP Endpoint (`/ws`):** Điểm kết nối ban đầu của Client.
- **Application Destination Prefix (`/app`):** Các thông điệp gửi tới `/app/...` được chuyển vào các phương thức gắn `@MessageMapping` trong Controller.
- **Message Broker (`/topic`, `/queue`):** Quản lý danh sách Client đã đăng ký (subscribe) và chuyển tiếp thông điệp khi Controller gọi `SimpMessagingTemplate.convertAndSend(...)`.

---

## CHƯƠNG 3: PHÂN TÍCH VÀ THIẾT KẾ

### 3.1. Sơ đồ Use Case (Mô tả chức năng theo vai trò)

```text
+--------------------+      +---------------------------------------------+
|     KHÁCH HÀNG     |----->| Đăng ký / Đăng nhập / Đăng xuất             |
|     (CUSTOMER)     |----->| Tạo cuộc hội thoại hỗ trợ mới               |
|                    |----->| Gửi & nhận tin nhắn thời gian thực (WS)     |
|                    |----->| Xem lịch sử trò chuyện của bản thân         |
+--------------------+      +---------------------------------------------+

+--------------------+      +---------------------------------------------+
|  NHÂN VIÊN HỖ TRỢ  |----->| Đăng nhập / Đăng xuất                       |
|      (STAFF)       |----->| Xem danh sách khách hàng & trạng thái online|
|                    |----->| Tiếp nhận & chat nhiều hội thoại cùng lúc   |
|                    |----->| Đánh dấu hội thoại Đã giải quyết / Mở lại   |
+--------------------+      +---------------------------------------------+

+--------------------+      +---------------------------------------------+
|   QUẢN TRỊ VIÊN    |----->| Xem Dashboard thống kê tổng quan            |
|      (ADMIN)       |----->| Quản lý tài khoản (Tạo mới, Đổi quyền, Khóa)|
|                    |----->| Xem toàn bộ lịch sử hội thoại & tin nhắn    |
+--------------------+      +---------------------------------------------+
```

### 3.2. Sơ đồ kiến trúc hệ thống

```text
[Trình duyệt Khách hàng] <--- SockJS / STOMP (/ws) ---> [Spring Boot Server]
                                                               |
[Trình duyệt Nhân viên]  <--- SockJS / STOMP (/ws) --->  +-----+-----+
                                                         |           |
                                                [Spring Security] [STOMP Broker]
                                                         |           |
                                                   [Service Layer (ChatService, UserService)]
                                                               |
                                                   [Spring Data JPA / Hibernate]
                                                               |
                                                          [MySQL 8 DB]
```

### 3.3. Sơ đồ tuần tự gửi và nhận tin nhắn

```text
Khách hàng (Browser)      Spring Boot (STOMP)       MySQL DB        Nhân viên (Browser)
        |                         |                     |                    |
        |-- CONNECT /ws --------->|                     |                    |
        |-- SUBSCRIBE /topic/conv.1                     |<-- SUBSCRIBE ------|
        |                         |                     |    /topic/conv.1   |
        |-- SEND /app/chat.send ->|                     |                    |
        |   {convId:1, content}   |-- INSERT message -->|                    |
        |                         |<-- Saved Message ---|                    |
        |<-- MESSAGE /topic/conv.1|--- MESSAGE /topic/conv.1 --------------->|
        |                         |--- MESSAGE /topic/staff.notifications -->|
        |                         |                     |                    |
        |                         |<-- SEND /app/chat.send (Phản hồi) -------|
        |                         |-- INSERT message -->|                    |
        |<-- MESSAGE /topic/conv.1|<-- Saved Message ---|--- MESSAGE ------->|
```

### 3.4. Thiết kế cơ sở dữ liệu (ERD & Mô tả các bảng)

Cơ sở dữ liệu `customer_support_chat` gồm 4 bảng có quan hệ chặt chẽ:

1. **Bảng `users`**: Lưu thông tin tài khoản (`id`, `username`, `password` mã hóa BCrypt, `full_name`, `email`, `phone`, `role` ENUM `ADMIN/STAFF/CUSTOMER`, `avatar_color`, `is_active`, `is_online`, `last_seen`, `created_at`).
2. **Bảng `conversations`**: Lưu thông tin mỗi cuộc hội thoại (`id`, `customer_id` FK → `users.id`, `staff_id` FK → `users.id`, `subject`, `status` ENUM `OPEN/IN_PROGRESS/RESOLVED`, `created_at`, `updated_at`).
3. **Bảng `conversation_participants`**: Quản lý danh sách thành viên tham gia từng hội thoại (`id`, `conversation_id` FK → `conversations.id`, `user_id` FK → `users.id`, `joined_at`, `last_read_at`), có ràng buộc `UNIQUE(conversation_id, user_id)`.
4. **Bảng `messages`**: Lưu chi tiết từng tin nhắn (`id`, `conversation_id` FK → `conversations.id`, `sender_id` FK → `users.id`, `content`, `message_type` ENUM `CHAT/SYSTEM`, `status` ENUM `SENT/DELIVERED/READ`, `created_at`).

Quan hệ chính:
- Một `User` (Khách hàng) có thể có nhiều `Conversation` (1 – N).
- Một `User` (Nhân viên) có thể phụ trách nhiều `Conversation` (1 – N).
- Một `Conversation` có nhiều `Message` (1 – N) và nhiều `ConversationParticipant` (1 – N).

---

## CHƯƠNG 4: XÂY DỰNG HỆ THỐNG

### 4.1. Cấu trúc dự án
Dự án được tổ chức theo mô hình phân lớp chuẩn của Spring Boot:
- `com.supportchat.model`: Định nghĩa các thực thể JPA (`User`, `Conversation`, `ConversationParticipant`, `Message`) và các Enum.
- `com.supportchat.repository`: Các interface kế thừa `JpaRepository` thao tác với MySQL.
- `com.supportchat.dto`: Các đối tượng truyền tải dữ liệu (`ChatMessageRequest`, `ChatMessageDTO`, `ConversationSummaryDTO`, `PresenceEventDTO`, `RegisterRequest`, `CreateUserRequest`).
- `com.supportchat.security`: Cấu hình Spring Security 6, `BCryptPasswordEncoder`, `CustomUserDetailsService`, `CustomAuthenticationSuccessHandler`.
- `com.supportchat.config`: `WebSocketConfig`, `WebSocketEventListener`, `OnlineUserTracker`, `DataInitializer`, `BrowserAutoLauncher`.
- `com.supportchat.service`: Xử lý nghiệp vụ người dùng và hội thoại, kiểm tra quyền truy cập từng cuộc hội thoại.
- `com.supportchat.controller`: Các Controller MVC, REST API tải lịch sử và `ChatWebSocketController` xử lý `@MessageMapping`.

### 4.2. Cấu hình WebSocket & Bảo mật
- File `WebSocketConfig.java` triển khai `WebSocketMessageBrokerConfigurer`, mở endpoint `/ws` với SockJS, định tuyến `/app` tới `@MessageMapping` và bật broker `/topic`, `/queue`.
- File `WebSocketEventListener.java` lắng nghe `SessionConnectedEvent` và `SessionDisconnectEvent` để cập nhật trạng thái `is_online` trong MySQL và phát sự kiện tới `/topic/presence`.
- File `SecurityConfig.java` phân quyền rõ ràng: `/admin/**` chỉ dành cho `ADMIN`, `/staff/**` dành cho `STAFF` và `ADMIN`, `/customer/**` dành cho `CUSTOMER` và `ADMIN`. Đồng thời `ChatService.verifyAccess(...)` đảm bảo khách hàng chỉ xem và gửi tin nhắn trong đúng cuộc hội thoại của mình.

### 4.3. Xây dựng giao diện và phía Client
- Giao diện sử dụng tông màu chủ đạo xanh dương (`#2563EB`) kết hợp trắng (`#FFFFFF`) và thanh sidebar tối màu (`#1E293B`).
- Tập tin `chat-client.js` sử dụng thư viện `SockJS` và `STOMP` (tích hợp sẵn qua WebJars) để kết nối `/ws`, hiển thị trạng thái kết nối trực quan kèm độ trễ thời gian thực (`RTT ms` đo bằng `/app/chat.ping` ↔ `/user/queue/pong`), tự động kết nối lại sau 4 giây nếu mất mạng kèm nút **Kết nối lại**, hiển thị thông báo toast + âm thanh khi có tin nhắn mới, hiệu ứng `đang nhập...` (`Typing Indicator`), bảng chọn Emoji và chế độ Sáng/Tối.
- Tích hợp **Live STOMP / WebSocket Protocol Inspector** ngay trong giao diện chat cho phép quan sát trực tiếp từng STOMP frame (`SEND`, `MESSAGE`, `SUBSCRIBE`, `PONG`) theo thời gian thực phục vụ trình diễn và kiểm chứng cơ chế WebSocket.
- Bổ sung trang cửa hàng mô phỏng **TechGear Store** (`/shop`) kèm **Floating Live WebSocket Chat Widget** ở góc dưới phải, luồng tiếp nhận hội thoại (thông báo hệ thống realtime), đánh giá hài lòng **CSAT 1–5 sao** và luồng giám sát **Admin Live Telemetry** (`/topic/admin.events`) trên Dashboard.

---

## CHƯƠNG 5: KIỂM THỬ VÀ KẾT QUẢ

### 5.1. Kết quả kiểm thử tự động thực tế (Spring Boot Integration Test + Real WebSocket STOMP)
Hệ thống đã được biên dịch bằng Apache Maven 3.10.0 trên JDK 21.0.2 (`mvn clean package` và `mvn test`) với bộ kiểm thử tích hợp `WebSocketChatIntegrationTest` khởi chạy máy chủ Tomcat thực tế và mở đồng thời 2 kết nối WebSocket STOMP độc lập (`customer01` và `staff01`):

| STT | Kịch bản kiểm thử | Mô tả thao tác thực tế | Kết quả đạt được | Trạng thái |
| :-: | :--- | :--- | :--- | :---: |
| 1 | Build Maven & Khởi động | Chạy `mvn clean package` và `mvn test` trên JDK 21 | Biên dịch thành công (`BUILD SUCCESS`), đóng gói `customer-support-chat-1.0.0.jar`, Tomcat 10.1.36 khởi động thành công | **ĐẠT** |
| 2 | Đăng ký & Mã hóa BCrypt | Gọi `UserService.registerCustomer()` với tài khoản `testuser99` | Tài khoản được lưu với vai trò `CUSTOMER`, mật khẩu mã hóa BCrypt khớp `PasswordEncoder.matches()` | **ĐẠT** |
| 3 | Đăng nhập & Phân quyền | Đăng nhập thật qua `POST /login` (có CSRF token) với `customer01` và `admin`; truy cập `/admin/dashboard` | `customer01` bị chặn với mã `403 Forbidden`; `admin` truy cập thành công (`200 OK`) | **ĐẠT** |
| 4 | Chat WebSocket 2 chiều | Mở đồng thời 2 phiên STOMP/SockJS (`customer01` & `staff01`) tới `/ws`, gửi tin nhắn qua `/app/chat.send` | `staff01` nhận ngay tin nhắn của `customer01` và `customer01` nhận ngay phản hồi của `staff01` trên `/topic/conversation.{id}` | **ĐẠT** |
| 5 | Lưu & Tải lại lịch sử | Truy vấn `MessageRepository` và gọi `GET /api/chat/conversations/{id}/messages` | Toàn bộ tin nhắn gửi qua WebSocket được lưu vào bảng `messages` và tải lại đầy đủ | **ĐẠT** |
| 6 | Sự kiện Online/Offline | Theo dõi `WebSocketEventListener` khi 2 client kết nối và ngắt kết nối | Log ghi nhận chính xác `WebSocket connected` và `WebSocket disconnected (now offline)` cho từng phiên | **ĐẠT** |

### 5.2. Hạng mục kiểm thử trên môi trường thực tế tại máy người dùng
- **Kết nối máy chủ MySQL 8 trực tiếp (`localhost:3306`) và thao tác giao diện thủ công trên 2 trình duyệt Chrome/Edge**: Tại thời điểm kiểm thử tự động, dịch vụ MySQL và Docker chưa được khởi động trên máy tính, nên bộ kiểm thử tự động chạy trên chế độ tương thích MySQL (`MODE=MySQL`). Sinh viên cần khởi động MySQL Server (hoặc XAMPP/Laragon/Docker MySQL), chạy file `database/database.sql`, nhấn nút **Run (`▶`)** trong Visual Studio Code và chụp ảnh màn hình thực tế lưu vào thư mục `docs/images/` để bổ sung minh chứng trực quan vào báo cáo.

---

## CHƯƠNG 6: KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN

### 6.1. Kết quả đạt được
- Hiểu rõ cơ chế hoạt động của WebSocket, STOMP, SockJS và vận dụng thành công vào bài toán thực tế.
- Xây dựng hoàn chỉnh hệ thống **WebSocket Customer Support Chat System** đáp ứng đầy đủ các chức năng cho 3 vai trò Khách hàng, Nhân viên hỗ trợ và Quản trị viên.
- Tin nhắn được truyền tải hai chiều theo thời gian thực qua WebSocket và lưu trữ bền vững trong MySQL.
- Dự án có cấu trúc rõ ràng, cấu hình chạy thuận tiện bằng nút Run (`▶`), phím `F5` trên Visual Studio Code và file `run_server.bat`.

### 6.2. Hạn chế
- Hệ thống hiện sử dụng Simple In-Memory Broker của Spring, phù hợp với quy mô triển khai một máy chủ (single-node); khi mở rộng nhiều server cùng lúc cần chuyển sang Broker chuyên dụng.
- Hiện hỗ trợ gửi tin nhắn văn bản, chưa tích hợp gửi tệp đính kèm (hình ảnh, PDF) hoặc gọi thoại/video.

### 6.3. Hướng phát triển
- Tích hợp **RabbitMQ** hoặc **Redis Pub/Sub** làm external STOMP broker để hỗ trợ mở rộng hệ thống theo chiều ngang (horizontal scaling).
- Bổ sung tính năng gửi hình ảnh/tệp đính kèm, hiển thị trạng thái "đang nhập..." (typing indicator) và đánh giá chất lượng phục vụ sau khi kết thúc hội thoại.
- Tích hợp chatbot trả lời tự động các câu hỏi thường gặp (FAQ) ngoài giờ hành chính.
