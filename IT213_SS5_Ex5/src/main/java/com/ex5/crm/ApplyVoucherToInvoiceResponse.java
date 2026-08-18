package com.ex5.crm;

import java.math.BigDecimal;

public record ApplyVoucherToInvoiceResponse(
        boolean success,
        String message,
        String invoiceId,
        String voucherCode,
        BigDecimal discountPercent) {

    public static ApplyVoucherToInvoiceResponse failure(String message) {
        return new ApplyVoucherToInvoiceResponse(false, message, null, null, null);
    }
}
