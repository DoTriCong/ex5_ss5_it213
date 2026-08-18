package com.ex5.crm;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CrmVoucherTools {

    private final Map<String, List<VoucherDto>> vouchersByCustomer = new ConcurrentHashMap<>();
    private final Map<String, Invoice> invoices = new ConcurrentHashMap<>();

    public CrmVoucherTools() {
        vouchersByCustomer.put("KH888", List.of(
                new VoucherDto("VIP20", new BigDecimal("20"), LocalDate.now().plusDays(30)),
                new VoucherDto("WELCOME10", new BigDecimal("10"), LocalDate.now().plusDays(10))));
        invoices.put("HD999", new Invoice("HD999", "KH888", InvoiceStatus.UNPAID));
        invoices.put("HDPAID", new Invoice("HDPAID", "KH888", InvoiceStatus.PAID));
    }

    @Tool(description = "Tra cứu các voucher còn hạn của khách hàng theo customerId. "
            + "Chỉ gọi sau khi đã có customerId; không tự đoán danh tính khách hàng.")
    public GetCustomerVouchersResponse getCustomerVouchers(GetCustomerVouchersRequest request) {
        if (request == null || isBlank(request.customerId())) {
            return GetCustomerVouchersResponse.failure("Thiếu mã khách hàng để tra cứu voucher.");
        }
        List<VoucherDto> validVouchers = vouchersByCustomer
                .getOrDefault(normalize(request.customerId()), List.of())
                .stream()
                .filter(voucher -> voucher.expiresOn() != null && !voucher.expiresOn().isBefore(LocalDate.now()))
                .sorted(Comparator.comparing(VoucherDto::discountPercent).reversed())
                .toList();
        if (validVouchers.isEmpty()) {
            return GetCustomerVouchersResponse.failure("Khách hàng không có voucher còn hạn sử dụng.");
        }
        return new GetCustomerVouchersResponse(true, "Đã tìm thấy voucher còn hạn.", validVouchers);
    }

    @Tool(description = "Áp dụng voucherCode vào invoiceId. Tool tự kiểm tra hóa đơn tồn tại, "
            + "chưa thanh toán và voucher vẫn còn hạn trước khi cập nhật.")
    public synchronized ApplyVoucherToInvoiceResponse applyVoucherToInvoice(ApplyVoucherToInvoiceRequest request) {
        if (request == null || isBlank(request.invoiceId()) || isBlank(request.voucherCode())) {
            return ApplyVoucherToInvoiceResponse.failure("Thiếu mã hóa đơn hoặc mã voucher.");
        }
        Invoice invoice = invoices.get(normalize(request.invoiceId()));
        if (invoice == null) {
            return ApplyVoucherToInvoiceResponse.failure("Không tìm thấy hóa đơn cần áp dụng voucher.");
        }
        if (invoice.status() == InvoiceStatus.PAID) {
            return ApplyVoucherToInvoiceResponse.failure("Hóa đơn đã thanh toán nên không thể áp dụng voucher.");
        }
        if (invoice.appliedVoucherCode() != null) {
            return ApplyVoucherToInvoiceResponse.failure("Hóa đơn đã có voucher được áp dụng trước đó.");
        }
        VoucherDto voucher = vouchersByCustomer.getOrDefault(invoice.customerId(), List.of()).stream()
                .filter(item -> item.code().equalsIgnoreCase(request.voucherCode()))
                .filter(item -> item.expiresOn() != null && !item.expiresOn().isBefore(LocalDate.now()))
                .findFirst()
                .orElse(null);
        if (voucher == null) {
            return ApplyVoucherToInvoiceResponse.failure("Voucher không tồn tại, đã hết hạn hoặc không thuộc về khách hàng của hóa đơn.");
        }
        invoice.setAppliedVoucherCode(voucher.code());
        return new ApplyVoucherToInvoiceResponse(true, "Áp dụng voucher thành công.", invoice.id(), voucher.code(), voucher.discountPercent());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private enum InvoiceStatus { UNPAID, PAID }

    private static final class Invoice {
        private final String id;
        private final String customerId;
        private final InvoiceStatus status;
        private String appliedVoucherCode;

        private Invoice(String id, String customerId, InvoiceStatus status) {
            this.id = id;
            this.customerId = customerId;
            this.status = status;
        }

        private String id() { return id; }
        private String customerId() { return customerId; }
        private InvoiceStatus status() { return status; }
        private String appliedVoucherCode() { return appliedVoucherCode; }
        private void setAppliedVoucherCode(String appliedVoucherCode) { this.appliedVoucherCode = appliedVoucherCode; }
    }
}
