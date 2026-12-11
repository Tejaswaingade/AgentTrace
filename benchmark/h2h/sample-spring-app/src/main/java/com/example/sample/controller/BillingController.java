package com.example.sample.controller;

import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/billing")
public class BillingController {

    @PostMapping("/payouts/{payoutId}/approve")
    @Secured("ROLE_FINANCE")
    public String approvePayout(@PathVariable String payoutId, @RequestParam BigDecimal amount) {
        return "APPROVED:" + payoutId + ":" + amount;
    }
}
