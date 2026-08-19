# BÀI 5 — Gỡ lỗi phòng thủ: Self-Invocation @Async & Trôi ngữ cảnh Security

**Công nghệ:** Java 17 · Spring Boot 3.3 · Spring Security · @Async

RikkeiPay ghi Audit Log bất đồng bộ sau khi chuyển tiền. Code gốc gặp 2 lỗi; project này refactor để sửa cả hai.

---

## 1. Phân tích nguyên nhân gốc rễ

### Lỗi 1 — Self-Invocation khiến `@Async` chạy đồng bộ

Trong code gốc, `writeAuditLog()` nằm **cùng class** với `executeTransfer()` và được gọi bằng `this.writeAuditLog(...)`.

Spring hiện thực `@Async` bằng **proxy AOP**: chỉ khi lời gọi đi từ **bên ngoài** qua bean proxy thì logic bất đồng bộ mới được kích hoạt. Gọi qua `this` là gọi thẳng method nội bộ, **bỏ qua proxy** → `@Async` bị vô hiệu → method chạy đồng bộ ngay trên thread request → API bị block 2 giây.

**Cách sửa:** tách `writeAuditLog` ra một bean riêng (`AuditLogService`), rồi từ `BankTransactionService` **inject** và gọi qua tham chiếu đó. Lời gọi đi qua proxy → `@Async` có hiệu lực.

### Lỗi 2 — Trôi ngữ cảnh Thread khiến SecurityContext null

`SecurityContextHolder` mặc định lưu context trong **ThreadLocal** — gắn chặt với từng thread. Khi `@Async` đẩy việc sang **thread con** của pool, thread con là một thread hoàn toàn khác, **không có** context của thread request → `getAuthentication()` trả `null` → `NullPointerException` khi gọi `.getName()`.

**Cách sửa:** bọc executor bằng **`DelegatingSecurityContextExecutor`**. Wrapper này copy `SecurityContext` từ thread cha sang thread con trước khi chạy tác vụ. (Bổ trợ: đặt strategy `MODE_INHERITABLETHREADLOCAL`.)

---

## 2. Mã nguồn đã refactor

```
bt5-async-security/
├── pom.xml
└── src/main/
    ├── java/com/rikkeipay/
    │   ├── BankApplication.java                 # main + set INHERITABLETHREADLOCAL
    │   ├── config/
    │   │   ├── AsyncConfig.java                  # @EnableAsync + DelegatingSecurityContextExecutor
    │   │   └── SecurityConfig.java               # user teller/123456 để có context thật
    │   ├── service/
    │   │   ├── BankTransactionService.java       # KHÔNG self-invocation, inject AuditLogService
    │   │   └── AuditLogService.java              # @Async writeAuditLog (bean riêng)
    │   └── controller/TransferController.java    # POST /api/transfer
    └── resources/application.yml
```

**Điểm mấu chốt từng file:**
- `AuditLogService` — chứa `@Async("securityAwareExecutor")` cho `writeAuditLog`. Là bean riêng nên gọi từ ngoài sẽ qua proxy.
- `BankTransactionService` — inject `AuditLogService` qua constructor, gọi `auditLogService.writeAuditLog(...)` (không dùng `this`).
- `AsyncConfig` — tạo `ThreadPoolTaskExecutor` rồi bọc `DelegatingSecurityContextExecutor`, đăng ký bean tên `securityAwareExecutor`.
- `SecurityConfig` — HTTP Basic + user `teller` để `SecurityContext` có dữ liệu thật.

---

## 3. Cách chạy & minh chứng

```bash
cd bt5-async-security
mvn spring-boot:run
```

```bash
# Gọi API (Basic Auth teller/123456). Chú ý: API trả về NGAY, không đợi 2 giây.
curl -u teller:123456 -X POST "localhost:8080/api/transfer?toAccount=123456&amount=500000"
```

### Log console kỳ vọng (dán vào bài nộp)

```
10:00:00.010 [http-nio-8080-exec-1] INFO  c.r.s.BankTransactionService - [Main-Thread: http-nio-8080-exec-1] Core Banking: Transferred 500000.0 to account 123456
10:00:00.012 [http-nio-8080-exec-1] INFO  c.r.s.BankTransactionService - [Main-Thread: http-nio-8080-exec-1] API tra ket qua chuyen tien NGAY cho khach (khong doi audit log).
10:00:00.015 [audit-async-1]       INFO  c.r.s.AuditLogService        - [Audit-Thread: audit-async-1] Audit log: transaction initiated by user teller
10:00:02.017 [audit-async-1]       INFO  c.r.s.AuditLogService        - [Audit-Thread: audit-async-1] Audit log successfully written to database for transaction to 123456
```

Ba bằng chứng cần chỉ ra khi nộp:
1. **2 thread khác nhau:** dòng Core Banking chạy trên `http-nio-8080-exec-1`, còn audit log chạy trên `audit-async-1` → thực sự bất đồng bộ.
2. **Không block:** dòng "API tra ket qua ... NGAY" in ra ngay lập tức; dòng "successfully written" xuất hiện muộn hơn ~2s trên thread khác, không chặn API.
3. **Lấy được user:** audit log in `by user teller` (không null) → SecurityContext đã được truyền sang thread con.

---

## 4. Ghi chú
- Đề yêu cầu **đẩy lên GitHub và nộp link repo riêng**. Tôi không chạy `git`/mạng trong môi trường này được — bạn tạo repo và push folder `bt5-async-security` lên, rồi dán log chạy thật (thay cho log mẫu ở trên) vào bài.
- Có thể cấu hình `DelegatingSecurityContextExecutor` theo cách khác (override `AsyncConfigurer.getAsyncExecutor()`); bản này chọn cách tạo bean executor riêng để rõ ràng cho người đọc.
