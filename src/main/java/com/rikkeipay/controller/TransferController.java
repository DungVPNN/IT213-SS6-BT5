package com.rikkeipay.controller;

import com.rikkeipay.service.BankTransactionService;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller để kích hoạt lệnh chuyển tiền và quan sát log bất đồng bộ.
 *
 * Gọi thử (HTTP Basic user teller/123456):
 *   curl -u teller:123456 -X POST "localhost:8080/api/transfer?toAccount=123456&amount=500000"
 *
 * Kỳ vọng: API trả về NGAY (không đợi 2s), còn audit log chạy ở thread khác và
 * vẫn lấy được user "teller".
 */
@RestController
@RequestMapping("/api")
public class TransferController {

    private final BankTransactionService bankTransactionService;

    public TransferController(BankTransactionService bankTransactionService) {
        this.bankTransactionService = bankTransactionService;
    }

    @PostMapping("/transfer")
    public String transfer(@RequestParam String toAccount, @RequestParam double amount) {
        bankTransactionService.executeTransfer(toAccount, amount);
        return "Giao dich chuyen tien da duoc tiep nhan. Audit log dang ghi bat dong bo.";
    }
}
