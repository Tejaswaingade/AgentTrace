package com.example.sample.dto;

import java.math.BigDecimal;

public record CustomerOrderRequest(
    String customerEmail,
    BigDecimal amount
) {
}
