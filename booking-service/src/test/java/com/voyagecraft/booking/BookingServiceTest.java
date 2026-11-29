package com.voyagecraft.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.voyagecraft.booking.client.PaymentClient;
import com.voyagecraft.booking.client.PackageClient;
import com.voyagecraft.booking.dto.PackageSummary;
import com.voyagecraft.booking.dto.PaymentRequest;
import com.voyagecraft.booking.dto.PaymentResponse;
import com.voyagecraft.booking.entity.Booking;
import com.voyagecraft.booking.exception.DownstreamServiceException;
import com.voyagecraft.booking.exception.InvalidBookingException;
import com.voyagecraft.booking.repository.BookingRepository;
import com.voyagecraft.booking.service.BookingService;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private PaymentClient paymentClient;

    @Mock
    private PackageClient packageClient;

    @InjectMocks
    private BookingService bookingService;

    @Test
    void calculateDiscountAppliesGroupAndPromoCodeDiscounts() {
        double discount = bookingService.calculateDiscount(10000.0, 4, "VOYAGE10");
        // 10% group + 10% promo = 20% = 2000.0
        assertThat(discount).isEqualTo(2000.0);

        double summer = bookingService.calculateDiscount(10000.0, 2, "SUMMER20");
        assertThat(summer).isEqualTo(2000.0);

        assertThatThrownBy(() -> bookingService.calculateDiscount(10000.0, 2, "BADCODE"))
                .isInstanceOf(InvalidBookingException.class);
    }

    @Test
    void createBookingConfirmsBookingAndForwardsDiscountedAmount() {
        Booking input = new Booking(1L, 1L, 4, 1.0, null); // Client total is deliberately untrusted.
        input.setPromoCode("VOYAGE10");
        PackageSummary catalogPackage = new PackageSummary();
        catalogPackage.setPrice(5000.0);
        catalogPackage.setActive(true);
        when(packageClient.getPackage(1L)).thenReturn(catalogPackage);

        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) b.setId(42L);
            return b;
        });

        PaymentResponse payRes = new PaymentResponse();
        payRes.setBookingId(42L);
        payRes.setPaymentStatus("SUCCESS");
        payRes.setTransactionId("TXN-ABC12345");
        when(paymentClient.processPayment(any(PaymentRequest.class), eq("Bearer jwt"))).thenReturn(payRes);

        Booking result = bookingService.createBooking(input, "user@voyagecraft.com", "Bearer jwt");

        assertThat(result.getBookingStatus()).isEqualTo("CONFIRMED");
        assertThat(result.getDiscountAmount()).isEqualTo(4000.0);
        assertThat(result.getFinalAmount()).isEqualTo(16000.0);
        assertThat(result.getTransactionId()).isEqualTo("TXN-ABC12345");
    }

    @Test
    void createBookingMarksPaymentFailedWhenDownstreamFails() {
        Booking input = new Booking(1L, 1L, 2, 10000.0, null);
        PackageSummary catalogPackage = new PackageSummary();
        catalogPackage.setPrice(5000.0);
        catalogPackage.setActive(true);
        when(packageClient.getPackage(1L)).thenReturn(catalogPackage);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) b.setId(7L);
            return b;
        });
        when(paymentClient.processPayment(any(PaymentRequest.class), eq("Bearer jwt")))
                .thenThrow(new DownstreamServiceException("PAYMENT-SERVICE unavailable"));

        assertThatThrownBy(() -> bookingService.createBooking(input, "user@voyagecraft.com", "Bearer jwt"))
                .isInstanceOf(DownstreamServiceException.class);
        assertThat(input.getBookingStatus()).isEqualTo("PAYMENT_FAILED");
    }

    @Test
    void cancelConfirmedBookingTriggersRefundCompensation() {
        Booking confirmed = new Booking(1L, 2L, 3, 15000.0, "CONFIRMED");
        confirmed.setId(5L);
        confirmed.setUserEmail("owner@voyagecraft.com");

        when(bookingRepository.findById(5L)).thenReturn(Optional.of(confirmed));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking cancelled = bookingService.cancelBooking(5L, "owner@voyagecraft.com", false, "Bearer jwt");

        assertThat(cancelled.getBookingStatus()).isEqualTo("CANCELLED");
        verify(paymentClient).refundPayment(5L, 2L, 3, "Bearer jwt");
    }

    @Test
    void cancelBookingByNonOwnerThrowsAccessDenied() {
        Booking confirmed = new Booking(1L, 2L, 3, 15000.0, "CONFIRMED");
        confirmed.setId(5L);
        confirmed.setUserEmail("owner@voyagecraft.com");

        when(bookingRepository.findById(5L)).thenReturn(Optional.of(confirmed));

        assertThatThrownBy(() -> bookingService.cancelBooking(5L, "other@voyagecraft.com", false, "Bearer jwt"))
                .isInstanceOf(AccessDeniedException.class);
    }
}

