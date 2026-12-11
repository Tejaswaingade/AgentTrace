package com.example.sample.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Objects;

@Service
public class OrderService {

    public String getOrderById(String orderId) {
        Objects.requireNonNull(orderId, "orderId must not be null");
        return "ORDER-" + orderId;
    }

    public BigDecimal calculateOrderTotal(BigDecimal subtotal, BigDecimal taxRate) {
        Objects.requireNonNull(subtotal, "subtotal must not be null");
        Objects.requireNonNull(taxRate, "taxRate must not be null");
        return subtotal.add(subtotal.multiply(taxRate));
    }

    @Transactional
    public String processRefund(String orderId, BigDecimal amount) {
        Objects.requireNonNull(orderId, "orderId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        return "REFUNDED:" + orderId + ":" + amount;
    }

    public String submitCustomerOrder(String customerEmail, BigDecimal amount) {
        Objects.requireNonNull(customerEmail, "customerEmail must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        return "CREATED:" + customerEmail + ":" + amount;
    }
}
