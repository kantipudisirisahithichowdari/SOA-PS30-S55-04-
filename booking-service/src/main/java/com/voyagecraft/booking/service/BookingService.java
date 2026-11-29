package com.voyagecraft.booking.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.voyagecraft.booking.client.PaymentClient;
import com.voyagecraft.booking.client.PackageClient;
import com.voyagecraft.booking.dto.PaymentRequest;
import com.voyagecraft.booking.dto.PaymentResponse;
import com.voyagecraft.booking.entity.Booking;
import com.voyagecraft.booking.exception.BookingNotFoundException;
import com.voyagecraft.booking.exception.InvalidBookingException;
import com.voyagecraft.booking.repository.BookingRepository;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final PaymentClient paymentClient;
    private final PackageClient packageClient;

    public BookingService(
            BookingRepository bookingRepository,
            PaymentClient paymentClient,
            PackageClient packageClient) {
        this.bookingRepository = bookingRepository;
        this.paymentClient = paymentClient;
        this.packageClient = packageClient;
    }

    /**
     * Calculates smart discount based on group size (4+ travelers -> 10% off)
     * and optional promo codes (VOYAGE10 -> 10%, SUMMER20 -> 20%).
     */
    public double calculateDiscount(double totalAmount, int numberOfTravelers, String promoCode) {
        double discountRate = 0.0;

        if (numberOfTravelers >= 4) {
            discountRate += 0.10;
        }

        if (promoCode != null && !promoCode.isBlank()) {
            String normalized = promoCode.trim().toUpperCase(Locale.ROOT);
            switch (normalized) {
                case "VOYAGE10" -> discountRate += 0.10;
                case "SUMMER20" -> discountRate += 0.20;
                default -> throw new InvalidBookingException("Invalid promo code: " + promoCode);
            }
        }

        discountRate = Math.min(discountRate, 0.50);
        return Math.round(totalAmount * discountRate * 100.0) / 100.0;
    }

    public Booking createBooking(
            Booking booking,
            String userEmail,
            String authorizationHeader) {

        if (booking.getPackageId() == null) {
            throw new InvalidBookingException("Package ID is required");
        }
        if (booking.getNumberOfTravelers() == null || booking.getNumberOfTravelers() <= 0) {
            throw new InvalidBookingException("Number of travelers must be greater than zero");
        }
        var travelPackage = packageClient.getPackage(booking.getPackageId());
        if (travelPackage == null || !Boolean.TRUE.equals(travelPackage.getActive())
                || travelPackage.getPrice() == null || travelPackage.getPrice() <= 0) {
            throw new InvalidBookingException("Selected travel package is unavailable");
        }
        double catalogTotal = Math.round(travelPackage.getPrice() * booking.getNumberOfTravelers() * 100.0) / 100.0;
        booking.setTotalAmount(catalogTotal);

        double discount = calculateDiscount(
                catalogTotal,
                booking.getNumberOfTravelers(),
                booking.getPromoCode()
        );
        double finalAmount = Math.max(1.0, Math.round((catalogTotal - discount) * 100.0) / 100.0);

        booking.setUserEmail(userEmail);
        booking.setUserId(null); // Identity is derived from the verified token, never accepted from the request body.
        booking.setDiscountAmount(discount);
        booking.setFinalAmount(finalAmount);
        booking.setBookingStatus("PENDING");
        booking.setCreatedAt(LocalDateTime.now());

        Booking savedBooking = bookingRepository.save(booking);

        PaymentRequest paymentRequest = new PaymentRequest(
                savedBooking.getId(),
                finalAmount,
                savedBooking.getPackageId(),
                savedBooking.getNumberOfTravelers()
        );

        try {
            PaymentResponse paymentResponse =
                    paymentClient.processPayment(paymentRequest, authorizationHeader);

            if (paymentResponse != null && "SUCCESS".equalsIgnoreCase(paymentResponse.getPaymentStatus())) {
                savedBooking.setBookingStatus("CONFIRMED");
                savedBooking.setTransactionId(paymentResponse.getTransactionId());
            } else {
                savedBooking.setBookingStatus("PAYMENT_FAILED");
            }
        } catch (RuntimeException ex) {
            savedBooking.setBookingStatus("PAYMENT_FAILED");
            bookingRepository.save(savedBooking);
            throw ex;
        }

        return bookingRepository.save(savedBooking);
    }

    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    public List<Booking> getBookingsForUser(String userEmail) {
        return bookingRepository.findByUserEmailOrderByCreatedAtDesc(userEmail);
    }

    public Booking getBookingById(Long id, String userEmail, boolean isAdmin) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new BookingNotFoundException("Booking not found with id: " + id));
        if (!isAdmin && (userEmail == null || booking.getUserEmail() == null
                || !booking.getUserEmail().equalsIgnoreCase(userEmail))) {
            throw new AccessDeniedException("You can only view your own bookings");
        }
        return booking;
    }

    @Transactional
    public Booking updateBookingStatus(Long id, String status) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new BookingNotFoundException("Booking not found with id: " + id));
        booking.setBookingStatus(status);
        return bookingRepository.save(booking);
    }

    /**
     * Cancels a booking and triggers Saga compensation (payment refund + seat release)
     * when the booking was previously CONFIRMED.
     */
    public Booking cancelBooking(
            Long id,
            String userEmail,
            boolean isAdmin,
            String authorizationHeader) {

        Booking booking = getBookingById(id, userEmail, isAdmin);

        if (!isAdmin && booking.getUserEmail() != null && !booking.getUserEmail().equalsIgnoreCase(userEmail)) {
            throw new AccessDeniedException("You can only cancel your own bookings");
        }

        if ("CANCELLED".equalsIgnoreCase(booking.getBookingStatus())) {
            throw new InvalidBookingException("Booking is already cancelled");
        }

        if ("CONFIRMED".equalsIgnoreCase(booking.getBookingStatus()) && authorizationHeader != null) {
            paymentClient.refundPayment(
                    booking.getId(),
                    booking.getPackageId(),
                    booking.getNumberOfTravelers(),
                    authorizationHeader
            );
        }

        booking.setBookingStatus("CANCELLED");
        return bookingRepository.save(booking);
    }

    @Transactional
    public void deleteBooking(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new BookingNotFoundException("Booking not found with id: " + id));
        bookingRepository.delete(booking);
    }
}
