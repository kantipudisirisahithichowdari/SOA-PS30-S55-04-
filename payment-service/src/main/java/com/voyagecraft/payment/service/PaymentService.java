package com.voyagecraft.payment.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.voyagecraft.payment.client.PackageClient;
import com.voyagecraft.payment.entity.Payment;
import com.voyagecraft.payment.exception.InvalidPaymentRequestException;
import com.voyagecraft.payment.exception.PaymentNotFoundException;
import com.voyagecraft.payment.repository.PaymentRepository;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PackageClient packageClient;

    public PaymentService(
            PaymentRepository paymentRepository,
            PackageClient packageClient) {
        this.paymentRepository = paymentRepository;
        this.packageClient = packageClient;
    }

    @Transactional
    public Payment processPayment(
            Payment payment,
            Long packageId,
            Integer numberOfTravelers,
            String authorizationHeader) {

        if (payment.getBookingId() == null) {
            throw new InvalidPaymentRequestException("Booking ID is required");
        }
        if (payment.getAmount() == null || payment.getAmount() <= 0) {
            throw new InvalidPaymentRequestException("Payment amount must be greater than zero");
        }
        if (packageId == null) {
            throw new InvalidPaymentRequestException("Package ID is required");
        }
        if (numberOfTravelers == null || numberOfTravelers <= 0) {
            throw new InvalidPaymentRequestException("Number of travelers must be greater than zero");
        }

        var existingPayment = paymentRepository.findByBookingId(payment.getBookingId());
        if (existingPayment.isPresent()) {
            return existingPayment.get();
        }

        packageClient.reserveCapacity(packageId, numberOfTravelers, authorizationHeader);

        payment.setTransactionId("TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setPaymentStatus("SUCCESS");
        payment.setCreatedAt(LocalDateTime.now());

        try {
            return paymentRepository.save(payment);
        } catch (RuntimeException saveFailure) {
            try {
                packageClient.releaseCapacity(packageId, numberOfTravelers, authorizationHeader);
            } catch (RuntimeException compensationFailure) {
                saveFailure.addSuppressed(compensationFailure);
            }
            throw saveFailure;
        }
    }

    @Transactional
    public Payment refundByBookingId(
            Long bookingId,
            Long packageId,
            Integer numberOfTravelers,
            String authorizationHeader) {

        Payment payment = paymentRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found for booking ID: " + bookingId));

        if ("REFUNDED".equalsIgnoreCase(payment.getPaymentStatus())) {
            return payment;
        }

        if (packageId != null && numberOfTravelers != null && numberOfTravelers > 0) {
            packageClient.releaseCapacity(packageId, numberOfTravelers, authorizationHeader);
        }

        payment.setPaymentStatus("REFUNDED");
        payment.setRefundedAt(LocalDateTime.now());
        return paymentRepository.save(payment);
    }

    public List<Payment> getAllPayments() {
        return paymentRepository.findAll();
    }

    public Payment getPaymentById(Long id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found with id: " + id));
    }

    public Payment getPaymentByBookingId(Long bookingId) {
        return paymentRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found for booking ID: " + bookingId));
    }

    @Transactional
    public Payment updatePaymentStatus(Long id, String status) {
        Payment payment = getPaymentById(id);
        payment.setPaymentStatus(status);
        return paymentRepository.save(payment);
    }
}
