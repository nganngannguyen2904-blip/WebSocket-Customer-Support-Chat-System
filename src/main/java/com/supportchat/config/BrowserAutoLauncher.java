package com.supportchat.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.awt.Desktop;
import java.net.URI;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Tự động mở trình duyệt mặc định tại http://localhost:8080
 * CHỈ KHI Spring Boot & Tomcat đã khởi động thành công hoàn toàn
 * (ApplicationReadyEvent) và không mở lặp lại nhiều lần.
 */
@Component
public class BrowserAutoLauncher {

    private static final Logger log = LoggerFactory.getLogger(BrowserAutoLauncher.class);
    private static final AtomicBoolean LAUNCHED = new AtomicBoolean(false);

    @Value("${app.browser.auto-open:true}")
    private boolean autoOpen;

    @Value("${app.browser.url:http://localhost:8080}")
    private String url;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        log.info("============================================================");
        log.info("  WEBSOCKET CUSTOMER SUPPORT CHAT SYSTEM DA SAN SANG!");
        log.info("  Truy cap tai: {}", url);
        log.info("============================================================");

        if (!autoOpen || !LAUNCHED.compareAndSet(false, true)) {
            return;
        }

        // Chạy trên luồng riêng nhẹ nhàng để không chặn luồng chính của Spring Boot
        Thread launcher = new Thread(() -> {
            try {
                Thread.sleep(500);
                String os = System.getProperty("os.name", "").toLowerCase();
                if (os.contains("win")) {
                    try {
                        new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
                    } catch (Exception ex) {
                        new ProcessBuilder("cmd", "/c", "start", "", url).start();
                    }
                } else if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(new URI(url));
                }
                log.info("Da tu dong mo trinh duyet tai {}", url);
            } catch (Exception e) {
                log.warn("Khong the tu dong mo trinh duyet ({}). Vui long mo thu cong: {}", e.getMessage(), url);
            }
        }, "browser-auto-launcher");
        launcher.setDaemon(true);
        launcher.start();
    }
}
