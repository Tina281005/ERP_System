package com.example.demo.controller;

import com.example.demo.service.PaymentService;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Controller
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    @PostMapping("/api/payments/create-payment-intent")
    @ResponseBody
    public ResponseEntity<?> createPaymentIntent(@RequestBody Map<String, Object> payload) {
        try {
            BigDecimal amount = new BigDecimal(payload.get("amount").toString());
            String currency = (String) payload.get("currency");
            String description = (String) payload.get("description");

            PaymentIntent intent = paymentService.createPaymentIntent(amount, currency, description);

            Map<String, String> response = new HashMap<>();
            response.put("clientSecret", intent.getClientSecret());

            return ResponseEntity.ok(response);
        } catch (StripeException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", e.getMessage()
            ));
        }
    }

    @GetMapping("/payment-confirmation")
    public String handlePaymentConfirmation(
            @RequestParam("employeeId") String employeeId,
            @RequestParam("payment_intent") String paymentIntent,
            @RequestParam("payment_intent_client_secret") String paymentIntentClientSecret,
            @RequestParam("redirect_status") String redirectStatus,
            Model model) {
        
        try {
            if ("succeeded".equals(redirectStatus)) {
                model.addAttribute("status", "success");
                model.addAttribute("message", "Payment processed successfully!");
                model.addAttribute("employeeId", employeeId);
                return "payment-confirmation";
            } else {
                model.addAttribute("status", "error");
                model.addAttribute("message", "Payment processing failed. Please try again.");
                model.addAttribute("employeeId", employeeId);
                return "payment-error";
            }
        } catch (Exception e) {
            model.addAttribute("status", "error");
            model.addAttribute("message", "An error occurred: " + e.getMessage());
            model.addAttribute("employeeId", employeeId);
            return "payment-error";
        }
    }
} 