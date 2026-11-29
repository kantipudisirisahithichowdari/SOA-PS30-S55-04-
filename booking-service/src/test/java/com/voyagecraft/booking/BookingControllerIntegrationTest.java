package com.voyagecraft.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.voyagecraft.booking.client.PaymentClient;
import com.voyagecraft.booking.client.PackageClient;
import com.voyagecraft.booking.dto.PackageSummary;
import com.voyagecraft.booking.dto.PaymentRequest;
import com.voyagecraft.booking.dto.PaymentResponse;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@SpringBootTest
@AutoConfigureMockMvc
class BookingControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentClient paymentClient;

    @MockBean
    private PackageClient packageClient;

    @Value("${jwt.secret}")
    private String jwtSecret;

    private String generateToken(String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();
    }

    @Test
    void bookingFlowAndPaymentContractVerification() throws Exception {
        PaymentResponse mockResponse = new PaymentResponse();
        mockResponse.setId(1L);
        mockResponse.setBookingId(1L);
        mockResponse.setAmount(18000.0);
        mockResponse.setPaymentStatus("SUCCESS");
        mockResponse.setTransactionId("TXN-TEST9999");

        when(paymentClient.processPayment(any(PaymentRequest.class), anyString())).thenReturn(mockResponse);
        PackageSummary catalogPackage = new PackageSummary();
        catalogPackage.setId(2L);
        catalogPackage.setPrice(10000.0);
        catalogPackage.setActive(true);
        when(packageClient.getPackage(2L)).thenReturn(catalogPackage);

        String userToken = generateToken("siri@voyagecraft.com", "USER");
        String adminToken = generateToken("admin@voyagecraft.com", "ADMIN");

        // Unauthenticated fails with 401
        mockMvc.perform(get("/bookings/my"))
                .andExpect(status().isUnauthorized());

        String bookingPayload = """
                {
                  "userId": 1,
                  "packageId": 2,
                  "numberOfTravelers": 2,
                  "totalAmount": 1.0,
                  "promoCode": "VOYAGE10"
                }
                """;

        mockMvc.perform(post("/bookings")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.discountAmount").value(2000.0))
                .andExpect(jsonPath("$.totalAmount").value(20000.0))
                .andExpect(jsonPath("$.finalAmount").value(18000.0))
                .andExpect(jsonPath("$.transactionId").value("TXN-TEST9999"));

        // Contract verification: assert outgoing PaymentRequest matches payment-service contract
        ArgumentCaptor<PaymentRequest> captor = ArgumentCaptor.forClass(PaymentRequest.class);
        verify(paymentClient).processPayment(captor.capture(), anyString());
        PaymentRequest sent = captor.getValue();
        assertThat(sent.getBookingId()).isNotNull();
        assertThat(sent.getPackageId()).isEqualTo(2L);
        assertThat(sent.getNumberOfTravelers()).isEqualTo(2);
        assertThat(sent.getAmount()).isEqualTo(18000.0);

        // User can see their own bookings
        mockMvc.perform(get("/bookings/my")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userEmail").value("siri@voyagecraft.com"));

        // USER cannot list all bookings -> 403, ADMIN can -> 200
        mockMvc.perform(get("/bookings")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/bookings")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // Cancel booking triggers refund
        mockMvc.perform(put("/bookings/1/cancel")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingStatus").value("CANCELLED"));
    }
}

