package com.voyagecraft.packageservice.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.voyagecraft.packageservice.entity.PackageReview;
import com.voyagecraft.packageservice.entity.TravelPackage;
import com.voyagecraft.packageservice.exception.InvalidPackageRequestException;
import com.voyagecraft.packageservice.exception.PackageNotFoundException;
import com.voyagecraft.packageservice.repository.PackageRepository;
import com.voyagecraft.packageservice.repository.PackageReviewRepository;

@Service
public class PackageService {

    private final PackageRepository packageRepository;
    private final PackageReviewRepository reviewRepository;

    public PackageService(PackageRepository packageRepository,
                          PackageReviewRepository reviewRepository) {
        this.packageRepository = packageRepository;
        this.reviewRepository = reviewRepository;
    }

    public TravelPackage createPackage(TravelPackage travelPackage) {
        if (travelPackage.getTotalCapacity() == null) {
            travelPackage.setTotalCapacity(travelPackage.getAvailableSeats());
        }
        if (travelPackage.getAvailableCapacity() == null) {
            travelPackage.setAvailableCapacity(travelPackage.getAvailableSeats());
        }
        return packageRepository.save(travelPackage);
    }

    public List<TravelPackage> getAllPackages() {
        return packageRepository.findAll();
    }

    public TravelPackage getPackageById(Long id) {
        return packageRepository.findById(id)
                .orElseThrow(() -> new PackageNotFoundException(id));
    }

    /**
     * Searches active packages by destination/name keyword, category, max price, and minimum seats.
     */
    public List<TravelPackage> searchPackages(String query, String category, Double maxPrice, Integer minSeats) {
        String normalizedQuery = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        String normalizedCategory = category != null ? category.trim().toLowerCase(Locale.ROOT) : "";

        return packageRepository.findAll().stream()
                .filter(TravelPackage::isActive)
                .filter(pkg -> normalizedQuery.isEmpty() || matchesQuery(pkg, normalizedQuery))
                .filter(pkg -> normalizedCategory.isEmpty()
                        || (pkg.getCategory() != null && pkg.getCategory().toLowerCase(Locale.ROOT).equals(normalizedCategory)))
                .filter(pkg -> maxPrice == null || pkg.getPrice() <= maxPrice)
                .filter(pkg -> minSeats == null || pkg.getAvailableSeats() >= minSeats)
                .toList();
    }

    private boolean matchesQuery(TravelPackage pkg, String q) {
        if (pkg.getName() != null && pkg.getName().toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        if (pkg.getDescription() != null && pkg.getDescription().toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        if (pkg.getDestinations() != null) {
            return pkg.getDestinations().stream().anyMatch(d ->
                    (d.getCity() != null && d.getCity().toLowerCase(Locale.ROOT).contains(q))
                    || (d.getCountry() != null && d.getCountry().toLowerCase(Locale.ROOT).contains(q)));
        }
        return false;
    }

    @Transactional
    public TravelPackage updatePackage(Long id, TravelPackage updatedPackage) {
        TravelPackage existingPackage = getPackageById(id);

        existingPackage.setName(updatedPackage.getName());
        existingPackage.setDescription(updatedPackage.getDescription());
        existingPackage.setPrice(updatedPackage.getPrice());
        existingPackage.setAvailableSeats(updatedPackage.getAvailableSeats());

        if (updatedPackage.getCategory() != null) {
            existingPackage.setCategory(updatedPackage.getCategory());
        }
        if (updatedPackage.getDurationDays() != null) {
            existingPackage.setDurationDays(updatedPackage.getDurationDays());
        }
        if (updatedPackage.getTotalCapacity() != null) {
            existingPackage.setTotalCapacity(updatedPackage.getTotalCapacity());
        }
        if (updatedPackage.getDestinations() != null) {
            existingPackage.getDestinations().clear();
            existingPackage.getDestinations().addAll(updatedPackage.getDestinations());
        }
        existingPackage.setActive(updatedPackage.isActive());

        return packageRepository.save(existingPackage);
    }

    @Transactional
    public void deletePackage(Long id) {
        TravelPackage travelPackage = getPackageById(id);
        packageRepository.delete(travelPackage);
    }

    @Transactional
    public TravelPackage updateAvailableCapacity(Long id, int newCapacity) {
        TravelPackage travelPackage = getPackageById(id);

        if (newCapacity < 0) {
            throw new InvalidPackageRequestException("Available capacity cannot be negative");
        }
        if (travelPackage.getTotalCapacity() != null && newCapacity > travelPackage.getTotalCapacity()) {
            throw new InvalidPackageRequestException("Available capacity cannot exceed total capacity");
        }

        travelPackage.setAvailableCapacity(newCapacity);
        return packageRepository.save(travelPackage);
    }

    @Transactional
    public TravelPackage reserveCapacity(Long packageId, int travelers) {
        if (travelers <= 0) {
            throw new InvalidPackageRequestException("Number of travelers must be greater than zero");
        }

        int updatedRows = packageRepository.reserveCapacity(packageId, travelers);
        if (updatedRows == 0) {
            throw new InvalidPackageRequestException("Not enough capacity or package is inactive");
        }

        return getPackageById(packageId);
    }

    @Transactional
    public TravelPackage releaseCapacity(Long packageId, int travelers) {
        if (travelers <= 0) {
            throw new InvalidPackageRequestException("Number of travelers must be greater than zero");
        }

        int updatedRows = packageRepository.releaseCapacity(packageId, travelers);
        if (updatedRows == 0) {
            throw new PackageNotFoundException(packageId);
        }

        return getPackageById(packageId);
    }

    @Transactional
    public PackageReview addReview(Long packageId, String userEmail, PackageReview review) {
        TravelPackage travelPackage = getPackageById(packageId);
        review.setPackageId(packageId);
        review.setUserEmail(userEmail);
        PackageReview saved = reviewRepository.save(review);

        List<PackageReview> allReviews = reviewRepository.findByPackageIdOrderByCreatedAtDesc(packageId);
        double avg = allReviews.stream().mapToInt(PackageReview::getRating).average().orElse(0.0);
        travelPackage.setAverageRating(Math.round(avg * 10.0) / 10.0);
        travelPackage.setReviewCount(allReviews.size());
        packageRepository.save(travelPackage);

        return saved;
    }

    public List<PackageReview> getReviews(Long packageId) {
        getPackageById(packageId);
        return reviewRepository.findByPackageIdOrderByCreatedAtDesc(packageId);
    }
}
