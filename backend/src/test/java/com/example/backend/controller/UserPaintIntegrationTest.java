package com.example.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.example.backend.TestJwtProperties;
import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.service.PaintService;

@SpringBootTest
@Transactional
class UserPaintIntegrationTest extends TestJwtProperties {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    @Autowired
    private PaintService paintService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters((Filter) springSecurityFilterChain)
                .build();
    }

    @Test
    void requiresAuthenticationForAllOwnershipOperations() throws Exception {
        UUID paintId = firstPaintId();
        mockMvc.perform(get("/api/user/paints")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/user/paints/{paintId}", paintId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OWNED\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/user/paints/{paintId}", paintId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void managesOwnershipAndNeverExposesAnotherUsersRecords() throws Exception {
        UUID paintId = firstPaintId();
        RegisteredUser firstUser = registerUser();
        RegisteredUser secondUser = registerUser();

        mockMvc.perform(get("/api/user/paints")
                        .header("Authorization", bearer(firstUser.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(put("/api/user/paints/{paintId}", paintId)
                        .header("Authorization", bearer(firstUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OWNED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paintId").value(paintId.toString()))
                .andExpect(jsonPath("$.status").value("OWNED"))
                .andExpect(jsonPath("$.paint.id").value(paintId.toString()));

        mockMvc.perform(put("/api/user/paints/{paintId}", paintId)
                        .header("Authorization", bearer(firstUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"WANTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WANTED"));

        mockMvc.perform(get("/api/user/paints")
                        .header("Authorization", bearer(firstUser.accessToken()))
                        .param("status", "WANTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("WANTED"));
        mockMvc.perform(get("/api/user/paints")
                        .header("Authorization", bearer(firstUser.accessToken()))
                        .param("status", "OWNED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/user/paints")
                        .header("Authorization", bearer(secondUser.accessToken()))
                        .param("userId", firstUser.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(put("/api/user/paints/{paintId}", paintId)
                        .header("Authorization", bearer(secondUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OWNED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OWNED"));
        mockMvc.perform(get("/api/user/paints")
                        .header("Authorization", bearer(firstUser.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("WANTED"));

        mockMvc.perform(delete("/api/user/paints/{paintId}", paintId)
                        .header("Authorization", bearer(secondUser.accessToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/user/paints")
                        .header("Authorization", bearer(secondUser.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/user/paints")
                        .header("Authorization", bearer(firstUser.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("WANTED"));

        mockMvc.perform(delete("/api/user/paints/{paintId}", paintId)
                        .header("Authorization", bearer(firstUser.accessToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/user/paints")
                        .header("Authorization", bearer(firstUser.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void rejectsUnknownPaintIdsAndInvalidStatuses() throws Exception {
        RegisteredUser user = registerUser();
        UUID missingPaintId = UUID.randomUUID();

        mockMvc.perform(put("/api/user/paints/{paintId}", missingPaintId)
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OWNED\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/user/paints/{paintId}", firstPaintId())
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNOWNED\"}"))
                .andExpect(status().isBadRequest());
    }

    private UUID firstPaintId() {
        PaintResponse paint = paintService.getPaints(null, null, null).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Paint catalog is empty."));
        return paint.id();
    }

    private RegisteredUser registerUser() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"PaintbenchPass123\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String response = result.getResponse().getContentAsString();
        return new RegisteredUser(
                UUID.fromString(JsonPath.read(response, "$.user.id")),
                JsonPath.read(response, "$.accessToken"));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record RegisteredUser(UUID id, String accessToken) {
    }
}
