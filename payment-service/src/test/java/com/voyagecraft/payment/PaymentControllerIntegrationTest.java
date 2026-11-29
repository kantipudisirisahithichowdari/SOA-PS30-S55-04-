package com.voyagecraft.payment;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.voyagecraft.payment.client.PackageClient;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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
    void processRefundAndRbacWorkEndToEnd() throws Exception {
        String userToken = generateToken("siri@voyagecraft.com", "USER");
        String adminToken = generateToken("admin@voyagecraft.com", "ADMIN");

        // Unauthenticated fails with 401
        mockMvc.perform(get("/payments"))
                .andExpect(status().isUnauthorized());

        String payload = """
                {
                  "bookingId": 101,
                  "amount": 15000.0,
                  "packageId": 5,
                  "numberOfTravelers": 3
                }
                """;

        mockMvc.perform(post("/payments")
                .header("Authorization", "Bearer " + userToken)
                .header("X-Internal-Service-Token", "wrong-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/payments")
                .header("Authorization", "Bearer " + userToken)
                .header("X-Internal-Service-Token", "local-only-change-me")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").value(101))
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESS"));

        verify(packageClient).reserveCapacity(5L, 3, "Bearer " + userToken);

        // USER cannot list all payments -> 403, ADMIN can -> 200
        mockMvc.perform(get("/payments")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/payments")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookingId").value(101));

        // Refund marks REFUNDED and releases seats
        mockMvc.perform(put("/payments/booking/101/refund")
                .header("Authorization", "Bearer " + userToken)
                .header("X-Internal-Service-Token", "local-only-change-me")
                .param("packageId", "5")
                .param("numberOfTravelers", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("REFUNDED"));

        verify(packageClient).releaseCapacity(5L, 3, "Bearer " + userToken);
    }
}

