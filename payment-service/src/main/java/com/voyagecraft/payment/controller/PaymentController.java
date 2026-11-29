package com.voyagecraft.payment.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.voyagecraft.payment.dto.PaymentRequest;
import com.voyagecraft.payment.entity.Payment;
import com.voyagecraft.payment.service.PaymentService;
import com.voyagecraft.payment.security.InternalServiceToken;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final InternalServiceToken internalServiceToken;

    public PaymentController(PaymentService paymentService, InternalServiceToken internalServiceToken) {
        this.paymentService = paymentService;
        this.internalServiceToken = internalServiceToken;
    }

    @PostMapping
    public ResponseEntity<Payment> processPayment(
            @Valid @RequestBody PaymentRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @RequestHeader("X-Internal-Service-Token") String serviceToken) {
        internalServiceToken.requireValid(serviceToken);

        Payment payment = new Payment();
        payment.setBookingId(request.getBookingId());
        payment.setAmount(request.getAmount());

        return ResponseEntity.status(HttpStatus.CREATED).body(
                paymentService.processPayment(
                        payment,
                        request.getPackageId(),
                        request.getNumberOfTravelers(),
                        authorizationHeader));
    }

    @PutMapping("/booking/{bookingId}/refund")
    public ResponseEntity<Payment> refundPayment(
            @PathVariable Long bookingId,
            @RequestParam(required = false) Long packageId,
            @RequestParam(required = false) Integer numberOfTravelers,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @RequestHeader("X-Internal-Service-Token") String serviceToken) {
        internalServiceToken.requireValid(serviceToken);
        return ResponseEntity.ok(
                paymentService.refundByBookingId(bookingId, packageId, numberOfTravelers, authorizationHeader));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<List<Payment>> getAllPayments() {
        return ResponseEntity.ok(paymentService.getAllPayments());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<Payment> getPaymentById(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getPaymentById(id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<Payment> getPaymentByBookingId(@PathVariable Long bookingId) {
        return ResponseEntity.ok(paymentService.getPaymentByBookingId(bookingId));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/status")
    public ResponseEntity<Payment> updatePaymentStatus(
            @PathVariable Long id,
            @RequestParam String status) {
        return ResponseEntity.ok(paymentService.updatePaymentStatus(id, status));
    }
}
