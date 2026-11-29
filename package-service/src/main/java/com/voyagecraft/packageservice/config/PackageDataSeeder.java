package com.voyagecraft.packageservice.config;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.voyagecraft.packageservice.entity.Destination;
import com.voyagecraft.packageservice.entity.TravelPackage;
import com.voyagecraft.packageservice.repository.PackageRepository;

/**
 * Seeds sample travel packages on initial startup when catalog is empty.
 */
@Configuration
public class PackageDataSeeder {

    @Bean
    CommandLineRunner seedPackages(PackageRepository packageRepository) {
        return args -> {
            if (packageRepository.count() == 0) {
                TravelPackage goa = new TravelPackage(
                        "Goa Beach Escape",
                        "3 days & 2 nights sun-soaked coastal retreat with sunset cruise and resort stay.",
                        15000.0,
                        25,
                        List.of(new Destination("Panaji", "India"), new Destination("Calangute", "India"))
                );
                goa.setCategory("BEACH");
                goa.setDurationDays(3);

                TravelPackage himalayas = new TravelPackage(
                        "Himalayan Trek Adventure",
                        "6 days guided alpine expedition across Manali, Solang Valley, and Rohtang Pass.",
                        28000.0,
                        15,
                        List.of(new Destination("Manali", "India"), new Destination("Leh", "India"))
                );
                himalayas.setCategory("ADVENTURE");
                himalayas.setDurationDays(6);

                TravelPackage rajasthan = new TravelPackage(
                        "Rajasthan Royal Heritage",
                        "5 days palace tour covering Jaipur forts, Udaipur lakes, and desert safari.",
                        32000.0,
                        18,
                        List.of(new Destination("Jaipur", "India"), new Destination("Udaipur", "India"))
                );
                rajasthan.setCategory("HERITAGE");
                rajasthan.setDurationDays(5);

                TravelPackage kerala = new TravelPackage(
                        "Kerala Backwaters Retreat",
                        "4 days houseboat cruise through Alleppey backwaters and Munnar tea estates.",
                        22000.0,
                        20,
                        List.of(new Destination("Alleppey", "India"), new Destination("Munnar", "India"))
                );
                kerala.setCategory("LUXURY");
                kerala.setDurationDays(4);

                packageRepository.saveAll(List.of(goa, himalayas, rajasthan, kerala));
            }
        };
    }
}

