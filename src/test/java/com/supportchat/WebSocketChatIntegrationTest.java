package com.supportchat;

import com.supportchat.dto.ChatMessageDTO;
import com.supportchat.dto.ChatMessageRequest;
import com.supportchat.dto.RegisterRequest;
import com.supportchat.model.Conversation;
import com.supportchat.model.Message;
import com.supportchat.model.Role;
import com.supportchat.model.User;
import com.supportchat.repository.ConversationRepository;
import com.supportchat.repository.MessageRepository;
import com.supportchat.repository.UserRepository;
import com.supportchat.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.web.socket.sockjs.client.SockJsClient;
import org.springframework.web.socket.sockjs.client.Transport;
import org.springframework.web.socket.sockjs.client.WebSocketTransport;

import java.lang.reflect.Type;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketChatIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String loginAndGetSessionCookie(String username, String password) throws Exception {
        String baseUrl = "http://localhost:" + port;
        java.net.http.HttpClient http = java.net.http.HttpClient.newBuilder()
                .followRedirects(java.net.http.HttpClient.Redirect.NEVER)
                .build();

        // 1. Lấy trang login để lấy CSRF token & session ban đầu
        java.net.http.HttpRequest getLogin = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/login"))
                .GET()
                .build();
        java.net.http.HttpResponse<String> loginPage = http.send(getLogin, java.net.http.HttpResponse.BodyHandlers.ofString());
        String body = loginPage.body();
        String marker = "name=\"_csrf\" value=\"";
        int idx = body.indexOf(marker);
        assertThat(idx).isGreaterThan(-1);
        int end = body.indexOf("\"", idx + marker.length());
        String csrfToken = body.substring(idx + marker.length(), end);

        List<String> initialCookies = loginPage.headers().allValues("set-cookie");
        assertThat(initialCookies).isNotEmpty();
        String initialCookieHeader = initialCookies.get(0).split(";")[0];

        // 2. Gửi POST /login
        String formBody = "username=" + java.net.URLEncoder.encode(username, java.nio.charset.StandardCharsets.UTF_8)
                + "&password=" + java.net.URLEncoder.encode(password, java.nio.charset.StandardCharsets.UTF_8)
                + "&_csrf=" + java.net.URLEncoder.encode(csrfToken, java.nio.charset.StandardCharsets.UTF_8);

        java.net.http.HttpRequest postLogin = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Cookie", initialCookieHeader)
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(formBody))
                .build();
        java.net.http.HttpResponse<String> response = http.send(postLogin, java.net.http.HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(302);
        String location = response.headers().firstValue("location").orElse("");
        assertThat(location).doesNotContain("error");

        List<String> authCookies = response.headers().allValues("set-cookie");
        assertThat(authCookies).isNotEmpty();
        return authCookies.get(0).split(";")[0];
    }

    private WebSocketStompClient createStompClient() {
        List<Transport> transports = List.of(new WebSocketTransport(new StandardWebSocketClient()));
        SockJsClient sockJsClient = new SockJsClient(transports);
        WebSocketStompClient stompClient = new WebSocketStompClient(sockJsClient);
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
        return stompClient;
    }

    @Test
    void testRegisterAndBCryptEncryption() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("testuser99");
        req.setFullName("Nguyễn Kiểm Thử");
        req.setEmail("testuser99@example.com");
        req.setPhone("0909999999");
        req.setPassword("matkhau123");
        req.setConfirmPassword("matkhau123");

        User created = userService.registerCustomer(req);
        assertThat(created.getId()).isNotNull();
        assertThat(created.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(created.getPassword()).isNotEqualTo("matkhau123");
        assertThat(passwordEncoder.matches("matkhau123", created.getPassword())).isTrue();
    }

    @Test
    void testRoleBasedAccessControl() throws Exception {
        String customerCookie = loginAndGetSessionCookie("customer01", "123456");
        String adminCookie = loginAndGetSessionCookie("admin", "123456");

        HttpHeaders custHeaders = new HttpHeaders();
        custHeaders.add(HttpHeaders.COOKIE, customerCookie);
        ResponseEntity<String> forbiddenResp = restTemplate.exchange(
                "http://localhost:" + port + "/admin/dashboard",
                HttpMethod.GET,
                new HttpEntity<>(custHeaders),
                String.class);
        assertThat(forbiddenResp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.add(HttpHeaders.COOKIE, adminCookie);
        ResponseEntity<String> okResp = restTemplate.exchange(
                "http://localhost:" + port + "/admin/dashboard",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders),
                String.class);
        assertThat(okResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(okResp.getBody()).contains("Bảng điều khiển Quản trị viên");
    }

    @Test
    void testRealTimeTwoWayWebSocketChatAndPersistence() throws Exception {
        // 1. Hai phiên đăng nhập độc lập: Khách hàng (customer01) và Nhân viên (staff01)
        String customerCookie = loginAndGetSessionCookie("customer01", "123456");
        String staffCookie = loginAndGetSessionCookie("staff01", "123456");

        User customer = userRepository.findByUsername("customer01").orElseThrow();
        List<Conversation> convs = conversationRepository.findByCustomerIdOrderByUpdatedAtDesc(customer.getId());
        assertThat(convs).isNotEmpty();
        Long convId = convs.get(0).getId();

        // 2. Kết nối 2 STOMP WebSocket client thật đến /ws
        WebSocketStompClient customerClient = createStompClient();
        WebSocketStompClient staffClient = createStompClient();

        WebSocketHttpHeaders custWsHeaders = new WebSocketHttpHeaders();
        custWsHeaders.add(HttpHeaders.COOKIE, customerCookie);

        WebSocketHttpHeaders staffWsHeaders = new WebSocketHttpHeaders();
        staffWsHeaders.add(HttpHeaders.COOKIE, staffCookie);

        String wsUrl = "ws://localhost:" + port + "/ws";
        StompSession customerSession = customerClient
                .connectAsync(wsUrl, custWsHeaders, new StompSessionHandlerAdapter() {})
                .get(10, TimeUnit.SECONDS);
        StompSession staffSession = staffClient
                .connectAsync(wsUrl, staffWsHeaders, new StompSessionHandlerAdapter() {})
                .get(10, TimeUnit.SECONDS);

        assertThat(customerSession.isConnected()).isTrue();
        assertThat(staffSession.isConnected()).isTrue();

        // 3. Cả hai cùng subscribe vào /topic/conversation.{convId}
        CompletableFuture<ChatMessageDTO> staffReceivedFromCustomer = new CompletableFuture<>();
        CompletableFuture<ChatMessageDTO> customerReceivedFromStaff = new CompletableFuture<>();

        staffSession.subscribe("/topic/conversation." + convId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDTO.class;
            }
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                ChatMessageDTO dto = (ChatMessageDTO) payload;
                if ("customer01".equals(dto.getSenderUsername())) {
                    staffReceivedFromCustomer.complete(dto);
                }
            }
        });

        customerSession.subscribe("/topic/conversation." + convId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDTO.class;
            }
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                ChatMessageDTO dto = (ChatMessageDTO) payload;
                if ("staff01".equals(dto.getSenderUsername())) {
                    customerReceivedFromStaff.complete(dto);
                }
            }
        });

        // Chờ ngắn để broker hoàn tất đăng ký subscription
        Thread.sleep(300);

        // 4. Khách hàng gửi tin nhắn -> Nhân viên nhận ngay lập tức
        ChatMessageRequest custReq = new ChatMessageRequest();
        custReq.setConversationId(convId);
        custReq.setContent("Xin chào nhân viên, tôi đang kiểm thử WebSocket hai chiều!");
        customerSession.send("/app/chat.send", custReq);

        ChatMessageDTO receivedByStaff = staffReceivedFromCustomer.get(10, TimeUnit.SECONDS);
        assertThat(receivedByStaff.getContent()).isEqualTo("Xin chào nhân viên, tôi đang kiểm thử WebSocket hai chiều!");
        assertThat(receivedByStaff.getSenderUsername()).isEqualTo("customer01");

        // 5. Nhân viên trả lời -> Khách hàng nhận ngay lập tức
        ChatMessageRequest staffReq = new ChatMessageRequest();
        staffReq.setConversationId(convId);
        staffReq.setContent("Chào bạn, nhân viên đã nhận được tin nhắn thời gian thực!");
        staffSession.send("/app/chat.send", staffReq);

        ChatMessageDTO receivedByCustomer = customerReceivedFromStaff.get(10, TimeUnit.SECONDS);
        assertThat(receivedByCustomer.getContent()).isEqualTo("Chào bạn, nhân viên đã nhận được tin nhắn thời gian thực!");
        assertThat(receivedByCustomer.getSenderUsername()).isEqualTo("staff01");

        // 6. Kiểm tra tin nhắn đã được lưu vào Database & tải lại qua API lịch sử
        List<Message> savedMessages = messageRepository.findByConversationIdOrderByCreatedAtAsc(convId);
        assertThat(savedMessages)
                .extracting(Message::getContent)
                .contains(
                        "Xin chào nhân viên, tôi đang kiểm thử WebSocket hai chiều!",
                        "Chào bạn, nhân viên đã nhận được tin nhắn thời gian thực!"
                );

        HttpHeaders histHeaders = new HttpHeaders();
        histHeaders.add(HttpHeaders.COOKIE, customerCookie);
        ResponseEntity<ChatMessageDTO[]> historyResp = restTemplate.exchange(
                "http://localhost:" + port + "/api/chat/conversations/" + convId + "/messages",
                HttpMethod.GET,
                new HttpEntity<>(histHeaders),
                ChatMessageDTO[].class);
        assertThat(historyResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(historyResp.getBody()).isNotNull();
        assertThat(historyResp.getBody().length).isGreaterThanOrEqualTo(5);

        customerSession.disconnect();
        staffSession.disconnect();
    }
}
