package com.ex5.crm;

import java.util.List;

public record GetCustomerVouchersResponse(boolean success, String message, List<VoucherDto> vouchers) {

    public static GetCustomerVouchersResponse failure(String message) {
        return new GetCustomerVouchersResponse(false, message, List.of());
    }
}
