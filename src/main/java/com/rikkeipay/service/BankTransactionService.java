package com.rikkeipay.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Service xử lý nghiệp vụ chuyển tiền.
 *
 * Điểm sửa quan trọng: KHÔNG còn gọi this.writeAuditLog(...) (self-invocation).
 * Thay vào đó INJECT AuditLogService (một bean khác) và gọi qua tham chiếu đó,
 * nên lời gọi đi qua proxy AOP -> @Async trong AuditLogService thực sự chạy bất
 * đồng bộ trên thread pool riêng, không block luồng API chính.
 */
@Service
public class BankTransactionService {

    private static final Logger log = LoggerFactory.getLogger(BankTransactionService.class);

    private final AuditLogService auditLogService;

    // Inject bean AuditLogService qua constructor (gọi ngoài -> qua proxy -> @Async có hiệu lực)
    public BankTransactionService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    public void executeTransfer(String toAccount, double amount) {
        // Nghiệp vụ xử lý chuyển tiền trong Core Banking DB...
        log.info("[Main-Thread: {}] Core Banking: Transferred {} to account {}",
                Thread.currentThread().getName(), amount, toAccount);

        // Gọi ghi audit log BẤT ĐỒNG BỘ qua bean khác (KHÔNG dùng this)
        auditLogService.writeAuditLog(toAccount, amount);

        log.info("[Main-Thread: {}] API tra ket qua chuyen tien NGAY cho khach (khong doi audit log).",
                Thread.currentThread().getName());
    }
}
