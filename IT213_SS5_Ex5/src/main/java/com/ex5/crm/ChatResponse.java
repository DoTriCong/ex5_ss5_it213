package com.ex5.crm;

public record ChatResponse(String conversationId, String answer, String customerId, String invoiceId, String voucherCode) {
}
