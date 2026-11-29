package com.voyagecraft.booking.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Column
    private String userEmail;

    @NotNull(message = "Package ID is required")
    @Column(nullable = false)
    private Long packageId;

    @NotNull(message = "Number of travelers is required")
    @Min(value = 1, message = "Number of travelers must be at least 1")
    @Column(nullable = false)
    private Integer numberOfTravelers;

    // Recalculated by booking-service from the catalog; this is never trusted from a client.
    @Column(nullable = false)
    private Double totalAmount;

    @Column
    private String promoCode;

    @Column
    private Double discountAmount = 0.0;

    @Column
    private Double finalAmount;

    @Column
    private String transactionId;

    @Column(nullable = false)
    private String bookingStatus;

    @Column
    private LocalDateTime createdAt = LocalDateTime.now();

    public Booking() {
    }

    public Booking(
            Long userId,
            Long packageId,
            Integer numberOfTravelers,
            Double totalAmount,
            String bookingStatus) {
        this.userId = userId;
        this.packageId = packageId;
        this.numberOfTravelers = numberOfTravelers;
        this.totalAmount = totalAmount;
        this.finalAmount = totalAmount;
        this.bookingStatus = bookingStatus;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public Long getPackageId() {
        return packageId;
    }

    public void setPackageId(Long packageId) {
        this.packageId = packageId;
    }

    public Integer getNumberOfTravelers() {
        return numberOfTravelers;
    }

    public void setNumberOfTravelers(Integer numberOfTravelers) {
        this.numberOfTravelers = numberOfTravelers;
    }

    public Double getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(Double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getPromoCode() {
        return promoCode;
    }

    public void setPromoCode(String promoCode) {
        this.promoCode = promoCode;
    }

    public Double getDiscountAmount() {
        return discountAmount != null ? discountAmount : 0.0;
    }

    public void setDiscountAmount(Double discountAmount) {
        this.discountAmount = discountAmount;
    }

    public Double getFinalAmount() {
        return finalAmount != null ? finalAmount : totalAmount;
    }

    public void setFinalAmount(Double finalAmount) {
        this.finalAmount = finalAmount;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public String getBookingStatus() {
        return bookingStatus;
    }

    public void setBookingStatus(String bookingStatus) {
        this.bookingStatus = bookingStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
