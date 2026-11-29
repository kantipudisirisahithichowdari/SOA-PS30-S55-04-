package com.voyagecraft.packageservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.voyagecraft.packageservice.entity.TravelPackage;

public interface PackageRepository extends JpaRepository<TravelPackage, Long> {

    @Modifying
    @Query("UPDATE TravelPackage t SET " +
           "t.availableCapacity = t.availableCapacity - :travelers, " +
           "t.availableSeats = t.availableSeats - :travelers " +
           "WHERE t.id = :packageId " +
           "AND t.availableSeats >= :travelers " +
           "AND t.active = true")
    int reserveCapacity(@Param("packageId") Long packageId,
                        @Param("travelers") int travelers);

    @Modifying
    @Query("UPDATE TravelPackage t SET " +
           "t.availableCapacity = t.availableCapacity + :travelers, " +
           "t.availableSeats = t.availableSeats + :travelers " +
           "WHERE t.id = :packageId")
    int releaseCapacity(@Param("packageId") Long packageId,
                        @Param("travelers") int travelers);
}
