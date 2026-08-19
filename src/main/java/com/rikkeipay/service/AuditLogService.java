package com.rikkeipay.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Service ghi Audit Log BẤT ĐỒNG BỘ — được TÁCH RIÊNG khỏi BankTransactionService.
 *
 * === SỬA LỖI 1: Self-Invocation ===
 * Ở code gốc, writeAuditLog() nằm CÙNG class và được gọi bằng this.writeAuditLog(...).
 * Khi gọi qua "this", lời gọi KHÔNG đi qua proxy AOP của Spring, nên annotation
 * @Async bị bỏ qua -> phương thức chạy ĐỒNG BỘ ngay trên thread của request
 * (block API 2 giây). Bằng cách tách sang bean khác và gọi từ ngoài, lời gọi sẽ
 * đi qua proxy -> @Async có hiệu lực -> chạy trên thread pool riêng.
 *
 * === SỬA LỖI 2: Trôi ngữ cảnh Security ===
 * Mặc định, SecurityContext lưu theo từng thread (ThreadLocal). Khi @Async đẩy
 * việc sang thread con, thread con KHÔNG có SecurityContext -> getAuthentication()
 * trả null -> NullPointerException. Ta khắc phục bằng cách cấu hình executor bọc
 * DelegatingSecurityContextExecutor (xem AsyncConfig) để COPY context của thread
 * cha sang thread con.
 */
@Service
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    @Async("securityAwareExecutor")
    public void writeAuditLog(String toAccount, double amount) {
        // Nhờ DelegatingSecurityContextExecutor, thread con này ĐÃ có SecurityContext
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String currentUser = (auth != null) ? auth.getName() : "UNKNOWN";

        log.info("[Audit-Thread: {}] Audit log: transaction initiated by user {}",
                Thread.currentThread().getName(), currentUser);

        // Giả lập tiến trình ghi Audit Log tốn thời gian
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        log.info("[Audit-Thread: {}] Audit log successfully written to database for transaction to {}",
                Thread.currentThread().getName(), toAccount);
    }
}
