package com.voyagecraft.packageservice.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.voyagecraft.packageservice.entity.PackageReview;
import com.voyagecraft.packageservice.entity.TravelPackage;
import com.voyagecraft.packageservice.dto.TravelRecommendation;
import com.voyagecraft.packageservice.service.PackageService;
import com.voyagecraft.packageservice.service.RecommendationService;
import com.voyagecraft.packageservice.security.InternalServiceToken;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/packages")
public class PackageController {

    private final PackageService packageService;
    private final RecommendationService recommendationService;
    private final InternalServiceToken internalServiceToken;

    @Value("${server.port:8082}")
    private String serverPort;

    public PackageController(PackageService packageService, RecommendationService recommendationService, InternalServiceToken internalServiceToken) {
        this.packageService = packageService;
        this.recommendationService = recommendationService;
        this.internalServiceToken = internalServiceToken;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<TravelPackage> createPackage(
            @Valid @RequestBody TravelPackage travelPackage) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(packageService.createPackage(travelPackage));
    }

    @GetMapping
    public ResponseEntity<List<TravelPackage>> getAllPackages() {
        return ResponseEntity.ok(packageService.getAllPackages());
    }

    @GetMapping("/search")
    public ResponseEntity<List<TravelPackage>> searchPackages(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(required = false) Integer minSeats) {
        return ResponseEntity.ok(packageService.searchPackages(query, category, maxPrice, minSeats));
    }

    @GetMapping("/recommendations")
    public ResponseEntity<List<TravelRecommendation>> recommendations(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(required = false) Integer travelers) {
        return ResponseEntity.ok(recommendationService.recommend(category, query, maxPrice, travelers));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TravelPackage> getPackageById(@PathVariable Long id) {
        return ResponseEntity.ok(packageService.getPackageById(id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<TravelPackage> updatePackage(
            @PathVariable Long id,
            @Valid @RequestBody TravelPackage travelPackage) {
        return ResponseEntity.ok(packageService.updatePackage(id, travelPackage));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deletePackage(@PathVariable Long id) {
        packageService.deletePackage(id);
        return ResponseEntity.ok("Travel package deleted successfully");
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/capacity")
    public ResponseEntity<TravelPackage> updateCapacity(
            @PathVariable Long id,
            @RequestParam int availableCapacity) {
        return ResponseEntity.ok(packageService.updateAvailableCapacity(id, availableCapacity));
    }

    @PutMapping("/{id}/reserve")
    public ResponseEntity<TravelPackage> reserveCapacity(
            @PathVariable Long id,
            @RequestParam int travelers,
            @RequestHeader("X-Internal-Service-Token") String serviceToken) {
        internalServiceToken.requireValid(serviceToken);
        return ResponseEntity.ok(packageService.reserveCapacity(id, travelers));
    }

    @PutMapping("/{id}/release")
    public ResponseEntity<TravelPackage> releaseCapacity(
            @PathVariable Long id,
            @RequestParam int travelers,
            @RequestHeader("X-Internal-Service-Token") String serviceToken) {
        internalServiceToken.requireValid(serviceToken);
        return ResponseEntity.ok(packageService.releaseCapacity(id, travelers));
    }

    @PostMapping("/{id}/reviews")
    public ResponseEntity<PackageReview> addReview(
            @PathVariable Long id,
            @Valid @RequestBody PackageReview review,
            Authentication authentication) {
        String email = authentication != null ? authentication.getName() : "anonymous@voyagecraft.com";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(packageService.addReview(id, email, review));
    }

    @GetMapping("/{id}/reviews")
    public ResponseEntity<List<PackageReview>> getReviews(@PathVariable Long id) {
        return ResponseEntity.ok(packageService.getReviews(id));
    }

    @GetMapping("/instance")
    public Map<String, String> getInstance() {
        return Map.of(
            "service", "PACKAGE-SERVICE",
            "port", serverPort
        );
    }
}
