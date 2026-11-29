package com.voyagecraft.packageservice.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.voyagecraft.packageservice.entity.PackageReview;

public interface PackageReviewRepository extends JpaRepository<PackageReview, Long> {
    List<PackageReview> findByPackageIdOrderByCreatedAtDesc(Long packageId);
}
