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
class ProjectIntegrationTest extends TestJwtProperties {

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
    void requiresAuthenticationForProtectedRoutesAndDeniesUnknownRoutes() throws Exception {
        UUID projectId = UUID.randomUUID();
        mockMvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/projects/{projectId}/steps", projectId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/unconfigured"))
                .andExpect(status().isUnauthorized());
        RegisteredUser user = registerUser();
        mockMvc.perform(get("/api/unconfigured")
                        .header("Authorization", bearer(user.accessToken())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Untitled\",\"subject\":\"Miniature\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void isolatesProjectCrudToAuthenticatedOwner() throws Exception {
        RegisteredUser owner = registerUser();
        RegisteredUser otherUser = registerUser();
        String createResponse = mockMvc.perform(post("/api/projects")
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"My project\",\"subject\":\"Knight\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("planned"))
                .andExpect(jsonPath("$.progress").value(0))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String projectId = JsonPath.read(createResponse, "$.id");

        mockMvc.perform(get("/api/projects")
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(projectId))
                .andExpect(jsonPath("$[0].completedStepCount").value(0))
                .andExpect(jsonPath("$[0].totalStepCount").value(0));
        mockMvc.perform(get("/api/projects")
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/projects/{projectId}", projectId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/projects/{projectId}", projectId)
                        .header("Authorization", bearer(otherUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hijack\",\"subject\":\"Other\",\"status\":\"planned\",\"progress\":0}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/projects/{projectId}", projectId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/projects/{projectId}", projectId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated project\",\"subject\":\"Knight\",\"status\":\"completed\",\"progress\":0.25}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated project"))
                .andExpect(jsonPath("$.status").value("completed"))
                .andExpect(jsonPath("$.progress").value(0.25));

        mockMvc.perform(delete("/api/projects/{projectId}", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/{projectId}", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNotFound());
    }

    @Test
    void createsAppendsReordersAndManagesPaintsOnOwnedSteps() throws Exception {
        RegisteredUser owner = registerUser();
        RegisteredUser otherUser = registerUser();
        String projectId = createProject(owner);
        UUID paintId = firstPaintId();
        String firstStepId = createStep(owner, projectId, "Basecoat", "Apply basecoat.");
        String secondStepId = createStep(owner, projectId, "Shade", "Apply a thin wash.");

        mockMvc.perform(get("/api/projects/{projectId}/steps", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stepOrder").value(1))
                .andExpect(jsonPath("$[1].stepOrder").value(2));

        mockMvc.perform(get("/api/projects/{projectId}/steps", projectId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/projects/{projectId}/steps/{stepId}", projectId, firstStepId)
                        .header("Authorization", bearer(otherUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unauthorized\",\"instructions\":\"Test instructions.\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/projects/{projectId}/steps/{stepId}/paints", projectId, firstStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paintIds\":[\"" + paintId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paints[0].id").value(paintId.toString()));

        mockMvc.perform(put("/api/projects/{projectId}/steps/{stepId}/completion", projectId, firstStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isCompleted\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isCompleted").value(true));

        mockMvc.perform(put("/api/projects/{projectId}/steps/reorder", projectId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderedStepIds\":[\"" + secondStepId + "\",\"" + firstStepId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[0].id").value(secondStepId))
                .andExpect(jsonPath("$.steps[0].stepOrder").value(1))
                .andExpect(jsonPath("$.steps[1].id").value(firstStepId))
                .andExpect(jsonPath("$.steps[1].stepOrder").value(2));

        mockMvc.perform(get("/api/projects/{projectId}/steps", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(secondStepId))
                .andExpect(jsonPath("$[1].id").value(firstStepId))
                .andExpect(jsonPath("$[1].paints[0].id").value(paintId.toString()));

        mockMvc.perform(put("/api/projects/{projectId}/steps/{stepId}", projectId, secondStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Edited shade\",\"instructions\":\"Thin glaze.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Edited shade"));

        mockMvc.perform(put("/api/projects/{projectId}/steps/{stepId}/paints", projectId, firstStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paintIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paints").isEmpty());

        mockMvc.perform(delete("/api/projects/{projectId}/steps/{stepId}", projectId, secondStepId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/{projectId}/steps", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].stepOrder").value(1));
    }

    @Test
    void returnsNotFoundForUnknownProjectAndStepIds() throws Exception {
        RegisteredUser user = registerUser();
        UUID unknownProjectId = UUID.randomUUID();
        UUID unknownStepId = UUID.randomUUID();

        mockMvc.perform(get("/api/projects/{projectId}", unknownProjectId)
                        .header("Authorization", bearer(user.accessToken())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/{projectId}/steps", unknownProjectId)
                        .header("Authorization", bearer(user.accessToken())))
                .andExpect(status().isNotFound());

        String projectId = createProject(user);
        mockMvc.perform(put("/api/projects/{projectId}/steps/{stepId}", projectId, unknownStepId)
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Missing\",\"instructions\":\"Missing step instructions.\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void projectListCalculatesStepProgressInBatch() throws Exception {
        RegisteredUser user = registerUser();
        String projectId = createProject(user);
        String firstStepId = createStep(user, projectId, "Basecoat", "Apply basecoat.");
        createStep(user, projectId, "Shade", "Apply shade.");
        mockMvc.perform(put(
                                "/api/projects/{projectId}/steps/{stepId}/completion",
                                projectId,
                                firstStepId)
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isCompleted\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/projects")
                        .header("Authorization", bearer(user.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(projectId))
                .andExpect(jsonPath("$[0].completedStepCount").value(1))
                .andExpect(jsonPath("$[0].totalStepCount").value(2))
                .andExpect(jsonPath("$[0].lastStepCompletedAt").isNotEmpty());
    }

    private String createProject(RegisteredUser user) throws Exception {
        String response = mockMvc.perform(post("/api/projects")
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"My project\",\"subject\":\"Miniature\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String createStep(
            RegisteredUser user,
            String projectId,
            String title,
            String instructions) throws Exception {
        String escapedInstructions = instructions.replace("\"", "\\\"");
        String response = mockMvc.perform(post("/api/projects/{projectId}/steps", projectId)
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"instructions\":\"" + escapedInstructions + "\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.id");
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
