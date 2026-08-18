package com.ex5.crm;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/crm-support")
public class CrmSupportController {

    private static final Pattern CUSTOMER_ID_PATTERN = Pattern.compile("\\bKH[0-9A-Z]+\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern INVOICE_ID_PATTERN = Pattern.compile("\\bHD[0-9A-Z]+\\b", Pattern.CASE_INSENSITIVE);

    private final ConversationMemory chatMemory;
    private final CrmVoucherTools crmVoucherTools;

    public CrmSupportController(ConversationMemory chatMemory, CrmVoucherTools crmVoucherTools) {
        this.chatMemory = chatMemory;
        this.crmVoucherTools = crmVoucherTools;
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        if (request == null || isBlank(request.conversationId()) || isBlank(request.message())) {
            return ResponseEntity.badRequest().body(new ChatResponse(
                    null, "Vui lòng cung cấp conversationId và nội dung tin nhắn.", null, null, null));
        }

        String conversationId = request.conversationId().trim();
        String customerId = findId(CUSTOMER_ID_PATTERN, request.message());
        if (customerId != null) {
            chatMemory.rememberCustomerId(conversationId, customerId);
        } else {
            customerId = chatMemory.getCustomerId(conversationId);
        }

        String invoiceId = findId(INVOICE_ID_PATTERN, request.message());
        if (customerId == null) {
            return ResponseEntity.ok(new ChatResponse(conversationId,
                    "Để áp dụng voucher, bạn vui lòng cung cấp mã khách hàng (ví dụ KH888) hoặc số điện thoại đã đăng ký.",
                    null, invoiceId, null));
        }
        if (invoiceId == null) {
            return ResponseEntity.ok(new ChatResponse(conversationId,
                    "Mình đã xác định khách hàng " + customerId + ". Vui lòng cho mình mã hóa đơn cần áp dụng voucher.",
                    customerId, null, null));
        }

        GetCustomerVouchersResponse vouchers = crmVoucherTools.getCustomerVouchers(
                new GetCustomerVouchersRequest(customerId));
        if (!vouchers.success()) {
            return ResponseEntity.ok(new ChatResponse(conversationId, vouchers.message(), customerId, invoiceId, null));
        }
        VoucherDto bestVoucher = vouchers.vouchers().stream()
                .max(Comparator.comparing(VoucherDto::discountPercent))
                .orElseThrow();
        ApplyVoucherToInvoiceResponse applied = crmVoucherTools.applyVoucherToInvoice(
                new ApplyVoucherToInvoiceRequest(invoiceId, bestVoucher.code()));
        if (!applied.success()) {
            return ResponseEntity.ok(new ChatResponse(conversationId, applied.message(), customerId, invoiceId, bestVoucher.code()));
        }
        String answer = "Đã áp dụng mã " + applied.voucherCode() + " giảm "
                + applied.discountPercent().stripTrailingZeros().toPlainString() + "% vào hóa đơn "
                + applied.invoiceId() + " thành công.";
        return ResponseEntity.ok(new ChatResponse(conversationId, answer, customerId, invoiceId, applied.voucherCode()));
    }

    private String findId(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text.toUpperCase(Locale.ROOT));
        return matcher.find() ? matcher.group().toUpperCase(Locale.ROOT) : null;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
