package com.ex5.crm;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VoucherDto(String code, BigDecimal discountPercent, LocalDate expiresOn) {
}
