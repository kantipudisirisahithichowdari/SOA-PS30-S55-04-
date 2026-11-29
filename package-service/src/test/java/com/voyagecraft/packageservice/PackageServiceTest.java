package com.voyagecraft.packageservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.voyagecraft.packageservice.entity.Destination;
import com.voyagecraft.packageservice.entity.PackageReview;
import com.voyagecraft.packageservice.entity.TravelPackage;
import com.voyagecraft.packageservice.exception.InvalidPackageRequestException;
import com.voyagecraft.packageservice.exception.PackageNotFoundException;
import com.voyagecraft.packageservice.repository.PackageRepository;
import com.voyagecraft.packageservice.repository.PackageReviewRepository;
import com.voyagecraft.packageservice.service.PackageService;

@ExtendWith(MockitoExtension.class)
class PackageServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @Mock
    private PackageReviewRepository reviewRepository;

    @InjectMocks
    private PackageService packageService;

    private TravelPackage samplePackage;

    @BeforeEach
    void setUp() {
        List<Destination> destinations = new ArrayList<>();
        destinations.add(new Destination(1L, "Panaji", "India"));
        destinations.add(new Destination(2L, "Calangute", "India"));

        samplePackage = new TravelPackage(
                1L,
                "Goa Beach Escape",
                "3 days and 2 nights beach vacation",
                15000.0,
                20,
                destinations
        );
        samplePackage.setCategory("BEACH");
    }

    @Test
    void testCreatePackage() {
        when(packageRepository.save(any(TravelPackage.class))).thenReturn(samplePackage);

        TravelPackage created = packageService.createPackage(samplePackage);

        assertThat(created).isNotNull();
        assertThat(created.getName()).isEqualTo("Goa Beach Escape");
        assertThat(created.getPrice()).isEqualTo(15000.0);
        assertThat(created.getDestinations()).hasSize(2);
        verify(packageRepository, times(1)).save(samplePackage);
    }

    @Test
    void testGetAllPackages() {
        when(packageRepository.findAll()).thenReturn(Arrays.asList(samplePackage));

        List<TravelPackage> list = packageService.getAllPackages();

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getName()).isEqualTo("Goa Beach Escape");
        verify(packageRepository, times(1)).findAll();
    }

    @Test
    void testGetPackageById_Success() {
        when(packageRepository.findById(1L)).thenReturn(Optional.of(samplePackage));

        TravelPackage found = packageService.getPackageById(1L);

        assertThat(found.getId()).isEqualTo(1L);
        assertThat(found.getDestinations()).extracting(Destination::getCity).containsExactly("Panaji", "Calangute");
        verify(packageRepository, times(1)).findById(1L);
    }

    @Test
    void testGetPackageById_NotFound() {
        when(packageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> packageService.getPackageById(99L))
                .isInstanceOf(PackageNotFoundException.class)
                .hasMessage("Travel package not found with id: 99");
    }

    @Test
    void testUpdatePackage_Success() {
        List<Destination> updatedDestinations = new ArrayList<>();
        updatedDestinations.add(new Destination("Vagator", "India"));

        TravelPackage updatedDetails = new TravelPackage(
                "Goa Premium Escape",
                "4 days and 3 nights premium vacation",
                20000.0,
                15,
                updatedDestinations
        );

        when(packageRepository.findById(1L)).thenReturn(Optional.of(samplePackage));
        when(packageRepository.save(any(TravelPackage.class))).thenReturn(samplePackage);

        TravelPackage result = packageService.updatePackage(1L, updatedDetails);

        assertThat(result.getName()).isEqualTo("Goa Premium Escape");
        assertThat(result.getPrice()).isEqualTo(20000.0);
        assertThat(result.getAvailableSeats()).isEqualTo(15);
    }

    @Test
    void testDeletePackage_Success() {
        when(packageRepository.findById(1L)).thenReturn(Optional.of(samplePackage));
        doNothing().when(packageRepository).delete(samplePackage);

        assertDoesNotThrow(() -> packageService.deletePackage(1L));
        verify(packageRepository, times(1)).delete(samplePackage);
    }

    @Test
    void testSearchPackagesByDestinationAndMaxPrice() {
        TravelPackage pricey = new TravelPackage("Swiss Alps", "Luxury snow tour", 95000.0, 10,
                List.of(new Destination("Zurich", "Switzerland")));
        when(packageRepository.findAll()).thenReturn(List.of(samplePackage, pricey));

        List<TravelPackage> results = packageService.searchPackages("Panaji", "BEACH", 20000.0, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getName()).isEqualTo("Goa Beach Escape");
    }

    @Test
    void testReserveAndReleaseCapacity() {
        when(packageRepository.reserveCapacity(1L, 3)).thenReturn(1);
        when(packageRepository.releaseCapacity(1L, 3)).thenReturn(1);
        when(packageRepository.findById(1L)).thenReturn(Optional.of(samplePackage));

        assertThat(packageService.reserveCapacity(1L, 3)).isNotNull();
        assertThat(packageService.releaseCapacity(1L, 3)).isNotNull();

        assertThatThrownBy(() -> packageService.reserveCapacity(1L, 0))
                .isInstanceOf(InvalidPackageRequestException.class);
    }

    @Test
    void testAddReviewUpdatesAverageRating() {
        PackageReview r1 = new PackageReview(1L, "a@test.com", "Alice", 5, "Amazing trip!");
        PackageReview r2 = new PackageReview(1L, "b@test.com", "Bob", 4, "Very good");
        when(packageRepository.findById(1L)).thenReturn(Optional.of(samplePackage));
        when(reviewRepository.save(any(PackageReview.class))).thenReturn(r1);
        when(reviewRepository.findByPackageIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(r1, r2));

        packageService.addReview(1L, "a@test.com", r1);

        assertThat(samplePackage.getAverageRating()).isEqualTo(4.5);
        assertThat(samplePackage.getReviewCount()).isEqualTo(2);
    }
}
