package com.example.sample.controller;

import com.example.sample.dto.CustomerOrderRequest;
import com.example.sample.service.OrderService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public String getOrder(@PathVariable String orderId) {
        return orderService.getOrderById(orderId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public String createOrder(@RequestBody CustomerOrderRequest request) {
        return orderService.submitCustomerOrder(request.customerEmail(), request.amount());
    }

    @GetMapping("/{orderId}/total")
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public BigDecimal getTotal(@PathVariable String orderId,
                               @RequestParam BigDecimal subtotal,
                               @RequestParam BigDecimal taxRate) {
        return orderService.calculateOrderTotal(subtotal, taxRate);
    }

    @DeleteMapping("/{orderId}")
    @PreAuthorize("hasRole('ADMIN')")
    public String deleteOrder(@PathVariable String orderId) {
        return "DELETED:" + orderId;
    }
}
