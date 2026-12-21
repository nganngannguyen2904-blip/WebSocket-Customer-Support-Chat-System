# WEBSOCKET CUSTOMER SUPPORT CHAT SYSTEM

Website hỗ trợ khách hàng trực tuyến theo thời gian thực sử dụng **Java 21**, **Spring Boot 3**, **Spring WebSocket (STOMP + SockJS)**, **Spring Security**, **Spring Data JPA**, **MySQL**, **Thymeleaf** và **Bootstrap 5**.

---

## 1. Giới thiệu & Chức năng chính

### Khách hàng (`CUSTOMER`)
- Đăng ký tài khoản mới, đăng nhập, đăng xuất (mật khẩu mã hóa BCrypt).
- Xem trang chủ hỗ trợ, tạo mới hoặc tiếp tục các cuộc hội thoại hỗ trợ.
- Gửi và nhận tin nhắn hai chiều **theo thời gian thực** qua WebSocket (không tải lại trang).
- Hiển thị thời gian gửi, trạng thái kết nối WebSocket (`Đã kết nối` / `Mất kết nối` + nút `Kết nối lại`), trạng thái tin nhắn (`Đã gửi` / `Đã đọc`).
- Nhận thông báo toast khi nhân viên phản hồi và xem lại toàn bộ lịch sử trò chuyện lưu trong MySQL.

### Nhân viên hỗ trợ (`STAFF`)
- Xem danh sách khách hàng cần hỗ trợ, lọc theo trạng thái (`Tất cả`, `Đang mở`, `Đã xong`).
- Theo dõi trạng thái khách hàng **Trực tuyến / Ngoại tuyến** theo thời gian thực qua WebSocket presence.
- Chọn khách hàng để nhắn tin trực tiếp hai chiều, xử lý đồng thời nhiều cuộc hội thoại.
- Nhận thông báo tức thì khi khách hàng gửi tin nhắn mới hoặc tạo yêu cầu mới.
- Đánh dấu hội thoại đã giải quyết hoặc mở lại.

### Quản trị viên (`ADMIN`)
- Dashboard thống kê tổng số khách hàng, nhân viên, cuộc hội thoại, tin nhắn và khách hàng đang trực tuyến.
- Quản lý tài khoản người dùng/nhân viên: thêm tài khoản mới, thay đổi vai trò (`ADMIN`, `STAFF`, `CUSTOMER`), khóa/mở khóa tài khoản.
- Xem toàn bộ lịch sử trò chuyện của hệ thống từ cơ sở dữ liệu MySQL.

---

## 2. Công nghệ sử dụng

| Thành phần | Công nghệ |
| :--- | :--- |
| Ngôn ngữ & Runtime | Java 21 (JDK 21) |
| Backend Framework | Spring Boot 3.4.3 |
| Real-time Messaging | Spring WebSocket, STOMP, SockJS |
| Bảo mật | Spring Security 6, BCryptPasswordEncoder |
| ORM & Database | Spring Data JPA, Hibernate, MySQL 8 |
| Giao diện | Thymeleaf, HTML5, CSS3, JavaScript (ES6), Bootstrap 5.3, Bootstrap Icons |
| Build Tool | Apache Maven |
| IDE | Visual Studio Code |

---

## 3. Cấu trúc thư mục

```text
customer-support-chat/
├── .vscode/
│   ├── launch.json                      # Cấu hình nhấn RUN (▶) và F5 Debug trong VS Code
│   ├── tasks.json                       # Maven build & run tasks
│   └── settings.json                    # Cấu hình Java/Maven cho VS Code
├── database/
│   └── database.sql                     # Script khởi tạo database & dữ liệu mẫu MySQL
├── docs/
│   ├── BaoCaoDoAn.docx                  # Báo cáo đồ án đầy đủ 6 chương (Word)
│   ├── BaoCaoDoAn.md                    # Bản Markdown của báo cáo đồ án
│   ├── README_WebSocket.md              # Tài liệu giải thích chi tiết cơ chế WebSocket & STOMP
│   └── images/                          # Hình ảnh minh họa & kết quả kiểm thử
├── src/
│   └── main/
│       ├── java/com/supportchat/
│       │   ├── CustomerSupportChatApplication.java
│       │   ├── config/                  # WebSocketConfig, EventListener, BrowserAutoLauncher, DataInitializer
│       │   ├── controller/              # Auth, Customer, Staff, Admin, ChatRest, ChatWebSocket
│       │   ├── dto/                     # Request & Response DTOs
│       │   ├── model/                   # JPA Entities: User, Conversation, Participant, Message
│       │   ├── repository/              # Spring Data JPA Repositories
│       │   ├── security/                # Spring Security Config & UserDetails
│       │   └── service/                 # UserService, ChatService
│       └── resources/
│           ├── application.properties
│           ├── static/css/style.css
│           ├── static/js/chat-client.js
│           └── templates/               # 9+ màn hình Thymeleaf (Login, Register, Customer, Staff, Admin)
├── application.properties.example       # File cấu hình mẫu (không chứa mật khẩu thật)
├── .gitignore
├── pom.xml
├── run_server.bat                       # Script kiểm tra môi trường & khởi động nhanh trên Windows
└── README.md
```

