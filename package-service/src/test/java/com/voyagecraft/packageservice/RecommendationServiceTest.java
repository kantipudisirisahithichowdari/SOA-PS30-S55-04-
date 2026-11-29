package com.voyagecraft.packageservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.voyagecraft.packageservice.entity.Destination;
import com.voyagecraft.packageservice.entity.TravelPackage;
import com.voyagecraft.packageservice.repository.PackageRepository;
import com.voyagecraft.packageservice.service.RecommendationService;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private RecommendationService recommendationService;

    @Test
    void ranksByPreferenceAndFiltersByBudgetAndPartySize() {
        TravelPackage beach = new TravelPackage(1L, "Goa Beach Escape", "Sunny coast", 12000.0, 8,
                List.of(new Destination(1L, "Goa", "India")));
        beach.setCategory("BEACH");
        beach.setAverageRating(4.8);
        TravelPackage adventure = new TravelPackage(2L, "Himalaya Trek", "Mountain hiking", 9000.0, 2,
                List.of(new Destination(2L, "Manali", "India")));
        adventure.setCategory("ADVENTURE");
        when(packageRepository.findAll()).thenReturn(List.of(adventure, beach));

        var result = recommendationService.recommend("BEACH", "Goa", 15000.0, 4);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).travelPackage().getId()).isEqualTo(1L);
        assertThat(result.get(0).matchScore()).isEqualTo(100);
        assertThat(result.get(0).reasons()).contains("Matches your beach preference", "Matches your destination or keyword");
    }
}
