package com.voyagecraft.booking.client;

import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.beans.factory.annotation.Value;
import java.util.concurrent.atomic.AtomicInteger;

import com.voyagecraft.booking.dto.PaymentRequest;
import com.voyagecraft.booking.dto.PaymentResponse;
import com.voyagecraft.booking.exception.DownstreamServiceException;
import com.voyagecraft.booking.exception.InvalidBookingException;

@Component
public class PaymentClient {

    private final RestClient restClient;
    private final DiscoveryClient discoveryClient;
    private final String internalServiceToken;
    private final AtomicInteger instanceCursor = new AtomicInteger();

    public PaymentClient(
            RestClient.Builder restClientBuilder,
            DiscoveryClient discoveryClient,
            @Value("${services.internal-token:local-only-change-me}") String internalServiceToken) {
        this.restClient = restClientBuilder.build();
        this.discoveryClient = discoveryClient;
        this.internalServiceToken = internalServiceToken;
    }

    public PaymentResponse processPayment(
            PaymentRequest request,
            String authorizationHeader) {

        String baseUrl = resolvePaymentServiceUrl();
        try {
            return restClient.post()
                    .uri(baseUrl + "/payments")
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .header("X-Internal-Service-Token", internalServiceToken)
                    .body(request)
                    .retrieve()
                    .body(PaymentResponse.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                throw new InvalidBookingException("Payment rejected: " + ex.getResponseBodyAsString());
            }
            throw new DownstreamServiceException("PAYMENT-SERVICE error: " + ex.getStatusCode());
        } catch (RestClientException ex) {
            throw new DownstreamServiceException("Failed to reach PAYMENT-SERVICE: " + ex.getMessage());
        }
    }

    public PaymentResponse refundPayment(
            Long bookingId,
            Long packageId,
            Integer numberOfTravelers,
            String authorizationHeader) {

        String baseUrl = resolvePaymentServiceUrl();
        String refundUrl = baseUrl + "/payments/booking/" + bookingId
                + "/refund?packageId=" + packageId
                + "&numberOfTravelers=" + numberOfTravelers;
        try {
            return restClient.put()
                    .uri(refundUrl)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .header("X-Internal-Service-Token", internalServiceToken)
                    .retrieve()
                    .body(PaymentResponse.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                throw new InvalidBookingException("Refund failed: " + ex.getResponseBodyAsString());
            }
            throw new DownstreamServiceException("PAYMENT-SERVICE refund error: " + ex.getStatusCode());
        } catch (RestClientException ex) {
            throw new DownstreamServiceException("Failed to reach PAYMENT-SERVICE for refund: " + ex.getMessage());
        }
    }

    private String resolvePaymentServiceUrl() {
        var instances = discoveryClient.getInstances("PAYMENT-SERVICE");
        if (instances == null || instances.isEmpty()) {
            throw new DownstreamServiceException("PAYMENT-SERVICE is not available in Eureka");
        }
        int index = Math.floorMod(instanceCursor.getAndIncrement(), instances.size());
        return instances.get(index).getUri().toString();
    }
}