---

## 4. Cấu hình Database (Chạy ngay KHÔNG cần cài MySQL, hoặc dùng MySQL Server)

- **Mặc định (Chạy ngay trong VS Code)**: Dự án sử dụng **H2 Embedded Database ở chế độ tương thích MySQL (`MODE=MySQL`)**, tự động lưu dữ liệu bền vững vào thư mục cục bộ `./data/customer_support_chat.mv.db`. Bạn chỉ cần nhấn **Run (`▶`)** là chạy ngay lập tức, không cần cài hay bật MySQL Server!
- **Khi muốn dùng MySQL Server thật (`localhost:3306`)**:
  1. Bật MySQL Server và chạy file `database/database.sql`.
  2. Chạy ứng dụng với profile `mysql`: `--spring.profiles.active=mysql` (và cấu hình mật khẩu nếu cần trong `src/main/resources/application-local.properties`).

---

## 5. Hướng dẫn chạy dự án (3 cách)

### Cách 1 (Khuyên dùng): Nhấn nút RUN (▶) trong Visual Studio Code
1. Mở thư mục dự án bằng **Visual Studio Code** (cài đặt *Extension Pack for Java* và *Spring Boot Extension Pack*).
2. Mở file `src/main/java/com/supportchat/CustomerSupportChatApplication.java`.
3. Nhấn nút **Run** (`▶`) ngay phía trên hàm `main(String[] args)`.
4. Spring Boot sẽ tự kết nối MySQL, khởi động Tomcat và **tự động mở trình duyệt tại `http://localhost:8080`** ngay khi hệ thống sẵn sàng.

### Cách 2: Nhấn `F5` để chạy Debug trong Visual Studio Code
1. Nhấn phím **`F5`** (hoặc vào mục **Run and Debug** chọn `Run Customer Support Chat (Spring Boot)`).
2. Đặt breakpoint tại `ChatWebSocketController.java` hoặc bất kỳ service nào để theo dõi luồng WebSocket trực tiếp.

### Cách 3: Chạy file `run_server.bat`
1. Nhấp đúp vào file `run_server.bat` tại thư mục gốc dự án (hoặc chạy `.\run_server.bat` trong Terminal).
2. Script sẽ tự kiểm tra Java, Maven, cổng MySQL `3306`, sau đó khởi động Spring Boot và tự mở trình duyệt tại `http://localhost:8080`.

---

## 6. Tài khoản đăng nhập mẫu

Mật khẩu chung cho tất cả tài khoản mẫu là: **`123456`** (lưu dạng BCrypt trong MySQL).

| Vai trò | Tên đăng nhập | Mật khẩu | Họ và tên |
| :--- | :--- | :--- | :--- |
| **ADMIN** | `admin` | `123456` | Quản trị viên Hệ thống |
| **STAFF** | `staff01` | `123456` | Nguyễn Minh Anh |
| **STAFF** | `staff02` | `123456` | Trần Quốc Bảo |
| **CUSTOMER** | `customer01` | `123456` | Lê Thị Thu Hà |
| **CUSTOMER** | `customer02` | `123456` | Phạm Văn Nam |

---

## 7. Cách kiểm chứng WebSocket hoạt động hai chiều

1. Mở **Trình duyệt 1** (Chrome thường) tại `http://localhost:8080`, đăng nhập bằng `customer01` / `123456`, vào trang **Hỗ trợ trực tuyến**.
2. Mở **Trình duyệt 2** (Chrome Ẩn danh / Edge) tại `http://localhost:8080`, đăng nhập bằng `staff01` / `123456`.
3. Quan sát badge **Đã kết nối WebSocket** màu xanh lá ở cả 2 trình duyệt và chấm xanh **Trực tuyến** bên cạnh tên khách hàng.
4. Gửi tin nhắn từ phía `customer01` → tin nhắn xuất hiện **ngay lập tức** bên cửa sổ `staff01` không cần tải lại trang.
5. Trả lời từ phía `staff01` → tin nhắn xuất hiện **ngay lập tức** bên cửa sổ `customer01`.
6. Nhấn `F5` tải lại trang hoặc đăng xuất rồi đăng nhập lại → toàn bộ lịch sử tin nhắn vẫn được giữ nguyên từ MySQL.

---

## 8. Đưa dự án lên GitHub

```bash
git init
git add .
git commit -m "Hoan thien do an WebSocket Customer Support Chat System"
git branch -M main
git remote add origin https://github.com/<TEN_GITHUB_CUA_BAN>/customer-support-chat.git
git push -u origin main
```
