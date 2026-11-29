package com.voyagecraft.payment.client;

import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.beans.factory.annotation.Value;
import java.util.concurrent.atomic.AtomicInteger;

import com.voyagecraft.payment.exception.DownstreamServiceException;
import com.voyagecraft.payment.exception.InvalidPaymentRequestException;

@Component
public class PackageClient {

    private final RestClient restClient;
    private final DiscoveryClient discoveryClient;
    private final String internalServiceToken;
    private final AtomicInteger instanceCursor = new AtomicInteger();

    public PackageClient(
            RestClient.Builder restClientBuilder,
            DiscoveryClient discoveryClient,
            @Value("${services.internal-token:local-only-change-me}") String internalServiceToken) {
        this.restClient = restClientBuilder.build();
        this.discoveryClient = discoveryClient;
        this.internalServiceToken = internalServiceToken;
    }

    public void reserveCapacity(Long packageId, int travelers, String authorizationHeader) {
        invokePackagePut("/packages/" + packageId + "/reserve?travelers=" + travelers, authorizationHeader);
    }

    public void releaseCapacity(Long packageId, int travelers, String authorizationHeader) {
        invokePackagePut("/packages/" + packageId + "/release?travelers=" + travelers, authorizationHeader);
    }

    private void invokePackagePut(String pathAndQuery, String authorizationHeader) {
        var instances = discoveryClient.getInstances("PACKAGE-SERVICE");
        if (instances == null || instances.isEmpty()) {
            throw new DownstreamServiceException("PACKAGE-SERVICE is not available in Eureka");
        }

        int index = Math.floorMod(instanceCursor.getAndIncrement(), instances.size());
        String packageUrl = instances.get(index).getUri().toString() + pathAndQuery;
        try {
            restClient.put()
                    .uri(packageUrl)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .header("X-Internal-Service-Token", internalServiceToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                throw new InvalidPaymentRequestException("Package capacity update failed: " + ex.getResponseBodyAsString());
            }
            throw new DownstreamServiceException("PACKAGE-SERVICE returned error: " + ex.getStatusCode());
        } catch (RestClientException ex) {
            throw new DownstreamServiceException("Failed to communicate with PACKAGE-SERVICE: " + ex.getMessage());
        }
    }
}
