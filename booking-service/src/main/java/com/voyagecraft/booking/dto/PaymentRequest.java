package com.voyagecraft.booking.dto;

public class PaymentRequest {

    private Long bookingId;
    private Double amount;
    private Long packageId;
    private Integer numberOfTravelers;

    public PaymentRequest() {
    }

    public PaymentRequest(
            Long bookingId,
            Double amount,
            Long packageId,
            Integer numberOfTravelers) {

        this.bookingId = bookingId;
        this.amount = amount;
        this.packageId = packageId;
        this.numberOfTravelers = numberOfTravelers;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public Double getAmount() {
        return amount;
    }

    public void setAmount(Double amount) {
        this.amount = amount;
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
}