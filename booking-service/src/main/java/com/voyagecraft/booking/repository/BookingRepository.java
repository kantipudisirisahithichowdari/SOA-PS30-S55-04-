package com.voyagecraft.booking.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.voyagecraft.booking.entity.Booking;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByUserEmailOrderByCreatedAtDesc(String userEmail);
}
