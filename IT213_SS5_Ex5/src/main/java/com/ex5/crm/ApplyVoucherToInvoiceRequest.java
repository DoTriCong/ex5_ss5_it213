package com.ex5.crm;

public record ApplyVoucherToInvoiceRequest(String invoiceId, String voucherCode) {
}
