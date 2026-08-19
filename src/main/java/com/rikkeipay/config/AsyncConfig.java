package com.rikkeipay.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutor;

import java.util.concurrent.Executor;

/**
 * Cấu hình Thread Pool cho @Async + truyền SecurityContext sang thread con.
 *
 * === Giải quyết LỖI 2 (trôi ngữ cảnh Security) ===
 * SecurityContext mặc định lưu theo ThreadLocal của từng thread. Khi @Async đẩy
 * việc sang thread con của pool, thread con không có context -> null.
 *
 * Cách xử lý: bọc executor gốc bằng DelegatingSecurityContextExecutor. Wrapper
 * này tự động COPY SecurityContext của thread cha (thread request) sang thread
 * con TRƯỚC khi chạy tác vụ, và dọn dẹp sau khi xong. Nhờ đó SecurityContextHolder
 * trong writeAuditLog() lấy được đúng user, không còn NullPointerException.
 */
@Configuration
@EnableAsync   // Bật cơ chế xử lý @Async
public class AsyncConfig {

    /** Thread pool gốc để chạy các tác vụ bất đồng bộ. */
    private Executor buildBaseExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("audit-async-");
        executor.initialize();
        return executor;
    }

    /**
     * Executor "security-aware": bọc pool gốc để tự truyền SecurityContext.
     * Tên bean "securityAwareExecutor" trùng với giá trị trong @Async(...) ở AuditLogService.
     */
    @Bean(name = "securityAwareExecutor")
    public TaskExecutor securityAwareExecutor() {
        Executor base = buildBaseExecutor();
        DelegatingSecurityContextExecutor delegating = new DelegatingSecurityContextExecutor(base);
        // Bọc lại dưới dạng TaskExecutor để Spring dùng cho @Async
        return delegating::execute;
    }
}
