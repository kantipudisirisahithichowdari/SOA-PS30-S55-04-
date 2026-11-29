package com.voyagecraft.packageservice.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.voyagecraft.packageservice.dto.TravelRecommendation;
import com.voyagecraft.packageservice.entity.TravelPackage;
import com.voyagecraft.packageservice.repository.PackageRepository;

/** Provides explainable travel recommendations using traveler preferences and live catalog data. */
@Service
public class RecommendationService {

    private final PackageRepository packageRepository;

    public RecommendationService(PackageRepository packageRepository) {
        this.packageRepository = packageRepository;
    }

    public List<TravelRecommendation> recommend(String category, String query, Double maxPrice, Integer travelers) {
        String wantedCategory = normalize(category);
        String wantedQuery = normalize(query);
        int partySize = travelers == null ? 1 : Math.max(1, travelers);

        return packageRepository.findAll().stream()
                .filter(TravelPackage::isActive)
                .filter(pkg -> maxPrice == null || pkg.getPrice() <= maxPrice)
                .filter(pkg -> pkg.getAvailableSeats() != null && pkg.getAvailableSeats() >= partySize)
                .map(pkg -> score(pkg, wantedCategory, wantedQuery, maxPrice, partySize))
                .sorted(Comparator.comparingInt(TravelRecommendation::matchScore).reversed()
                        .thenComparing(r -> r.travelPackage().getPrice()))
                .limit(6)
                .toList();
    }

    private TravelRecommendation score(TravelPackage pkg, String category, String query, Double maxPrice, int travelers) {
        int score = 20; // A viable trip that has room for the full party starts as a reasonable match.
        List<String> reasons = new ArrayList<>();
        if (!category.isBlank() && category.equals(normalize(pkg.getCategory()))) {
            score += 35;
            reasons.add("Matches your " + pkg.getCategory().toLowerCase(Locale.ROOT) + " preference");
        }
        if (!query.isBlank() && matches(pkg, query)) {
            score += 35;
            reasons.add("Matches your destination or keyword");
        }
        if (pkg.getAverageRating() != null && pkg.getAverageRating() >= 4.0) {
            score += 20;
            reasons.add("Highly rated by travelers");
        }
        if (maxPrice != null) {
            score += 10;
            reasons.add("Within your budget");
        }
        reasons.add("Has room for " + travelers + (travelers == 1 ? " traveler" : " travelers"));
        if (reasons.size() == 1) {
            reasons.add("A popular option from the available trips");
        }
        return new TravelRecommendation(pkg, Math.min(score, 100), List.copyOf(reasons));
    }

    private boolean matches(TravelPackage pkg, String query) {
        if (pkg.getName() != null && normalize(pkg.getName()).contains(query)) return true;
        if (pkg.getDescription() != null && normalize(pkg.getDescription()).contains(query)) return true;
        return pkg.getDestinations() != null && pkg.getDestinations().stream().anyMatch(destination ->
                (destination.getCity() != null && normalize(destination.getCity()).contains(query))
                        || (destination.getCountry() != null && normalize(destination.getCountry()).contains(query)));
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
