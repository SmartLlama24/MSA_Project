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
class PaintingSchemeIntegrationTest extends TestJwtProperties {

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
    void requiresAuthenticationForSchemesAndSteps() throws Exception {
        UUID schemeId = UUID.randomUUID();
        mockMvc.perform(get("/api/painting-schemes"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/painting-schemes/{schemeId}/steps", schemeId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/painting-schemes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Untitled scheme\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void isolatesSchemeCrudToAuthenticatedOwner() throws Exception {
        RegisteredUser owner = registerUser();
        RegisteredUser otherUser = registerUser();
        String schemeId = createScheme(owner, "My scheme");

        mockMvc.perform(get("/api/painting-schemes")
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(schemeId))
                .andExpect(jsonPath("$[0].stepCount").value(0));
        mockMvc.perform(get("/api/painting-schemes")
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/painting-schemes/{schemeId}", schemeId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/painting-schemes/{schemeId}", schemeId)
                        .header("Authorization", bearer(otherUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hijack\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/painting-schemes/{schemeId}", schemeId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/painting-schemes/{schemeId}", schemeId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated scheme\",\"description\":\"Updated description\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated scheme"))
                .andExpect(jsonPath("$.description").value("Updated description"));

        mockMvc.perform(delete("/api/painting-schemes/{schemeId}", schemeId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/painting-schemes/{schemeId}", schemeId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNotFound());
    }

    @Test
    void appendsReordersAndManagesOwnedSchemeStepsAndPaints() throws Exception {
        RegisteredUser owner = registerUser();
        RegisteredUser otherUser = registerUser();
        String schemeId = createScheme(owner, "Layering recipe");
        UUID paintId = firstPaintId();
        String firstStepId = createStep(owner, schemeId, "Basecoat", "Apply the basecoat.");
        String secondStepId = createStep(owner, schemeId, "Shade", "Apply the shade.");
        String thirdStepId = createStep(owner, schemeId, "Highlight", "Apply highlights.");

        mockMvc.perform(get("/api/painting-schemes/{schemeId}/steps", schemeId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stepOrder").value(1))
                .andExpect(jsonPath("$[1].stepOrder").value(2))
                .andExpect(jsonPath("$[2].stepOrder").value(3));
        mockMvc.perform(get("/api/painting-schemes/{schemeId}/steps", schemeId)
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/{stepId}", schemeId, firstStepId)
                        .header("Authorization", bearer(otherUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unauthorized\",\"description\":\"Not permitted.\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put(
                                "/api/painting-schemes/{schemeId}/steps/{stepId}/paints",
                                schemeId,
                                firstStepId)
                        .header("Authorization", bearer(otherUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paintIds\":[]}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/{stepId}/paints", schemeId, firstStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paintIds\":[\"" + paintId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paints[0].id").value(paintId.toString()));
        mockMvc.perform(put(
                                "/api/painting-schemes/{schemeId}/steps/{stepId}/paints",
                                schemeId,
                                firstStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paintIds\":[\"" + UUID.randomUUID() + "\"]}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/reorder", schemeId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderedStepIds\":[\""
                                + thirdStepId + "\",\"" + firstStepId + "\",\"" + secondStepId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[0].id").value(thirdStepId))
                .andExpect(jsonPath("$.steps[0].stepOrder").value(1))
                .andExpect(jsonPath("$.steps[1].id").value(firstStepId))
                .andExpect(jsonPath("$.steps[1].stepOrder").value(2))
                .andExpect(jsonPath("$.steps[2].id").value(secondStepId))
                .andExpect(jsonPath("$.steps[2].stepOrder").value(3));

        mockMvc.perform(get("/api/painting-schemes/{schemeId}", schemeId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[0].id").value(thirdStepId))
                .andExpect(jsonPath("$.steps[1].paints[0].id").value(paintId.toString()));

        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/{stepId}", schemeId, secondStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Edited shade\",\"description\":\"A thin glaze.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Edited shade"));
        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/{stepId}/paints", schemeId, firstStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paintIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paints").isEmpty());
        mockMvc.perform(delete("/api/painting-schemes/{schemeId}/steps/{stepId}", schemeId, secondStepId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/painting-schemes/{schemeId}/steps", schemeId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].stepOrder").value(1))
                .andExpect(jsonPath("$[1].stepOrder").value(2));
    }

    @Test
    void createsIndependentProjectCopiesFromOwnedScheme() throws Exception {
        RegisteredUser owner = registerUser();
        RegisteredUser otherUser = registerUser();
        UUID paintId = firstPaintId();
        String schemeId = createScheme(owner, "Knight recipe");
        String primeStepId = createStep(owner, schemeId, "Prime", "Prime the model.");
        String shadeStepId = createStep(owner, schemeId, "Shade", "Shade the armor.");
        setStepPaints(owner, schemeId, shadeStepId, paintId);
        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/reorder", schemeId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderedStepIds\":[\"" + shadeStepId + "\",\"" + primeStepId + "\"]}"))
                .andExpect(status().isOk());

        String projectResponse = mockMvc.perform(post("/api/projects/from-scheme")
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"My knight\",\"subject\":\"Knight\",\"schemeId\":\""
                                + schemeId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceSchemeId").value(schemeId))
                .andExpect(jsonPath("$.totalStepCount").value(2))
                .andExpect(jsonPath("$.completedStepCount").value(0))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String projectId = JsonPath.read(projectResponse, "$.id");

        mockMvc.perform(get("/api/projects/{projectId}/steps", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Shade"))
                .andExpect(jsonPath("$[0].stepOrder").value(1))
                .andExpect(jsonPath("$[0].isCompleted").value(false))
                .andExpect(jsonPath("$[0].paints[0].id").value(paintId.toString()))
                .andExpect(jsonPath("$[1].title").value("Prime"))
                .andExpect(jsonPath("$[1].stepOrder").value(2))
                .andExpect(jsonPath("$[1].isCompleted").value(false));

        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/{stepId}", schemeId, shadeStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Scheme shade edited\",\"description\":\"New scheme text.\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/projects/{projectId}/steps", projectId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Shade"));

        String copiedProjectStepId = JsonPath.read(
                mockMvc.perform(get("/api/projects/{projectId}/steps", projectId)
                                .header("Authorization", bearer(owner.accessToken())))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$[0].id");
        mockMvc.perform(put("/api/projects/{projectId}/steps/{stepId}", projectId, copiedProjectStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Project-only edit\",\"instructions\":\"Project copy.\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put(
                                "/api/projects/{projectId}/steps/{stepId}/paints",
                                projectId,
                                copiedProjectStepId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paintIds\":[]}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/painting-schemes/{schemeId}/steps", schemeId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Scheme shade edited"))
                .andExpect(jsonPath("$[0].paints[0].id").value(paintId.toString()))
                .andExpect(jsonPath("$[1].title").value("Prime"));

        mockMvc.perform(post("/api/projects/from-scheme")
                        .header("Authorization", bearer(otherUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"No access\",\"subject\":\"Knight\",\"schemeId\":\""
                                + schemeId + "\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects")
                        .header("Authorization", bearer(otherUser.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void returnsNotFoundForUnknownSchemeAndStepIds() throws Exception {
        RegisteredUser user = registerUser();
        UUID unknownSchemeId = UUID.randomUUID();
        UUID unknownStepId = UUID.randomUUID();

        mockMvc.perform(get("/api/painting-schemes/{schemeId}", unknownSchemeId)
                        .header("Authorization", bearer(user.accessToken())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/painting-schemes/{schemeId}/steps", unknownSchemeId)
                        .header("Authorization", bearer(user.accessToken())))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects/from-scheme")
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Missing scheme project\",\"subject\":\"Knight\",\"schemeId\":\""
                                + unknownSchemeId + "\"}"))
                .andExpect(status().isNotFound());

        String schemeId = createScheme(user, "Recipe");
        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/{stepId}", schemeId, unknownStepId)
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Missing\",\"description\":\"Missing step.\"}"))
                .andExpect(status().isNotFound());
    }

    private String createScheme(RegisteredUser user, String name) throws Exception {
        String response = mockMvc.perform(post("/api/painting-schemes")
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"Reusable recipe\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String createStep(
            RegisteredUser user,
            String schemeId,
            String title,
            String description) throws Exception {
        String response = mockMvc.perform(post("/api/painting-schemes/{schemeId}/steps", schemeId)
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"description\":\"" + description + "\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private void setStepPaints(
            RegisteredUser user,
            String schemeId,
            String stepId,
            UUID paintId) throws Exception {
        mockMvc.perform(put("/api/painting-schemes/{schemeId}/steps/{stepId}/paints", schemeId, stepId)
                        .header("Authorization", bearer(user.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paintIds\":[\"" + paintId + "\"]}"))
                .andExpect(status().isOk());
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
