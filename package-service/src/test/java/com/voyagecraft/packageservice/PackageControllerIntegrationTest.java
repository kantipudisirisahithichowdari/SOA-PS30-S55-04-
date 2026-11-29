package com.voyagecraft.packageservice;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@SpringBootTest
@AutoConfigureMockMvc
class PackageControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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
    void seededPackagesAreSearchableAndRbacEnforcedOnCreate() throws Exception {
        // Public search works without token
        mockMvc.perform(get("/packages/search").param("query", "Goa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Goa Beach Escape"));

        mockMvc.perform(get("/packages/recommendations")
                .param("category", "BEACH")
                .param("travelers", "2"))
                .andExpect(status().isOk());

        String createPayload = """
                {
                  "name": "Andaman Coral Reef",
                  "description": "4 days scuba and island hopping adventure",
                  "category": "BEACH",
                  "durationDays": 4,
                  "price": 24000.0,
                  "availableSeats": 12,
                  "destinations": [{"city": "Port Blair", "country": "India"}]
                }
                """;

        String userToken = generateToken("user@voyagecraft.com", "USER");
        String adminToken = generateToken("admin@voyagecraft.com", "ADMIN");

        // USER cannot create package -> 403 Forbidden
        mockMvc.perform(post("/packages")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
                .andExpect(status().isForbidden());

        // ADMIN can create package -> 201 Created
        String createdJson = mockMvc.perform(post("/packages")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Andaman Coral Reef"))
                .andReturn().getResponse().getContentAsString();

        assertThat(createdJson).contains("Andaman Coral Reef");

        // Authenticated USER can submit a review -> 201 Created
        String reviewPayload = """
                {
                  "reviewerName": "Siri",
                  "rating": 5,
                  "comment": "Crystal clear water and great itinerary!"
                }
                """;
        mockMvc.perform(post("/packages/1/reviews")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(reviewPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5));

        // Reserve and release capacity
        mockMvc.perform(put("/packages/1/reserve")
                .header("Authorization", "Bearer " + userToken)
                .header("X-Internal-Service-Token", "wrong-token")
                .param("travelers", "2"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/packages/1/reserve")
                .header("Authorization", "Bearer " + userToken)
                .header("X-Internal-Service-Token", "local-only-change-me")
                .param("travelers", "2"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/packages/1/release")
                .header("Authorization", "Bearer " + userToken)
                .header("X-Internal-Service-Token", "local-only-change-me")
                .param("travelers", "2"))
                .andExpect(status().isOk());
    }
}

