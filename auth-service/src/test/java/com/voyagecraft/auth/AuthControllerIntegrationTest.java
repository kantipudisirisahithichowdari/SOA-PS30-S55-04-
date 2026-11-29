package com.voyagecraft.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registerLoginProfileAndRbacFlowWorksEndToEnd() throws Exception {
        String registerPayload = """
                {
                  "name": "Traveler One",
                  "email": "traveler1@voyagecraft.com",
                  "password": "password123"
                }
                """;

        MvcResult regResult = mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("USER"))
                .andReturn();

        String userToken = objectMapper.readTree(regResult.getResponse().getContentAsString()).get("token").asText();
        assertThat(userToken).isNotBlank();

        // Duplicate registration returns 409 Conflict
        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerPayload))
                .andExpect(status().isConflict());

        // Unauthenticated /auth/me returns 401
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized());

        // Authenticated /auth/me returns 200
        mockMvc.perform(get("/auth/me")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("traveler1@voyagecraft.com"));

        // USER cannot access /auth/admin/users -> 403 Forbidden
        mockMvc.perform(get("/auth/admin/users")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Seeded ADMIN login succeeds and can access /auth/admin/users -> 200 OK
        String adminLogin = """
                {
                  "email": "admin@voyagecraft.com",
                  "password": "Admin@1234567"
                }
                """;
        MvcResult adminResult = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminLogin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();

        JsonNode adminJson = objectMapper.readTree(adminResult.getResponse().getContentAsString());
        String adminToken = adminJson.get("token").asText();

        mockMvc.perform(get("/auth/admin/users")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").isNotEmpty());
    }

    @Test
    void invalidRegistrationPayloadReturns400ValidationError() throws Exception {
        String badPayload = """
                {
                  "name": "",
                  "email": "not-an-email",
                  "password": "123"
                }
                """;

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(badPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"));
    }
}

