package com.voyagecraft.booking.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.voyagecraft.booking.dto.PackageSummary;
import com.voyagecraft.booking.exception.DownstreamServiceException;

@Component
public class PackageClient {
    private final RestClient restClient;

    public PackageClient(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    public PackageSummary getPackage(Long packageId) {
        try {
            return restClient.get()
                    .uri("http://PACKAGE-SERVICE/packages/{id}", packageId)
                    .retrieve()
                    .body(PackageSummary.class);
        } catch (RuntimeException ex) {
            throw new DownstreamServiceException("Could not load package " + packageId + " from PACKAGE-SERVICE: " + ex.getMessage());
        }
    }
}
