package com.voyagecraft.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.voyagecraft.payment.client.PackageClient;
import com.voyagecraft.payment.entity.Payment;
import com.voyagecraft.payment.exception.InvalidPaymentRequestException;
import com.voyagecraft.payment.repository.PaymentRepository;
import com.voyagecraft.payment.service.PaymentService;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PackageClient packageClient;

    @InjectMocks
    private PaymentService paymentService;

    @Test
    void processPaymentReservesCapacityAndCreatesTransaction() {
        Payment payment = new Payment();
        payment.setBookingId(10L);
        payment.setAmount(15000.0);

        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findByBookingId(10L)).thenReturn(Optional.empty());

        Payment saved = paymentService.processPayment(payment, 3L, 2, "Bearer jwt");

        verify(packageClient).reserveCapacity(3L, 2, "Bearer jwt");
        assertThat(saved.getPaymentStatus()).isEqualTo("SUCCESS");
        assertThat(saved.getTransactionId()).startsWith("TXN-");
    }

    @Test
    void processPaymentIsIdempotentForAnExistingBooking() {
        Payment existing = new Payment(10L, 15000.0, "TXN-12345678", "SUCCESS");
        when(paymentRepository.findByBookingId(10L)).thenReturn(Optional.of(existing));

        Payment returned = paymentService.processPayment(existing, 3L, 2, "Bearer jwt");

        assertThat(returned).isSameAs(existing);
        org.mockito.Mockito.verifyNoInteractions(packageClient);
    }

    @Test
    void processPaymentRejectsInvalidAmount() {
        Payment payment = new Payment();
        payment.setBookingId(10L);
        payment.setAmount(0.0);

        assertThatThrownBy(() -> paymentService.processPayment(payment, 3L, 2, "Bearer jwt"))
                .isInstanceOf(InvalidPaymentRequestException.class);
    }

    @Test
    void refundByBookingIdReleasesPackageSeatsAndMarksRefunded() {
        Payment existing = new Payment(10L, 15000.0, "TXN-12345678", "SUCCESS");
        when(paymentRepository.findByBookingId(10L)).thenReturn(Optional.of(existing));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        Payment refunded = paymentService.refundByBookingId(10L, 3L, 2, "Bearer jwt");

        verify(packageClient).releaseCapacity(3L, 2, "Bearer jwt");
        assertThat(refunded.getPaymentStatus()).isEqualTo("REFUNDED");
        assertThat(refunded.getRefundedAt()).isNotNull();
    }
}

