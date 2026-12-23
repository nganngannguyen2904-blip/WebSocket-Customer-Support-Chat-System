# GIẢI THÍCH CƠ CHẾ HOẠT ĐỘNG WEBSOCKET & STOMP TRONG DỰ ÁN

## 1. WebSocket là gì?

**WebSocket** (RFC 6455) là một giao thức truyền thông mạng cung cấp kênh giao tiếp **hai chiều toàn phần (full-duplex)** trên một kết nối TCP duy nhất giữa trình duyệt (Client) và máy chủ (Server).

Khác với HTTP truyền thống (chỉ Client gửi yêu cầu, Server mới được trả lời rồi đóng kết nối), sau khi hoàn tất quá trình bắt tay (**WebSocket Handshake**) qua HTTP Upgrade (`101 Switching Protocols`), cả Client và Server đều có thể chủ động đẩy dữ liệu cho nhau bất cứ lúc nào với độ trễ rất thấp.

---

## 2. So sánh HTTP, Polling và WebSocket

| Tiêu chí | HTTP Request/Response | Short/Long Polling | WebSocket |
| :--- | :--- | :--- | :--- |
| Chiều truyền dữ liệu | Một chiều (Client → Server) | Giả lập hai chiều | Hai chiều thực sự (Full-duplex) |
| Kết nối TCP | Mở/đóng liên tục theo từng request | Lặp lại liên tục theo chu kỳ | Duy trì 1 kết nối TCP bền vững |
| Overhead (Header) | Lớn (mỗi request gửi lại toàn bộ HTTP headers & Cookie) | Rất lớn khi nhiều người dùng | Rất nhỏ (chỉ vài byte framing) |
| Độ trễ tin nhắn | Cao (chỉ cập nhật khi tải lại trang) | Trung bình (phụ thuộc chu kỳ poll) | Tức thì (real-time, mili-giây) |
| Phù hợp cho Chat? | Không | Kém hiệu quả, tốn tài nguyên | Lý tưởng |

---

## 3. STOMP và SockJS là gì?

### 3.1. STOMP (Simple Text Oriented Messaging Protocol)
WebSocket thuần chỉ định nghĩa việc truyền chuỗi văn bản hoặc byte thô, không định nghĩa cấu trúc định tuyến tin nhắn (như gửi đến phòng chat nào, ai nhận, loại sự kiện gì).
**STOMP** là giao thức con (sub-protocol) chạy trên WebSocket, cung cấp các lệnh rõ ràng như `CONNECT`, `SUBSCRIBE`, `SEND`, `UNSUBSCRIBE`, `DISCONNECT` theo mô hình **Publish / Subscribe** (Pub/Sub).

### 3.2. SockJS
**SockJS** là thư viện giúp tạo kết nối giống WebSocket và tự động chuyển sang cơ chế dự phòng (XHR-streaming, XHR-polling) nếu trình duyệt cũ hoặc tường lửa/proxy chặn WebSocket thuần.

---

## 4. Kiến trúc WebSocket trong dự án Spring Boot này

### 4.1. Cấu hình tại Server (`WebSocketConfig.java`)
- **Endpoint kết nối**: `/ws` (có bật `.withSockJS()`).
- **Application Destination Prefix**: `/app` — mọi tin nhắn Client gửi lên có tiền tố `/app/...` sẽ được định tuyến vào các hàm `@MessageMapping` trong Controller.
- **Simple Message Broker**: `/topic` (phát broadcast cho nhiều người đăng ký) và `/queue` (gửi riêng cho từng người dùng qua prefix `/user`).

### 4.2. Các kênh (Destinations) sử dụng trong hệ thống

| Hướng | Destination | Mục đích |
| :--- | :--- | :--- |
| Client → Server | `/app/chat.send` | Gửi tin nhắn mới (`conversationId`, `content`) |
| Client → Server | `/app/chat.read` | Đánh dấu đã đọc tin nhắn trong cuộc hội thoại |
| Client → Server | `/app/chat.typing` | Phát trạng thái đang nhập (`typing: true/false`) |
| Client → Server | `/app/chat.ping` | Gửi gói Ping kèm timestamp để đo độ trễ RTT (`ms`) trên WebSocket |
| Server → Client | `/topic/conversation.{id}` | Phát tin nhắn mới & thông báo hệ thống (nhân viên tham gia, đánh giá CSAT) |
| Server → Client | `/topic/conversation.{id}.read` | Cập nhật trạng thái tin nhắn từ `Đã gửi` sang `Đã đọc` |
| Server → Client | `/topic/conversation.{id}.typing` | Hiển thị hiệu ứng 3 chấm `"đang nhập..."` theo thời gian thực |
| Server → Client | `/topic/conversation.{id}.status` | Đồng bộ tức thì khi hội thoại chuyển sang `RESOLVED` (hiển thị bảng đánh giá 1–5 sao) |
| Server → Client | `/topic/staff.notifications` | Thông báo tin nhắn mới cho toàn bộ nhân viên hỗ trợ |
| Server → Client | `/topic/staff.conversations` | Cập nhật danh sách hội thoại của nhân viên khi có hội thoại mới hoặc đổi trạng thái |
| Server → Client | `/user/queue/notifications` | Thông báo riêng cho khách hàng khi nhân viên phản hồi |
| Server → Client | `/user/queue/pong` | Trả về gói Pong tính độ trễ thời gian thực (`ms`) |
| Server → Client | `/topic/presence` | Phát sự kiện Online/Offline thời gian thực khi kết nối/ngắt kết nối WebSocket |
| Server → Client | `/topic/admin.events` | Luồng telemetry trực tiếp lên Dashboard Quản trị viên (kết nối, tin nhắn, tiếp nhận, CSAT) |

---

## 5. Luồng gửi và nhận tin nhắn thực tế

1. **Khách hàng đăng nhập** qua Spring Security (tạo phiên đăng nhập `JSESSIONID`).
2. **Mở trang chat**: `chat-client.js` khởi tạo `new SockJS('/ws')` và `Stomp.over(socket)`.
3. **Handshake & Subscribe**: Sau khi kết nối thành công, Client đăng ký lắng nghe `/topic/conversation.{id}`, `/topic/presence` và kênh thông báo cá nhân. `WebSocketEventListener` ghi nhận người dùng đang **Trực tuyến** và phát sự kiện lên `/topic/presence`.
4. **Khách hàng gửi tin nhắn**: Client gọi `stompClient.send('/app/chat.send', {}, JSON.stringify({ conversationId, content }))`.
5. **Xử lý ở Backend (`ChatWebSocketController`)**:
   - Xác thực `Principal` từ phiên Spring Security.
   - Gọi `ChatService.saveMessage(...)` để kiểm tra quyền tham gia hội thoại và lưu bản ghi `Message` vào bảng `messages` trong **MySQL**.
   - Dùng `SimpMessagingTemplate.convertAndSend("/topic/conversation." + id, savedMessage)` phát tin nhắn xuống trình duyệt của cả khách hàng và nhân viên.
6. **Nhân viên nhận & trả lời**: Giao diện nhân viên hiển thị tin nhắn tức thì không cần tải lại trang. Khi nhân viên trả lời, luồng tương tự diễn ra theo chiều ngược lại và khách hàng nhận ngay lập tức.
